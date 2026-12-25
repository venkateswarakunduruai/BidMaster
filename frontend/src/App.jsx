import React from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import Navbar from './components/Navbar';
import ProtectedRoute from './components/ProtectedRoute';

import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import MarketplacePage from './pages/MarketplacePage';
import AuctionDetailsPage from './pages/AuctionDetailsPage';
import LiveBiddingPage from './pages/LiveBiddingPage';
import BuyerDashboardPage from './pages/BuyerDashboardPage';
import SellerDashboardPage from './pages/SellerDashboardPage';
import CreateAuctionPage from './pages/CreateAuctionPage';
import MyBidsPage from './pages/MyBidsPage';
import WonAuctionsPage from './pages/WonAuctionsPage';
import AdminDashboardPage from './pages/AdminDashboardPage';
import NotificationsPage from './pages/NotificationsPage';
import ProfilePage from './pages/ProfilePage';
import ErrorPage from './pages/ErrorPage';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Navbar />
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/marketplace" element={<MarketplacePage />} />
          <Route path="/auctions/:id" element={<AuctionDetailsPage />} />
          <Route path="/auctions/:id/live" element={<LiveBiddingPage />} />

          <Route
            path="/buyer/dashboard"
            element={<ProtectedRoute><BuyerDashboardPage /></ProtectedRoute>}
          />
          <Route
            path="/my-bids"
            element={<ProtectedRoute><MyBidsPage /></ProtectedRoute>}
          />
          <Route
            path="/won-auctions"
            element={<ProtectedRoute><WonAuctionsPage /></ProtectedRoute>}
          />
          <Route
            path="/notifications"
            element={<ProtectedRoute><NotificationsPage /></ProtectedRoute>}
          />
          <Route
            path="/profile"
            element={<ProtectedRoute><ProfilePage /></ProtectedRoute>}
          />

          <Route
            path="/seller/dashboard"
            element={<ProtectedRoute roles={['SELLER', 'ADMIN']}><SellerDashboardPage /></ProtectedRoute>}
          />
          <Route
            path="/seller/create"
            element={<ProtectedRoute roles={['SELLER', 'ADMIN']}><CreateAuctionPage /></ProtectedRoute>}
          />
          <Route
            path="/seller/edit/:id"
            element={<ProtectedRoute roles={['SELLER', 'ADMIN']}><CreateAuctionPage /></ProtectedRoute>}
          />

          <Route
            path="/admin/dashboard"
            element={<ProtectedRoute roles={['ADMIN']}><AdminDashboardPage /></ProtectedRoute>}
          />

          <Route path="/error" element={<ErrorPage />} />
          <Route path="*" element={<ErrorPage />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
