import { ReactNode, useState } from 'react';
import { PoolStandings } from './PoolStandings/PoolStandings';
import { MatchCard } from './MatchCard/MatchCard';
import { EliminationBracket } from './EliminationBracket/EliminationBracket';
import { TournamentTabs } from './TournamentTabs/TournamentTabs';
import { updateMatchScore, recordForfeit } from '../api';
import { Event, Match } from '../api/types';
import { getStatusLabel, getStatusColor } from '../utils/eventStatus';
import { useEventSubscription } from '../hooks/useEventSubscription';

function isPlayedMatch(match?: Match | null): boolean {
    return match?.status === 'COMPLETED' || match?.status === 'FORFEIT' || match?.status === 'WALKOVER';
}

interface EventScoringPanelProps {
    event: Event;
    canEdit: boolean;
    onEventUpdate: (updated: Event) => void;
    headerActions?: ReactNode;
}

export function EventScoringPanel({ event, canEdit, onEventUpdate, headerActions }: EventScoringPanelProps) {
    const [hasThirdPlaceMatch, setHasThirdPlaceMatch] = useState(Boolean(event.eliminationBracket?.thirdPlaceMatch));
    const [actionError, setActionError] = useState<string | null>(null);

    useEventSubscription(event, onEventUpdate);

    const handleScoreUpdate = async (matchId: string, team1Score: number, team2Score: number) => {
        setActionError(null);
        const response = await updateMatchScore(event.id, matchId, { team1Score, team2Score });
        if (response.success) {
            onEventUpdate(response.data);
        } else {
            setActionError(response.error);
        }
    };

    const handleForfeit = async (matchId: string, winnerId: string, status: 'FORFEIT' | 'WALKOVER') => {
        setActionError(null);
        const response = await recordForfeit(event.id, matchId, { winnerId, status });
        if (response.success) {
            onEventUpdate(response.data);
        } else {
            setActionError(response.error);
        }
    };

    const isCompleted = event.status === 'COMPLETED';
    const effectiveCanEdit = canEdit && !isCompleted;
    const bracketHasPlayedMatch = Boolean(
        event.eliminationBracket && (
            event.eliminationBracket.rounds.some((r) => r.matches.some(isPlayedMatch))
            || isPlayedMatch(event.eliminationBracket.thirdPlaceMatch)
            || isPlayedMatch(event.eliminationBracket.grandFinalGame1)
            || isPlayedMatch(event.eliminationBracket.grandFinalGame2)
            || event.eliminationBracket.consolationBracket?.rounds.some((r) => r.matches.some(isPlayedMatch))
        )
    );
    const canEditPoolMatches = effectiveCanEdit && !bracketHasPlayedMatch;
    const hasFinishedThirdPlace = isPlayedMatch(event.eliminationBracket?.thirdPlaceMatch);
    const showThirdPlace = isCompleted ? hasFinishedThirdPlace : hasThirdPlaceMatch;
    const highlightTop = event.format === 'ROUND_ROBIN_ONLY' ? 0 : (event.advancementPerPool || 2);

    return (
        <>
            <div className="detail-header">
                <div className="header-info">
                    <h1>{event.name}</h1>
                    <span className={`status-badge ${getStatusColor(event.status)}`}>
                        {getStatusLabel(event.status)}
                    </span>
                </div>
                {headerActions && (
                    <div className="header-actions">
                        {headerActions}
                    </div>
                )}
            </div>

            {actionError && <p className="error-message" style={{ marginBottom: '1rem' }}>{actionError}</p>}

            <TournamentTabs
                hasPoolPlay={event.pools.length > 0}
                hasPlayoffs={!!event.eliminationBracket}
            >
                {{
                    poolPlay: (
                        <section className="pools-section">
                            {event.pools.map(pool => (
                                <div key={pool.id} className="pool-container">
                                    <div className="pool-grid">
                                        <PoolStandings
                                            poolName={pool.name}
                                            standings={pool.standings}
                                            highlightTop={highlightTop}
                                            showQualifyBadge={false}
                                        />

                                        <div className="pool-matches">
                                            <h4>Matches</h4>
                                            <div className="matches-grid">
                                                {pool.matches.map((match) => (
                                                    <MatchCard
                                                        key={match.id}
                                                        match={match}
                                                        teams={event.teams}
                                                        isAdmin={canEditPoolMatches}
                                                        poolTeamIds={pool.teamIds}
                                                        onScoreUpdate={canEditPoolMatches ? handleScoreUpdate : undefined}
                                                        onForfeit={canEditPoolMatches ? handleForfeit : undefined}
                                                    />
                                                ))}
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            ))}
                        </section>
                    ),
                    playoffs: (
                        <section className="elimination-section">
                            {event.eliminationBracket ? (
                                <EliminationBracket
                                    bracket={event.eliminationBracket}
                                    teams={event.teams}
                                    isAdmin={effectiveCanEdit}
                                    hasThirdPlaceMatch={showThirdPlace}
                                    onThirdPlaceToggle={effectiveCanEdit ? setHasThirdPlaceMatch : undefined}
                                    onScoreUpdate={effectiveCanEdit ? handleScoreUpdate : undefined}
                                    onForfeit={effectiveCanEdit ? handleForfeit : undefined}
                                />
                            ) : (
                                <div className="empty-bracket-message">
                                    <div className="empty-icon">🏆</div>
                                    <h3>Playoffs Not Started</h3>
                                    <p>Complete all pool matches to generate the elimination bracket.</p>
                                </div>
                            )}
                        </section>
                    )
                }}
            </TournamentTabs>
        </>
    );
}
