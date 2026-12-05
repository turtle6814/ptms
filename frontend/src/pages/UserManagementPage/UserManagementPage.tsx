import { useEffect, useState } from 'react';
import { Users, Search } from 'lucide-react';
import { Header } from '../../components/Header/Header';
import { LoadingState } from '../../components/LoadingState/LoadingState';
import { getAdminUsers, updateUserRole } from '../../api';
import { User, Role } from '../../api/types';
import { useAuth } from '../../context/useAuth';
import './UserManagementPage.css';

const ROLES: Role[] = ['ADMIN', 'ORGANIZER', 'REFEREE', 'USER'];

export function UserManagementPage() {
    const { user: currentUser } = useAuth();
    const [users, setUsers] = useState<User[]>([]);
    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);
    const [roleFilter, setRoleFilter] = useState<Role | ''>('');
    const [search, setSearch] = useState('');
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let cancelled = false;
        async function fetchUsers() {
            const response = await getAdminUsers({
                page,
                size: 20,
                role: roleFilter || undefined,
                search: search.trim() || undefined,
            });
            if (cancelled) return;
            if (response.success) {
                setUsers(response.data.content);
                setTotalPages(response.data.totalPages);
                setTotalElements(response.data.totalElements);
                setError(null);
            } else {
                setError(response.error);
            }
            setIsLoading(false);
        }
        fetchUsers();
        return () => {
            cancelled = true;
        };
    }, [page, roleFilter, search]);

    const handleRoleChange = async (userId: string, role: Role) => {
        setError(null);
        const response = await updateUserRole(userId, role);
        if (response.success) {
            setUsers(prev => prev.map(u => u.id === userId ? response.data : u));
        } else {
            setError(response.error);
        }
    };

    const formatLocation = (u: User) => {
        if (u.city && u.country) return `${u.city}, ${u.country}`;
        if (u.country) return u.country;
        if (u.city) return u.city;
        return '—';
    };

    const formatLastActive = (iso?: string | null) => {
        if (!iso) return 'Never';
        return new Date(iso).toLocaleString();
    };

    return (
        <div className="events-page">
            <Header />
            <main className="events-content">
                <div className="events-header">
                    <div className="header-text">
                        <h1>Users</h1>
                        <p>Manage account roles and activity ({totalElements} total)</p>
                    </div>
                </div>

                <div className="user-filters">
                    <div className="user-search-box">
                        <Search size={16} />
                        <input
                            type="text"
                            placeholder="Search username or phone..."
                            value={search}
                            onChange={e => { setSearch(e.target.value); setPage(0); }}
                        />
                    </div>
                    <select
                        value={roleFilter}
                        onChange={e => { setRoleFilter(e.target.value as Role | ''); setPage(0); }}
                        className="user-role-filter"
                    >
                        <option value="">All Roles</option>
                        {ROLES.map(r => <option key={r} value={r}>{r}</option>)}
                    </select>
                </div>

                {error && <p className="error-message" style={{ marginBottom: '1rem' }}>{error}</p>}

                {isLoading ? (
                    <LoadingState message="Loading users..." />
                ) : (
                    <section className="events-section">
                        <h2 className="section-title">
                            <Users size={20} />
                            All Users
                        </h2>
                        <table className="user-table">
                            <thead>
                                <tr>
                                    <th>Username</th>
                                    <th>Phone</th>
                                    <th>Location</th>
                                    <th>Last Active</th>
                                    <th>Role</th>
                                </tr>
                            </thead>
                            <tbody>
                                {users.map(user => (
                                    <tr key={user.id}>
                                        <td>{user.username}</td>
                                        <td>{user.phoneNumber}</td>
                                        <td>{formatLocation(user)}</td>
                                        <td>{formatLastActive(user.lastActiveAt)}</td>
                                        <td>
                                            <select
                                                value={user.role}
                                                disabled={user.id === currentUser?.id}
                                                onChange={e => handleRoleChange(user.id, e.target.value as Role)}
                                            >
                                                {ROLES.map(role => (
                                                    <option key={role} value={role}>{role}</option>
                                                ))}
                                            </select>
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>

                        {totalPages > 1 && (
                            <div className="pagination-bar">
                                <button disabled={page <= 0} onClick={() => setPage(p => p - 1)}>Previous</button>
                                <span>Page {page + 1} of {totalPages}</span>
                                <button disabled={page + 1 >= totalPages} onClick={() => setPage(p => p + 1)}>Next</button>
                            </div>
                        )}
                    </section>
                )}
            </main>
        </div>
    );
}
