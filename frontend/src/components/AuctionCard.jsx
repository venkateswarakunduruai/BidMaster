import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { formatCurrency, formatCountdown, resolveImageUrl } from '../api/axiosClient';

export default function AuctionCard({ auction, isFavorite, onToggleFavorite }) {
  const [countdown, setCountdown] = useState(() => formatCountdown(auction.endTime));

  useEffect(() => {
    const update = () => {
      if (auction.status === 'UPCOMING') {
        setCountdown('Starts ' + formatCountdown(auction.startTime));
      } else if (auction.status === 'LIVE') {
        setCountdown(formatCountdown(auction.endTime));
      } else {
        setCountdown(auction.status);
      }
    };
    update();
    const timer = setInterval(update, 1000);
    return () => clearInterval(timer);
  }, [auction.endTime, auction.startTime, auction.status]);

  const displayBid = Number(auction.currentHighestBid) > 0
    ? auction.currentHighestBid
    : auction.startingPrice;

  return (
    <div className="bl-card h-100 d-flex flex-column overflow-hidden">
      <div className="position-relative">
        <img
          src={resolveImageUrl(auction.imageUrl)}
          alt={auction.productName}
          className="auction-card-img"
        />
        <span
          className={`badge position-absolute top-0 start-0 m-2 ${
            auction.status === 'LIVE'
              ? 'bg-success'
              : auction.status === 'UPCOMING'
                ? 'bg-primary'
                : auction.status === 'COMPLETED'
                  ? 'bg-secondary'
                  : 'bg-danger'
          }`}
        >
          {auction.status === 'LIVE' && <span className="live-pulse me-1"></span>}
          {auction.status}
        </span>
        {auction.featured && (
          <span className="badge bg-warning text-dark position-absolute top-0 end-0 m-2">
            Featured
          </span>
        )}
      </div>

      <div className="p-3 d-flex flex-column flex-grow-1">
        <div className="d-flex justify-content-between align-items-start gap-2 mb-1">
          <span className="text-uppercase text-muted fw-semibold" style={{ fontSize: '0.72rem' }}>
            {auction.category}
          </span>
          {onToggleFavorite && (
            <button
              type="button"
              className="btn btn-sm p-0 border-0 text-danger"
              onClick={() => onToggleFavorite(auction.id)}
              title={isFavorite ? 'Remove favorite' : 'Save favorite'}
            >
              <i className={`bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'}`}></i>
            </button>
          )}
        </div>

        <h6 className="fw-bold mb-1">{auction.productName}</h6>
        <p className="text-muted small mb-3 text-truncate">{auction.description}</p>

        <div className="bg-light rounded-3 p-2 mb-3">
          <div className="row g-2">
            <div className="col-6">
              <div className="text-muted" style={{ fontSize: '0.72rem' }}>
                {Number(auction.currentHighestBid) > 0 ? 'Current Highest Bid' : 'Starting Price'}
              </div>
              <div className="fw-bold text-success num">{formatCurrency(displayBid)}</div>
            </div>
            <div className="col-6 text-end">
              <div className="text-muted" style={{ fontSize: '0.72rem' }}>Remaining</div>
              <div className="fw-semibold small num">{countdown}</div>
            </div>
          </div>
        </div>

        <div className="d-flex justify-content-between align-items-center small text-muted mb-3 mt-auto">
          <span><i className="bi bi-people me-1"></i>{auction.bidCount} bid{auction.bidCount === 1 ? '' : 's'}</span>
          <span>Min +{formatCurrency(auction.minimumIncrement)}</span>
        </div>

        <div className="d-flex gap-2">
          <Link to={`/auctions/${auction.id}`} className="btn btn-outline-secondary btn-sm flex-grow-1">
            Details
          </Link>
          <Link
            to={`/auctions/${auction.id}/live`}
            className={`btn btn-sm flex-grow-1 fw-semibold ${
              auction.status === 'LIVE' ? 'btn-primary' : 'btn-outline-primary'
            }`}
          >
            {auction.status === 'LIVE' ? 'Bid Live' : 'Open Room'}
          </Link>
        </div>
      </div>
    </div>
  );
}
