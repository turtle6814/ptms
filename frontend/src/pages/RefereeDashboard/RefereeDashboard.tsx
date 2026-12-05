import { useEffect, useState } from 'react';
import { Header } from '../../components/Header/Header';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import { EmptyState } from '../../components/EmptyState/EmptyState';
import { EventScoringPanel } from '../../components/EventScoringPanel';
import { getEventById, getMyAssignedEvents } from '../../api';
import { Event, EventSummary } from '../../api/types';
import { getStatusLabel, getStatusColor } from '../../utils/eventStatus';
import '../OrganizerDashboard/OrganizerDashboard.css';

export function RefereeDashboard() {
    const [events, setEvents] = useState<EventSummary[]>([]);
    const [selectedEvent, setSelectedEvent] = useState<Event | null>(null);
    const [loading, setLoading] = useState(true);
    const [loadingEvent, setLoadingEvent] = useState(false);

    useEffect(() => {
        const init = async () => {
            const response = await getMyAssignedEvents();
            if (response.success) {
                setEvents(response.data);
            }
            setLoading(false);
        };
        init();
    }, []);

    const handleSelectEvent = async (summary: EventSummary) => {
        setLoadingEvent(true);
        const response = await getEventById(summary.id);
        if (response.success) {
            setSelectedEvent(response.data);
        }
        setLoadingEvent(false);
    };

    const handleEventUpdate = (updated: Event) => {
        setSelectedEvent(updated);
        setEvents(prev => prev.map(e =>
            e.id === updated.id ? { ...e, name: updated.name, status: updated.status } : e
        ));
    };

    if (loading) {
        return (
            <div className="admin-page">
                <Header />
                <main className="admin-content">
                    <LoadingState message="Loading your assigned events..." />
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
                        <h2>Assigned Events</h2>
                    </div>

                    {events.length === 0 ? (
                        <EmptyState
                            className="empty-state--compact"
                            description="No events assigned to you yet"
                        />
                    ) : (
                        <ul className="event-list">
                            {events.map(event => (
                                <li
                                    key={event.id}
                                    className={`tournament-item ${selectedEvent?.id === event.id ? 'active' : ''}`}
                                >
                                    <button
                                        className="tournament-select-btn"
                                        onClick={() => handleSelectEvent(event)}
                                    >
                                        <span className="tournament-name">{event.name}</span>
                                        <span className={`tournament-status ${getStatusColor(event.status)}`}>
                                            {getStatusLabel(event.status)}
                                        </span>
                                    </button>
                                </li>
                            ))}
                        </ul>
                    )}
                </aside>

                <div className="tournament-detail">
                    {loadingEvent ? (
                        <LoadingState message="Loading event details..." />
                    ) : !selectedEvent ? (
                        <EmptyState
                            className="empty-state--fill"
                            title="Select an event"
                            description="Choose an event from the sidebar to start scoring"
                        />
                    ) : (
                        <EventScoringPanel
                            key={selectedEvent.id}
                            event={selectedEvent}
                            canEdit={true}
                            onEventUpdate={handleEventUpdate}
                        />
                    )}
                </div>
            </main>
        </div>
    );
}
