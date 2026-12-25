import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axiosClient, { formatCurrency } from '../api/axiosClient';
import AuctionCard from '../components/AuctionCard';

export default function BuyerDashboardPage() {
  const [favorites, setFavorites] = useState([]);
  const [myBids, setMyBids] = useState([]);
  const [wonAuctions, setWonAuctions] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      axiosClient.get('/api/favorites').catch(() => ({ data: [] })),
      axiosClient.get('/api/users/me/bids').catch(() => ({ data: [] })),
      axiosClient.get('/api/users/me/won-auctions').catch(() => ({ data: [] })),
    ])
      .then(([f, b, w]) => {
        setFavorites(f.data || []);
        setMyBids(b.data || []);
        setWonAuctions(w.data || []);
      })
      .finally(() => setLoading(false));
  }, []);

  async function removeFavorite(auctionId) {
    await axiosClient.delete(`/api/favorites/${auctionId}`);
    setFavorites((prev) => prev.filter((a) => a.id !== auctionId));
  }

  if (loading) return <div className="container py-5 text-center"><div className="spinner-border text-primary"></div></div>;

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-2">
        <div>
          <h2 className="fw-bold mb-0">Buyer Dashboard</h2>
          <p className="text-muted small mb-0">Track favorite auctions, active bids, and completed wins.</p>
        </div>
        <Link to="/marketplace" className="btn btn-primary btn-sm">Browse Live Auctions</Link>
      </div>

      <div className="row g-3 mb-4">
        <div className="col-md-4">
          <div className="bl-card p-3">
            <div className="small text-muted">Saved Favorites</div>
            <div className="fs-3 fw-bold num">{favorites.length}</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="bl-card p-3">
            <div className="small text-muted">Total Bids Placed</div>
            <div className="fs-3 fw-bold text-primary num">{myBids.length}</div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="bl-card p-3">
            <div className="small text-muted">Auctions Won</div>
            <div className="fs-3 fw-bold text-success num">{wonAuctions.length}</div>
          </div>
        </div>
      </div>

      <h5 className="fw-bold mb-3">Saved &amp; Tracked Auctions</h5>
      {favorites.length === 0 ? (
        <div className="bl-card p-4 text-muted text-center mb-4">
          No saved favorites yet. Click the heart icon on any auction in the Marketplace to track it.
        </div>
      ) : (
        <div className="row g-4 mb-4">
          {favorites.map((a) => (
            <div className="col-md-6 col-lg-3" key={a.id}>
              <AuctionCard auction={a} isFavorite onToggleFavorite={removeFavorite} />
            </div>
          ))}
        </div>
      )}

      <div className="bl-card p-4">
        <div className="d-flex justify-content-between align-items-center mb-3">
          <h5 className="fw-bold mb-0">Recent Bids</h5>
          <Link to="/my-bids" className="btn btn-outline-primary btn-sm">View All Bids</Link>
        </div>
        {myBids.length === 0 ? (
          <p className="text-muted mb-0">You haven&apos;t placed any bids yet.</p>
        ) : (
          <div className="table-responsive">
            <table className="table table-sm align-middle mb-0">
              <thead>
                <tr>
                  <th>Auction</th>
                  <th>Bid Amount</th>
                  <th>Auction Status</th>
                  <th>Position</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {myBids.slice(0, 6).map((b) => (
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
