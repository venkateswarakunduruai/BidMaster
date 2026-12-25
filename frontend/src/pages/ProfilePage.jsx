import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProfilePage() {
  const { user } = useAuth();
  if (!user) return null;

  return (
    <div className="container py-4" style={{ maxWidth: 680 }}>
      <div className="bl-card p-4 p-md-5">
        <div className="d-flex align-items-center gap-3 mb-4">
          <div className="rounded-circle bg-primary text-white d-flex align-items-center justify-content-center" style={{ width: 56, height: 56 }}>
            <i className="bi bi-person-fill fs-3"></i>
          </div>
          <div>
            <h3 className="fw-bold mb-0">{user.name}</h3>
            <span className="text-muted small">{user.email}</span>
          </div>
        </div>

        <dl className="row mb-4">
          <dt className="col-sm-4 text-muted">Role</dt>
          <dd className="col-sm-8"><span className="badge bg-primary">{user.role}</span></dd>
          <dt className="col-sm-4 text-muted">Account Status</dt>
          <dd className="col-sm-8"><span className="badge bg-success">{user.accountStatus}</span></dd>
          <dt className="col-sm-4 text-muted">Member Since</dt>
          <dd className="col-sm-8">{new Date(user.createdAt).toLocaleDateString()}</dd>
        </dl>

        <div className="d-flex gap-2 flex-wrap">
          <Link to="/my-bids" className="btn btn-outline-primary btn-sm">My Bids</Link>
          <Link to="/won-auctions" className="btn btn-outline-success btn-sm">Won Auctions</Link>
          <Link to="/notifications" className="btn btn-outline-secondary btn-sm">Notifications</Link>
        </div>
      </div>
    </div>
  );
}
