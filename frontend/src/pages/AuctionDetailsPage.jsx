import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import axiosClient, { formatCurrency, formatCountdown, resolveImageUrl } from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';

export default function AuctionDetailsPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const [auction, setAuction] = useState(null);
  const [bids, setBids] = useState([]);
  const [isFavorite, setIsFavorite] = useState(false);
  const [countdown, setCountdown] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([
      axiosClient.get(`/api/auctions/${id}`),
      axiosClient.get(`/api/auctions/${id}/bids`),
    ])
      .then(([aucRes, bidsRes]) => {
        setAuction(aucRes.data);
        setBids(bidsRes.data || []);
      })
      .catch((err) => setError(err.message));

    if (user) {
      axiosClient.get('/api/favorites').then((res) => {
        setIsFavorite((res.data || []).some((a) => String(a.id) === String(id)));
      }).catch(() => {});
    }
  }, [id, user]);

  useEffect(() => {
    if (!auction) return undefined;
    const t = setInterval(() => {
      setCountdown(formatCountdown(auction.status === 'UPCOMING' ? auction.startTime : auction.endTime));
    }, 1000);
    return () => clearInterval(t);
  }, [auction]);

  async function toggleFavorite() {
    if (!user || !auction) return;
    if (isFavorite) {
      await axiosClient.delete(`/api/favorites/${auction.id}`);
      setIsFavorite(false);
    } else {
      await axiosClient.post(`/api/favorites/${auction.id}`);
      setIsFavorite(true);
    }
  }

  if (error) return <div className="container py-5"><div className="alert alert-danger">{error}</div></div>;
  if (!auction) return <div className="container py-5 text-center"><div className="spinner-border text-primary"></div></div>;

  return (
    <div className="container py-4">
      <div className="row g-4">
        <div className="col-lg-6">
          <div className="bl-card overflow-hidden">
            <img
              src={resolveImageUrl(auction.imageUrl)}
              alt={auction.productName}
              className="w-100"
              style={{ maxHeight: 420, objectFit: 'cover' }}
            />
          </div>
        </div>

        <div className="col-lg-6">
          <div className="bl-card p-4 h-100 d-flex flex-column">
            <div className="d-flex justify-content-between align-items-center mb-2">
              <span className="badge bg-primary">{auction.category}</span>
              <span className={`badge ${auction.status === 'LIVE' ? 'bg-success' : 'bg-secondary'}`}>
                {auction.status}
              </span>
            </div>

            <h2 className="fw-bold">{auction.productName}</h2>
            <p className="text-muted small mb-3">Listed by <strong>{auction.sellerName}</strong></p>
            <p className="mb-4">{auction.description}</p>

            <div className="row g-3 bg-light rounded-3 p-3 mb-4">
              <div className="col-6">
                <div className="small text-muted">Starting Price</div>
                <div className="fw-bold num">{formatCurrency(auction.startingPrice)}</div>
              </div>
              <div className="col-6">
                <div className="small text-muted">Current Highest Bid</div>
                <div className="fw-bold text-success fs-5 num">
                  {Number(auction.currentHighestBid) > 0 ? formatCurrency(auction.currentHighestBid) : 'No bids yet'}
                </div>
              </div>
              <div className="col-6">
                <div className="small text-muted">Minimum Next Bid</div>
                <div className="fw-semibold num">{formatCurrency(auction.minimumNextBid)}</div>
              </div>
              <div className="col-6">
                <div className="small text-muted">{auction.status === 'UPCOMING' ? 'Starts In' : 'Time Remaining'}</div>
                <div className="fw-semibold num">{countdown || auction.status}</div>
              </div>
            </div>

            <div className="mt-auto d-flex gap-2">
              <Link to={`/auctions/${auction.id}/live`} className="btn btn-primary flex-grow-1 fw-semibold">
                <i className="bi bi-broadcast me-2"></i>Open Live Bidding Room
              </Link>
              {user && (
                <button type="button" className="btn btn-outline-danger" onClick={toggleFavorite}>
                  <i className={`bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'}`}></i>
                </button>
              )}
            </div>
          </div>
        </div>
      </div>

      <div className="bl-card p-4 mt-4">
        <h5 className="fw-bold mb-3">Bid History ({bids.length})</h5>
        {bids.length === 0 ? (
          <p className="text-muted mb-0">No bids placed yet.</p>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>Bidder</th>
                  <th>Amount</th>
                  <th>Time</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {bids.map((b) => (
                  <tr key={b.id}>
                    <td>{b.bidderName}</td>
                    <td className="fw-bold num">{formatCurrency(b.bidAmount)}</td>
                    <td className="small text-muted">{new Date(b.bidTime).toLocaleString()}</td>
                    <td>{b.leading ? <span className="badge bg-success">Leading</span> : <span className="badge bg-light text-dark">Outbid</span>}</td>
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
