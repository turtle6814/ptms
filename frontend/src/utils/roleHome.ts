import { Role } from '../api/types';

export function getHomeRoute(role: Role): string {
    switch (role) {
        case 'ADMIN':
            return '/admin';
        case 'ORGANIZER':
            return '/organizer';
        case 'REFEREE':
            return '/referee';
        default:
            return '/';
    }
}
