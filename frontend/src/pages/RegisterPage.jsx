import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';

export default function RegisterPage() {
  const { loginWithAuthResponse } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: '', email: '', password: '', role: 'BUYER' });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    if (form.password.length < 6) {
      setError('Password must be at least 6 characters long.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await axiosClient.post('/api/auth/register', form);
      loginWithAuthResponse(res.data);
      navigate(res.data.user.role === 'SELLER' ? '/seller/dashboard' : '/buyer/dashboard');
    } catch (err) {
      setError(err.message || 'Registration failed.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="container py-5">
      <div className="row justify-content-center">
        <div className="col-md-6 col-lg-5">
          <div className="bl-card p-4 p-md-5">
            <h2 className="fw-bold mb-1">Create BidLive Account</h2>
            <p className="text-muted small mb-4">Join as a Buyer to bid live or a Seller to host auctions.</p>

            {error && <div className="alert alert-danger py-2 small">{error}</div>}

            <form onSubmit={handleSubmit}>
              <div className="mb-3">
                <label className="form-label fw-semibold small">Full Name</label>
                <input
                  type="text"
                  className="form-control"
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  required
                />
              </div>
              <div className="mb-3">
                <label className="form-label fw-semibold small">Email Address</label>
                <input
                  type="email"
                  className="form-control"
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                  required
                />
              </div>
              <div className="mb-3">
                <label className="form-label fw-semibold small">Account Type</label>
                <select
                  className="form-select"
                  value={form.role}
                  onChange={(e) => setForm({ ...form, role: e.target.value })}
                >
                  <option value="BUYER">Buyer (Participate &amp; Bid in Auctions)</option>
                  <option value="SELLER">Seller (Create &amp; Manage Auctions)</option>
                </select>
              </div>
              <div className="mb-4">
                <label className="form-label fw-semibold small">Password</label>
                <input
                  type="password"
                  className="form-control"
                  minLength={6}
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  required
                />
              </div>
              <button type="submit" className="btn btn-primary w-100 fw-semibold py-2" disabled={submitting}>
                {submitting ? 'Creating account...' : 'Register'}
              </button>
            </form>

            <div className="text-center mt-4 small text-muted">
              Already registered? <Link to="/login" className="fw-semibold">Sign in</Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
