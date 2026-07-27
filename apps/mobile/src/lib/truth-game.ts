import { useEffect } from 'react';

import { API_BASE_URL, getSession } from '@/lib/api';
import type { TruthGameSnapshot, TruthGameStatus } from '@/lib/types';

export const truthGameStatusLabels: Record<TruthGameStatus, string> = {
  LOBBY: '等待侦探加入',
  QUESTIONING: '侦探正在提问',
  ANSWERING: '两名嫌疑人正在回答',
  VOTING: '侦探正在盖章',
  EVIDENCE_PICK: '侦探正在指认破绽',
  RESULT: '探案复盘完成',
  EXPIRED: '房间已过期',
  CANCELLED: '房间已取消',
};

export function shouldPollTruthGameRoom(room?: TruthGameSnapshot | null) {
  return !!room && !['RESULT', 'EXPIRED', 'CANCELLED'].includes(room.status);
}

export function useTruthGameSocket(roomId: string | undefined, onRoomUpdated: () => void) {
  useEffect(() => {
    if (!roomId) return;
    let socket: WebSocket | null = null;
    let timer: ReturnType<typeof setTimeout> | null = null;
    let stopped = false;
    const connect = () => {
      const session = getSession();
      if (!session || stopped) return;
      socket = new WebSocket(`${API_BASE_URL.replace(/^http/, 'ws')}/ws/truth-game`);
      socket.onopen = () => socket?.send(JSON.stringify({ type: 'AUTH', accessToken: session.accessToken }));
      socket.onmessage = (event) => {
        try {
          const message = JSON.parse(event.data);
          if (message.type === 'ROOM_UPDATED' && message.roomId === roomId) onRoomUpdated();
        } catch { /* Ignore malformed realtime messages. */ }
      };
      socket.onclose = () => { if (!stopped) timer = setTimeout(connect, 1500); };
    };
    connect();
    return () => { stopped = true; if (timer) clearTimeout(timer); socket?.close(); };
  }, [roomId, onRoomUpdated]);
}
