import { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Calendar, Plus, Trophy } from 'lucide-react';
import { CreateTournamentRequest, Tournament } from '../../api/types';
import { getTournaments, createTournament } from '../../api';
import { Header } from '../../components/Header/Header';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import { EmptyState } from '../../components/EmptyState/EmptyState';
import { Modal } from '../../components/Modal/Modal';
import { ConfirmDialog } from '../../components/ConfirmDialog/ConfirmDialog';
import { CharacterCounter } from '../../components/CharacterCounter/CharacterCounter';
import { focusFieldById } from '../../utils/formFocus';
import './TournamentsPage.css';

interface TournamentFormErrors {
    name?: string;
    endDate?: string;
}

const NAME_MAX_LENGTH = 255;
const DESCRIPTION_MAX_LENGTH = 65535;

export function TournamentsPage() {
    const navigate = useNavigate();
    const [tournaments, setTournaments] = useState<Tournament[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [showCreateModal, setShowCreateModal] = useState(false);
    const [newTournamentName, setNewTournamentName] = useState('');
    const [newTournamentDescription, setNewTournamentDescription] = useState('');
    const [newStartDate, setNewStartDate] = useState('');
    const [newEndDate, setNewEndDate] = useState('');
    const [error, setError] = useState('');
    const [fieldErrors, setFieldErrors] = useState<TournamentFormErrors>({});
    const [pendingTournament, setPendingTournament] = useState<CreateTournamentRequest | null>(null);
    const [isCreating, setIsCreating] = useState(false);

    const nameOverLimit = newTournamentName.length > NAME_MAX_LENGTH;
    const descriptionOverLimit = newTournamentDescription.length > DESCRIPTION_MAX_LENGTH;

    useEffect(() => {
        const init = async () => {
            setIsLoading(true);
            const tournamentsRes = await getTournaments({ page: 0, size: 100 });

            if (tournamentsRes.success && tournamentsRes.data) {
                setTournaments(tournamentsRes.data.content);
            }
            setIsLoading(false);
        };
        init();
    }, []);

    const handleCloseCreateModal = () => {
        if (isCreating || pendingTournament) return;
        setShowCreateModal(false);
        setFieldErrors({});
        setError('');
    };

    const handleCreateTournament = (e: React.FormEvent) => {
        e.preventDefault();
        if (isCreating || nameOverLimit || descriptionOverLimit) return;
        setError('');

        const nextErrors: TournamentFormErrors = {};
        if (!newTournamentName.trim()) {
            nextErrors.name = 'Tournament name is required';
        }
        if (newStartDate && newEndDate && newEndDate < newStartDate) {
            nextErrors.endDate = 'End date cannot be before start date';
        }

        if (nextErrors.name || nextErrors.endDate) {
            setFieldErrors(nextErrors);
            focusFieldById(nextErrors.name ? 'tournamentName' : 'tournamentEndDate');
            return;
        }

        setFieldErrors({});
        setPendingTournament({
            name: newTournamentName.trim(),
            description: newTournamentDescription.trim() || undefined,
            startDate: newStartDate || undefined,
            endDate: newEndDate || undefined,
        });
    };

    const handleConfirmCreateTournament = async () => {
        if (!pendingTournament || isCreating) return;

        setIsCreating(true);
        setError('');

        try {
            const result = await createTournament(pendingTournament);

            if (result.success) {
                setTournaments(prev => [result.data, ...prev]);
                setPendingTournament(null);
                setShowCreateModal(false);
                setNewTournamentName('');
                setNewTournamentDescription('');
                setNewStartDate('');
                setNewEndDate('');
                // Navigate to the new tournament
                navigate(`/tournaments/${result.data.id}`);
            } else {
                setPendingTournament(null);
                setError(result.error || 'Failed to create tournament');
            }
        } catch (err) {
            setPendingTournament(null);
            setError('An unexpected error occurred');
            console.error(err);
        } finally {
            setIsCreating(false);
        }
    };


    const getEventCount = (tournament: Tournament) => {
        return tournament.eventIds?.length || 0;
    };



    if (isLoading) {
        return (
            <div className="events-page">
                <Header />
                <LoadingState message="Loading tournaments..." />
            </div>
        );
    }

    return (
        <div className="events-page">
            <Header />

            <main className="events-content">
                <Link to="/organizer" className="back-to-organizer-btn">
                    <ArrowLeft size={16} />
                    Back
                </Link>

                <div className="events-header">
                    <div className="header-text">
                        <h1>Tournaments</h1>
                        <p>Manage your tournaments and events</p>
                    </div>
                    <button
                        className="create-event-btn"
                        onClick={() => setShowCreateModal(true)}
                    >
                        <Plus size={20} />
                        Create Tournament
                    </button>
                </div>

                {tournaments.length === 0 ? (
                    <EmptyState
                        className="empty-state--full"
                        icon={<Calendar size={64} />}
                        title="No Tournaments Yet"
                        description="Create your first tournament to organize multiple events together."
                        action={
                            <button
                                className="create-event-btn-large"
                                onClick={() => setShowCreateModal(true)}
                            >
                                Create Your First Tournament
                            </button>
                        }
                    />
                ) : (
                    <>
                        {/* Tournaments List */}
                        <section className="events-section">
                            <h2 className="section-title">
                                <Calendar size={20} />
                                Your Tournaments
                            </h2>
                            <div className="events-grid">
                                {tournaments.map(tournament => (
                                    <div key={tournament.id} className="event-card">
                                        <Link to={`/tournaments/${tournament.id}`} className="event-card-content">
                                            <div className="event-icon">
                                                <Calendar size={24} />
                                            </div>
                                            <div className="event-info">
                                                <h3 title={tournament.name}>{tournament.name}</h3>
                                                {tournament.description && (
                                                    <p className="event-description" title={tournament.description}>{tournament.description}</p>
                                                )}
                                                <div className="event-meta">
                                                    <span className="tournament-count">
                                                        <Trophy size={14} />
                                                        {getEventCount(tournament)} event{getEventCount(tournament) !== 1 ? 's' : ''}
                                                    </span>
                                                </div>
                                            </div>
                                        </Link>
                                    </div>
                                ))}
                            </div>
                        </section>
                    </>
                )}
            </main>

            {/* Create Tournament Modal */}
            {showCreateModal && (
                <Modal onClose={handleCloseCreateModal}>
                    <h2>Create New Tournament</h2>
                    <form onSubmit={handleCreateTournament} noValidate>
                        <div className="form-group">
                            <label htmlFor="tournamentName">
                                Tournament Name<span className="required-mark" aria-hidden="true">*</span>
                            </label>
                            <input
                                id="tournamentName"
                                type="text"
                                value={newTournamentName}
                                onChange={e => {
                                    setNewTournamentName(e.target.value);
                                    if (fieldErrors.name) {
                                        setFieldErrors(prev => ({ ...prev, name: undefined }));
                                    }
                                }}
                                placeholder="e.g., Summer Pickleball Championship 2026"
                                maxLength={NAME_MAX_LENGTH}
                                className={nameOverLimit || fieldErrors.name ? 'input-error' : ''}
                                aria-invalid={Boolean(nameOverLimit || fieldErrors.name)}
                                aria-describedby={fieldErrors.name ? 'tournament-name-error' : undefined}
                                autoFocus
                            />
                            {fieldErrors.name && (
                                <p id="tournament-name-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.name}</span>
                                </p>
                            )}
                            <CharacterCounter current={newTournamentName.length} max={NAME_MAX_LENGTH} />
                        </div>
                        <div className="form-group">
                            <label htmlFor="tournamentDescription">Description (optional)</label>
                            <textarea
                                id="tournamentDescription"
                                value={newTournamentDescription}
                                onChange={e => setNewTournamentDescription(e.target.value)}
                                placeholder="Describe your tournament..."
                                rows={3}
                                maxLength={DESCRIPTION_MAX_LENGTH}
                                className={descriptionOverLimit ? 'input-error' : ''}
                            />
                            <CharacterCounter current={newTournamentDescription.length} max={DESCRIPTION_MAX_LENGTH} />
                        </div>
                        <div className="form-group" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                            <div>
                                <label htmlFor="tournamentStartDate">Start Date (optional)</label>
                                <input
                                    id="tournamentStartDate"
                                    type="date"
                                    value={newStartDate}
                                    onChange={e => {
                                        setNewStartDate(e.target.value);
                                        if (fieldErrors.endDate) {
                                            setFieldErrors(prev => ({ ...prev, endDate: undefined }));
                                        }
                                    }}
                                />
                            </div>
                            <div>
                                <label htmlFor="tournamentEndDate">End Date (optional)</label>
                                <input
                                    id="tournamentEndDate"
                                    type="date"
                                    value={newEndDate}
                                    min={newStartDate || undefined}
                                    onChange={e => {
                                        setNewEndDate(e.target.value);
                                        if (fieldErrors.endDate) {
                                            setFieldErrors(prev => ({ ...prev, endDate: undefined }));
                                        }
                                    }}
                                    className={fieldErrors.endDate ? 'input-error' : ''}
                                    aria-invalid={Boolean(fieldErrors.endDate)}
                                    aria-describedby={fieldErrors.endDate ? 'tournament-end-date-error' : undefined}
                                />
                                {fieldErrors.endDate && (
                                    <p id="tournament-end-date-error" className="field-error" role="alert">
                                        <AlertCircle size={14} />
                                        <span>{fieldErrors.endDate}</span>
                                    </p>
                                )}
                            </div>
                        </div>
                        {error && <p className="error-message" role="alert">{error}</p>}
                        <div className="modal-actions">
                            <button
                                type="button"
                                className="modal-btn-secondary"
                                onClick={handleCloseCreateModal}
                                disabled={isCreating}
                            >
                                Cancel
                            </button>
                            <button
                                type="submit"
                                className="modal-btn-primary"
                                disabled={isCreating || nameOverLimit || descriptionOverLimit}
                            >
                                Create Tournament
                            </button>
                        </div>
                    </form>
                </Modal>
            )}

            <ConfirmDialog
                isOpen={Boolean(pendingTournament)}
                title="Create Tournament?"
                message="Are you sure you want to create this tournament?"
                icon={<Calendar size={22} />}
                confirmLabel="Yes"
                cancelLabel="Cancel"
                loadingLabel="Creating..."
                isLoading={isCreating}
                onConfirm={handleConfirmCreateTournament}
                onCancel={() => {
                    if (!isCreating) {
                        setPendingTournament(null);
                    }
                }}
            />
        </div>
    );
}
