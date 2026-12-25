import React, { useEffect, useState, useCallback } from 'react';
import axiosClient, { formatCurrency } from '../api/axiosClient';

export default function AdminDashboardPage() {
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState([]);
  const [auctions, setAuctions] = useState([]);
  const [bids, setBids] = useState([]);
  const [tab, setTab] = useState('AUCTIONS');
  const [error, setError] = useState('');

  const loadAll = useCallback(async () => {
    try {
      const [sRes, uRes, aRes, bRes] = await Promise.all([
        axiosClient.get('/api/admin/statistics'),
        axiosClient.get('/api/admin/users'),
        axiosClient.get('/api/admin/auctions?size=50'),
        axiosClient.get('/api/admin/bids?size=50'),
      ]);
      setStats(sRes.data);
      setUsers(uRes.data || []);
      setAuctions(aRes.data?.content || []);
      setBids(bRes.data?.content || []);
    } catch (err) {
      setError(err.message);
    }
  }, []);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  async function toggleSuspend(u) {
    const next = u.accountStatus === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    try {
      await axiosClient.patch(`/api/admin/users/${u.id}/status`, { accountStatus: next });
      loadAll();
    } catch (err) {
      setError(err.message);
    }
  }

  async function removeListing(id) {
    if (!window.confirm('Remove/cancel this auction listing?')) return;
    try {
      await axiosClient.delete(`/api/auctions/${id}`);
      loadAll();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <div>
          <h2 className="fw-bold mb-0">Admin Console</h2>
          <p className="text-muted small mb-0">Platform telemetry, user moderation, and live auction oversight.</p>
        </div>
        <button type="button" className="btn btn-outline-primary btn-sm" onClick={loadAll}>
          Refresh Data
        </button>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      {stats && (
        <div className="row g-3 mb-4">
          <div className="col-6 col-md-3">
            <div className="bl-card p-3">
              <div className="small text-muted">Total Users</div>
              <div className="fs-4 fw-bold num">{stats.totalUsers}</div>
              <div className="small text-muted">{stats.totalSellers} sellers / {stats.totalBuyers} buyers</div>
            </div>
          </div>
          <div className="col-6 col-md-3">
            <div className="bl-card p-3">
              <div className="small text-muted">Active Auctions</div>
              <div className="fs-4 fw-bold text-success num">{stats.activeAuctions}</div>
              <div className="small text-muted">{stats.completedAuctions} completed</div>
            </div>
          </div>
          <div className="col-6 col-md-3">
            <div className="bl-card p-3">
              <div className="small text-muted">Total Bids</div>
              <div className="fs-4 fw-bold text-primary num">{stats.totalBids}</div>
            </div>
          </div>
          <div className="col-6 col-md-3">
            <div className="bl-card p-3">
              <div className="small text-muted">Winning Bid Value</div>
              <div className="fs-4 fw-bold text-success num">{formatCurrency(stats.totalWinningBidValue)}</div>
            </div>
          </div>
        </div>
      )}

      <ul className="nav nav-tabs mb-3">
        <li className="nav-item">
          <button type="button" className={`nav-link ${tab === 'AUCTIONS' ? 'active' : ''}`} onClick={() => setTab('AUCTIONS')}>
            Auctions ({auctions.length})
          </button>
        </li>
        <li className="nav-item">
          <button type="button" className={`nav-link ${tab === 'USERS' ? 'active' : ''}`} onClick={() => setTab('USERS')}>
            Users ({users.length})
          </button>
        </li>
        <li className="nav-item">
          <button type="button" className={`nav-link ${tab === 'BIDS' ? 'active' : ''}`} onClick={() => setTab('BIDS')}>
            All Bids ({bids.length})
          </button>
        </li>
      </ul>

      <div className="bl-card p-4">
        {tab === 'AUCTIONS' && (
          <div className="table-responsive">
            <table className="table table-sm align-middle mb-0">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Product</th>
                  <th>Seller</th>
                  <th>Highest Bid</th>
                  <th>Winner</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {auctions.map((a) => (
                  <tr key={a.id}>
                    <td>#{a.id}</td>
                    <td className="fw-semibold">{a.productName}</td>
                    <td>{a.sellerName}</td>
                    <td className="fw-bold num">{formatCurrency(a.currentHighestBid || a.startingPrice)}</td>
                    <td>{a.winnerName || '—'}</td>
                    <td><span className={`badge ${a.status === 'LIVE' ? 'bg-success' : 'bg-secondary'}`}>{a.status}</span></td>
                    <td>
                      <button type="button" className="btn btn-outline-danger btn-sm" onClick={() => removeListing(a.id)}>
                        Remove
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {tab === 'USERS' && (
          <div className="table-responsive">
            <table className="table table-sm align-middle mb-0">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => (
                  <tr key={u.id}>
                    <td>#{u.id}</td>
                    <td className="fw-semibold">{u.name}</td>
                    <td>{u.email}</td>
                    <td><span className="badge bg-primary">{u.role}</span></td>
                    <td>
                      <span className={`badge ${u.accountStatus === 'ACTIVE' ? 'bg-success' : 'bg-danger'}`}>
                        {u.accountStatus}
                      </span>
                    </td>
                    <td>
                      {u.role !== 'ADMIN' && (
                        <button
                          type="button"
                          className={`btn btn-sm ${u.accountStatus === 'ACTIVE' ? 'btn-outline-danger' : 'btn-outline-success'}`}
                          onClick={() => toggleSuspend(u)}
                        >
                          {u.accountStatus === 'ACTIVE' ? 'Suspend' : 'Activate'}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {tab === 'BIDS' && (
          <div className="table-responsive">
            <table className="table table-sm align-middle mb-0">
              <thead>
                <tr>
                  <th>Bid ID</th>
                  <th>Auction</th>
                  <th>Bidder</th>
                  <th>Amount</th>
                  <th>Time</th>
                </tr>
              </thead>
              <tbody>
                {bids.map((b) => (
                  <tr key={b.id}>
                    <td>#{b.id}</td>
                    <td>{b.productName}</td>
                    <td>{b.bidderName}</td>
                    <td className="fw-bold num">{formatCurrency(b.bidAmount)}</td>
                    <td className="small text-muted">{new Date(b.bidTime).toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
