import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { API_BASE_URL } from '../api/axiosClient';

export function createStompClient({ token, onConnect, onDisconnect, onError }) {
  const wsHttpUrl = API_BASE_URL ? `${API_BASE_URL}/ws` : '/ws';

  const client = new Client({
    webSocketFactory: () => new SockJS(wsHttpUrl),
    connectHeaders: token ? { Authorization: `Bearer ${token}` } : {},
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    onConnect: () => {
      if (onConnect) onConnect(client);
    },
    onWebSocketClose: () => {
      if (onDisconnect) onDisconnect();
    },
    onStompError: (frame) => {
      if (onError) onError(frame.headers?.message || 'WebSocket connection error');
    },
  });

  return client;
}
