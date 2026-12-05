import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { ProtectedRoute } from './components/ProtectedRoute';
import { LandingPage } from './pages/LandingPage/LandingPage';
import { EventSetup } from './pages/EventSetup/EventSetup';
import { OrganizerDashboard } from './pages/OrganizerDashboard/OrganizerDashboard';
import { AdminAnalyticsPage } from './pages/AdminAnalyticsPage/AdminAnalyticsPage';
import { RefereeDashboard } from './pages/RefereeDashboard/RefereeDashboard';
import { UserManagementPage } from './pages/UserManagementPage/UserManagementPage';
import { TournamentViewerPage } from './pages/TournamentViewerPage/TournamentViewerPage';
import { LoginPage } from './pages/LoginPage/LoginPage';
import { SignupPage } from './pages/SignupPage/SignupPage';
import { TournamentsPage } from './pages/TournamentsPage/TournamentsPage';
import { TournamentDetailPage } from './pages/TournamentDetailPage/TournamentDetailPage';
import './index.css';

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* Public landing page - redirects to role home if logged in */}
          <Route path="/" element={<LandingPage />} />

          {/* Auth routes */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/signup" element={<SignupPage />} />

          {/* Admin-only routes */}
          <Route path="/admin" element={
            <ProtectedRoute allowedRoles={['ADMIN']}>
              <AdminAnalyticsPage />
            </ProtectedRoute>
          } />
          <Route path="/admin/users" element={
            <ProtectedRoute allowedRoles={['ADMIN']}>
              <UserManagementPage />
            </ProtectedRoute>
          } />

          {/* Organizer/admin routes */}
          <Route path="/organizer" element={
            <ProtectedRoute allowedRoles={['ORGANIZER', 'ADMIN']}>
              <OrganizerDashboard />
            </ProtectedRoute>
          } />
          <Route path="/setup" element={
            <ProtectedRoute allowedRoles={['ORGANIZER', 'ADMIN']}>
              <EventSetup />
            </ProtectedRoute>
          } />

          {/* Tournaments routes */}
          <Route path="/tournaments" element={
            <ProtectedRoute allowedRoles={['ORGANIZER', 'ADMIN']}>
              <TournamentsPage />
            </ProtectedRoute>
          } />
          <Route path="/tournaments/:tournamentId" element={
            <ProtectedRoute allowedRoles={['ORGANIZER', 'ADMIN']}>
              <TournamentDetailPage />
            </ProtectedRoute>
          } />

          {/* Referee routes */}
          <Route path="/referee" element={
            <ProtectedRoute allowedRoles={['REFEREE', 'ADMIN']}>
              <RefereeDashboard />
            </ProtectedRoute>
          } />

          {/* Public tournament viewer route - no auth required */}
          <Route path="/view/tournament/:tournamentId" element={<TournamentViewerPage />} />

          {/* Fallback to landing */}
          <Route path="*" element={<LandingPage />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
