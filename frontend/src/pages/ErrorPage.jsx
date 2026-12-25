import React from 'react';
import { Link, useLocation } from 'react-router-dom';

export default function ErrorPage() {
  const location = useLocation();
  const code = location.state?.code || 404;
  const message = location.state?.message || 'The page you are looking for could not be found.';

  return (
    <div className="container py-5 text-center" style={{ maxWidth: 560 }}>
      <div className="bl-card p-5">
        <span className="badge bg-danger px-3 py-2 mb-3">Error {code}</span>
        <h2 className="fw-bold mb-2">Oops! Something went wrong</h2>
        <p className="text-muted mb-4">{message}</p>
        <div className="d-flex justify-content-center gap-2">
          <Link to="/" className="btn btn-primary px-4">Go Home</Link>
          <Link to="/marketplace" className="btn btn-outline-secondary px-4">Browse Marketplace</Link>
        </div>
      </div>
    </div>
  );
}
