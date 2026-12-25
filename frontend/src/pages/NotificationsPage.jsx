import React, { useEffect, useState } from 'react';
import axiosClient from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';

export default function NotificationsPage() {
  const { setUnreadCount } = useAuth();
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    axiosClient.get('/api/notifications')
      .then((res) => {
        const list = res.data || [];
        setNotifications(list);
        setUnreadCount(list.filter((n) => !n.read).length);
      })
      .finally(() => setLoading(false));
  }, [setUnreadCount]);

  async function markRead(id) {
    await axiosClient.patch(`/api/notifications/${id}/read`);
    setNotifications((prev) => {
      const next = prev.map((n) => (n.id === id ? { ...n, read: true } : n));
      setUnreadCount(next.filter((n) => !n.read).length);
      return next;
    });
  }

  if (loading) return <div className="container py-5 text-center"><div className="spinner-border text-primary"></div></div>;

  return (
    <div className="container py-4" style={{ maxWidth: 820 }}>
      <h2 className="fw-bold mb-1">Notifications</h2>
      <p className="text-muted small mb-4">Outbid alerts, auction completions, and payment confirmations.</p>

      <div className="bl-card p-3">
        {notifications.length === 0 ? (
          <div className="text-center py-4 text-muted">No notifications yet.</div>
        ) : (
          <div className="list-group list-group-flush">
            {notifications.map((n) => (
              <div
                key={n.id}
                className={`list-group-item d-flex justify-content-between align-items-center gap-3 ${
                  !n.read ? 'bg-primary bg-opacity-10' : ''
                }`}
              >
                <div>
                  <div className={!n.read ? 'fw-semibold' : ''}>{n.message}</div>
                  <div className="small text-muted">{new Date(n.createdAt).toLocaleString()}</div>
                </div>
                {!n.read && (
                  <button type="button" className="btn btn-outline-primary btn-sm" onClick={() => markRead(n.id)}>
                    Mark Read
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
