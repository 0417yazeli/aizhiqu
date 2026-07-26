import { useAudioPlayer } from 'expo-audio';
import { useEffect } from 'react';

import type { BlindBoxGameStatus } from '@/lib/types';

const lobbyTrack = require('../../assets/audio/bgm-lobby.wav');
const workTrack = require('../../assets/audio/bgm-work.wav');
const successTrack = require('../../assets/audio/bgm-success.wav');
const failTrack = require('../../assets/audio/bgm-fail.wav');
const shakeTrack = require('../../assets/audio/sfx-shake.wav');
const boomTrack = require('../../assets/audio/sfx-boom.wav');

export function BlindBoxSoundscape({ status, score }: { status: BlindBoxGameStatus; score: number | null }) {
  const lobby = useAudioPlayer(lobbyTrack);
  const work = useAudioPlayer(workTrack);
  const success = useAudioPlayer(successTrack);
  const fail = useAudioPlayer(failTrack);
  const shake = useAudioPlayer(shakeTrack);
  const boom = useAudioPlayer(boomTrack);

  useEffect(() => {
    const players = [lobby, work, success, fail];
    players.forEach(player => player.pause());
    const active = status === 'LOBBY' ? lobby : status === 'RESULT' ? (score !== null && score > 80 ? success : fail) : work;
    // Expo Audio exposes these controls as mutable native-player properties.
    // eslint-disable-next-line react-hooks/immutability
    active.volume = status === 'RESULT' ? 0.34 : 0.2;
    active.loop = status !== 'RESULT';
    active.seekTo(0); active.play();
    if (status === 'IMAGE_GENERATING') { shake.seekTo(0); shake.play(); }
    if (status === 'RESULT') { boom.seekTo(0); boom.play(); }
    return () => active.pause();
  }, [boom, fail, lobby, score, shake, status, success, work]);

  return null;
}
