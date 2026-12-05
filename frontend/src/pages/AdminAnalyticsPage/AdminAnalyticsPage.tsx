import { useEffect, useState, useMemo } from 'react';
import { Link } from 'react-router-dom';
import {
    Activity,
    AlertTriangle,
    BarChart3,
    Clock,
    Globe,
    RefreshCw,
    Trophy,
    Users,
    Wifi,
} from 'lucide-react';
import { Header } from '../../components/Header/Header';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import {
    getAdminAnalyticsOverview,
    getAdminEndpointPerformance,
    getAdminLocationAnalytics,
} from '../../api';
import {
    AdminAnalyticsOverview,
    EndpointPerformance,
    LocationAnalytics,
} from '../../api/types';
import './AdminAnalyticsPage.css';

const WINDOW_OPTIONS = [
    { label: 'Last 24h', days: 1 },
    { label: 'Last 7d', days: 7 },
    { label: 'Last 30d', days: 30 },
];

export function AdminAnalyticsPage() {
    const [days, setDays] = useState(7);
    const [overview, setOverview] = useState<AdminAnalyticsOverview | null>(null);
    const [locations, setLocations] = useState<LocationAnalytics | null>(null);
    const [endpoints, setEndpoints] = useState<EndpointPerformance[]>([]);
    const [sortBy, setSortBy] = useState<'requests' | 'p95'>('requests');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const [refreshTick, setRefreshTick] = useState(0);

    useEffect(() => {
        let cancelled = false;
        async function fetchMetrics() {
            const [overviewRes, locRes, epRes] = await Promise.all([
                getAdminAnalyticsOverview(days),
                getAdminLocationAnalytics(days),
                getAdminEndpointPerformance(days),
            ]);
            if (cancelled) return;

            if (overviewRes.success) {
                setOverview(overviewRes.data);
                setError(null);
            } else {
                setError(overviewRes.error);
            }
            if (locRes.success) {
                setLocations(locRes.data);
            }
            if (epRes.success) {
                setEndpoints(epRes.data);
            }
            setLoading(false);
        }
        fetchMetrics();
        return () => {
            cancelled = true;
        };
    }, [days, refreshTick]);

    const handleChangeDays = (nextDays: number) => {
        setLoading(true);
        setDays(nextDays);
    };

    const handleRefresh = () => {
        setLoading(true);
        setRefreshTick(t => t + 1);
    };

    const sortedEndpoints = useMemo(() => {
        return [...endpoints].sort((a, b) =>
            sortBy === 'p95'
                ? b.p95LatencyMs - a.p95LatencyMs
                : b.requestCount - a.requestCount
        );
    }, [endpoints, sortBy]);

    const maxDailyRequests = useMemo(() => {
        const list = overview?.requestsPerDay ?? [];
        return Math.max(1, ...list.map(d => d.requests));
    }, [overview]);

    const matchCompletionPct = useMemo(() => {
        if (!overview || overview.totalMatches === 0) return 0;
        return Math.round((overview.completedMatches / overview.totalMatches) * 100);
    }, [overview]);

    return (
        <div className="analytics-page">
            <Header />

            <main className="analytics-content">
                <div className="analytics-header">
                    <div>
                        <p className="analytics-eyebrow">Admin Operations</p>
                        <h1>Platform Analytics &amp; Performance</h1>
                    </div>
                    <div className="analytics-controls">
                        <div className="window-pills" role="group" aria-label="Time window">
                            {WINDOW_OPTIONS.map(opt => (
                                <button
                                    key={opt.days}
                                    className={`window-pill ${days === opt.days ? 'active' : ''}`}
                                    onClick={() => handleChangeDays(opt.days)}
                                >
                                    {opt.label}
                                </button>
                            ))}
                        </div>
                        <button
                            className="analytics-btn"
                            onClick={handleRefresh}
                            disabled={loading}
                            title="Refresh metrics"
                        >
                            <RefreshCw size={16} />
                            Refresh
                        </button>
                        <Link to="/admin/users" className="analytics-btn analytics-btn--primary">
                            <Users size={16} />
                            Manage Users
                        </Link>
                    </div>
                </div>

                {error && <div className="analytics-error">{error}</div>}

                {loading && !overview ? (
                    <LoadingState message="Loading platform metrics..." />
                ) : overview ? (
                    <>
                        {/* KPI Strip */}
                        <section className="analytics-kpi-grid">
                            <div className="analytics-kpi-card">
                                <div className="kpi-top">
                                    <span className="kpi-label">Total Users</span>
                                    <Users size={18} className="kpi-icon" />
                                </div>
                                <div className="kpi-number">{overview.totalUsers.toLocaleString()}</div>
                                <div className="kpi-sub">+{overview.newUsersInPeriod} new in last {overview.windowDays}d</div>
                            </div>

                            <div className="analytics-kpi-card">
                                <div className="kpi-top">
                                    <span className="kpi-label">Active Users</span>
                                    <Activity size={18} className="kpi-icon" />
                                </div>
                                <div className="kpi-number">{overview.activeUsers24h.toLocaleString()}</div>
                                <div className="kpi-sub">
                                    24h · {overview.activeUsers7d} (7d) · {overview.activeUsers30d} (30d)
                                </div>
                            </div>

                            <div className="analytics-kpi-card">
                                <div className="kpi-top">
                                    <span className="kpi-label">Live WebSockets</span>
                                    <Wifi size={18} className="kpi-icon kpi-icon--live" />
                                </div>
                                <div className="kpi-number">{overview.activeWebSocketConnections}</div>
                                <div className="kpi-sub">Connected spectators &amp; dashboards</div>
                            </div>

                            <div className="analytics-kpi-card">
                                <div className="kpi-top">
                                    <span className="kpi-label">Tournaments &amp; Events</span>
                                    <Trophy size={18} className="kpi-icon" />
                                </div>
                                <div className="kpi-number">{overview.totalTournaments} / {overview.totalEvents}</div>
                                <div className="kpi-sub">{overview.activeEvents} active · {overview.completedEvents} completed</div>
                            </div>

                            <div className="analytics-kpi-card">
                                <div className="kpi-top">
                                    <span className="kpi-label">API Latency</span>
                                    <Clock size={18} className="kpi-icon" />
                                </div>
                                <div className="kpi-number">{overview.avgLatencyMs} ms</div>
                                <div className="kpi-sub">p95: {overview.p95LatencyMs} ms</div>
                            </div>

                            <div className="analytics-kpi-card">
                                <div className="kpi-top">
                                    <span className="kpi-label">API Traffic &amp; Errors</span>
                                    <AlertTriangle
                                        size={18}
                                        className={`kpi-icon ${overview.errorRatePercent >= 5 ? 'kpi-icon--warn' : ''}`}
                                    />
                                </div>
                                <div className="kpi-number">{overview.totalRequests.toLocaleString()}</div>
                                <div className="kpi-sub">
                                    {overview.errorRatePercent}% error rate ({overview.clientErrors4xx} 4xx · {overview.serverErrors5xx} 5xx)
                                </div>
                            </div>
                        </section>

                        {/* Daily Traffic Chart */}
                        <section className="analytics-card">
                            <div className="card-header">
                                <h2><BarChart3 size={18} /> Daily Request Volume ({overview.windowDays}d)</h2>
                                <span className="chart-legend">
                                    <span className="legend-dot legend-dot--ok" /> Requests
                                    <span className="legend-dot legend-dot--err" /> Errors (4xx/5xx)
                                </span>
                            </div>

                            {overview.requestsPerDay.length === 0 ? (
                                <p className="empty-hint">No API requests recorded in this window yet.</p>
                            ) : (
                                <div className="chart-wrapper">
                                    <svg
                                        className="traffic-svg"
                                        viewBox={`0 0 ${Math.max(overview.requestsPerDay.length * 46, 320)} 180`}
                                        preserveAspectRatio="none"
                                    >
                                        {overview.requestsPerDay.map((day, idx) => {
                                            const barWidth = 28;
                                            const gap = 18;
                                            const x = idx * (barWidth + gap) + 12;
                                            const totalH = Math.max(4, Math.round((day.requests / maxDailyRequests) * 130));
                                            const errH = day.errors > 0
                                                ? Math.max(3, Math.round((day.errors / maxDailyRequests) * 130))
                                                : 0;
                                            const y = 148 - totalH;
                                            return (
                                                <g key={day.date}>
                                                    <title>
                                                        {`${day.date}: ${day.requests} requests, ${day.errors} errors, avg ${day.avgLatencyMs}ms, ${day.uniqueActiveUsers} active users`}
                                                    </title>
                                                    <rect
                                                        x={x}
                                                        y={y}
                                                        width={barWidth}
                                                        height={totalH}
                                                        rx={4}
                                                        className="bar-requests"
                                                    />
                                                    {errH > 0 && (
                                                        <rect
                                                            x={x}
                                                            y={148 - errH}
                                                            width={barWidth}
                                                            height={errH}
                                                            rx={4}
                                                            className="bar-errors"
                                                        />
                                                    )}
                                                    <text x={x + barWidth / 2} y={168} textAnchor="middle" className="bar-label">
                                                        {day.date.slice(5)}
                                                    </text>
                                                </g>
                                            );
                                        })}
                                    </svg>
                                </div>
                            )}
                        </section>

                        {/* Locations & Roles Grid */}
                        <div className="analytics-two-col">
                            <section className="analytics-card">
                                <div className="card-header">
                                    <h2><Globe size={18} /> User Locations</h2>
                                    {locations && (
                                        <div className="source-badges">
                                            {Object.entries(locations.locationSourceBreakdown).map(([source, count]) => (
                                                <span key={source} className="source-pill">
                                                    {source}: {count}
                                                </span>
                                            ))}
                                        </div>
                                    )}
                                </div>

                                {!locations || locations.byCountry.length === 0 ? (
                                    <p className="empty-hint">No location data recorded in this window yet.</p>
                                ) : (
                                    <>
                                        <div className="location-bars">
                                            {locations.byCountry.map(item => (
                                                <div key={item.country} className="location-row">
                                                    <div className="location-row-head">
                                                        <strong>{item.country}</strong>
                                                        <span className="mono-muted">
                                                            {item.userCount} users · {item.requestCount} req ({item.sharePercent}%)
                                                        </span>
                                                    </div>
                                                    <div className="progress-track">
                                                        <div
                                                            className="progress-fill"
                                                            style={{ width: `${Math.min(100, Math.max(3, item.sharePercent))}%` }}
                                                        />
                                                    </div>
                                                </div>
                                            ))}
                                        </div>

                                        {locations.byCity.length > 0 && (
                                            <div className="city-list-wrap">
                                                <h3>Top Cities</h3>
                                                <table className="analytics-table analytics-table--compact">
                                                    <thead>
                                                        <tr>
                                                            <th>City</th>
                                                            <th>Country</th>
                                                            <th>Users</th>
                                                            <th>Requests</th>
                                                        </tr>
                                                    </thead>
                                                    <tbody>
                                                        {locations.byCity.slice(0, 10).map(city => (
                                                            <tr key={`${city.country}-${city.city}`}>
                                                                <td>{city.city}</td>
                                                                <td>{city.country}</td>
                                                                <td className="mono">{city.userCount}</td>
                                                                <td className="mono">{city.requestCount}</td>
                                                            </tr>
                                                        ))}
                                                    </tbody>
                                                </table>
                                            </div>
                                        )}
                                    </>
                                )}
                            </section>

                            <section className="analytics-card">
                                <div className="card-header">
                                    <h2><Users size={18} /> Accounts &amp; Match Throughput</h2>
                                </div>

                                <div className="role-breakdown">
                                    {Object.entries(overview.usersByRole).map(([role, count]) => {
                                        const pct = overview.totalUsers > 0
                                            ? Math.round((count / overview.totalUsers) * 100)
                                            : 0;
                                        return (
                                            <div key={role} className="location-row">
                                                <div className="location-row-head">
                                                    <span className="role-chip">{role}</span>
                                                    <span className="mono-muted">{count} ({pct}%)</span>
                                                </div>
                                                <div className="progress-track">
                                                    <div className="progress-fill" style={{ width: `${Math.max(pct, 2)}%` }} />
                                                </div>
                                            </div>
                                        );
                                    })}
                                </div>

                                <div className="match-meter">
                                    <div className="location-row-head">
                                        <strong>Match Completion</strong>
                                        <span className="mono-muted">
                                            {overview.completedMatches} / {overview.totalMatches} ({matchCompletionPct}%)
                                        </span>
                                    </div>
                                    <div className="progress-track">
                                        <div
                                            className="progress-fill progress-fill--court"
                                            style={{ width: `${matchCompletionPct}%` }}
                                        />
                                    </div>
                                </div>
                            </section>
                        </div>

                        {/* Endpoint Performance Table */}
                        <section className="analytics-card">
                            <div className="card-header">
                                <h2><Clock size={18} /> Endpoint Performance</h2>
                                <div className="window-pills">
                                    <button
                                        className={`window-pill ${sortBy === 'requests' ? 'active' : ''}`}
                                        onClick={() => setSortBy('requests')}
                                    >
                                        Most Called
                                    </button>
                                    <button
                                        className={`window-pill ${sortBy === 'p95' ? 'active' : ''}`}
                                        onClick={() => setSortBy('p95')}
                                    >
                                        Slowest p95
                                    </button>
                                </div>
                            </div>

                            {sortedEndpoints.length === 0 ? (
                                <p className="empty-hint">No endpoint metrics captured in this window yet.</p>
                            ) : (
                                <div className="table-scroll">
                                    <table className="analytics-table">
                                        <thead>
                                            <tr>
                                                <th>Method</th>
                                                <th>Route</th>
                                                <th>Calls</th>
                                                <th>Errors</th>
                                                <th>Avg (ms)</th>
                                                <th>p95 (ms)</th>
                                                <th>Max (ms)</th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            {sortedEndpoints.map(ep => (
                                                <tr key={`${ep.method}:${ep.pathPattern}`}>
                                                    <td>
                                                        <span className={`method-badge method-${ep.method.toLowerCase()}`}>
                                                            {ep.method}
                                                        </span>
                                                    </td>
                                                    <td className="mono">{ep.pathPattern}</td>
                                                    <td className="mono">{ep.requestCount}</td>
                                                    <td className={`mono ${ep.errorCount > 0 ? 'text-err' : ''}`}>
                                                        {ep.errorCount} ({ep.errorRatePercent}%)
                                                    </td>
                                                    <td className="mono">{ep.avgLatencyMs}</td>
                                                    <td className="mono">{ep.p95LatencyMs}</td>
                                                    <td className="mono">{ep.maxLatencyMs}</td>
                                                </tr>
                                            ))}
                                        </tbody>
                                    </table>
                                </div>
                            )}
                        </section>
                    </>
                ) : null}
            </main>
        </div>
    );
}
