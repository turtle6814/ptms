import { useState, useEffect, useCallback } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import { Header } from '../../components/Header/Header';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import { EmptyState } from '../../components/EmptyState/EmptyState';
import { QRCodeShare } from '../../components/QRCodeShare/QRCodeShare';
import { Modal } from '../../components/Modal/Modal';
import { EventScoringPanel } from '../../components/EventScoringPanel';
import { RefereeAssignmentModal } from '../../components/RefereeAssignmentModal/RefereeAssignmentModal';
import {
    getEventById,
    getOrganizerDashboard,
} from '../../api';
import { Event, OrganizerDashboard as OrganizerDashboardData } from '../../api/types';
import { getStatusLabel, getStatusColor } from '../../utils/eventStatus';
import { useAuth } from '../../context/useAuth';
import { Share2, Users, ChevronDown, ChevronRight, ArrowLeft, Calendar, Trophy, Activity, CheckCircle2 } from 'lucide-react';
import './OrganizerDashboard.css';

export function OrganizerDashboard() {
    const { user } = useAuth();
    const canEdit = user?.role === 'ADMIN' || user?.role === 'ORGANIZER';
    const [searchParams, setSearchParams] = useSearchParams();
    const eventId = searchParams.get('id');

    const [dashboard, setDashboard] = useState<OrganizerDashboardData | null>(null);
    const [expandedTournaments, setExpandedTournaments] = useState<Set<string>>(new Set());
    const [selectedEvent, setSelectedEvent] = useState<Event | null>(null);
    const [shareTournamentId, setShareTournamentId] = useState<string | null>(null);
    const [showShareModal, setShowShareModal] = useState(false);
    const [showRefereeModal, setShowRefereeModal] = useState(false);
    const [loading, setLoading] = useState(true);

    const loadDashboard = useCallback(async () => {
        const res = await getOrganizerDashboard();
        if (res.success && res.data) {
            setDashboard(res.data);
            return res.data;
        }
        return null;
    }, []);

    const loadSelectedEvent = useCallback(async (id: string) => {
        const response = await getEventById(id);
        if (response.success && response.data) {
            setSelectedEvent(response.data);
        }
    }, []);

    useEffect(() => {
        let cancelled = false;
        const init = async () => {
            setLoading(true);
            await loadDashboard();
            if (cancelled) return;
            if (eventId) {
                await loadSelectedEvent(eventId);
            } else {
                setSelectedEvent(null);
            }
            if (!cancelled) {
                setLoading(false);
            }
        };
        init();
        return () => {
            cancelled = true;
        };
    }, [eventId, loadDashboard, loadSelectedEvent]);

    const handleEventUpdate = (updated: Event) => {
        setSelectedEvent(updated);
        setDashboard(prev => {
            if (!prev) return prev;
            return {
                ...prev,
                tournaments: prev.tournaments.map(group => ({
                    ...group,
                    events: group.events.map(e =>
                        e.id === updated.id ? { ...e, name: updated.name, status: updated.status } : e
                    ),
                })),
            };
        });
    };

    const handleSelectEvent = (id: string) => {
        setSearchParams({ id });
    };

    const handleBackToOverview = () => {
        setSearchParams({});
    };

    const toggleTournamentExpand = (tournamentId: string) => {
        setExpandedTournaments(prev => {
            const next = new Set(prev);
            if (next.has(tournamentId)) {
                next.delete(tournamentId);
            } else {
                next.add(tournamentId);
            }
            return next;
        });
    };

    const tournamentGroups = dashboard?.tournaments ?? [];
    const tournamentsWithEvents = tournamentGroups.filter(group => group.events.length > 0);

    if (loading) {
        return (
            <div className="admin-page">
                <Header />
                <main className="organizer-content">
                    <LoadingState message="Loading organizer workspace..." />
                </main>
            </div>
        );
    }

    return (
        <div className="admin-page">
            <Header />

            <main className="organizer-content">
                {!selectedEvent ? (
                    <div className="organizer-overview">
                        {dashboard && (
                            <div className="organizer-kpi-grid">
                                <div className="organizer-kpi-card">
                                    <span className="kpi-icon"><Calendar size={18} /></span>
                                    <div>
                                        <span className="kpi-label">Tournaments</span>
                                        <strong className="kpi-value">{dashboard.totalTournaments}</strong>
                                    </div>
                                </div>
                                <div className="organizer-kpi-card">
                                    <span className="kpi-icon"><Trophy size={18} /></span>
                                    <div>
                                        <span className="kpi-label">Active / Total Events</span>
                                        <strong className="kpi-value">{dashboard.activeEvents} / {dashboard.totalEvents}</strong>
                                    </div>
                                </div>
                                <div className="organizer-kpi-card">
                                    <span className="kpi-icon"><CheckCircle2 size={18} /></span>
                                    <div>
                                        <span className="kpi-label">Completed Matches</span>
                                        <strong className="kpi-value">{dashboard.completedMatches} / {dashboard.totalMatches}</strong>
                                    </div>
                                </div>
                                <div className="organizer-kpi-card">
                                    <span className="kpi-icon"><Activity size={18} /></span>
                                    <div>
                                        <span className="kpi-label">Teams / Referees</span>
                                        <strong className="kpi-value">{dashboard.totalTeams} / {dashboard.assignedRefereesCount}</strong>
                                    </div>
                                </div>
                            </div>
                        )}

                        {tournamentsWithEvents.length === 0 ? (
                            <EmptyState
                                className="empty-state--fill"
                                title="No events yet"
                                description="Create a tournament and add events to start entering scores"
                                action={
                                    <Link to="/tournaments" className="create-btn-large">
                                        <Calendar size={20} />
                                        Go to Tournaments
                                    </Link>
                                }
                            />
                        ) : (
                            <section className="organizer-tournaments-section">
                                <div className="organizer-section-header">
                                    <div>
                                        <h2>Select an event</h2>
                                        <p>Expand a tournament below to choose an event and enter scores.</p>
                                    </div>
                                    <Link to="/tournaments" className="organizer-manage-link">
                                        <Calendar size={16} />
                                        Manage Tournaments
                                    </Link>
                                </div>

                                <ul className="organizer-accordion-list">
                                    {tournamentsWithEvents.map(({ tournament, events }) => {
                                        const isExpanded = expandedTournaments.has(tournament.id);
                                        return (
                                            <li key={tournament.id} className="organizer-accordion-item">
                                                <button
                                                    type="button"
                                                    className={`organizer-accordion-trigger ${isExpanded ? 'expanded' : ''}`}
                                                    onClick={() => toggleTournamentExpand(tournament.id)}
                                                    aria-expanded={isExpanded}
                                                >
                                                    <ChevronDown
                                                        size={18}
                                                        className={`expand-icon ${isExpanded ? 'rotated' : ''}`}
                                                    />
                                                    <div className="organizer-accordion-title">
                                                        <span className="organizer-tournament-name">{tournament.name}</span>
                                                        {(tournament.startDate || tournament.endDate) && (
                                                            <span className="organizer-tournament-dates">
                                                                {tournament.startDate || 'TBD'}
                                                                {tournament.endDate ? ` – ${tournament.endDate}` : ''}
                                                            </span>
                                                        )}
                                                    </div>
                                                    <span className="organizer-event-count">
                                                        {events.length} event{events.length !== 1 ? 's' : ''}
                                                    </span>
                                                </button>

                                                {isExpanded && (
                                                    <ul className="organizer-events-dropdown">
                                                        {events.map(e => (
                                                            <li key={e.id} className="organizer-event-row">
                                                                <button
                                                                    type="button"
                                                                    className="organizer-event-row-btn"
                                                                    onClick={() => handleSelectEvent(e.id)}
                                                                >
                                                                    <div className="organizer-event-row-info">
                                                                        <span className="organizer-event-row-name">{e.name}</span>
                                                                        <div className="organizer-event-row-meta">
                                                                            <span className={`tournament-status ${getStatusColor(e.status)}`}>
                                                                                {getStatusLabel(e.status)}
                                                                            </span>
                                                                            <span className="organizer-event-stat">
                                                                                {e.poolCount} pools · {e.teamCount} teams · {e.completedMatchCount}/{e.matchCount} matches
                                                                            </span>
                                                                        </div>
                                                                    </div>
                                                                    <ChevronRight size={18} className="organizer-event-arrow" />
                                                                </button>
                                                            </li>
                                                        ))}
                                                    </ul>
                                                )}
                                            </li>
                                        );
                                    })}
                                </ul>
                            </section>
                        )}
                    </div>
                ) : (
                    <div className="organizer-scoring-view">
                        <button
                            type="button"
                            className="organizer-back-btn"
                            onClick={handleBackToOverview}
                        >
                            <ArrowLeft size={16} />
                            Back to Tournaments
                        </button>

                        <EventScoringPanel
                            key={selectedEvent.id}
                            event={selectedEvent}
                            canEdit={canEdit}
                            onEventUpdate={handleEventUpdate}
                            headerActions={canEdit ? (
                                <>
                                    <button
                                        className="action-btn"
                                        onClick={() => setShowRefereeModal(true)}
                                    >
                                        <Users size={16} />
                                        Referees
                                    </button>
                                    <button
                                        className="action-btn share"
                                        onClick={() => {
                                            setShareTournamentId(selectedEvent.tournamentId);
                                            setShowShareModal(true);
                                        }}
                                    >
                                        <Share2 size={16} />
                                        Share Tournament
                                    </button>
                                </>
                            ) : undefined}
                        />
                    </div>
                )}
            </main>

            {/* Share Modal */}
            {showShareModal && shareTournamentId && (
                <Modal onClose={() => setShowShareModal(false)}>
                    <button className="modal-close" onClick={() => setShowShareModal(false)}>×</button>
                    <QRCodeShare
                        url={`${window.location.origin}/view/tournament/${shareTournamentId}`}
                        tournamentName={
                            tournamentGroups.find(g => g.tournament.id === shareTournamentId)?.tournament.name || 'Tournament'
                        }
                    />
                </Modal>
            )}

            {/* Referee Assignment Modal */}
            {showRefereeModal && selectedEvent && (
                <RefereeAssignmentModal
                    eventId={selectedEvent.id}
                    onClose={() => {
                        setShowRefereeModal(false);
                        loadDashboard();
                    }}
                />
            )}
        </div>
    );
}
