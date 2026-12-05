// ================================
// Tournament Manager - Type Definitions
// Mirrors backend DTOs
// ================================

// ----------------------------------------------------------
// Shared Pagination Envelope
// ----------------------------------------------------------
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

// ----------------------------------------------------------
// User & Auth Schemas
// ----------------------------------------------------------
export type Role = 'ADMIN' | 'ORGANIZER' | 'REFEREE' | 'USER';

export interface User {
  id: string; // uuid
  username: string;
  phoneNumber: string;
  role: Role;
  country?: string | null;
  city?: string | null;
  lastActiveAt?: string | null; // date-time
  createdAt: string; // date-time
}

export interface UpdateRoleRequest {
  role: Role;
}

export interface UpdateProfileRequest {
  country?: string;
  city?: string;
}

export interface EventReferee {
  id: string; // uuid
  eventId: string; // uuid
  refereeId: string; // uuid
  refereeUsername: string;
  assignedAt: string; // date-time
}

export interface LoginRequest {
  phoneNumber: string;
  password: string;
}

export interface SignupRequest {
  username: string;
  phoneNumber: string;
  password: string;
  country?: string;
  city?: string;
}

export interface AuthResponse {
  user: User;
  token: string;
}

// ----------------------------------------------------------
// Tournament Schemas (top-level owned container)
// ----------------------------------------------------------
export interface Tournament {
  id: string; // uuid
  name: string;
  description?: string | null;
  startDate?: string | null; // date
  endDate?: string | null; // date
  eventIds: string[]; // array of uuid
  createdAt: string; // date-time
  updatedAt: string; // date-time
}

export interface CreateTournamentRequest {
  name: string;
  description?: string | null;
  startDate?: string | null; // date
  endDate?: string | null; // date
}

export interface UpdateTournamentRequest {
  name?: string;
  description?: string | null;
  startDate?: string | null; // date
  endDate?: string | null; // date
}

// ----------------------------------------------------------
// Event Schemas (competition unit)
// ----------------------------------------------------------
export interface Team {
  id: string; // uuid
  name: string;
  eventId?: string; // uuid
  createdAt?: string | null; // date-time
}

export interface ScoreRules {
  targetScore: number;
  winByTwo: boolean;
  scoreCap: number;
}

export interface Match {
  id: string; // uuid
  eventId: string; // uuid
  poolId?: string | null; // uuid
  bracketRound?: number | null;
  bracketPosition?: number | null;
  team1Id: string | null; // uuid
  team2Id: string | null; // uuid
  team1Score?: number | null;
  team2Score?: number | null;
  winnerId?: string | null; // uuid
  status: 'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'FORFEIT' | 'WALKOVER' | 'SKIPPED';
  targetScore: number;
  winByTwo: boolean;
  scoreCap: number;
  createdAt: string; // date-time
  updatedAt: string; // date-time
}

export interface PoolStanding {
  teamId: string; // uuid
  teamName: string;
  wins: number;
  losses: number;
  pointsFor: number;
  pointsAgainst: number;
  pointDifferential: number;
}

export interface Pool {
  id: string; // uuid
  eventId: string; // uuid
  name: string;
  teamIds: string[]; // uuid[]
  matches: Match[];
  standings: PoolStanding[];
  isComplete: boolean;
}

export interface BracketRound {
  roundNumber: number;
  name: string;
  matches: Match[];
}

export interface EliminationBracket {
  eventId: string; // uuid
  rounds: BracketRound[];
  champion?: string | null; // uuid
  thirdPlaceMatch?: Match | null;
  thirdPlaceTeamId?: string | null; // uuid
  consolationBracket?: EliminationBracket | null;
  grandFinalGame1?: Match | null;
  grandFinalGame2?: Match | null;
}

export type EventFormat = 'POOL_TO_ELIMINATION' | 'ROUND_ROBIN_ONLY' | 'POOL_TO_SERIES_AB' | 'POOL_TO_DOUBLE_ELIMINATION';

export type EventStatus = 'SETUP' | 'POOL_PLAY' | 'ELIMINATION' | 'COMPLETED';

export interface EventSummary {
  id: string; // uuid
  tournamentId: string; // uuid
  tournamentName?: string | null;
  name: string;
  status: EventStatus;
  format: EventFormat;
  advancementPerPool: number;
  wildcardCount: number;
  poolCount: number;
  teamCount: number;
  matchCount: number;
  completedMatchCount: number;
  createdAt: string; // date-time
  updatedAt: string; // date-time
}

export interface Event {
  id: string; // uuid
  tournamentId: string; // uuid
  name: string;
  status: EventStatus;
  format: EventFormat;
  advancementPerPool: number;
  wildcardCount: number;
  teams: Team[];
  pools: Pool[];
  eliminationBracket?: EliminationBracket | null;
  createdAt: string; // date-time
  updatedAt: string; // date-time
}

export interface PoolConfig {
  name: string;
  teamNames: string[];
}

export interface CreateEventRequest {
  name: string;
  pools: PoolConfig[];
  format?: EventFormat;
  advancementPerPool?: number;
  wildcardCount?: number;
  poolStageRules?: ScoreRules;
  playoffStageRules?: ScoreRules;
}

export interface UpdateEventRequest {
  name?: string;
}

export interface ScoreUpdateRequest {
  team1Score: number;
  team2Score: number;
}

export interface ForfeitRequest {
  winnerId: string; // uuid
  status: 'FORFEIT' | 'WALKOVER';
}

// ----------------------------------------------------------
// Organizer Dashboard Schemas
// ----------------------------------------------------------
export interface TournamentWithEvents {
  tournament: Tournament;
  events: EventSummary[];
}

export interface OrganizerDashboard {
  totalTournaments: number;
  totalEvents: number;
  activeEvents: number;
  completedEvents: number;
  totalTeams: number;
  totalMatches: number;
  completedMatches: number;
  assignedRefereesCount: number;
  tournaments: TournamentWithEvents[];
}

// ----------------------------------------------------------
// Admin Analytics Schemas
// ----------------------------------------------------------
export interface DailyMetric {
  date: string; // yyyy-MM-dd
  requests: number;
  errors: number;
  avgLatencyMs: number;
  uniqueActiveUsers: number;
}

export interface AdminAnalyticsOverview {
  windowDays: number;
  totalUsers: number;
  newUsersInPeriod: number;
  activeUsers24h: number;
  activeUsers7d: number;
  activeUsers30d: number;
  usersByRole: Record<string, number>;
  totalTournaments: number;
  totalEvents: number;
  activeEvents: number;
  completedEvents: number;
  totalMatches: number;
  completedMatches: number;
  activeWebSocketConnections: number;
  totalRequests: number;
  clientErrors4xx: number;
  serverErrors5xx: number;
  errorRatePercent: number;
  avgLatencyMs: number;
  p95LatencyMs: number;
  requestsPerDay: DailyMetric[];
}

export interface CountryLocationBreakdown {
  country: string;
  userCount: number;
  requestCount: number;
  sharePercent: number;
}

export interface CityLocationBreakdown {
  country: string;
  city: string;
  userCount: number;
  requestCount: number;
}

export interface LocationAnalytics {
  windowDays: number;
  totalRequests: number;
  byCountry: CountryLocationBreakdown[];
  byCity: CityLocationBreakdown[];
  locationSourceBreakdown: Record<string, number>;
}

export interface EndpointPerformance {
  method: string;
  pathPattern: string;
  requestCount: number;
  errorCount: number;
  errorRatePercent: number;
  avgLatencyMs: number;
  p95LatencyMs: number;
  maxLatencyMs: number;
}

// ----------------------------------------------------------
// Response Wrappers
// ----------------------------------------------------------
export type ApiResponse<T> =
  | { success: true; data: T }
  | { success: false; error: string };
