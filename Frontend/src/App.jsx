import { BrowserRouter, Routes, Route } from 'react-router-dom'
import Toast from './components/ui/Toast'

import LandingPage from './pages/LandingPage'
import PlannerSetupPage from './pages/PlannerSetupPage'
import ChatPlannerPage from './pages/ChatPlannerPage'
import ItineraryPage from './pages/ItineraryPage'
import ExplorePage from './pages/ExplorePage'
import BudgetPage from './pages/BudgetPage'
import SavedTripsPage from './pages/SavedTripsPage'
import LoginPage from './pages/LoginPage'
import SignupPage from './pages/SignupPage'
import AdminDashboard from './pages/AdminDashboard'
import BusRoutesPage from './pages/BusRoutesPage'
import ProtectedRoute from './components/auth/ProtectedRoute'
import AdminRoute from './components/auth/AdminRoute'
import AdminPlacesPage from './pages/AdminPlacesPage'
import AdminBusesPage from './pages/AdminBusesPage'
import RoutePlannerPage from './pages/RoutePlannerPage'

export default function App() {
  return (
    <BrowserRouter>
      <Toast />
      <Routes>
        {/* Public routes — Login & Signup */}
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />

        {/* Protected routes — user must be logged in */}
        <Route
          path="/"
          element={
            <ProtectedRoute>
              <LandingPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/plan/setup"
          element={
            <ProtectedRoute>
              <PlannerSetupPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/plan/chat"
          element={
            <ProtectedRoute>
              <ChatPlannerPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/itinerary"
          element={
            <ProtectedRoute>
              <ItineraryPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/explore"
          element={
            <ProtectedRoute>
              <ExplorePage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/budget"
          element={
            <ProtectedRoute>
              <BudgetPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/saved"
          element={
            <ProtectedRoute>
              <SavedTripsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/buses"
          element={
            <ProtectedRoute>
              <BusRoutesPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/route-planner"
          element={
            <ProtectedRoute>
              <RoutePlannerPage />
            </ProtectedRoute>
          }
        />

        {/* Admin routes */}
        <Route
          path="/admin"
          element={
            <AdminRoute>
              <AdminDashboard />
            </AdminRoute>
          }
        />
        <Route
          path="/admin/places"
          element={
            <AdminRoute>
              <AdminPlacesPage />
            </AdminRoute>
          }
        />
        <Route
          path="/admin/buses"
          element={
            <AdminRoute>
              <AdminBusesPage />
            </AdminRoute>
          }
        />

        {/* Catch-all — redirect to login */}
        <Route path="*" element={<LoginPage />} />
      </Routes>
    </BrowserRouter>
  )
}
