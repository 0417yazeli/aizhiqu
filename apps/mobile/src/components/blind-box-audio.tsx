import { RecordingPresets, requestRecordingPermissionsAsync, setAudioModeAsync, useAudioPlayer, useAudioRecorder, useAudioRecorderState } from 'expo-audio';
import Mic from 'lucide-react-native/icons/mic';
import Play from 'lucide-react-native/icons/play';
import Square from 'lucide-react-native/icons/square';
import Upload from 'lucide-react-native/icons/upload';
import { useMemo, useState } from 'react';
import { Platform, Pressable, StyleSheet, Text, View } from 'react-native';

import { apiFormRequest, apiUrl, createRequestId, getSession } from '@/lib/api';
import { Colors, Radius, Space } from '@/constants/design';
import type { BlindBoxSnapshot } from '@/lib/types';

export function VoiceRecorder({ room, onUpdated }: { room: BlindBoxSnapshot; onUpdated: (room: BlindBoxSnapshot) => void }) {
  const recorder = useAudioRecorder(RecordingPresets.HIGH_QUALITY);
  const state = useAudioRecorderState(recorder);
  const preview = useAudioPlayer(null);
  const [uri, setUri] = useState<string | null>(null);
  const [error, setError] = useState('');
  const [sending, setSending] = useState(false);
  const seconds = Math.min(30, Math.ceil(state.durationMillis / 1000));

  async function toggleRecord() {
    setError('');
    if (state.isRecording) {
      await recorder.stop();
      setUri(recorder.uri);
      return;
    }
    try {
      const permission = await requestRecordingPermissionsAsync();
      if (!permission.granted) {
        setError(Platform.OS === 'web' ? '请点击地址栏左侧的站点设置，允许此网站使用麦克风后重试。' : '请在系统设置中允许麦克风权限。');
        return;
      }
      await setAudioModeAsync({ playsInSilentMode: true, allowsRecording: true });
      await recorder.prepareToRecordAsync();
      recorder.record({ forDuration: 30 });
    } catch {
      setError(Platform.OS === 'web'
        ? '站点权限已允许，但系统没有提供麦克风。请在 macOS 系统设置 > 隐私与安全性 > 麦克风中允许 Microsoft Edge，然后完全退出并重开浏览器。'
        : '无法启动录音，请检查系统麦克风权限后重试。');
    }
  }

  async function upload() {
    if (!uri) return;
    setSending(true); setError('');
    try {
      const form = new FormData();
      form.append('requestId', createRequestId());
      if (Platform.OS === 'web') {
        const blob = await (await fetch(uri)).blob();
        form.append('audio', blob, '需求录音.webm');
      } else {
        form.append('audio', { uri, name: '需求录音.m4a', type: 'audio/mp4' } as never);
      }
      onUpdated(await apiFormRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${room.id}/audio`, form));
    } catch { setError('录音发送失败，请重试。'); } finally { setSending(false); }
  }

  return <View style={styles.card}>
    <Text style={styles.timer}>{state.isRecording ? `录音中 ${seconds}/30s` : uri ? '录音已完成' : '准备传达需求'}</Text>
    <View style={styles.row}>
      <CircleButton icon={state.isRecording ? Square : Mic} label={state.isRecording ? '停止' : '录音'} active={state.isRecording} onPress={toggleRecord} />
      {uri ? <CircleButton icon={Play} label="试听" onPress={() => { preview.replace(uri); preview.seekTo(0); preview.play(); }} /> : null}
      {uri ? <CircleButton icon={Upload} label={sending ? '发送中' : '发送'} disabled={sending} onPress={upload} /> : null}
    </View>
    {error ? <Text style={styles.error}>{error}</Text> : null}
  </View>;
}

export function VoicePlayer({ path }: { path: string | null }) {
  const source = useMemo(() => {
    const session = getSession();
    return path && session ? { uri: apiUrl(path), headers: { Authorization: `Bearer ${session.accessToken}` } } : null;
  }, [path]);
  const player = useAudioPlayer(source);
  if (!path) return null;
  return <Pressable style={styles.playback} onPress={() => { player.seekTo(0); player.play(); }}><Play size={18} color="#1D2129" /><Text style={styles.playbackText}>播放老板需求录音</Text></Pressable>;
}

function CircleButton({ icon: Icon, label, onPress, active, disabled }: { icon: typeof Mic; label: string; onPress: () => void; active?: boolean; disabled?: boolean }) {
  return <Pressable disabled={disabled} onPress={onPress} style={({ pressed }) => [styles.circle, active && styles.circleActive, (pressed || disabled) && styles.dim]}><Icon size={22} color="#1D2129" /><Text style={styles.circleText}>{label}</Text></Pressable>;
}

const styles = StyleSheet.create({
  card: { gap: Space.md, padding: Space.lg, backgroundColor: '#FFF0E7', borderColor: '#1D2129', borderWidth: 3, borderRadius: Radius.md, alignItems: 'center' },
  timer: { color: '#1D2129', fontWeight: '900', fontSize: 18, lineHeight: 24 },
  row: { flexDirection: 'row', gap: Space.md, justifyContent: 'center', flexWrap: 'wrap' },
  circle: { minWidth: 76, minHeight: 76, borderRadius: 38, backgroundColor: '#FFD66B', borderWidth: 3, borderColor: '#1D2129', alignItems: 'center', justifyContent: 'center', gap: 3, shadowColor: '#1D2129', shadowOffset: { width: 3, height: 4 }, shadowOpacity: 1, shadowRadius: 0 },
  circleActive: { backgroundColor: '#E69A9A' },
  circleText: { color: '#1D2129', fontWeight: '800', fontSize: 12 },
  dim: { opacity: 0.6 },
  error: { color: Colors.red, fontWeight: '700', textAlign: 'center' },
  playback: { minHeight: 48, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: Space.sm, paddingHorizontal: Space.lg, borderWidth: 2, borderColor: '#1D2129', backgroundColor: '#FFF8E7', borderRadius: 999 },
  playbackText: { color: '#1D2129', fontWeight: '800' },
});
