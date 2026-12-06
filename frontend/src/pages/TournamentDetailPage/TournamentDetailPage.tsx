import { useState, useEffect } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Calendar, Trophy, Plus, Trash2, Edit2, X, Check } from 'lucide-react';
import { Tournament, EventSummary } from '../../api/types';
import { getTournamentById, updateTournament, getTournamentEvents, deleteEvent, deleteTournament } from '../../api';
import { Header } from '../../components/Header/Header';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import { EmptyState } from '../../components/EmptyState/EmptyState';
import { getStatusLabel, getStatusColor } from '../../utils/eventStatus';
import { CharacterCounter } from '../../components/CharacterCounter/CharacterCounter';
import { focusFieldById } from '../../utils/formFocus';
import './TournamentDetailPage.css';

interface EditTournamentFieldErrors {
    name?: string;
    endDate?: string;
}

const NAME_MAX_LENGTH = 255;
const DESCRIPTION_MAX_LENGTH = 65535;

export function TournamentDetailPage() {
    const { tournamentId } = useParams<{ tournamentId: string }>();
    const navigate = useNavigate();

    const [tournament, setTournament] = useState<Tournament | null>(null);
    const [events, setEvents] = useState<EventSummary[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [isEditing, setIsEditing] = useState(false);
    const [editName, setEditName] = useState('');
    const [editDescription, setEditDescription] = useState('');
    const [editStartDate, setEditStartDate] = useState('');
    const [editEndDate, setEditEndDate] = useState('');
    const [editError, setEditError] = useState('');
    const [editFieldErrors, setEditFieldErrors] = useState<EditTournamentFieldErrors>({});

    const editNameOverLimit = editName.length > NAME_MAX_LENGTH;
    const editDescriptionOverLimit = editDescription.length > DESCRIPTION_MAX_LENGTH;

    useEffect(() => {
        const init = async () => {
            if (!tournamentId) return;

            setIsLoading(true);
            const [tournamentRes, eventsRes] = await Promise.all([
                getTournamentById(tournamentId),
                getTournamentEvents(tournamentId)
            ]);

            if (tournamentRes.success && tournamentRes.data) {
                setTournament(tournamentRes.data);
                setEditName(tournamentRes.data.name);
                setEditDescription(tournamentRes.data.description || '');
                setEditStartDate(tournamentRes.data.startDate || '');
                setEditEndDate(tournamentRes.data.endDate || '');
            }
            if (eventsRes.success && eventsRes.data) {
                setEvents(eventsRes.data);
            }
            setIsLoading(false);
        };
        init();
    }, [tournamentId]);

    const handleSaveEdit = async () => {
        if (!tournamentId) return;

        setEditError('');

        const nextErrors: EditTournamentFieldErrors = {};
        if (!editName.trim()) {
            nextErrors.name = 'Tournament name is required';
        }
        if (editStartDate && editEndDate && editEndDate < editStartDate) {
            nextErrors.endDate = 'End date cannot be before start date';
        }

        if (nextErrors.name || nextErrors.endDate) {
            setEditFieldErrors(nextErrors);
            focusFieldById(nextErrors.name ? 'editTournamentName' : 'editTournamentEndDate');
            return;
        }

        setEditFieldErrors({});

        const result = await updateTournament(tournamentId, {
            name: editName.trim(),
            description: editDescription.trim(),
            startDate: editStartDate || undefined,
            endDate: editEndDate || undefined,
        });

        if (result.success) {
            setTournament(result.data);
            setIsEditing(false);
        } else {
            setEditError(result.error || 'Failed to update tournament');
        }
    };

    const handleDeleteEventFromTournament = async (eventId: string) => {
        if (!confirm('Delete this event? This cannot be undone.')) return;

        const result = await deleteEvent(eventId);
        if (result.success) {
            setEvents(prev => prev.filter(e => e.id !== eventId));
        }
    };

    const handleDeleteTournament = async () => {
        if (!tournamentId) return;
        if (!confirm('Delete this tournament?')) return;

        const result = await deleteTournament(tournamentId);
        if (result.success) {
            navigate('/tournaments');
        }
    };

    if (isLoading) {
        return (
            <div className="event-detail-page">
                <Header />
                <LoadingState message="Loading tournament..." />
            </div>
        );
    }

    if (!tournament) {
        return (
            <div className="event-detail-page">
                <Header />
                <div className="error-state">
                    <h2>Tournament Not Found</h2>
                    <Link to="/tournaments" className="back-nav">
                        <ArrowLeft size={16} />
                        Back
                    </Link>
                </div>
            </div>
        );
    }

    return (
        <div className="event-detail-page">
            <Header />

            <main className="event-detail-content">
                {/* Back Navigation */}
                <Link to="/tournaments" className="back-nav">
                    <ArrowLeft size={16} />
                    Back
                </Link>

                {/* Tournament Header */}
                <div className="event-header-card">
                    <div className="event-header-icon">
                        <Calendar size={32} />
                    </div>

                    <div className="event-header-content">
                        {isEditing ? (
                            <form
                                className="edit-form"
                                onSubmit={(e) => {
                                    e.preventDefault();
                                    handleSaveEdit();
                                }}
                                noValidate
                            >
                                <div className="edit-field">
                                    <label htmlFor="editTournamentName" className="edit-field-label">
                                        Tournament Name<span className="required-mark" aria-hidden="true">*</span>
                                    </label>
                                    <input
                                        id="editTournamentName"
                                        type="text"
                                        value={editName}
                                        onChange={e => {
                                            setEditName(e.target.value);
                                            if (editFieldErrors.name) {
                                                setEditFieldErrors(prev => ({ ...prev, name: undefined }));
                                            }
                                        }}
                                        className={`edit-input edit-name-input${editNameOverLimit || editFieldErrors.name ? ' input-error' : ''}`}
                                        aria-invalid={Boolean(editNameOverLimit || editFieldErrors.name)}
                                        aria-describedby={editFieldErrors.name ? 'edit-tournament-name-error' : undefined}
                                        placeholder="e.g., Summer Pickleball Championship 2026"
                                        maxLength={NAME_MAX_LENGTH}
                                        autoFocus
                                    />
                                    {editFieldErrors.name && (
                                        <p id="edit-tournament-name-error" className="field-error" role="alert">
                                            <AlertCircle size={14} />
                                            <span>{editFieldErrors.name}</span>
                                        </p>
                                    )}
                                    <CharacterCounter current={editName.length} max={NAME_MAX_LENGTH} />
                                </div>

                                <div className="edit-field">
                                    <label htmlFor="editTournamentDescription" className="edit-field-label">
                                        Description (optional)
                                    </label>
                                    <textarea
                                        id="editTournamentDescription"
                                        value={editDescription}
                                        onChange={e => setEditDescription(e.target.value)}
                                        className={`edit-input edit-description-input${editDescriptionOverLimit ? ' input-error' : ''}`}
                                        placeholder="Describe your tournament..."
                                        rows={3}
                                        maxLength={DESCRIPTION_MAX_LENGTH}
                                    />
                                    <CharacterCounter current={editDescription.length} max={DESCRIPTION_MAX_LENGTH} />
                                </div>

                                <div className="edit-dates-grid">
                                    <div className="edit-field">
                                        <label htmlFor="editTournamentStartDate" className="edit-field-label">
                                            Start Date (optional)
                                        </label>
                                        <input
                                            id="editTournamentStartDate"
                                            type="date"
                                            value={editStartDate}
                                            onChange={e => {
                                                setEditStartDate(e.target.value);
                                                if (editFieldErrors.endDate) {
                                                    setEditFieldErrors(prev => ({ ...prev, endDate: undefined }));
                                                }
                                            }}
                                            className="edit-input"
                                        />
                                    </div>
                                    <div className="edit-field">
                                        <label htmlFor="editTournamentEndDate" className="edit-field-label">
                                            End Date (optional)
                                        </label>
                                        <input
                                            id="editTournamentEndDate"
                                            type="date"
                                            value={editEndDate}
                                            min={editStartDate || undefined}
                                            onChange={e => {
                                                setEditEndDate(e.target.value);
                                                if (editFieldErrors.endDate) {
                                                    setEditFieldErrors(prev => ({ ...prev, endDate: undefined }));
                                                }
                                            }}
                                            className={`edit-input${editFieldErrors.endDate ? ' input-error' : ''}`}
                                            aria-invalid={Boolean(editFieldErrors.endDate)}
                                            aria-describedby={editFieldErrors.endDate ? 'edit-tournament-end-date-error' : undefined}
                                        />
                                        {editFieldErrors.endDate && (
                                            <p id="edit-tournament-end-date-error" className="field-error" role="alert">
                                                <AlertCircle size={14} />
                                                <span>{editFieldErrors.endDate}</span>
                                            </p>
                                        )}
                                    </div>
                                </div>

                                {editError && <p className="error-message" role="alert">{editError}</p>}

                                <div className="edit-actions">
                                    <button
                                        type="button"
                                        className="edit-btn-cancel"
                                        onClick={() => {
                                            setEditName(tournament.name);
                                            setEditDescription(tournament.description || '');
                                            setEditStartDate(tournament.startDate || '');
                                            setEditEndDate(tournament.endDate || '');
                                            setIsEditing(false);
                                            setEditError('');
                                            setEditFieldErrors({});
                                        }}
                                    >
                                        <X size={16} />
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="edit-btn-save"
                                        disabled={editNameOverLimit || editDescriptionOverLimit}
                                    >
                                        <Check size={16} />
                                        Save Changes
                                    </button>
                                </div>
                            </form>
                        ) : (
                            <>
                                <h1 title={tournament.name}>{tournament.name}</h1>
                                {tournament.description && <p className="event-description" title={tournament.description}>{tournament.description}</p>}
                                <div className="event-meta">
                                    <span className="tournament-count">
                                        <Trophy size={16} />
                                        {events.length} event{events.length !== 1 ? 's' : ''}
                                    </span>
                                    {(tournament.startDate || tournament.endDate) && (
                                        <span className="tournament-count">
                                            <Calendar size={16} />
                                            {tournament.startDate || 'TBD'} {tournament.endDate ? `– ${tournament.endDate}` : ''}
                                        </span>
                                    )}
                                </div>
                            </>
                        )}
                    </div>

                    {!isEditing && (
                        <div className="event-header-actions">
                            <button className="btn-icon" onClick={() => { setIsEditing(true); setEditError(''); }}>
                                <Edit2 size={18} />
                            </button>
                            <button className="btn-icon btn-danger" onClick={handleDeleteTournament}>
                                <Trash2 size={18} />
                            </button>
                        </div>
                    )}
                </div>

                {/* Events Section */}
                <section className="tournaments-section">
                    <div className="section-header">
                        <h2>
                            <Trophy size={20} />
                            Events
                        </h2>
                        <Link to={`/setup?tournamentId=${tournamentId}`} className="add-tournament-btn">
                            <Plus size={18} />
                            Add Event
                        </Link>
                    </div>

                    {events.length === 0 ? (
                        <EmptyState
                            className="empty-state--card"
                            icon={<Trophy size={48} />}
                            title="No Events Yet"
                            description="Create your first event for this tournament"
                            action={
                                <Link to={`/setup?tournamentId=${tournamentId}`} className="create-tournament-btn">
                                    Create Event
                                </Link>
                            }
                        />
                    ) : (
                        <div className="tournaments-grid">
                            {events.map(event => (
                                <div key={event.id} className="tournament-card">
                                    <Link to={`/organizer?id=${event.id}`} className="tournament-card-content">
                                        <div className="tournament-info">
                                            <h3 title={event.name}>{event.name}</h3>
                                            <div className="tournament-meta">
                                                <span className={`status-badge ${getStatusColor(event.status)}`}>
                                                    {getStatusLabel(event.status)}
                                                </span>
                                                <span className="team-count">
                                                    {event.teamCount} teams
                                                </span>
                                                <span className="pool-count">
                                                    {event.poolCount} pools
                                                </span>
                                            </div>
                                        </div>
                                    </Link>
                                    <button
                                        className="remove-tournament-btn"
                                        onClick={() => handleDeleteEventFromTournament(event.id)}
                                        title="Delete event"
                                    >
                                        <Trash2 size={16} />
                                    </button>
                                </div>
                            ))}
                        </div>
                    )}
                </section>
            </main>
        </div>
    );
}
