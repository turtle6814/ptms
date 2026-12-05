import { useState, useEffect } from 'react';
import { useParams } from 'react-router-dom';
import { Header } from '../../components/Header/Header';
import { PoolStandings } from '../../components/PoolStandings/PoolStandings';
import { MatchCard } from '../../components/MatchCard/MatchCard';
import { EliminationBracket } from '../../components/EliminationBracket/EliminationBracket';
import { TournamentTabs } from '../../components/TournamentTabs/TournamentTabs';
import { getTournamentById, getTournamentEvents, pollEvent } from '../../api';
import { Event, EventSummary, Tournament } from '../../api/types';
import { useEventSubscription } from '../../hooks/useEventSubscription';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import { EmptyState } from '../../components/EmptyState/EmptyState';
import { getStatusLabel, getStatusColor } from '../../utils/eventStatus';
import { Wifi, ChevronDown, Trophy } from 'lucide-react';
import './TournamentViewerPage.css';

export function TournamentViewerPage() {
    const { tournamentId } = useParams<{ tournamentId: string }>();
    const [tournament, setTournament] = useState<Tournament | null>(null);
    const [events, setEvents] = useState<EventSummary[]>([]);
    const [selectedEvent, setSelectedEvent] = useState<Event | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
    const [dropdownOpen, setDropdownOpen] = useState(false);

    useEffect(() => {
        const init = async () => {
            if (!tournamentId) {
                setError('No tournament ID provided');
                setLoading(false);
                return;
            }

            const [tournamentRes, eventsRes] = await Promise.all([
                getTournamentById(tournamentId),
                getTournamentEvents(tournamentId)
            ]);

            if (tournamentRes.success) {
                setTournament(tournamentRes.data);
                setError('');
            } else {
                setError(tournamentRes.error || 'Tournament not found');
                setLoading(false);
                return;
            }

            if (eventsRes.success) {
                setEvents(eventsRes.data);
                // Auto-select first event and fetch full hydrated event data
                if (eventsRes.data.length > 0) {
                    const firstEvent = eventsRes.data[0];
                    const fullData = await pollEvent(firstEvent.id);
                    if (fullData.success) {
                        setSelectedEvent(fullData.data);
                    } else {
                        setSelectedEvent(null);
                    }
                } else {
                    setSelectedEvent(null);
                }
                setLastUpdated(new Date());
            }
            setLoading(false);
        };
        init();
    }, [tournamentId]);

    // Subscribe to live updates for selected event
    useEventSubscription(selectedEvent, (updated) => {
        setSelectedEvent(updated);
        setEvents(prev => prev.map(e =>
            e.id === updated.id ? { ...e, name: updated.name, status: updated.status } : e
        ));
        setLastUpdated(new Date());
    });

    // Poll removed — using WebSocket (subscribeEvent) for real-time updates

    const handleSelectEvent = async (event: EventSummary) => {
        setDropdownOpen(false);
        const response = await pollEvent(event.id);
        if (response.success) {
            setSelectedEvent(response.data);
            setEvents(prev => prev.map(e =>
                e.id === response.data.id ? { ...e, name: response.data.name, status: response.data.status } : e
            ));
            setLastUpdated(new Date());
        }
    };

    if (loading) {
        return (
            <div className="event-viewer-page">
                <Header />
                <main className="viewer-content">
                    <LoadingState message="Loading tournament..." />
                </main>
            </div>
        );
    }

    if (error || !tournament) {
        return (
            <div className="event-viewer-page">
                <Header />
                <main className="viewer-content">
                    <div className="error-state">
                        <h2>Tournament Not Found</h2>
                        <p>{error || 'The tournament you\'re looking for doesn\'t exist or has been deleted.'}</p>
                    </div>
                </main>
            </div>
        );
    }

    return (
        <div className="event-viewer-page">
            <Header />

            <main className="viewer-content">
                <div className="viewer-header">
                    <div className="event-info">
                        <h1>{tournament.name}</h1>

                        {/* Event Selector Dropdown */}
                        {events.length > 0 && (
                            <div className="tournament-selector">
                                <button
                                    className={`selector-btn ${dropdownOpen ? 'open' : ''}`}
                                    onClick={() => setDropdownOpen(!dropdownOpen)}
                                >
                                    <Trophy size={16} />
                                    <span>{selectedEvent?.name || 'Select Event'}</span>
                                    {selectedEvent && (
                                        <span className={`status-badge ${getStatusColor(selectedEvent.status)}`}>
                                            {getStatusLabel(selectedEvent.status)}
                                        </span>
                                    )}
                                    <ChevronDown size={16} className={`dropdown-arrow ${dropdownOpen ? 'open' : ''}`} />
                                </button>

                                {dropdownOpen && (
                                    <ul className="tournament-dropdown-menu">
                                        {events.map(e => (
                                            <li key={e.id}>
                                                <button
                                                    className={`dropdown-item ${selectedEvent?.id === e.id ? 'active' : ''}`}
                                                    onClick={() => handleSelectEvent(e)}
                                                >
                                                    <span className="tournament-name">{e.name}</span>
                                                    <span className={`status-badge ${getStatusColor(e.status)}`}>
                                                        {getStatusLabel(e.status)}
                                                    </span>
                                                </button>
                                            </li>
                                        ))}
                                    </ul>
                                )}
                            </div>
                        )}

                        <div className="meta-badges">
                            {selectedEvent && selectedEvent.status !== 'COMPLETED' && (
                                <span className="live-badge">
                                    <Wifi size={12} />
                                    Live
                                </span>
                            )}
                        </div>
                    </div>

                    {lastUpdated && (
                        <div className="last-updated">
                            Last updated: {lastUpdated.toLocaleTimeString()}
                        </div>
                    )}
                </div>

                {!selectedEvent ? (
                    <EmptyState
                        className="empty-state--viewer"
                        icon={<Trophy size={48} />}
                        title="No Events"
                        description="This tournament doesn't have any events yet."
                    />
                ) : (
                    <TournamentTabs
                        hasPoolPlay={selectedEvent.pools.length > 0}
                        hasPlayoffs={!!selectedEvent.eliminationBracket}
                    >
                        {{
                            poolPlay: (
                                <section className="viewer-section">
                                    {selectedEvent.pools.map(pool => (
                                        <div key={pool.id} className="pool-view-container">
                                            <div className="pool-view-grid">
                                                <PoolStandings
                                                    poolName={pool.name}
                                                    standings={pool.standings}
                                                    highlightTop={
                                                        selectedEvent.format === 'ROUND_ROBIN_ONLY'
                                                            ? 0
                                                            : (selectedEvent.advancementPerPool || 2)
                                                    }
                                                />

                                                <div className="pool-matches-view">
                                                    <h4>Match Results</h4>
                                                    <div className="matches-view-grid">
                                                        {pool.matches.map((match) => (
                                                            <MatchCard
                                                                key={match.id}
                                                                match={match}
                                                                teams={selectedEvent.teams}
                                                                isAdmin={false}
                                                                poolTeamIds={pool.teamIds}
                                                            />
                                                        ))}
                                                    </div>
                                                </div>
                                            </div>
                                        </div>
                                    ))}
                                </section>
                            ),
                            playoffs: selectedEvent.eliminationBracket && (
                                <section className="viewer-section">
                                    <EliminationBracket
                                        bracket={selectedEvent.eliminationBracket}
                                        teams={selectedEvent.teams}
                                        isAdmin={false}
                                        hasThirdPlaceMatch={
                                            selectedEvent.status === 'COMPLETED'
                                                ? ['COMPLETED', 'FORFEIT', 'WALKOVER'].includes(
                                                    selectedEvent.eliminationBracket.thirdPlaceMatch?.status ?? ''
                                                )
                                                : !!selectedEvent.eliminationBracket.thirdPlaceMatch
                                        }
                                    />
                                </section>
                            )
                        }}
                    </TournamentTabs>
                )}
            </main>
        </div>
    );
}
