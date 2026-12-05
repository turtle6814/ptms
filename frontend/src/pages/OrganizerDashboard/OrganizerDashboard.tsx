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
import { Share2, Users, ChevronDown, Calendar, Trophy, Activity, CheckCircle2 } from 'lucide-react';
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
            const data = await loadDashboard();
            if (cancelled) return;
            if (eventId) {
                await loadSelectedEvent(eventId);
                if (data) {
                    const parent = data.tournaments.find(item => item.events.some(e => e.id === eventId));
                    if (parent) {
                        setExpandedTournaments(prev => new Set(prev).add(parent.tournament.id));
                    }
                }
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

    if (loading) {
        return (
            <div className="admin-page">
                <Header />
                <main className="admin-content">
                    <LoadingState message="Loading organizer workspace..." />
                </main>
            </div>
        );
    }

    return (
        <div className="admin-page">
            <Header />

            <main className="admin-content">
                <aside className="tournaments-sidebar">
                    <div className="sidebar-header">
                        <h2>Tournaments</h2>
                        <Link to="/tournaments" className="manage-events-btn" title="Manage tournaments">
                            <Calendar size={16} />
                        </Link>
                    </div>

                    {tournamentGroups.length === 0 ? (
                        <EmptyState
                            className="empty-state--compact"
                            description="No tournaments yet"
                            action={
                                <Link to="/tournaments" className="create-link">Create your first tournament</Link>
                            }
                        />
                    ) : (
                        <ul className="event-list">
                            {tournamentGroups.map(({ tournament, events }) => (
                                <li key={tournament.id} className="event-item">
                                    <button
                                        className={`event-header-btn ${expandedTournaments.has(tournament.id) ? 'expanded' : ''}`}
                                        onClick={() => toggleTournamentExpand(tournament.id)}
                                    >
                                        <ChevronDown
                                            size={16}
                                            className={`expand-icon ${expandedTournaments.has(tournament.id) ? 'rotated' : ''}`}
                                        />
                                        <span className="event-name">{tournament.name}</span>
                                        <span className="tournament-count">{events.length}</span>
                                    </button>

                                    {expandedTournaments.has(tournament.id) && (
                                        <ul className="tournament-dropdown">
                                            {events.length === 0 ? (
                                                <li className="no-tournaments">
                                                    <Link to={`/setup?tournamentId=${tournament.id}`}>+ Add event</Link>
                                                </li>
                                            ) : (
                                                events.map(e => (
                                                    <li
                                                        key={e.id}
                                                        className={`tournament-item ${selectedEvent?.id === e.id ? 'active' : ''}`}
                                                    >
                                                        <button
                                                            className="tournament-select-btn"
                                                            onClick={() => handleSelectEvent(e.id)}
                                                        >
                                                            <span className="tournament-name">{e.name}</span>
                                                            <span className={`tournament-status ${getStatusColor(e.status)}`}>
                                                                {getStatusLabel(e.status)}
                                                            </span>
                                                        </button>
                                                    </li>
                                                ))
                                            )}
                                        </ul>
                                    )}
                                </li>
                            ))}
                        </ul>
                    )}
                </aside>

                <div className="tournament-detail">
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

                            <EmptyState
                                className="empty-state--fill"
                                title="Select an event"
                                description="Choose an event from the sidebar to enter scores, or go to Tournaments to create one"
                                action={
                                    <Link to="/tournaments" className="create-btn-large">
                                        <Calendar size={20} />
                                        Go to Tournaments
                                    </Link>
                                }
                            />
                        </div>
                    ) : (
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
                    )}
                </div>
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
