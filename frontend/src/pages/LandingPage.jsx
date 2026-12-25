import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import AuctionCard from '../components/AuctionCard';
import { useAuth } from '../context/AuthContext';

export default function LandingPage() {
  const { user } = useAuth();
  const [featured, setFeatured] = useState([]);
  const [live, setLive] = useState([]);
  const [upcoming, setUpcoming] = useState([]);
  const [completed, setCompleted] = useState([]);

  useEffect(() => {
    Promise.all([
      axiosClient.get('/api/auctions?featured=true&size=3').catch(() => ({ data: { content: [] } })),
      axiosClient.get('/api/auctions/live?size=4').catch(() => ({ data: { content: [] } })),
      axiosClient.get('/api/auctions/upcoming?size=4').catch(() => ({ data: { content: [] } })),
      axiosClient.get('/api/auctions/completed?size=4').catch(() => ({ data: { content: [] } })),
    ]).then(([f, l, u, c]) => {
      setFeatured(f.data?.content || []);
      setLive(l.data?.content || []);
      setUpcoming(u.data?.content || []);
      setCompleted(c.data?.content || []);
    });
  }, []);

  return (
    <div>
      <section className="bl-hero py-5">
        <div className="container py-4">
          <div className="row align-items-center g-4">
            <div className="col-lg-7">
              <span className="badge bg-light text-primary mb-3 px-3 py-2 fw-semibold">
                Real-Time WebSocket + STOMP Bidding
              </span>
              <h1 className="display-5 fw-bold mb-3">
                BidLive — Instant, Fair &amp; Verified Online Auctions
              </h1>
              <p className="lead text-light opacity-75 mb-4">
                Compete in real time with atomic concurrency locking, live countdown timers,
                automatic winner determination, and secure Razorpay winner checkout.
              </p>
              <div className="d-flex flex-wrap gap-3">
                <Link to="/marketplace" className="btn btn-light btn-lg fw-semibold text-primary px-4">
                  Explore Marketplace
                </Link>
                {user ? (
                  <Link
                    to={
                      user.role === 'ADMIN'
                        ? '/admin/dashboard'
                        : user.role === 'SELLER'
                          ? '/seller/dashboard'
                          : '/buyer/dashboard'
                    }
                    className="btn btn-outline-light btn-lg px-4"
                  >
                    Open Dashboard
                  </Link>
                ) : (
                  <Link to="/register" className="btn btn-outline-light btn-lg px-4">
                    Create Free Account
                  </Link>
                )}
              </div>
            </div>
            <div className="col-lg-5">
              <div className="bg-dark bg-opacity-50 border border-light border-opacity-25 rounded-4 p-4">
                <h5 className="fw-bold mb-3">Platform Guarantees</h5>
                <ul className="list-unstyled mb-0 d-grid gap-2 small">
                  <li><i className="bi bi-lightning-charge-fill text-warning me-2"></i>Zero-refresh STOMP WebSocket bid updates</li>
                  <li><i className="bi bi-shield-lock-fill text-info me-2"></i>Pessimistic DB locking + idempotency keys</li>
                  <li><i className="bi bi-clock-fill text-success me-2"></i>Authoritative server-side countdown &amp; winner selection</li>
                  <li><i className="bi bi-credit-card-fill text-primary me-2"></i>Verified Razorpay order &amp; webhook settlement</li>
                </ul>
              </div>
            </div>
          </div>
        </div>
      </section>

      <div className="container py-5">
        {featured.length > 0 && (
          <section className="mb-5">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h3 className="fw-bold mb-0">Featured Auctions</h3>
              <Link to="/marketplace" className="btn btn-outline-primary btn-sm">View All</Link>
            </div>
            <div className="row g-4">
              {featured.map((a) => (
                <div className="col-md-4" key={a.id}><AuctionCard auction={a} /></div>
              ))}
            </div>
          </section>
        )}

        <section className="mb-5">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h3 className="fw-bold mb-0">
              <span className="live-pulse me-2"></span>Live Auctions
            </h3>
            <Link to="/marketplace?status=LIVE" className="btn btn-outline-primary btn-sm">All Live</Link>
          </div>
          {live.length === 0 ? (
            <div className="bl-card p-4 text-center text-muted">No auctions are live at this moment.</div>
          ) : (
            <div className="row g-4">
              {live.map((a) => (
                <div className="col-md-6 col-lg-3" key={a.id}><AuctionCard auction={a} /></div>
              ))}
            </div>
          )}
        </section>

        <section className="mb-5">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h3 className="fw-bold mb-0">Upcoming Auctions</h3>
            <Link to="/marketplace?status=UPCOMING" className="btn btn-outline-primary btn-sm">All Upcoming</Link>
          </div>
          {upcoming.length === 0 ? (
            <div className="bl-card p-4 text-center text-muted">No upcoming auctions scheduled yet.</div>
          ) : (
            <div className="row g-4">
              {upcoming.map((a) => (
                <div className="col-md-6 col-lg-3" key={a.id}><AuctionCard auction={a} /></div>
              ))}
            </div>
          )}
        </section>

        <section>
          <div className="d-flex justify-content-between align-items-center mb-3">
            <h3 className="fw-bold mb-0">Recently Completed</h3>
            <Link to="/marketplace?status=COMPLETED" className="btn btn-outline-secondary btn-sm">All Completed</Link>
          </div>
          {completed.length === 0 ? (
            <div className="bl-card p-4 text-center text-muted">No completed auctions yet.</div>
          ) : (
            <div className="row g-4">
              {completed.map((a) => (
                <div className="col-md-6 col-lg-3" key={a.id}><AuctionCard auction={a} /></div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
