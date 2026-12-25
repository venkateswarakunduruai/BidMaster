import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axiosClient, { formatCurrency } from '../api/axiosClient';

export default function SellerDashboardPage() {
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  async function loadDashboard() {
    setLoading(true);
    try {
      const res = await axiosClient.get('/api/seller/dashboard');
      setDashboard(res.data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadDashboard();
  }, []);

  async function handleDelete(id) {
    if (!window.confirm('Remove or cancel this auction?')) return;
    try {
      await axiosClient.delete(`/api/auctions/${id}`);
      loadDashboard();
    } catch (err) {
      setError(err.message);
    }
  }

  if (loading) return <div className="container py-5 text-center"><div className="spinner-border text-primary"></div></div>;

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-2">
        <div>
          <h2 className="fw-bold mb-0">Seller Studio</h2>
          <p className="text-muted small mb-0">Create products, monitor incoming bids, and track winners.</p>
        </div>
        <Link to="/seller/create" className="btn btn-primary fw-semibold">
          <i className="bi bi-plus-lg me-1"></i>Create Auction
        </Link>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      {dashboard && (
        <>
          <div className="row g-3 mb-4">
            <div className="col-6 col-md-3">
              <div className="bl-card p-3">
                <div className="small text-muted">Total Auctions</div>
                <div className="fs-3 fw-bold num">{dashboard.totalAuctions}</div>
              </div>
            </div>
            <div className="col-6 col-md-3">
              <div className="bl-card p-3">
                <div className="small text-muted">Live Now</div>
                <div className="fs-3 fw-bold text-success num">{dashboard.liveAuctions}</div>
              </div>
            </div>
            <div className="col-6 col-md-3">
              <div className="bl-card p-3">
                <div className="small text-muted">Incoming Bids</div>
                <div className="fs-3 fw-bold text-primary num">{dashboard.totalBidsReceived}</div>
              </div>
            </div>
            <div className="col-6 col-md-3">
              <div className="bl-card p-3">
                <div className="small text-muted">Total Winning Value</div>
                <div className="fs-3 fw-bold text-success num">{formatCurrency(dashboard.totalWinningValue)}</div>
              </div>
            </div>
          </div>

          <div className="bl-card p-4">
            <h5 className="fw-bold mb-3">My Auctions</h5>
            {dashboard.auctions.length === 0 ? (
              <p className="text-muted mb-0">You haven&apos;t created any auctions yet.</p>
            ) : (
              <div className="table-responsive">
                <table className="table table-hover align-middle mb-0">
                  <thead>
                    <tr>
                      <th>Product</th>
                      <th>Starting</th>
                      <th>Highest Bid</th>
                      <th>Highest / Winning Bidder</th>
                      <th>Bids</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dashboard.auctions.map((a) => (
                      <tr key={a.id}>
                        <td>
                          <strong>{a.productName}</strong>
                          <div className="small text-muted">{a.category}</div>
                        </td>
                        <td className="num">{formatCurrency(a.startingPrice)}</td>
                        <td className="fw-bold text-success num">
                          {Number(a.currentHighestBid) > 0 ? formatCurrency(a.currentHighestBid) : '—'}
                        </td>
                        <td>{a.winnerName || a.highestBidderName || '—'}</td>
                        <td className="num">{a.bidCount}</td>
                        <td>
                          <span className={`badge ${a.status === 'LIVE' ? 'bg-success' : 'bg-secondary'}`}>
                            {a.status}
                          </span>
                        </td>
                        <td>
                          <div className="d-flex gap-1">
                            <Link to={`/auctions/${a.id}/live`} className="btn btn-outline-primary btn-sm">
                              Room
                            </Link>
                            {(a.status === 'UPCOMING' || a.status === 'LIVE') && (
                              <Link to={`/seller/edit/${a.id}`} className="btn btn-outline-secondary btn-sm">
                                Edit
                              </Link>
                            )}
                            <button
                              type="button"
                              className="btn btn-outline-danger btn-sm"
                              onClick={() => handleDelete(a.id)}
                            >
                              Delete
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}
