import client from './client';
import {
    ApiResponse,
    PageResponse,
    LoginRequest,
    SignupRequest,
    UpdateProfileRequest,
    AuthResponse,
    User,
    Tournament,
    CreateTournamentRequest,
    UpdateTournamentRequest,
    Event,
    EventSummary,
    EventStatus,
    CreateEventRequest,
    UpdateEventRequest,
    ScoreUpdateRequest,
    ScoreRules,
    ForfeitRequest,
    Match,
    Role,
    EventReferee,
    OrganizerDashboard,
    AdminAnalyticsOverview,
    LocationAnalytics,
    EndpointPerformance,
} from './types';

// ================================
// Shared error normalization
// ================================

interface ErrorWithMessage {
    message?: string;
    response?: { data?: { error?: string } };
}

function apiErrorMessage(error: unknown, fallback: string): string {
    if (typeof error === 'object' && error !== null) {
        const e = error as ErrorWithMessage;
        if (e.response?.data?.error) return e.response.data.error;
        if (e.message) return e.message;
    }
    return fallback;
}

async function apiCall<T>(
    fn: () => Promise<ApiResponse<T>>,
    fallbackMessage: string
): Promise<ApiResponse<T>> {
    try {
        return await fn();
    } catch (error) {
        return {
            success: false,
            error: apiErrorMessage(error, fallbackMessage),
        };
    }
}

// ================================
// Auth API
// ================================

export async function login(payload: LoginRequest): Promise<ApiResponse<AuthResponse>> {
    return apiCall(
        async () => (await client.post<ApiResponse<AuthResponse>>('/auth/login', payload)).data,
        'Login failed'
    );
}

export async function signup(payload: SignupRequest): Promise<ApiResponse<AuthResponse>> {
    return apiCall(
        async () => (await client.post<ApiResponse<AuthResponse>>('/auth/signup', payload)).data,
        'Signup failed'
    );
}

export async function getCurrentUser(): Promise<ApiResponse<User>> {
    return apiCall(
        async () => (await client.get<ApiResponse<User>>('/auth/me')).data,
        'Failed to get current user'
    );
}

export async function updateProfile(payload: UpdateProfileRequest): Promise<ApiResponse<User>> {
    return apiCall(
        async () => (await client.patch<ApiResponse<User>>('/auth/me', payload)).data,
        'Failed to update profile'
    );
}

export async function logout(): Promise<ApiResponse<void>> {
    // Client-side logout only since JWT is stateless
    return { success: true, data: undefined };
}

// ================================
// Tournament API (top-level container)
// ================================

export async function getTournaments(params?: {
    page?: number;
    size?: number;
    search?: string;
}): Promise<ApiResponse<PageResponse<Tournament>>> {
    return apiCall(
        async () => (await client.get<ApiResponse<PageResponse<Tournament>>>('/tournaments', { params })).data,
        'Failed to fetch tournaments'
    );
}

export async function getTournamentById(id: string): Promise<ApiResponse<Tournament>> {
    return apiCall(
        async () => (await client.get<ApiResponse<Tournament>>(`/tournaments/${id}`)).data,
        'Tournament not found'
    );
}

export async function createTournament(payload: CreateTournamentRequest): Promise<ApiResponse<Tournament>> {
    return apiCall(
        async () => (await client.post<ApiResponse<Tournament>>('/tournaments', payload)).data,
        'Failed to create tournament'
    );
}

export async function updateTournament(id: string, payload: UpdateTournamentRequest): Promise<ApiResponse<Tournament>> {
    return apiCall(
        async () => (await client.patch<ApiResponse<Tournament>>(`/tournaments/${id}`, payload)).data,
        'Failed to update tournament'
    );
}

export async function deleteTournament(id: string): Promise<ApiResponse<void>> {
    return apiCall(async () => {
        await client.delete(`/tournaments/${id}`);
        return { success: true, data: undefined };
    }, 'Failed to delete tournament');
}

export async function getTournamentEvents(tournamentId: string): Promise<ApiResponse<EventSummary[]>> {
    return apiCall(
        async () => (await client.get<ApiResponse<EventSummary[]>>(`/tournaments/${tournamentId}/events`)).data,
        'Failed to get tournament events'
    );
}

export async function createEvent(
    tournamentId: string,
    payload: CreateEventRequest
): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.post<ApiResponse<Event>>(`/tournaments/${tournamentId}/events`, payload)).data,
        'Failed to create event'
    );
}

// ================================
// Event API (competition unit)
// ================================

export async function getEvents(params?: {
    page?: number;
    size?: number;
    status?: EventStatus;
    tournamentId?: string;
}): Promise<ApiResponse<PageResponse<EventSummary>>> {
    return apiCall(
        async () => (await client.get<ApiResponse<PageResponse<EventSummary>>>('/events', { params })).data,
        'Failed to fetch events'
    );
}

export async function getEventById(id: string): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.get<ApiResponse<Event>>(`/events/${id}`)).data,
        'Event not found'
    );
}

export async function updateEvent(id: string, payload: UpdateEventRequest): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.patch<ApiResponse<Event>>(`/events/${id}`, payload)).data,
        'Failed to update event'
    );
}

export async function deleteEvent(id: string): Promise<ApiResponse<void>> {
    return apiCall(async () => {
        await client.delete(`/events/${id}`);
        return { success: true, data: undefined };
    }, 'Failed to delete event');
}

export async function getEventReferees(eventId: string): Promise<ApiResponse<EventReferee[]>> {
    return apiCall(
        async () => (await client.get<ApiResponse<EventReferee[]>>(`/events/${eventId}/referees`)).data,
        'Failed to fetch referees'
    );
}

export async function assignReferee(eventId: string, userId: string): Promise<ApiResponse<EventReferee>> {
    return apiCall(
        async () => (await client.post<ApiResponse<EventReferee>>(`/events/${eventId}/referees`, { userId })).data,
        'Failed to assign referee'
    );
}

export async function unassignReferee(eventId: string, userId: string): Promise<ApiResponse<void>> {
    return apiCall(async () => {
        await client.delete(`/events/${eventId}/referees/${userId}`);
        return { success: true, data: undefined };
    }, 'Failed to unassign referee');
}

// ================================
// Organizer API
// ================================

export async function getOrganizerDashboard(): Promise<ApiResponse<OrganizerDashboard>> {
    return apiCall(
        async () => (await client.get<ApiResponse<OrganizerDashboard>>('/organizer/dashboard')).data,
        'Failed to load organizer dashboard'
    );
}

export async function getOrganizerReferees(): Promise<ApiResponse<User[]>> {
    return apiCall(
        async () => (await client.get<ApiResponse<User[]>>('/organizer/referees')).data,
        'Failed to fetch referees'
    );
}

// ================================
// Referee API
// ================================

export async function getMyAssignedEvents(): Promise<ApiResponse<EventSummary[]>> {
    return apiCall(
        async () => (await client.get<ApiResponse<EventSummary[]>>('/referee/events')).data,
        'Failed to fetch assigned events'
    );
}

// ================================
// Admin API (Users & Analytics)
// ================================

export async function getAdminUsers(params?: {
    page?: number;
    size?: number;
    role?: Role;
    search?: string;
}): Promise<ApiResponse<PageResponse<User>>> {
    return apiCall(
        async () => (await client.get<ApiResponse<PageResponse<User>>>('/admin/users', { params })).data,
        'Failed to fetch users'
    );
}

export async function updateUserRole(userId: string, role: Role): Promise<ApiResponse<User>> {
    return apiCall(
        async () => (await client.patch<ApiResponse<User>>(`/admin/users/${userId}/role`, { role })).data,
        'Failed to update role'
    );
}

export async function getAdminAnalyticsOverview(days = 30): Promise<ApiResponse<AdminAnalyticsOverview>> {
    return apiCall(
        async () => (await client.get<ApiResponse<AdminAnalyticsOverview>>('/admin/analytics/overview', { params: { days } })).data,
        'Failed to fetch analytics overview'
    );
}

export async function getAdminLocationAnalytics(days = 30): Promise<ApiResponse<LocationAnalytics>> {
    return apiCall(
        async () => (await client.get<ApiResponse<LocationAnalytics>>('/admin/analytics/locations', { params: { days } })).data,
        'Failed to fetch location analytics'
    );
}

export async function getAdminEndpointPerformance(days = 7): Promise<ApiResponse<EndpointPerformance[]>> {
    return apiCall(
        async () => (await client.get<ApiResponse<EndpointPerformance[]>>('/admin/analytics/endpoints', { params: { days } })).data,
        'Failed to fetch endpoint performance'
    );
}

// ================================
// Match API
// ================================

export async function getMatchById(eventId: string, matchId: string): Promise<ApiResponse<Match>> {
    return apiCall(
        async () => (await client.get<ApiResponse<Match>>(`/events/${eventId}/matches/${matchId}`)).data,
        'Match not found'
    );
}

export async function updateMatchScore(
    eventId: string,
    matchId: string,
    update: ScoreUpdateRequest
): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.put<ApiResponse<Event>>(`/events/${eventId}/matches/${matchId}/score`, update)).data,
        'Failed to update score'
    );
}

export async function updateMatchRules(
    eventId: string,
    matchId: string,
    rules: ScoreRules
): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.patch<ApiResponse<Event>>(`/events/${eventId}/matches/${matchId}/rules`, rules)).data,
        'Failed to update scoring rules'
    );
}

export async function recordForfeit(
    eventId: string,
    matchId: string,
    payload: ForfeitRequest
): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.put<ApiResponse<Event>>(`/events/${eventId}/matches/${matchId}/forfeit`, payload)).data,
        'Failed to record forfeit'
    );
}

// ================================
// Utilities
// ================================
export function generateShareableLink(tournamentId: string): string {
    const baseUrl = window.location.origin;
    return `${baseUrl}/view/tournament/${tournamentId}`;
}


// ================================
// Real-time (WebSockets)
// ================================
import { Client } from '@stomp/stompjs';

export function subscribeEvent(
    eventId: string,
    callback: (data: Event) => void,
    onReconnect?: () => void
): () => void {
    let hasConnectedOnce = false;

    const client = new Client({
        brokerURL: import.meta.env.VITE_WS_URL || `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}/ws`,
        reconnectDelay: 5000,
        heartbeatIncoming: 4000,
        heartbeatOutgoing: 4000,
    });

    client.onConnect = () => {
        const isReconnect = hasConnectedOnce;
        hasConnectedOnce = true;

        client.subscribe(`/topic/event/${eventId}`, (message) => {
            if (message.body) {
                try {
                    const event: Event = JSON.parse(message.body);
                    if (event && typeof event.id === 'string' && Array.isArray(event.pools)) {
                        callback(event);
                    }
                } catch (err) {
                    console.error('Failed to parse WebSocket event payload:', err);
                }
            }
        });

        if (isReconnect) {
            onReconnect?.();
        }
    };

    client.onStompError = (frame) => {
        console.error('Broker reported error: ' + frame.headers['message']);
        console.error('Additional details: ' + frame.body);
    };

    client.activate();

    // Return cleanup function
    return () => {
        client.deactivate();
    };
}

// One-shot full refresh (pools, standings, bracket) — used alongside the WebSocket stream
export async function pollEvent(id: string): Promise<ApiResponse<Event>> {
    return getEventById(id);
}
