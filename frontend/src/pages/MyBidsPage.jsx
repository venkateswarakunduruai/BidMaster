import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axiosClient, { formatCurrency } from '../api/axiosClient';

export default function MyBidsPage() {
  const [bids, setBids] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    axiosClient.get('/api/users/me/bids')
      .then((res) => setBids(res.data || []))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="container py-5 text-center"><div className="spinner-border text-primary"></div></div>;

  return (
    <div className="container py-4">
      <h2 className="fw-bold mb-1">My Bids</h2>
      <p className="text-muted small mb-4">Complete history of bids placed across all auctions.</p>

      <div className="bl-card p-4">
        {bids.length === 0 ? (
          <div className="text-center py-4 text-muted">
            No bids placed yet. <Link to="/marketplace">Browse Marketplace</Link>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>Auction</th>
                  <th>Bid Amount</th>
                  <th>Auction Status</th>
                  <th>Standing</th>
                  <th>Placed At</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {bids.map((b) => (
                  <tr key={b.id}>
                    <td className="fw-semibold">{b.productName}</td>
                    <td className="fw-bold num">{formatCurrency(b.bidAmount)}</td>
                    <td><span className="badge bg-secondary">{b.auctionStatus}</span></td>
                    <td>
                      {b.leading ? (
                        <span className="badge bg-success">Leading</span>
                      ) : (
                        <span className="badge bg-warning text-dark">Outbid</span>
                      )}
                    </td>
                    <td className="small text-muted">{new Date(b.bidTime).toLocaleString()}</td>
                    <td>
                      <Link to={`/auctions/${b.auctionId}/live`} className="btn btn-outline-primary btn-sm">
                        Open Room
                      </Link>
                    </td>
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
