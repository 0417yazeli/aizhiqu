import { useEffect } from 'react';

import { API_BASE_URL, getSession } from '@/lib/api';
import type { BlindBoxGameStatus, BlindBoxSnapshot } from '@/lib/types';

export const blindBoxStatusLabels: Record<BlindBoxGameStatus, string> = {
  LOBBY: '等待设计师加入',
  DISCOVERY: '老板正在挖需求',
  VOICE_BRIEFING: '老板正在录需求',
  PROMPT_WRITING: '设计师正在施法',
  IMAGE_GENERATING: '盲盒正在出图',
  AI_JUDGING: '甲方正在验收',
  RESULT: '验收完成',
  EXPIRED: '房间已过期',
  CANCELLED: '房间已取消',
};

export function shouldPollBlindBoxRoom(room?: BlindBoxSnapshot | null) {
  return !!room && !['RESULT', 'EXPIRED', 'CANCELLED'].includes(room.status);
}

export function useBlindBoxSocket(roomId: string | undefined, onRoomUpdated: () => void) {
  useEffect(() => {
    if (!roomId) return;
    let socket: WebSocket | null = null;
    let timer: ReturnType<typeof setTimeout> | null = null;
    let stopped = false;
    const connect = () => {
      const session = getSession();
      if (!session || stopped) return;
      const base = API_BASE_URL.replace(/^http/, 'ws');
      socket = new WebSocket(`${base}/ws/blind-box`);
      socket.onopen = () => socket?.send(JSON.stringify({ type: 'AUTH', accessToken: session.accessToken }));
      socket.onmessage = (event) => {
        try { const message = JSON.parse(event.data); if (message.type === 'ROOM_UPDATED' && message.roomId === roomId) onRoomUpdated(); } catch { /* Ignore malformed transport messages. */ }
      };
      socket.onclose = () => { if (!stopped) timer = setTimeout(connect, 1500); };
    };
    connect();
    return () => { stopped = true; if (timer) clearTimeout(timer); socket?.close(); };
  }, [roomId, onRoomUpdated]);
}
