import React, { useEffect, useState, useCallback } from 'react';
import { useSearchParams } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import AuctionCard from '../components/AuctionCard';
import { useAuth } from '../context/AuthContext';
import { createStompClient } from '../services/websocket';

const CATEGORIES = ['ALL', 'Electronics', 'Watches', 'Art', 'Vehicles', 'Collectibles', 'Fashion', 'Other'];

export default function MarketplacePage() {
  const { user, token } = useAuth();
  const [searchParams] = useSearchParams();
  const [filters, setFilters] = useState({
    search: '',
    category: 'ALL',
    status: searchParams.get('status') || 'ALL',
    minPrice: '',
    maxPrice: '',
  });
  const [auctions, setAuctions] = useState([]);
  const [favoriteIds, setFavoriteIds] = useState(new Set());
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);

  const loadAuctions = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({ page: String(page), size: '12' });
      if (filters.search.trim()) params.set('search', filters.search.trim());
      if (filters.category !== 'ALL') params.set('category', filters.category);
      if (filters.status !== 'ALL') params.set('status', filters.status);
      if (filters.minPrice) params.set('minPrice', filters.minPrice);
      if (filters.maxPrice) params.set('maxPrice', filters.maxPrice);

      const res = await axiosClient.get(`/api/auctions?${params.toString()}`);
      setAuctions(res.data?.content || []);
      setTotalPages(Math.max(1, res.data?.totalPages || 1));
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    loadAuctions();
  }, [loadAuctions]);

  useEffect(() => {
    if (!user) return;
    axiosClient.get('/api/favorites').then((res) => {
      setFavoriteIds(new Set((res.data || []).map((a) => a.id)));
    }).catch(() => {});
  }, [user]);

  // Live marketplace updates over STOMP /topic/auctions
  useEffect(() => {
    const client = createStompClient({
      token,
      onConnect: (stomp) => {
        stomp.subscribe('/topic/auctions', (msg) => {
          const ev = JSON.parse(msg.body);
          setAuctions((prev) =>
            prev.map((a) =>
              a.id === ev.auctionId
                ? {
                    ...a,
                    status: ev.status,
                    currentHighestBid: ev.currentHighestBid,
                    minimumNextBid: ev.minimumNextBid,
                    highestBidderId: ev.highestBidderId,
                    highestBidderName: ev.highestBidderName,
                    winnerId: ev.winnerId,
                    winnerName: ev.winnerName,
                    bidCount: ev.bidCount,
                  }
                : a
            )
          );
        });
      },
    });
    client.activate();
    return () => client.deactivate();
  }, [token]);

  async function toggleFavorite(auctionId) {
    if (!user) return;
    if (favoriteIds.has(auctionId)) {
      await axiosClient.delete(`/api/favorites/${auctionId}`);
      setFavoriteIds((prev) => {
        const next = new Set(prev);
        next.delete(auctionId);
        return next;
      });
    } else {
      await axiosClient.post(`/api/favorites/${auctionId}`);
      setFavoriteIds((prev) => new Set(prev).add(auctionId));
    }
  }

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
        <div>
          <h2 className="fw-bold mb-0">Auction Marketplace</h2>
          <p className="text-muted small mb-0">Search live, upcoming, and completed auctions with real-time pricing.</p>
        </div>
      </div>

      <div className="bl-card p-3 mb-4">
        <div className="row g-2 align-items-end">
          <div className="col-md-4">
            <label className="form-label small fw-semibold">Search</label>
            <input
              type="text"
              className="form-control"
              placeholder="Search products..."
              value={filters.search}
              onChange={(e) => {
                setPage(0);
                setFilters({ ...filters, search: e.target.value });
              }}
            />
          </div>
          <div className="col-md-2">
            <label className="form-label small fw-semibold">Category</label>
            <select
              className="form-select"
              value={filters.category}
              onChange={(e) => {
                setPage(0);
                setFilters({ ...filters, category: e.target.value });
              }}
            >
              {CATEGORIES.map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>
          </div>
          <div className="col-md-2">
            <label className="form-label small fw-semibold">Status</label>
            <select
              className="form-select"
              value={filters.status}
              onChange={(e) => {
                setPage(0);
                setFilters({ ...filters, status: e.target.value });
              }}
            >
              <option value="ALL">All</option>
              <option value="LIVE">Live</option>
              <option value="UPCOMING">Upcoming</option>
              <option value="COMPLETED">Completed</option>
            </select>
          </div>
          <div className="col-md-2">
            <label className="form-label small fw-semibold">Min Price (₹)</label>
            <input
              type="number"
              className="form-control"
              value={filters.minPrice}
              onChange={(e) => {
                setPage(0);
                setFilters({ ...filters, minPrice: e.target.value });
              }}
            />
          </div>
          <div className="col-md-2">
            <label className="form-label small fw-semibold">Max Price (₹)</label>
            <input
              type="number"
              className="form-control"
              value={filters.maxPrice}
              onChange={(e) => {
                setPage(0);
                setFilters({ ...filters, maxPrice: e.target.value });
              }}
            />
          </div>
        </div>
      </div>

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-primary"></div>
        </div>
      ) : auctions.length === 0 ? (
        <div className="bl-card p-5 text-center text-muted">
          No auctions matched your filters.
        </div>
      ) : (
        <>
          <div className="row g-4">
            {auctions.map((a) => (
              <div className="col-md-6 col-lg-3" key={a.id}>
                <AuctionCard
                  auction={a}
                  isFavorite={favoriteIds.has(a.id)}
                  onToggleFavorite={user ? toggleFavorite : null}
                />
              </div>
            ))}
          </div>

          <div className="d-flex justify-content-center gap-2 mt-4">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              disabled={page === 0}
              onClick={() => setPage((p) => p - 1)}
            >
              Previous
            </button>
            <span className="align-self-center small text-muted">
              Page {page + 1} of {totalPages}
            </span>
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </>
      )}
    </div>
  );
}
