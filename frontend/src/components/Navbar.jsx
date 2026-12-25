import React from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, unreadCount, liveNotifications, dismissToast, logout } = useAuth();
  const navigate = useNavigate();

  async function handleLogout() {
    await logout();
    navigate('/login');
  }

  return (
    <>
      <nav className="navbar navbar-expand-lg navbar-dark bl-navbar sticky-top shadow-sm">
        <div className="container">
          <Link className="navbar-brand fw-bold d-flex align-items-center gap-2" to="/">
            <i className="bi bi-hammer text-primary fs-4"></i>
            <span>BidLive</span>
          </Link>

          <button
            className="navbar-toggler"
            type="button"
            data-bs-toggle="collapse"
            data-bs-target="#bidliveNav"
          >
            <span className="navbar-toggler-icon"></span>
          </button>

          <div className="collapse navbar-collapse" id="bidliveNav">
            <ul className="navbar-nav me-auto mb-2 mb-lg-0">
              <li className="nav-item">
                <NavLink className="nav-link" to="/marketplace">Marketplace</NavLink>
              </li>

              {user && (
                <>
                  <li className="nav-item">
                    <NavLink className="nav-link" to="/buyer/dashboard">Buyer Hub</NavLink>
                  </li>
                  <li className="nav-item">
                    <NavLink className="nav-link" to="/my-bids">My Bids</NavLink>
                  </li>
                  <li className="nav-item">
                    <NavLink className="nav-link" to="/won-auctions">Won Auctions</NavLink>
                  </li>
                </>
              )}

              {user && (user.role === 'SELLER' || user.role === 'ADMIN') && (
                <>
                  <li className="nav-item">
                    <NavLink className="nav-link" to="/seller/dashboard">Seller Studio</NavLink>
                  </li>
                  <li className="nav-item">
                    <NavLink className="nav-link" to="/seller/create">Create Auction</NavLink>
                  </li>
                </>
              )}

              {user && user.role === 'ADMIN' && (
                <li className="nav-item">
                  <NavLink className="nav-link text-warning fw-semibold" to="/admin/dashboard">
                    Admin Console
                  </NavLink>
                </li>
              )}
            </ul>

            <div className="d-flex align-items-center gap-2">
              {user ? (
                <>
                  <Link to="/notifications" className="btn btn-outline-light btn-sm position-relative">
                    <i className="bi bi-bell"></i>
                    {unreadCount > 0 && (
                      <span className="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger">
                        {unreadCount}
                      </span>
                    )}
                  </Link>
                  <Link to="/profile" className="btn btn-outline-light btn-sm d-flex align-items-center gap-2">
                    <i className="bi bi-person-circle"></i>
                    <span>{user.name}</span>
                    <span className="badge bg-primary">{user.role}</span>
                  </Link>
                  <button type="button" className="btn btn-danger btn-sm" onClick={handleLogout}>
                    Logout
                  </button>
                </>
              ) : (
                <>
                  <Link to="/login" className="btn btn-outline-light btn-sm px-3">Login</Link>
                  <Link to="/register" className="btn btn-primary btn-sm px-3 fw-semibold">Register</Link>
                </>
              )}
            </div>
          </div>
        </div>
      </nav>

      {/* Real-time private STOMP notification toasts */}
      {liveNotifications.length > 0 && (
        <div className="position-fixed bottom-0 end-0 p-3" style={{ zIndex: 1080, maxWidth: 380 }}>
          {liveNotifications.map((n) => (
            <div key={n.id} className="toast show mb-2 border-primary shadow" role="alert">
              <div className="toast-header bg-primary text-white">
                <i className="bi bi-bell-fill me-2"></i>
                <strong className="me-auto">BidLive Alert</strong>
                <button
                  type="button"
                  className="btn-close btn-close-white"
                  onClick={() => dismissToast(n.id)}
                ></button>
              </div>
              <div className="toast-body small">{n.message}</div>
            </div>
          ))}
        </div>
      )}
    </>
  );
}
