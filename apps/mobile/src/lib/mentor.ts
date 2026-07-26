import type { RoomSnapshot, RoomStatus } from '@/lib/types';

export const roomStatusLabels: Record<RoomStatus, string> = {
  WAITING_FOR_NOVICE: '等待新手加入',
  NOVICE_WORKING: '新手正在完成任务',
  WAITING_FOR_MENTOR: '等待老手指导',
  WAITING_FOR_NOVICE_CONFIRM: '等待新手确认',
  COMPLETED: '任务已完成',
  EXPIRED: '房间已过期',
  CANCELLED: '房间已取消',
};

export function roomStatusTone(status: RoomStatus) {
  if (status === 'COMPLETED') return 'green' as const;
  if (status === 'EXPIRED' || status === 'CANCELLED') return 'red' as const;
  if (status === 'WAITING_FOR_NOVICE_CONFIRM') return 'amber' as const;
  return 'blue' as const;
}

export function shouldPollRoom(room?: RoomSnapshot | null) {
  return !!room && !['COMPLETED', 'EXPIRED', 'CANCELLED'].includes(room.status);
}
