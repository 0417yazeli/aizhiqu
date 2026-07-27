import { useEffect } from 'react';

import { API_BASE_URL, getSession } from '@/lib/api';
import type { JailbreakGameSnapshot, JailbreakGameStatus } from '@/lib/types';

export const jailbreakStatusLabels: Record<JailbreakGameStatus, string> = {
  LOBBY: '正在组建机房小队',
  BRIEFING: '情报员正在传递情报',
  OPERATOR_INPUT: '终端等待操作指令',
  RESOLVING: '守卫正在解析命令',
  FEEDBACK: '情报员收到反馈',
  LEVEL_CLEAR: '当前关已突破',
  GAME_OVER: '本关防线已锁死',
  GAME_SUCCESS: '机房防线全部突破',
  CANCELLED: '房间已取消',
  EXPIRED: '房间已过期',
};

export function shouldPollJailbreakRoom(room?: JailbreakGameSnapshot | null) {
  return !!room && !['GAME_SUCCESS', 'CANCELLED', 'EXPIRED'].includes(room.status);
}

export function useJailbreakSocket(roomId: string | undefined, onRoomUpdated: () => void) {
  useEffect(() => {
    if (!roomId) return;
    let socket: WebSocket | null = null;
    let reconnect: ReturnType<typeof setTimeout> | null = null;
    let stopped = false;
    const connect = () => {
      const session = getSession();
      if (!session || stopped) return;
      socket = new WebSocket(`${API_BASE_URL.replace(/^http/, 'ws')}/ws/jailbreak-game`);
      socket.onopen = () => socket?.send(JSON.stringify({ type: 'AUTH', accessToken: session.accessToken }));
      socket.onmessage = (event) => {
        try {
          const message = JSON.parse(event.data);
          if (message.type === 'ROOM_UPDATED' && message.roomId === roomId) onRoomUpdated();
        } catch { /* Ignore malformed transport notifications. */ }
      };
      socket.onclose = () => { if (!stopped) reconnect = setTimeout(connect, 1500); };
    };
    connect();
    return () => { stopped = true; if (reconnect) clearTimeout(reconnect); socket?.close(); };
  }, [roomId, onRoomUpdated]);
}
