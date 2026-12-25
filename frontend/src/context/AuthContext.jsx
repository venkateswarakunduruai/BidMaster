import React, { createContext, useContext, useEffect, useState, useCallback } from 'react';
import axiosClient from '../api/axiosClient';
import { createStompClient } from '../services/websocket';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(() => localStorage.getItem('bidlive_token'));
  const [loading, setLoading] = useState(true);
  const [unreadCount, setUnreadCount] = useState(0);
  const [liveNotifications, setLiveNotifications] = useState([]);

  const loadUnreadCount = useCallback(async () => {
    try {
      const res = await axiosClient.get('/api/notifications');
      const list = Array.isArray(res.data) ? res.data : [];
      setUnreadCount(list.filter((n) => !n.read).length);
    } catch {
      // ignore
    }
  }, []);

  const restoreSession = useCallback(async () => {
    const savedToken = localStorage.getItem('bidlive_token');
    if (!savedToken) {
      setUser(null);
      setLoading(false);
      return;
    }
    try {
      const res = await axiosClient.get('/api/auth/me');
      setUser(res.data);
      setToken(savedToken);
      loadUnreadCount();
    } catch {
      localStorage.removeItem('bidlive_token');
      setUser(null);
      setToken(null);
    } finally {
      setLoading(false);
    }
  }, [loadUnreadCount]);

  useEffect(() => {
    restoreSession();
  }, [restoreSession]);

  // Global STOMP private notifications subscription for logged-in users
  useEffect(() => {
    if (!token || !user) return undefined;

    const client = createStompClient({
      token,
      onConnect: (stomp) => {
        stomp.subscribe('/user/queue/notifications', (msg) => {
          try {
            const payload = JSON.parse(msg.body);
            setUnreadCount((c) => c + 1);
            setLiveNotifications((prev) => [payload, ...prev].slice(0, 5));
          } catch {
            // ignore
          }
        });
      },
    });
    client.activate();

    return () => {
      client.deactivate();
    };
  }, [token, user]);

  function loginWithAuthResponse(authData) {
    localStorage.setItem('bidlive_token', authData.token);
    setToken(authData.token);
    setUser(authData.user);
    loadUnreadCount();
  }

  async function logout() {
    try {
      await axiosClient.post('/api/auth/logout');
    } catch {
      // stateless logout
    }
    localStorage.removeItem('bidlive_token');
    setToken(null);
    setUser(null);
    setUnreadCount(0);
    setLiveNotifications([]);
  }

  function dismissToast(id) {
    setLiveNotifications((prev) => prev.filter((n) => n.id !== id));
  }

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        loading,
        unreadCount,
        setUnreadCount,
        liveNotifications,
        dismissToast,
        loginWithAuthResponse,
        logout,
        refreshUnread: loadUnreadCount,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
