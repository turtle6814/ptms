import { useState } from 'react';
import { useNavigate, useSearchParams, Link } from 'react-router-dom';
import { createEvent } from '../../api';
import { CreateEventRequest, EventFormat, ScoreRules } from '../../api/types';
import { ConfirmDialog } from '../../components/ConfirmDialog/ConfirmDialog';
import { focusFieldById } from '../../utils/formFocus';
import { AlertCircle, ChevronLeft, Plus, Trash2, Trophy, Users } from 'lucide-react';
import './EventSetup.css';

interface ScoreRulesDraft {
    targetScore: string;
    scoreCap: string;
    winByTwo: boolean;
}

interface PoolDraft {
    name: string;
    teams: string[];
}

interface EventFormErrors {
    eventName?: string;
    format?: string;
    advancementPerPool?: string;
    wildcardCount?: string;
    poolTargetScore?: string;
    poolScoreCap?: string;
    playoffTargetScore?: string;
    playoffScoreCap?: string;
    poolErrors: Record<number, string>;
    teamErrors: Record<string, string>;
    submitError?: string;
}

const EMPTY_ERRORS: EventFormErrors = {
    poolErrors: {},
    teamErrors: {},
};

function sanitizeWholeNumberInput(raw: string): string {
    const digits = raw.replace(/\D/g, '');
    return digits.replace(/^0+(?=\d)/, '');
}

function isPowerOfTwo(n: number): boolean {
    return n > 0 && (n & (n - 1)) === 0;
}

function countClientErrors(errors: EventFormErrors): number {
    let count = 0;
    if (errors.eventName) count++;
    if (errors.format) count++;
    if (errors.advancementPerPool) count++;
    if (errors.wildcardCount) count++;
    if (errors.poolTargetScore) count++;
    if (errors.poolScoreCap) count++;
    if (errors.playoffTargetScore) count++;
    if (errors.playoffScoreCap) count++;
    count += Object.keys(errors.poolErrors).length;
    count += Object.keys(errors.teamErrors).length;
    return count;
}

function findFirstErrorElementId(errors: EventFormErrors, pools: PoolDraft[]): string | null {
    if (errors.eventName) return 'name';
    if (errors.format) return 'format';
    if (errors.advancementPerPool) return 'advancementPerPool';
    if (errors.wildcardCount) return 'wildcardCount';
    if (errors.poolTargetScore) return 'pool-target';
    if (errors.poolScoreCap) return 'pool-cap';
    if (errors.playoffTargetScore) return 'playoff-target';
    if (errors.playoffScoreCap) return 'playoff-cap';

    for (let poolIndex = 0; poolIndex < pools.length; poolIndex++) {
        const pool = pools[poolIndex];
        for (let teamIndex = 0; teamIndex < pool.teams.length; teamIndex++) {
            if (errors.teamErrors[`${poolIndex}-${teamIndex}`]) {
                return `team-${poolIndex}-${teamIndex}`;
            }
        }
        if (errors.poolErrors[poolIndex]) {
            const firstEmptyIndex = pool.teams.findIndex((t) => !t.trim());
            if (firstEmptyIndex >= 0) {
                return `team-${poolIndex}-${firstEmptyIndex}`;
            }
            return `pool-${poolIndex}`;
        }
    }

    return null;
}

export function EventSetup() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const tournamentId = searchParams.get('tournamentId');

    const [eventName, setEventName] = useState('');
    const [format, setFormat] = useState<EventFormat>('POOL_TO_ELIMINATION');
    const [advancementPerPool, setAdvancementPerPool] = useState('2');
    const [wildcardCount, setWildcardCount] = useState('0');

    const [poolRules, setPoolRules] = useState<ScoreRulesDraft>({ targetScore: '11', winByTwo: true, scoreCap: '15' });
    const [playoffRules, setPlayoffRules] = useState<ScoreRulesDraft>({ targetScore: '15', winByTwo: true, scoreCap: '21' });

    // Initial state: 1 pool with 2 empty slots
    const [pools, setPools] = useState<PoolDraft[]>([
        { name: 'Pool A', teams: ['', ''] }
    ]);

    const [loading, setLoading] = useState(false);
    const [pendingEvent, setPendingEvent] = useState<CreateEventRequest | null>(null);
    const [errors, setErrors] = useState<EventFormErrors>(EMPTY_ERRORS);

    const clearTopologyErrors = () => {
        setErrors((prev) => ({
            ...prev,
            format: undefined,
            advancementPerPool: undefined,
            wildcardCount: undefined,
            submitError: undefined,
        }));
    };

    const clearPoolAndTeamErrors = () => {
        setErrors((prev) => ({
            ...prev,
            format: undefined,
            advancementPerPool: undefined,
            wildcardCount: undefined,
            poolErrors: {},
            teamErrors: {},
            submitError: undefined,
        }));
    };

    const addPool = () => {
        const nextPoolName = `Pool ${String.fromCharCode(65 + pools.length)}`;
        setPools([
            ...pools,
            { name: nextPoolName, teams: ['', ''] }
        ]);
        clearPoolAndTeamErrors();
    };

    const removePool = (index: number) => {
        if (pools.length > 1) {
            const newPools = pools.filter((_, i) => i !== index);
            const renumbered = newPools.map((pool, i) => ({
                ...pool,
                name: `Pool ${String.fromCharCode(65 + i)}`
            }));
            setPools(renumbered);
            clearPoolAndTeamErrors();
        }
    };

    const updateTeamName = (poolIndex: number, teamIndex: number, name: string) => {
        const newPools = pools.map((pool, i) =>
            i === poolIndex
                ? { ...pool, teams: pool.teams.map((t, j) => (j === teamIndex ? name : t)) }
                : pool
        );
        setPools(newPools);
        clearPoolAndTeamErrors();
    };

    const addTeamSlot = (poolIndex: number) => {
        const newPools = pools.map((pool, i) =>
            i === poolIndex ? { ...pool, teams: [...pool.teams, ''] } : pool
        );
        setPools(newPools);
        clearPoolAndTeamErrors();
    };

    const removeTeamSlot = (poolIndex: number, teamIndex: number) => {
        const newPools = pools.map((pool, i) => {
            if (i !== poolIndex || pool.teams.length <= 2) return pool;
            return { ...pool, teams: pool.teams.filter((_, j) => j !== teamIndex) };
        });
        setPools(newPools);
        clearPoolAndTeamErrors();
    };

    const validateAll = (): {
        nextErrors: EventFormErrors;
        parsedAdvancement: number;
        parsedWildcards: number;
        parsedPoolRules?: ScoreRules;
        parsedPlayoffRules?: ScoreRules;
    } => {
        const nextErrors: EventFormErrors = {
            poolErrors: {},
            teamErrors: {},
        };

        if (!eventName.trim()) {
            nextErrors.eventName = 'Please enter an event name';
        }

        // Validate pools & detect cross-pool case-insensitive duplicate teams
        const seenTeams = new Map<string, Array<{ poolIndex: number; teamIndex: number; poolName: string }>>();
        const validTeamCounts: number[] = [];

        pools.forEach((pool, poolIndex) => {
            let validCount = 0;
            pool.teams.forEach((rawTeam, teamIndex) => {
                const trimmed = rawTeam.trim();
                if (!trimmed) return;
                validCount++;
                const key = trimmed.toLowerCase();
                const list = seenTeams.get(key) ?? [];
                list.push({ poolIndex, teamIndex, poolName: pool.name });
                seenTeams.set(key, list);
            });
            validTeamCounts.push(validCount);
            if (validCount < 2) {
                nextErrors.poolErrors[poolIndex] = `${pool.name} needs at least 2 teams`;
            }
        });

        seenTeams.forEach((occurrences) => {
            if (occurrences.length <= 1) return;
            occurrences.forEach((entry) => {
                const otherPools = Array.from(
                    new Set(occurrences.filter((o) => o.poolIndex !== entry.poolIndex).map((o) => o.poolName))
                );
                const samePoolDup = occurrences.some(
                    (o) => o.poolIndex === entry.poolIndex && o.teamIndex !== entry.teamIndex
                );
                const msg = otherPools.length > 0
                    ? `Duplicate team name (also in ${otherPools.join(', ')})`
                    : samePoolDup
                        ? `Duplicate team name in ${entry.poolName}`
                        : 'Duplicate team name';
                nextErrors.teamErrors[`${entry.poolIndex}-${entry.teamIndex}`] = msg;
            });
        });

        // Validate advancement & wildcards
        const parsedAdvancement = Number.parseInt(advancementPerPool, 10);
        const advancementValid = Number.isInteger(parsedAdvancement) && parsedAdvancement >= 1 && parsedAdvancement <= 100;
        if (!advancementValid) {
            nextErrors.advancementPerPool = 'Enter a whole number between 1 and 100';
        }

        const parsedWildcards = wildcardCount === '' ? 0 : Number.parseInt(wildcardCount, 10);
        const wildcardsValid = Number.isInteger(parsedWildcards) && parsedWildcards >= 0 && parsedWildcards <= 100;
        if (!wildcardsValid) {
            nextErrors.wildcardCount = 'Enter a whole number between 0 and 100';
        }

        // Playoff topology checks
        if (format !== 'ROUND_ROBIN_ONLY' && advancementValid && wildcardsValid) {
            const minPoolSize = Math.min(...validTeamCounts);
            const hasFullPools = Object.keys(nextErrors.poolErrors).length === 0;

            if (hasFullPools && parsedAdvancement > minPoolSize) {
                nextErrors.advancementPerPool = `Cannot exceed the smallest pool size (${minPoolSize})`;
            } else if (parsedAdvancement % 2 !== 0 && pools.length % 2 !== 0) {
                nextErrors.advancementPerPool = 'Odd advancing count with an odd number of pools needs a round-1 bye (use an even value or even pool count)';
            }

            if (parsedWildcards % 2 !== 0) {
                nextErrors.wildcardCount = 'Wildcard slots must be an even number';
            } else if (hasFullPools && !nextErrors.advancementPerPool) {
                const remainingTeams = validTeamCounts.reduce((sum, count) => sum + Math.max(0, count - parsedAdvancement), 0);
                if (parsedWildcards > remainingTeams) {
                    nextErrors.wildcardCount = `Only ${remainingTeams} non-advancing team${remainingTeams === 1 ? '' : 's'} available for wildcards`;
                }
            }

            if (!nextErrors.advancementPerPool && !nextErrors.wildcardCount) {
                const totalQualifiers = pools.length * parsedAdvancement + parsedWildcards;
                const round1Matches = totalQualifiers / 2;

                if (totalQualifiers < 2) {
                    nextErrors.format = 'Playoffs require at least 2 qualifying teams';
                } else if (format === 'POOL_TO_DOUBLE_ELIMINATION' && (round1Matches < 2 || !isPowerOfTwo(round1Matches))) {
                    nextErrors.format = `Double elimination requires 4, 8, 16, ... total qualifying teams (currently ${totalQualifiers})`;
                } else if (format === 'POOL_TO_SERIES_AB' && round1Matches >= 2 && round1Matches % 2 !== 0) {
                    nextErrors.format = `Series A/B requires an even number of Round-1 matchups (currently ${round1Matches} — adjust pools, advancing teams, or wildcards)`;
                }
            }
        }

        // Validate scoring rules
        const poolTarget = Number.parseInt(poolRules.targetScore, 10);
        const poolCap = Number.parseInt(poolRules.scoreCap, 10);
        if (!Number.isInteger(poolTarget) || poolTarget < 1) {
            nextErrors.poolTargetScore = 'Target score must be at least 1';
        }
        if (!Number.isInteger(poolCap) || poolCap < 1) {
            nextErrors.poolScoreCap = 'Score cap must be at least 1';
        } else if (Number.isInteger(poolTarget) && poolTarget >= 1 && poolCap < poolTarget) {
            nextErrors.poolScoreCap = `Score cap must be at least ${poolTarget}`;
        }

        const parsedPoolRules: ScoreRules | undefined =
            !nextErrors.poolTargetScore && !nextErrors.poolScoreCap
                ? { targetScore: poolTarget, scoreCap: poolCap, winByTwo: poolRules.winByTwo }
                : undefined;

        let parsedPlayoffRules: ScoreRules | undefined;
        if (format !== 'ROUND_ROBIN_ONLY') {
            const playoffTarget = Number.parseInt(playoffRules.targetScore, 10);
            const playoffCap = Number.parseInt(playoffRules.scoreCap, 10);
            if (!Number.isInteger(playoffTarget) || playoffTarget < 1) {
                nextErrors.playoffTargetScore = 'Target score must be at least 1';
            }
            if (!Number.isInteger(playoffCap) || playoffCap < 1) {
                nextErrors.playoffScoreCap = 'Score cap must be at least 1';
            } else if (Number.isInteger(playoffTarget) && playoffTarget >= 1 && playoffCap < playoffTarget) {
                nextErrors.playoffScoreCap = `Score cap must be at least ${playoffTarget}`;
            }

            if (!nextErrors.playoffTargetScore && !nextErrors.playoffScoreCap) {
                parsedPlayoffRules = {
                    targetScore: playoffTarget,
                    scoreCap: playoffCap,
                    winByTwo: playoffRules.winByTwo,
                };
            }
        }

        return {
            nextErrors,
            parsedAdvancement,
            parsedWildcards,
            parsedPoolRules,
            parsedPlayoffRules,
        };
    };

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();

        if (!tournamentId) {
            setErrors({ ...EMPTY_ERRORS, submitError: 'No tournament selected — go back and add an event from a tournament page' });
            return;
        }

        const { nextErrors, parsedAdvancement, parsedWildcards, parsedPoolRules, parsedPlayoffRules } = validateAll();
        const firstErrorId = findFirstErrorElementId(nextErrors, pools);
        if (firstErrorId || !parsedPoolRules) {
            setErrors(nextErrors);
            if (firstErrorId) {
                focusFieldById(firstErrorId);
            }
            return;
        }

        setErrors(EMPTY_ERRORS);
        setPendingEvent({
            name: eventName.trim(),
            format,
            pools: pools.map(pool => ({
                name: pool.name,
                teamNames: pool.teams.map(t => t.trim()).filter(Boolean)
            })),
            advancementPerPool: parsedAdvancement,
            wildcardCount: parsedWildcards,
            poolStageRules: parsedPoolRules,
            ...(parsedPlayoffRules ? { playoffStageRules: parsedPlayoffRules } : {}),
        });
    };

    const handleConfirmCreate = async () => {
        if (!tournamentId || !pendingEvent || loading) return;

        setErrors(EMPTY_ERRORS);
        setLoading(true);

        try {
            const response = await createEvent(tournamentId, pendingEvent);

            if (response.success) {
                setPendingEvent(null);
                navigate(`/tournaments/${tournamentId}`);
            } else {
                setPendingEvent(null);
                setErrors({ ...EMPTY_ERRORS, submitError: response.error || 'Failed to create event' });
            }
        } catch (err) {
            setPendingEvent(null);
            setErrors({ ...EMPTY_ERRORS, submitError: 'An unexpected error occurred' });
            console.error(err);
        } finally {
            setLoading(false);
        }
    };

    const handleBack = () => {
        if (tournamentId) {
            navigate(`/tournaments/${tournamentId}`);
        } else {
            navigate('/tournaments');
        }
    };

    if (!tournamentId) {
        return (
            <div className="setup-container">
                <header className="setup-header">
                    <button onClick={() => navigate('/tournaments')} className="back-button">
                        <ChevronLeft size={20} />
                        Back
                    </button>
                    <h1>No Tournament Selected</h1>
                </header>
                <div className="setup-content">
                    <p>An event must be created from inside a tournament. <Link to="/tournaments">Go to Tournaments</Link> and use "Add Event" from a tournament page.</p>
                </div>
            </div>
        );
    }

    const clientErrorCount = countClientErrors(errors);
    const firstErrorId = findFirstErrorElementId(errors, pools);

    return (
        <div className="setup-container">
            <header className="setup-header">
                <button onClick={handleBack} className="back-button">
                    <ChevronLeft size={20} />
                    Back
                </button>
                <h1>Create New Event</h1>
            </header>

            <div className="setup-content">
                <form onSubmit={handleSubmit} className="setup-form" noValidate>
                    <div className="form-section">
                        <div className="section-header">
                            <h2>Event Details</h2>
                        </div>
                        <div className="input-group">
                            <label htmlFor="name">
                                Event Name<span className="required-mark" aria-hidden="true">*</span>
                            </label>
                            <input
                                type="text"
                                id="name"
                                value={eventName}
                                onChange={(e) => {
                                    setEventName(e.target.value);
                                    if (errors.eventName || errors.submitError) {
                                        setErrors((prev) => ({ ...prev, eventName: undefined, submitError: undefined }));
                                    }
                                }}
                                placeholder="e.g. Summer Pickleball Open 2024"
                                maxLength={255}
                                className={errors.eventName ? 'input-error' : undefined}
                                aria-invalid={Boolean(errors.eventName)}
                                aria-describedby={errors.eventName ? 'name-error' : undefined}
                                disabled={loading}
                            />
                            {errors.eventName && (
                                <p id="name-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{errors.eventName}</span>
                                </p>
                            )}
                        </div>

                        <div className="input-group">
                            <label htmlFor="format">
                                Format<span className="required-mark" aria-hidden="true">*</span>
                            </label>
                            <select
                                id="format"
                                value={format}
                                onChange={(e) => {
                                    setFormat(e.target.value as EventFormat);
                                    clearTopologyErrors();
                                }}
                                className={errors.format ? 'input-error' : undefined}
                                aria-invalid={Boolean(errors.format)}
                                aria-describedby={errors.format ? 'format-error' : undefined}
                                disabled={loading}
                            >
                                <option value="POOL_TO_ELIMINATION">Pool Play + Playoffs</option>
                                <option value="ROUND_ROBIN_ONLY">Round Robin Only</option>
                                <option value="POOL_TO_SERIES_AB">Pool Play + Series A/B</option>
                                <option value="POOL_TO_DOUBLE_ELIMINATION">Pool Play + Double Elimination</option>
                            </select>
                            {errors.format && (
                                <p id="format-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{errors.format}</span>
                                </p>
                            )}
                        </div>

                        <div className="input-group">
                            <label htmlFor="advancementPerPool">
                                Teams Advancing Per Pool<span className="required-mark" aria-hidden="true">*</span>
                            </label>
                            <input
                                type="text"
                                inputMode="numeric"
                                id="advancementPerPool"
                                value={advancementPerPool}
                                placeholder="2"
                                onFocus={(e) => e.currentTarget.select()}
                                onChange={(e) => {
                                    setAdvancementPerPool(sanitizeWholeNumberInput(e.target.value));
                                    clearTopologyErrors();
                                }}
                                className={errors.advancementPerPool ? 'input-error' : undefined}
                                aria-invalid={Boolean(errors.advancementPerPool)}
                                aria-describedby={errors.advancementPerPool ? 'advancement-error' : undefined}
                                disabled={loading}
                            />
                            {errors.advancementPerPool && (
                                <p id="advancement-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{errors.advancementPerPool}</span>
                                </p>
                            )}
                        </div>

                        <div className="input-group">
                            <label htmlFor="wildcardCount">Wildcard Slots</label>
                            <input
                                type="text"
                                inputMode="numeric"
                                id="wildcardCount"
                                value={wildcardCount}
                                placeholder="0"
                                onFocus={(e) => e.currentTarget.select()}
                                onChange={(e) => {
                                    setWildcardCount(sanitizeWholeNumberInput(e.target.value));
                                    clearTopologyErrors();
                                }}
                                onBlur={() => {
                                    if (wildcardCount === '') setWildcardCount('0');
                                }}
                                className={errors.wildcardCount ? 'input-error' : undefined}
                                aria-invalid={Boolean(errors.wildcardCount)}
                                aria-describedby={errors.wildcardCount ? 'wildcard-error' : undefined}
                                disabled={loading}
                            />
                            {errors.wildcardCount && (
                                <p id="wildcard-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{errors.wildcardCount}</span>
                                </p>
                            )}
                        </div>
                    </div>

                    <div className="form-section">
                        <div className="section-header">
                            <h2>Scoring Rules</h2>
                        </div>
                        <div className="pools-grid scoring-rules-grid">
                            <ScoreRulesGroup
                                title="Pool Play"
                                idPrefix="pool"
                                rules={poolRules}
                                targetError={errors.poolTargetScore}
                                capError={errors.poolScoreCap}
                                onChange={(next) => {
                                    setPoolRules(next);
                                    if (errors.poolTargetScore || errors.poolScoreCap || errors.submitError) {
                                        setErrors((prev) => ({
                                            ...prev,
                                            poolTargetScore: undefined,
                                            poolScoreCap: undefined,
                                            submitError: undefined,
                                        }));
                                    }
                                }}
                                disabled={loading}
                            />
                            {format !== 'ROUND_ROBIN_ONLY' && (
                                <ScoreRulesGroup
                                    title="Playoffs"
                                    idPrefix="playoff"
                                    rules={playoffRules}
                                    targetError={errors.playoffTargetScore}
                                    capError={errors.playoffScoreCap}
                                    onChange={(next) => {
                                        setPlayoffRules(next);
                                        if (errors.playoffTargetScore || errors.playoffScoreCap || errors.submitError) {
                                            setErrors((prev) => ({
                                                ...prev,
                                                playoffTargetScore: undefined,
                                                playoffScoreCap: undefined,
                                                submitError: undefined,
                                            }));
                                        }
                                    }}
                                    disabled={loading}
                                />
                            )}
                        </div>
                    </div>

                    <div className="pools-grid">
                        {pools.map((pool, poolIndex) => {
                            const poolError = errors.poolErrors[poolIndex];
                            const hasTeamError = pool.teams.some((_, teamIndex) => Boolean(errors.teamErrors[`${poolIndex}-${teamIndex}`]));
                            const cardHasError = Boolean(poolError || hasTeamError);

                            return (
                                <div
                                    key={poolIndex}
                                    id={`pool-${poolIndex}`}
                                    className={`form-section pool-section${cardHasError ? ' has-error' : ''}`}
                                >
                                    <div className="pool-header">
                                        <h3>{pool.name}</h3>
                                        <div className="pool-header-actions">
                                            <span className="team-count">{pool.teams.filter(t => t.trim()).length} Teams</span>
                                            {pools.length > 1 && (
                                                <button
                                                    type="button"
                                                    onClick={() => removePool(poolIndex)}
                                                    className="remove-pool-btn"
                                                    title="Remove Pool"
                                                >
                                                    <Trash2 size={16} />
                                                </button>
                                            )}
                                        </div>
                                    </div>

                                    {poolError && (
                                        <p className="field-error pool-field-error" role="alert">
                                            <AlertCircle size={14} />
                                            <span>{poolError}</span>
                                        </p>
                                    )}

                                    <div className="teams-list">
                                        {pool.teams.map((team, teamIndex) => {
                                            const teamKey = `${poolIndex}-${teamIndex}`;
                                            const teamError = errors.teamErrors[teamKey];
                                            const markBlankForPoolError = Boolean(poolError && !team.trim());
                                            const showInputError = Boolean(teamError || markBlankForPoolError);

                                            return (
                                                <div key={teamIndex} className="team-input-field">
                                                    <div className="team-input-row">
                                                        <span className="team-number">#{teamIndex + 1}</span>
                                                        <input
                                                            id={`team-${teamKey}`}
                                                            type="text"
                                                            value={team}
                                                            onChange={(e) => updateTeamName(poolIndex, teamIndex, e.target.value)}
                                                            placeholder="Team Name"
                                                            maxLength={255}
                                                            className={showInputError ? 'input-error' : undefined}
                                                            aria-invalid={showInputError}
                                                            aria-describedby={teamError ? `team-error-${teamKey}` : undefined}
                                                            disabled={loading}
                                                        />
                                                        {pool.teams.length > 2 && (
                                                            <button
                                                                type="button"
                                                                onClick={() => removeTeamSlot(poolIndex, teamIndex)}
                                                                className="remove-team-btn"
                                                                disabled={loading}
                                                            >
                                                                <Trash2 size={18} />
                                                            </button>
                                                        )}
                                                    </div>
                                                    {teamError && (
                                                        <p id={`team-error-${teamKey}`} className="field-error team-field-error" role="alert">
                                                            <AlertCircle size={14} />
                                                            <span>{teamError}</span>
                                                        </p>
                                                    )}
                                                </div>
                                            );
                                        })}
                                    </div>

                                    <button
                                        type="button"
                                        onClick={() => addTeamSlot(poolIndex)}
                                        className="add-team-btn"
                                        disabled={loading}
                                    >
                                        <Plus size={18} />
                                        Add Team Slot
                                    </button>
                                </div>
                            );
                        })}

                        {/* Add Pool Button */}
                        <div className="add-pool-section">
                            <button
                                type="button"
                                onClick={addPool}
                                className="add-pool-btn"
                                disabled={loading}
                            >
                                <Plus size={24} />
                                <span>Add Another Pool</span>
                            </button>
                        </div>
                    </div>

                    <div className="form-actions sticky-actions">
                        {errors.submitError && (
                            <div className="error-message" role="alert">
                                <AlertCircle size={16} />
                                <span>{errors.submitError}</span>
                            </div>
                        )}
                        {!errors.submitError && clientErrorCount > 0 && firstErrorId && (
                            <button
                                type="button"
                                className="sticky-error-summary"
                                onClick={() => focusFieldById(firstErrorId)}
                            >
                                <AlertCircle size={16} />
                                <span>
                                    {clientErrorCount} {clientErrorCount === 1 ? 'field needs' : 'fields need'} attention — jump to first issue
                                </span>
                            </button>
                        )}
                        <button
                            type="submit"
                            className="create-btn"
                            disabled={loading}
                        >
                            {loading ? 'Creating...' : 'Create Event'}
                        </button>
                    </div>
                </form>

                <div className="setup-info">
                    <div className="info-card">
                        <Users size={24} />
                        <h3>Builder Guide</h3>
                        <p>
                            Construct your event by adding pools and teams.
                        </p>
                        <ul>
                            <li><strong>Pools:</strong> Add as many as needed (A, B, C...).</li>
                            <li><strong>Teams:</strong> Minimum 2 per pool.</li>
                            <li><strong>Scoring:</strong> Round-robin within pools.</li>
                            <li><strong>Playoffs:</strong> Top teams from each pool advance and cross-seed into Round 1.</li>
                            <li><strong>Wildcards:</strong> Extra playoff spots awarded to the best non-advancing teams across all pools once pool play finishes (ranked by wins, point differential, then points for). Must be an even number since wildcards pair off against each other in Round 1.</li>
                        </ul>
                    </div>
                </div>
            </div>

            <ConfirmDialog
                isOpen={Boolean(pendingEvent)}
                title="Create Event?"
                message="Are you sure you want to create this event?"
                icon={<Trophy size={22} />}
                confirmLabel="Yes"
                cancelLabel="Cancel"
                loadingLabel="Creating..."
                isLoading={loading}
                onConfirm={handleConfirmCreate}
                onCancel={() => {
                    if (!loading) {
                        setPendingEvent(null);
                    }
                }}
            />
        </div>
    );
}

function ScoreRulesGroup({ title, idPrefix, rules, targetError, capError, onChange, disabled }: {
    title: string;
    idPrefix: string;
    rules: ScoreRulesDraft;
    targetError?: string;
    capError?: string;
    onChange: (rules: ScoreRulesDraft) => void;
    disabled: boolean;
}) {
    const hasError = Boolean(targetError || capError);

    return (
        <div className={`form-section pool-section${hasError ? ' has-error' : ''}`}>
            <div className="pool-header">
                <h3>{title}</h3>
            </div>
            <div className="teams-list scoring-rules-list">
                <div className="team-input-field">
                    <div className="team-input-row">
                        <span className="rule-label">Target</span>
                        <input
                            id={`${idPrefix}-target`}
                            type="text"
                            inputMode="numeric"
                            value={rules.targetScore}
                            onFocus={(e) => e.currentTarget.select()}
                            onChange={(e) => onChange({ ...rules, targetScore: sanitizeWholeNumberInput(e.target.value) })}
                            className={targetError ? 'input-error' : undefined}
                            aria-invalid={Boolean(targetError)}
                            aria-describedby={targetError ? `${idPrefix}-target-error` : undefined}
                            disabled={disabled}
                        />
                    </div>
                    {targetError && (
                        <p id={`${idPrefix}-target-error`} className="field-error rule-field-error" role="alert">
                            <AlertCircle size={14} />
                            <span>{targetError}</span>
                        </p>
                    )}
                </div>
                <div className="team-input-field">
                    <div className="team-input-row">
                        <span className="rule-label">Cap</span>
                        <input
                            id={`${idPrefix}-cap`}
                            type="text"
                            inputMode="numeric"
                            value={rules.scoreCap}
                            onFocus={(e) => e.currentTarget.select()}
                            onChange={(e) => onChange({ ...rules, scoreCap: sanitizeWholeNumberInput(e.target.value) })}
                            className={capError ? 'input-error' : undefined}
                            aria-invalid={Boolean(capError)}
                            aria-describedby={capError ? `${idPrefix}-cap-error` : undefined}
                            disabled={disabled}
                        />
                    </div>
                    {capError && (
                        <p id={`${idPrefix}-cap-error`} className="field-error rule-field-error" role="alert">
                            <AlertCircle size={14} />
                            <span>{capError}</span>
                        </p>
                    )}
                </div>
                <label className={`rule-checkbox-row${disabled ? ' is-disabled' : ''}`}>
                    <input
                        type="checkbox"
                        className="rule-checkbox"
                        checked={rules.winByTwo}
                        onChange={(e) => onChange({ ...rules, winByTwo: e.target.checked })}
                        disabled={disabled}
                    />
                    <span className="rule-checkbox-label">Win by two</span>
                </label>
            </div>
        </div>
    );
}
