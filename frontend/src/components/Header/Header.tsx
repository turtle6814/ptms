import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import {
    LayoutGrid,
    Calendar,
    BarChart3,
    Users,
    Layers,
    ChevronDown,
    ClipboardList,
    Eye,
    LogIn,
    LogOut,
    User,
} from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import './Header.css';

export function PickleballMark() {
    return (
        <svg className="logo-mark" width="26" height="26" viewBox="0 0 40 40" aria-hidden="true">
            <circle cx="20" cy="20" r="19" fill="var(--accent-court)" />
            <ellipse cx="20" cy="9.5" rx="4.4" ry="2.8" fill="var(--bg-secondary)" transform="rotate(12 20 9.5)" />
            <ellipse cx="30.5" cy="15" rx="4" ry="2.6" fill="var(--bg-secondary)" transform="rotate(70 30.5 15)" />
            <ellipse cx="30.5" cy="26" rx="4" ry="2.6" fill="var(--bg-secondary)" transform="rotate(115 30.5 26)" />
            <ellipse cx="20" cy="31" rx="4.4" ry="2.8" fill="var(--bg-secondary)" transform="rotate(-8 20 31)" />
            <ellipse cx="9.5" cy="25" rx="4" ry="2.6" fill="var(--bg-secondary)" transform="rotate(-60 9.5 25)" />
            <ellipse cx="9.5" cy="14" rx="4" ry="2.6" fill="var(--bg-secondary)" transform="rotate(-115 9.5 14)" />
            <circle cx="20" cy="20" r="4.6" fill="var(--bg-secondary)" />
        </svg>
    );
}

export function Header() {
    const location = useLocation();
    const navigate = useNavigate();
    const { user, isAuthenticated, logout } = useAuth();
    const [workspacesOpen, setWorkspacesOpen] = useState(false);
    const workspacesRef = useRef<HTMLDivElement | null>(null);

    const isViewerPage = location.pathname.startsWith('/view');
    const isAuthPage = location.pathname === '/login' || location.pathname === '/signup';

    useEffect(() => {
        if (!workspacesOpen) return;

        const handlePointerDown = (event: MouseEvent) => {
            if (workspacesRef.current && !workspacesRef.current.contains(event.target as Node)) {
                setWorkspacesOpen(false);
            }
        };

        const handleKeyDown = (event: KeyboardEvent) => {
            if (event.key === 'Escape') {
                setWorkspacesOpen(false);
            }
        };

        document.addEventListener('mousedown', handlePointerDown);
        document.addEventListener('keydown', handleKeyDown);
        return () => {
            document.removeEventListener('mousedown', handlePointerDown);
            document.removeEventListener('keydown', handleKeyDown);
        };
    }, [workspacesOpen]);

    const handleLogout = async () => {
        await logout();
        navigate('/login');
    };

    const isDashboardActive = location.pathname.startsWith('/organizer');
    const isTournamentsActive = location.pathname.startsWith('/tournaments') || location.pathname.startsWith('/setup');
    const isAnalyticsActive = location.pathname === '/admin';
    const isUsersActive = location.pathname.startsWith('/admin/users');
    const isRefereeActive = location.pathname.startsWith('/referee');
    const isWorkspacesActive = isDashboardActive || isRefereeActive;

    const hasCenterNav = !isViewerPage && !isAuthPage && isAuthenticated && Boolean(user) && (
        user?.role === 'ORGANIZER'
        || user?.role === 'ADMIN'
        || user?.role === 'REFEREE'
    );

    return (
        <>
        <header className={`app-header${hasCenterNav ? ' has-center-nav' : ''}`}>
            <div className="header-left">
                {isViewerPage ? (
                    <div className="logo">
                        <PickleballMark />
                        <span className="logo-text">HaPi<span className="logo-accent">Pickleball</span></span>
                    </div>
                ) : (
                    <Link to="/" className="logo">
                        <PickleballMark />
                        <span className="logo-text">HaPi<span className="logo-accent">Pickleball</span></span>
                    </Link>
                )}
            </div>

            {hasCenterNav && user && (
                <nav className="header-center" aria-label="Primary navigation">
                    {user.role === 'ORGANIZER' && (
                        <>
                            <Link to="/organizer" className={`nav-tab${isDashboardActive ? ' active' : ''}`}>
                                <LayoutGrid size={16} />
                                <span>Dashboard</span>
                            </Link>
                            <Link to="/tournaments" className={`nav-tab${isTournamentsActive ? ' active' : ''}`}>
                                <Calendar size={16} />
                                <span>Tournaments</span>
                            </Link>
                        </>
                    )}

                    {user.role === 'ADMIN' && (
                        <>
                            <Link to="/admin" className={`nav-tab${isAnalyticsActive ? ' active' : ''}`}>
                                <BarChart3 size={16} />
                                <span>Analytics</span>
                            </Link>
                            <Link to="/admin/users" className={`nav-tab${isUsersActive ? ' active' : ''}`}>
                                <Users size={16} />
                                <span>Users</span>
                            </Link>
                            <Link to="/tournaments" className={`nav-tab${isTournamentsActive ? ' active' : ''}`}>
                                <Calendar size={16} />
                                <span>Tournaments</span>
                            </Link>
                            <div ref={workspacesRef} className="nav-dropdown">
                                <button
                                    type="button"
                                    className={`nav-tab nav-dropdown-trigger${isWorkspacesActive ? ' active' : ''}`}
                                    aria-expanded={workspacesOpen}
                                    aria-haspopup="menu"
                                    onClick={() => setWorkspacesOpen(prev => !prev)}
                                >
                                    <Layers size={16} />
                                    <span>Workspaces</span>
                                    <ChevronDown
                                        size={14}
                                        className={`nav-dropdown-chevron${workspacesOpen ? ' open' : ''}`}
                                    />
                                </button>
                                {workspacesOpen && (
                                    <div className="nav-dropdown-menu" role="menu">
                                        <Link
                                            to="/organizer"
                                            role="menuitem"
                                            className={`nav-dropdown-item${isDashboardActive ? ' active' : ''}`}
                                            onClick={() => setWorkspacesOpen(false)}
                                        >
                                            <LayoutGrid size={15} />
                                            <span>Organizer Dashboard</span>
                                        </Link>
                                        <Link
                                            to="/referee"
                                            role="menuitem"
                                            className={`nav-dropdown-item${isRefereeActive ? ' active' : ''}`}
                                            onClick={() => setWorkspacesOpen(false)}
                                        >
                                            <ClipboardList size={15} />
                                            <span>Referee Scoring</span>
                                        </Link>
                                    </div>
                                )}
                            </div>
                        </>
                    )}

                    {user.role === 'REFEREE' && (
                        <Link to="/referee" className={`nav-tab${isRefereeActive ? ' active' : ''}`}>
                            <ClipboardList size={16} />
                            <span>Assigned Events</span>
                        </Link>
                    )}
                </nav>
            )}

            <div className="header-right">
                {isViewerPage && (
                    <div className="viewer-badge">
                        <Eye size={14} />
                        Viewer Mode
                    </div>
                )}

                {!isViewerPage && isAuthenticated && user && (
                    <div className="user-section">
                        <div className="user-badge">
                            <User size={14} />
                            <span className="username">{user.username}</span>
                        </div>
                        <button type="button" onClick={handleLogout} className="logout-button">
                            <LogOut size={16} />
                            <span>Logout</span>
                        </button>
                    </div>
                )}

                {!isViewerPage && !isAuthPage && !isAuthenticated && (
                    <Link to="/login" className="login-nav-btn">
                        <LogIn size={16} />
                        <span>Login</span>
                    </Link>
                )}
            </div>
        </header>
        <div className="kitchen-line" role="presentation" />
        </>
    );
}
