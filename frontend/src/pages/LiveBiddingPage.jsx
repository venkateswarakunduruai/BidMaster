import React, { useEffect, useState, useRef } from 'react';
import { Link, useParams } from 'react-router-dom';
import axiosClient, { formatCurrency, formatCountdown, resolveImageUrl } from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';
import { createStompClient } from '../services/websocket';

export default function LiveBiddingPage() {
  const { id } = useParams();
  const { user, token } = useAuth();
  const [auction, setAuction] = useState(null);
  const [bids, setBids] = useState([]);
  const [bidAmount, setBidAmount] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [wsConnected, setWsConnected] = useState(false);
  const [feedback, setFeedback] = useState({ type: '', text: '' });
  const [countdown, setCountdown] = useState('');
  const serverOffsetRef = useRef(0);

  useEffect(() => {
    Promise.all([
      axiosClient.get(`/api/auctions/${id}`),
      axiosClient.get(`/api/auctions/${id}/bids`),
    ])
      .then(([aucRes, bidsRes]) => {
        const auc = aucRes.data;
        if (auc.serverTime) {
          serverOffsetRef.current = new Date(auc.serverTime).getTime() - Date.now();
        }
        setAuction(auc);
        setBids(bidsRes.data || []);
        setBidAmount(String(auc.minimumNextBid || auc.startingPrice));
      })
      .catch((err) => setFeedback({ type: 'danger', text: err.message }));
  }, [id]);

  // Live countdown synchronized to server time
  useEffect(() => {
    if (!auction) return undefined;
    const tick = () => {
      if (auction.status === 'LIVE') {
        setCountdown(formatCountdown(auction.endTime, serverOffsetRef.current));
      } else if (auction.status === 'UPCOMING') {
        setCountdown('Starts in ' + formatCountdown(auction.startTime, serverOffsetRef.current));
      } else {
        setCountdown(auction.status);
      }
    };
    tick();
    const timer = setInterval(tick, 1000);
    return () => clearInterval(timer);
  }, [auction]);

  // STOMP WebSocket subscription with auto-reconnect
  useEffect(() => {
    const client = createStompClient({
      token,
      onConnect: (stomp) => {
        setWsConnected(true);
        stomp.subscribe(`/topic/auctions/${id}`, (msg) => {
          const ev = JSON.parse(msg.body);
          if (ev.serverTime) {
            serverOffsetRef.current = new Date(ev.serverTime).getTime() - Date.now();
          }
          setAuction((prev) =>
            prev
              ? {
                  ...prev,
                  status: ev.status,
                  currentHighestBid: ev.currentHighestBid,
                  minimumNextBid: ev.minimumNextBid,
                  highestBidderId: ev.highestBidderId,
                  highestBidderName: ev.highestBidderName,
                  winnerId: ev.winnerId,
                  winnerName: ev.winnerName,
                  bidCount: ev.bidCount,
                }
              : prev
          );
          if (ev.latestBid) {
            setBids((prev) => {
              const filtered = prev.filter((b) => b.id !== ev.latestBid.id).map((b) => ({ ...b, leading: false }));
              return [{ ...ev.latestBid, leading: true }, ...filtered];
            });
            setBidAmount(String(ev.minimumNextBid));
          }
          if (ev.eventType === 'AUCTION_COMPLETED') {
            setFeedback({
              type: 'info',
              text: ev.winnerName
                ? `Auction completed! Winner: ${ev.winnerName} at ${formatCurrency(ev.currentHighestBid)}.`
                : 'Auction ended with no bids placed.',
            });
          }
        });
      },
      onDisconnect: () => setWsConnected(false),
    });

    client.activate();
    return () => client.deactivate();
  }, [id, token]);

  async function handlePlaceBid(e) {
    e.preventDefault();
    if (!auction) return;
    setFeedback({ type: '', text: '' });
    setSubmitting(true);

    const idempotencyKey = crypto.randomUUID
      ? crypto.randomUUID()
      : `${user.id}-${auction.id}-${Date.now()}-${Math.random().toString(36).slice(2)}`;

    try {
      const res = await axiosClient.post(
        `/api/auctions/${auction.id}/bids`,
        { bidAmount: Number(bidAmount), idempotencyKey },
        { headers: { 'Idempotency-Key': idempotencyKey } }
      );
      setFeedback({
        type: 'success',
        text: `Bid of ${formatCurrency(res.data.bidAmount)} placed successfully!`,
      });
    } catch (err) {
      setFeedback({ type: 'danger', text: err.message });
    } finally {
      setSubmitting(false);
    }
  }

  if (!auction) {
    return (
      <div className="container py-5 text-center">
        {feedback.text ? <div className="alert alert-danger">{feedback.text}</div> : <div className="spinner-border text-primary"></div>}
      </div>
    );
  }

  const isEnded = auction.status === 'COMPLETED' || auction.status === 'CANCELLED' || countdown === 'Ended';
  const isSeller = user && Number(user.id) === Number(auction.sellerId);
  const bidDisabled = !user || isSeller || isEnded || auction.status !== 'LIVE' || submitting;

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
        <Link to={`/auctions/${auction.id}`} className="btn btn-outline-secondary btn-sm">
          <i className="bi bi-arrow-left me-1"></i>Back to Details
        </Link>
        <span className={`badge ${wsConnected ? 'bg-success' : 'bg-warning text-dark'}`}>
          {wsConnected ? 'WebSocket Connected (Live)' : 'Reconnecting Live Feed...'}
        </span>
      </div>

      <div className="row g-4">
        <div className="col-lg-5">
          <div className="bl-card overflow-hidden">
            <img
              src={resolveImageUrl(auction.imageUrl)}
              alt={auction.productName}
              className="w-100"
              style={{ maxHeight: 340, objectFit: 'cover' }}
            />
            <div className="p-4">
              <div className="d-flex justify-content-between align-items-center mb-2">
                <span className="badge bg-primary">{auction.category}</span>
                <span className={`badge ${auction.status === 'LIVE' ? 'bg-success' : 'bg-secondary'}`}>
                  {auction.status}
                </span>
              </div>
              <h3 className="fw-bold">{auction.productName}</h3>
              <p className="text-muted small mb-0">{auction.description}</p>
            </div>
          </div>
        </div>

        <div className="col-lg-7">
          <div className="bl-card p-4 mb-4">
            <div className="row g-3 text-center mb-4">
              <div className="col-6 col-md-3">
                <div className="p-2 bg-light rounded-3">
                  <div className="small text-muted">Starting Price</div>
                  <div className="fw-bold num">{formatCurrency(auction.startingPrice)}</div>
                </div>
              </div>
              <div className="col-6 col-md-3">
                <div className="p-2 bg-light rounded-3">
                  <div className="small text-muted">Highest Bid</div>
                  <div className="fw-bold text-success fs-5 num">
                    {Number(auction.currentHighestBid) > 0 ? formatCurrency(auction.currentHighestBid) : '—'}
                  </div>
                </div>
              </div>
              <div className="col-6 col-md-3">
                <div className="p-2 bg-light rounded-3">
                  <div className="small text-muted">Min Next Bid</div>
                  <div className="fw-bold text-primary num">{formatCurrency(auction.minimumNextBid)}</div>
                </div>
              </div>
              <div className="col-6 col-md-3">
                <div className="p-2 bg-light rounded-3">
                  <div className="small text-muted">Remaining Time</div>
                  <div className="fw-bold num">{countdown}</div>
                </div>
              </div>
            </div>

            <div className="d-flex justify-content-between align-items-center p-3 bg-light rounded-3 mb-3">
              <div>
                <span className="small text-muted d-block">
                  {auction.status === 'COMPLETED' ? 'Auction Winner' : 'Current Highest Bidder'}
                </span>
                <strong className="fs-6">
                  {auction.status === 'COMPLETED'
                    ? auction.winnerName || 'No winner (no bids)'
                    : auction.highestBidderName || 'No bids placed yet'}
                </strong>
              </div>
              <span className="badge bg-dark">{auction.bidCount} total bid(s)</span>
            </div>

            {feedback.text && (
              <div className={`alert alert-${feedback.type} py-2 small`}>{feedback.text}</div>
            )}

            {!user && (
              <div className="alert alert-warning py-2 small">
                Please <Link to="/login" className="fw-bold">log in</Link> as a Buyer to place live bids.
              </div>
            )}
            {isSeller && (
              <div className="alert alert-info py-2 small">
                You are the seller of this item. Sellers cannot bid on their own auction.
              </div>
            )}

            <form onSubmit={handlePlaceBid} className="row g-2 align-items-center">
              <div className="col-sm-7">
                <div className="input-group">
                  <span className="input-group-text">₹</span>
                  <input
                    type="number"
                    step="1"
                    min={auction.minimumNextBid}
                    className="form-control form-control-lg num"
                    value={bidAmount}
                    onChange={(e) => setBidAmount(e.target.value)}
                    disabled={bidDisabled}
                    required
                  />
                </div>
              </div>
              <div className="col-sm-5">
                <button
                  type="submit"
                  className="btn btn-primary btn-lg w-100 fw-semibold"
                  disabled={bidDisabled}
                >
                  {submitting ? 'Placing Bid...' : 'Place Bid'}
                </button>
              </div>
            </form>
          </div>

          <div className="bl-card p-4">
            <h5 className="fw-bold mb-3">Live Bid History</h5>
            {bids.length === 0 ? (
              <p className="text-muted mb-0">Waiting for the opening bid...</p>
            ) : (
              <div className="table-responsive" style={{ maxHeight: 300 }}>
                <table className="table table-sm align-middle mb-0">
                  <thead>
                    <tr>
                      <th>Bidder</th>
                      <th>Bid Amount</th>
                      <th>Time</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {bids.map((b) => (
                      <tr key={b.id}>
                        <td className="fw-semibold">{b.bidderName}</td>
                        <td className="fw-bold text-success num">{formatCurrency(b.bidAmount)}</td>
                        <td className="small text-muted">{new Date(b.bidTime).toLocaleTimeString()}</td>
                        <td>
                          {b.leading ? (
                            <span className="badge bg-success">Leading</span>
                          ) : (
                            <span className="badge bg-secondary">Outbid</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
