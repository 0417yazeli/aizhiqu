import type { MagicGameSnapshot, MagicGameStatus } from '@/lib/types';

export const magicStatusLabels: Record<MagicGameStatus, string> = {
  LOBBY: '等待新手加入',
  ROUND_1: '老手正在施法',
  ROUND_2: '新手正在猜词',
  RESULT: '魔法评级完成',
  EXPIRED: '魔法已失效',
  CANCELLED: '魔法已取消',
};

export const magicPillGroups = [
  { label: '魔法地点', options: ['月光城堡', '星光森林', '云端图书馆', '机械花园'] },
  { label: '神秘物件', options: ['漂浮书本', '发光魔法镜', '会说话的地图', '星尘药瓶'] },
  { label: '正在发生', options: ['寻找星光钥匙', '修复魔法地图', '开启时间之门', '收集遗失的记忆'] },
  { label: '绘本画风', options: ['童话水彩', '柔软黏土', '彩色蜡笔', '细腻纸雕'] },
] as const;

export function defaultMagicTerms() {
  return magicPillGroups.map((group) => group.options[0]);
}

export function shouldPollMagicRoom(room?: MagicGameSnapshot | null) {
  return !!room && !['RESULT', 'EXPIRED', 'CANCELLED'].includes(room.status);
}
