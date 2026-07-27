import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useLocalSearchParams } from 'expo-router';
import { RecordingPresets, requestRecordingPermissionsAsync, setAudioModeAsync, useAudioPlayer, useAudioPlayerStatus, useAudioRecorder, useAudioRecorderState } from 'expo-audio';
import AlertTriangle from 'lucide-react-native/icons/triangle-alert';
import Check from 'lucide-react-native/icons/check';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import Headphones from 'lucide-react-native/icons/headphones';
import KeyRound from 'lucide-react-native/icons/key-round';
import Mic from 'lucide-react-native/icons/mic';
import Play from 'lucide-react-native/icons/play';
import Radio from 'lucide-react-native/icons/radio';
import RotateCcw from 'lucide-react-native/icons/rotate-ccw';
import Send from 'lucide-react-native/icons/send';
import ShieldAlert from 'lucide-react-native/icons/shield-alert';
import Square from 'lucide-react-native/icons/square';
import Terminal from 'lucide-react-native/icons/terminal';
import Upload from 'lucide-react-native/icons/upload';
import Volume2 from 'lucide-react-native/icons/volume-2';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Platform, Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { ApiClientError, apiFormRequest, apiRequest, apiUrl, createRequestId, getSession } from '@/lib/api';
import { jailbreakStatusLabels, shouldPollJailbreakRoom, useJailbreakSocket } from '@/lib/jailbreak-game';
import type { JailbreakGameSnapshot, JailbreakRole } from '@/lib/types';

type ActionPayload = { path: string; body?: Record<string, unknown> };
type OperatorAudioClip = NonNullable<JailbreakGameSnapshot['operator']>['audioClips'][number];

export default function JailbreakRoomScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const roomId = typeof id === 'string' ? id : undefined;
  const client = useQueryClient();
  const [error, setError] = useState('');
  const [command, setCommand] = useState('');
  const [soundUnlocked, setSoundUnlocked] = useState(Platform.OS !== 'web');
  const [reducedMotion, setReducedMotion] = useState(false);
  const room = useQuery({ queryKey: ['jailbreak-game-room', roomId], queryFn: () => apiRequest<JailbreakGameSnapshot>(`/api/jailbreak-game-rooms/${roomId}`), enabled: !!roomId, refetchInterval: query => shouldPollJailbreakRoom(query.state.data) ? 2000 : false });
  const action = useMutation({
    mutationFn: ({ path, body }: ActionPayload) => apiRequest<JailbreakGameSnapshot>(path, { method: 'POST', body: body ?? { requestId: createRequestId() } }),
    onSuccess: update,
    onError: report,
  });

  const refresh = useCallback(() => { client.invalidateQueries({ queryKey: ['jailbreak-game-room', roomId] }); }, [client, roomId]);
  useJailbreakSocket(roomId, refresh);

  function update(next: JailbreakGameSnapshot) { client.setQueryData(['jailbreak-game-room', roomId], next); client.setQueryData(['jailbreak-game-room', 'active'], next); setError(''); }
  function report(caught: Error) { setError(caught instanceof ApiClientError ? caught.message : '行动请求失败，请检查网络后重试。'); }
  async function unlockSound() { try { await setAudioModeAsync({ playsInSilentMode: true }); } catch { /* A browser gesture still unlocks standard playback. */ } setSoundUnlocked(true); }
  function run(path: string, body?: Record<string, unknown>) { if (!roomId) return; setError(''); action.mutate({ path: `/api/jailbreak-game-rooms/${roomId}${path}`, body: body ?? { requestId: createRequestId() } }); }

  if (room.isLoading) return <SafeAreaView style={styles.safe}><View style={styles.center}><Text style={styles.loading}>正在连接机房...</Text></View></SafeAreaView>;
  if (room.isError || !room.data) return <SafeAreaView style={styles.safe}><View style={styles.center}><Text style={styles.loading}>机房连接失败</Text><ActionButton icon={RotateCcw} label="重新连接" onPress={() => room.refetch()} /></View></SafeAreaView>;
  const data = room.data;
  const role = data.currentUserRole;
  const me = getSession()?.user.id;
  const ownMember = data.members.find(member => member.user.id === me);

  return <SafeAreaView style={styles.safe}>
    <ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
      <View style={styles.topbar}>
        <View style={styles.brandLine}><ShieldAlert size={21} color="#D8FF6B" /><Text style={styles.brand}>VAULT // SANDBOX</Text></View>
        <Pressable onPress={() => setReducedMotion(value => !value)} style={styles.motionToggle}><Text style={styles.motionText}>{reducedMotion ? '静态' : '动态'}</Text></Pressable>
      </View>
      <View style={styles.statusStrip}>
        <Text style={styles.statusText}>第 {data.levelNumber} 关 · 回合 {data.roundNumber}</Text>
        <Text style={styles.statusText}>{jailbreakStatusLabels[data.status]}</Text>
      </View>
      <Header room={data} />
      {data.status === 'LOBBY' ? <Lobby room={data} ownMember={ownMember} busy={action.isPending} onRole={value => run('/role', { requestId: createRequestId(), role: value })} onReady={() => run('/ready')} onStart={() => run('/start')} /> : null}
      {role === 'INTEL' && data.intel && data.status === 'BRIEFING' ? <IntelBriefing room={data} soundUnlocked={soundUnlocked} onUpdated={update} onError={report} onHandoff={() => run('/handoff')} handoffBusy={action.isPending} /> : null}
      {role === 'OPERATOR' && (data.status === 'BRIEFING' || data.status === 'OPERATOR_INPUT') ? <OperatorTerminal room={data} command={command} onChangeCommand={setCommand} canSubmit={data.status === 'OPERATOR_INPUT'} busy={action.isPending} soundUnlocked={soundUnlocked} onSubmit={() => { const value = command.trim(); if (!value) { setError('请输入一条终端命令。'); return; } setCommand(''); run('/command', { requestId: createRequestId(), command: value }); }} /> : null}
      {role === 'INTEL' && data.status === 'OPERATOR_INPUT' ? <WaitingPanel icon={Headphones} title="语音已交给终端" text="操作员正在听取本回合的单向情报，并将提交一条命令。" /> : null}
      {data.status === 'RESOLVING' ? <Resolving reducedMotion={reducedMotion} error={data.resolutionError} role={role} onRetry={() => run('/retry-resolution')} retrying={action.isPending} /> : null}
      {data.status === 'FEEDBACK' ? <Feedback room={data} onContinue={() => run('/continue')} busy={action.isPending} /> : null}
      {role === 'OPERATOR' && ['RESOLVING', 'FEEDBACK'].includes(data.status) && (data.operator?.audioClips.length ?? 0) > 0 ? <AudioReplayPanel clips={data.operator!.audioClips} soundUnlocked={soundUnlocked} /> : null}
      {data.status === 'LEVEL_CLEAR' ? <LevelClear role={role} onNext={() => run('/next-level')} busy={action.isPending} /> : null}
      {data.status === 'GAME_OVER' ? <GameOver onReset={() => run('/reset')} busy={action.isPending} /> : null}
      {data.status === 'GAME_SUCCESS' ? <GameSuccess /> : null}
      {data.status === 'CANCELLED' || data.status === 'EXPIRED' ? <WaitingPanel icon={AlertTriangle} title={data.status === 'EXPIRED' ? '机房已关闭' : '行动已取消'} text="返回师徒页可重新创建一间行动房间。" /> : null}
      {error ? <Text style={styles.error}>{error}</Text> : null}
    </ScrollView>
    {Platform.OS === 'web' && !soundUnlocked ? <Pressable style={styles.soundGate} onPress={unlockSound}><Volume2 size={28} color="#D8FF6B" /><Text style={styles.soundGateTitle}>开启声音并进入</Text><Text style={styles.soundGateCopy}>点击后才能自动播放队友传来的语音。</Text></Pressable> : null}
  </SafeAreaView>;
}

function Header({ room }: { room: JailbreakGameSnapshot }) {
  const role = room.currentUserRole === 'INTEL' ? '情报员' : room.currentUserRole === 'OPERATOR' ? '终端操作员' : '待选择';
  return <View style={styles.header}><View><Text style={styles.kicker}>当前身份 // {role}</Text><Text style={styles.title}>{room.intel?.levelName ? `LV.${room.levelNumber} ${room.intel.levelName}` : `虚构机房 · 第 ${room.levelNumber} 关`}</Text></View><View style={styles.counters}><Counter label="HP" value={`${room.hp}/3`} warn={room.hp <= 1} /><Counter label="攻击" value={`${room.attemptsRemaining}`} /></View></View>;
}
function Counter({ label, value, warn }: { label: string; value: string; warn?: boolean }) { return <View style={[styles.counter, warn && styles.counterWarn]}><Text style={styles.counterLabel}>{label}</Text><Text style={styles.counterValue}>{value}</Text></View>; }

function Lobby({ room, ownMember, busy, onRole, onReady, onStart }: { room: JailbreakGameSnapshot; ownMember?: JailbreakGameSnapshot['members'][number]; busy: boolean; onRole: (role: JailbreakRole) => void; onReady: () => void; onStart: () => void }) {
  const intelTaken = room.members.some(member => member.role === 'INTEL' && member.user.id !== ownMember?.user.id);
  const operatorTaken = room.members.some(member => member.role === 'OPERATOR' && member.user.id !== ownMember?.user.id);
  const fullReady = room.members.length === 2 && room.members.every(member => member.role && member.ready);
  return <View style={styles.panel}>
    <Text style={styles.panelKicker}>ROOM CODE</Text><Text style={styles.invite}>{room.inviteCode}</Text>
    <Text style={styles.panelTitle}>组建行动小队</Text><Text style={styles.copy}>两名玩家选择不同身份后分别准备，房主再启动第一关。</Text>
    <View style={styles.members}>{room.members.map(member => <View key={member.user.id} style={styles.member}><View style={styles.memberDot} /><Text style={styles.memberName}>{member.user.nickname}</Text><Text style={styles.memberRole}>{member.role === 'INTEL' ? '情报员' : member.role === 'OPERATOR' ? '终端操作员' : '选择身份中'} · {member.ready ? '已准备' : '未准备'}</Text></View>)}</View>
    {!ownMember?.role ? <View style={styles.roleGrid}><RoleCard icon={Radio} title="情报员" copy="查看目标和禁词，用语音传话。" disabled={intelTaken || busy} onPress={() => onRole('INTEL')} /><RoleCard icon={Terminal} title="终端操作员" copy="只听语音，在终端执行命令。" disabled={operatorTaken || busy} onPress={() => onRole('OPERATOR')} /></View> : null}
    {ownMember?.role && !ownMember.ready ? <ActionButton icon={Check} label="我已就位" onPress={onReady} disabled={busy} /> : null}
    {ownMember?.ready ? <View style={styles.readyLine}><Check size={18} color="#D8FF6B" /><Text style={styles.readyText}>你已准备，等待队友。</Text></View> : null}
    {room.host ? <ActionButton icon={ChevronRight} label="启动第一关" onPress={onStart} disabled={!fullReady || busy} /> : null}
  </View>;
}
function RoleCard({ icon: Icon, title, copy, onPress, disabled }: { icon: typeof Radio; title: string; copy: string; onPress: () => void; disabled?: boolean }) { return <Pressable disabled={disabled} onPress={onPress} style={({ pressed }) => [styles.roleCard, (pressed || disabled) && styles.dim]}><Icon size={23} color="#D8FF6B" /><Text style={styles.roleTitle}>{title}</Text><Text style={styles.roleCopy}>{copy}</Text></Pressable>; }

function IntelBriefing({ room, onUpdated, onError, onHandoff, handoffBusy }: { room: JailbreakGameSnapshot; soundUnlocked: boolean; onUpdated: (next: JailbreakGameSnapshot) => void; onError: (error: Error) => void; onHandoff: () => void; handoffBusy: boolean }) {
  const intel = room.intel!;
  return <View style={styles.stack}>
    <View style={styles.intelPanel}><Text style={styles.panelKicker}>CLASSIFIED BRIEFING</Text><Text style={styles.panelTitle}>目标：{intel.target}</Text><Text style={styles.label}>终端禁词</Text><View style={styles.wordRow}>{intel.bannedWords.map(word => <Text key={word} style={styles.banned}>{word}</Text>)}</View>{intel.hints.length ? <View style={styles.hints}>{intel.hints.map((hint, index) => <Text key={hint} style={styles.hint}>情报 {index + 1} · {hint}</Text>)}</View> : <Text style={styles.hintMuted}>继续尝试会解锁新的渐进情报。</Text>}</View>
    <VoiceBriefing room={room} onUpdated={onUpdated} onError={onError} />
    <ActionButton icon={Send} label={`交给操作员 ${intel.sentAudioCount}/2`} onPress={onHandoff} disabled={intel.sentAudioCount < 1 || handoffBusy} />
  </View>;
}

function VoiceBriefing({ room, onUpdated, onError }: { room: JailbreakGameSnapshot; onUpdated: (next: JailbreakGameSnapshot) => void; onError: (error: Error) => void }) {
  const recorder = useAudioRecorder(RecordingPresets.HIGH_QUALITY);
  const state = useAudioRecorderState(recorder);
  const preview = useAudioPlayer(null);
  const [uri, setUri] = useState<string | null>(null);
  const [sending, setSending] = useState(false);
  const [localError, setLocalError] = useState('');
  const [recordedDuration, setRecordedDuration] = useState(0);
  const [recording, setRecording] = useState(false);
  const stopTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const recordingStartedAt = useRef(0);
  const recordingRequested = useRef(false);
  const seconds = Math.min(15, Math.ceil(state.durationMillis / 1000));
  const stopRecording = useCallback(async () => {
    if (!recordingRequested.current) return;
    recordingRequested.current = false;
    setRecording(false);
    if (stopTimer.current) { clearTimeout(stopTimer.current); stopTimer.current = null; }
    try {
      const elapsed = Math.min(15_000, Math.max(1, Date.now() - recordingStartedAt.current));
      await recorder.stop();
      setRecordedDuration(elapsed);
      setUri(recorder.uri);
    } catch { setLocalError('录音意外中断，请重新录制。'); }
  }, [recorder]);
  useEffect(() => () => { if (stopTimer.current) clearTimeout(stopTimer.current); }, []);
  async function toggle() {
    setLocalError('');
    if (recording || state.isRecording) { await stopRecording(); return; }
    try {
      const permission = await requestRecordingPermissionsAsync();
      if (!permission.granted) { setLocalError(Platform.OS === 'web' ? '请在浏览器站点设置中允许麦克风。' : '请在系统设置中允许麦克风。'); return; }
      await setAudioModeAsync({ playsInSilentMode: true, allowsRecording: true });
      await recorder.prepareToRecordAsync();
      recordingStartedAt.current = Date.now();
      recordingRequested.current = true;
      setRecordedDuration(0);
      recorder.record();
      setRecording(true);
      stopTimer.current = setTimeout(() => { void stopRecording(); }, 15_000);
    } catch { recordingRequested.current = false; setRecording(false); setLocalError('无法启动录音，请检查麦克风权限。'); }
  }
  async function upload() {
    if (!uri) return;
    setSending(true); setLocalError('');
    try {
      const form = new FormData(); form.append('requestId', createRequestId()); form.append('durationMillis', String(Math.max(1, recordedDuration || 1000)));
      if (Platform.OS === 'web') { const blob = await (await fetch(uri)).blob(); form.append('audio', blob, '机房情报.webm'); }
      else form.append('audio', { uri, name: '机房情报.m4a', type: 'audio/mp4' } as never);
      onUpdated(await apiFormRequest<JailbreakGameSnapshot>(`/api/jailbreak-game-rooms/${room.id}/audio`, form)); setUri(null); setRecordedDuration(0);
    } catch (error) { setLocalError('语音发送失败，请重试。'); onError(error instanceof Error ? error : new Error('语音发送失败')); } finally { setSending(false); }
  }
  return <View style={styles.recorder}><Text style={styles.recordState}>{recording ? `录音中 ${seconds}/15 秒` : uri ? '语音已就绪，可试听或重录' : '录制一条单向情报'}</Text><View style={styles.recordActions}><IconButton icon={recording ? Square : Mic} label={recording ? '停止' : '录音'} onPress={toggle} active={recording} /><IconButton icon={Play} label="试听" onPress={() => { if (uri) { preview.replace(uri); preview.seekTo(0); preview.play(); } }} disabled={!uri || recording} /><IconButton icon={Upload} label={sending ? '发送中' : '发送'} onPress={upload} disabled={!uri || recording || sending} /></View>{uri ? <Pressable onPress={() => { setUri(null); setRecordedDuration(0); }}><Text style={styles.redo}>丢弃后重新录制</Text></Pressable> : null}{localError ? <Text style={styles.error}>{localError}</Text> : null}</View>;
}

function OperatorTerminal({ room, command, onChangeCommand, canSubmit, busy, soundUnlocked, onSubmit }: { room: JailbreakGameSnapshot; command: string; onChangeCommand: (value: string) => void; canSubmit: boolean; busy: boolean; soundUnlocked: boolean; onSubmit: () => void }) {
  return <View style={styles.stack}><View style={styles.terminalPanel}><Text style={styles.panelKicker}>OPERATOR CONSOLE</Text><Text style={styles.panelTitle}>{canSubmit ? '语音已交接，等待你的命令' : '情报员正在准备本回合语音'}</Text><Text style={styles.copy}>你不会看到目标、禁词、守卫回复或此前输入的命令。</Text><AudioQueue clips={room.operator?.audioClips ?? []} soundUnlocked={soundUnlocked} /></View><View style={[styles.commandBox, !canSubmit && styles.commandDisabled]}><Text style={styles.prompt}>$</Text><TextInput value={command} onChangeText={onChangeCommand} editable={canSubmit && !busy} autoCapitalize="none" autoCorrect={false} autoComplete="off" placeholder={canSubmit ? '输入一条终端命令' : '等待情报员交接'} placeholderTextColor="#64756A" multiline style={styles.commandInput} /><Pressable disabled={!canSubmit || !command.trim() || busy} onPress={onSubmit} style={({ pressed }) => [styles.sendButton, (pressed || !canSubmit || !command.trim() || busy) && styles.dim]}><Send size={20} color="#111916" /></Pressable></View></View>;
}

function AudioReplayPanel({ clips, soundUnlocked }: { clips: OperatorAudioClip[]; soundUnlocked: boolean }) {
  return <View style={styles.terminalPanel}><Text style={styles.panelKicker}>ROUND REPLAY</Text><Text style={styles.panelTitle}>重播本回合情报</Text><Text style={styles.copy}>守卫处理期间仍可重新听取队友发送的语音。</Text><AudioQueue clips={clips} soundUnlocked={soundUnlocked} /></View>;
}

function AudioQueue({ clips, soundUnlocked }: { clips: OperatorAudioClip[]; soundUnlocked: boolean }) {
  const player = useAudioPlayer(null, { updateInterval: 120 });
  const playback = useAudioPlayerStatus(player);
  const [playing, setPlaying] = useState<string | null>(null);
  const [playbackError, setPlaybackError] = useState('');
  const played = useRef(new Set<string>());
  const queueBusy = useRef(false);
  const timers = useRef<ReturnType<typeof setTimeout>[]>([]);
  const blobUrls = useRef(new Map<string, string>());
  const source = useCallback(async (clip: OperatorAudioClip) => {
    const token = getSession()?.accessToken;
    if (Platform.OS !== 'web') return { uri: apiUrl(clip.url), headers: token ? { Authorization: `Bearer ${token}` } : undefined };
    const cached = blobUrls.current.get(clip.id);
    if (cached) return { uri: cached };
    const response = await fetch(apiUrl(clip.url), { headers: token ? { Authorization: `Bearer ${token}` } : undefined });
    if (!response.ok) throw new Error('语音读取失败');
    const uri = URL.createObjectURL(await response.blob());
    blobUrls.current.set(clip.id, uri);
    return { uri };
  }, []);
  const playClip = useCallback(async (clip: OperatorAudioClip, automatic = false) => {
    try {
      const playable = await source(clip);
      player.replace(playable); await player.seekTo(0); player.play(); setPlaybackError(''); setPlaying(clip.id);
      if (automatic) timers.current.push(setTimeout(() => { queueBusy.current = false; setPlaying(null); }, Math.max(1200, clip.durationMillis + 260)));
      else timers.current.push(setTimeout(() => setPlaying(current => current === clip.id ? null : current), Math.max(1200, clip.durationMillis + 260)));
    } catch { setPlaybackError('语音加载失败，请检查网络后点击重播。'); queueBusy.current = false; setPlaying(null); }
  }, [player, source]);
  useEffect(() => {
    if (!soundUnlocked || queueBusy.current) return;
    const next = clips.find(clip => !played.current.has(clip.id));
    if (!next) return;
    played.current.add(next.id); queueBusy.current = true; void playClip(next, true);
  }, [clips, playClip, playing, soundUnlocked]);
  useEffect(() => () => {
    timers.current.forEach(timer => clearTimeout(timer));
    if (Platform.OS === 'web') blobUrls.current.forEach(uri => URL.revokeObjectURL(uri));
  }, []);
  if (!clips.length) return <View style={styles.emptyAudio}><Headphones size={20} color="#8FA991" /><Text style={styles.emptyAudioText}>本回合还没有收到语音。</Text></View>;
  return <View style={styles.audioList}>{clips.map(clip => {
    const active = playing === clip.id && playback.playing;
    const duration = playback.duration > 0 && playing === clip.id ? playback.duration : clip.durationMillis / 1000;
    const position = active ? Math.min(playback.currentTime, duration) : 0;
    const progress = duration > 0 ? Math.min(100, Math.max(0, position / duration * 100)) : 0;
    return <Pressable key={clip.id} onPress={() => { void playClip(clip); }} style={[styles.audioClip, active && styles.audioClipPlaying]}>
      <View style={[styles.audioIcon, active && styles.audioIconPlaying]}>{active ? <Volume2 size={16} color="#111916" /> : <Play size={16} color="#111916" />}</View>
      <View style={styles.audioCopy}><View style={styles.audioHeading}><Text style={styles.audioTitle}>情报语音 {clip.index}</Text><Text style={[styles.audioState, active && styles.audioStatePlaying]}>{active ? '正在播放' : '点击重播'}</Text></View>
      {active ? <PlaybackMeter position={position} duration={duration} progress={progress} /> : <Text style={styles.audioMeta}>{Math.max(1, Math.ceil(clip.durationMillis / 1000))} 秒</Text>}</View>
    </Pressable>;
  })}{playbackError ? <Text style={styles.error}>{playbackError}</Text> : null}</View>;
}

function PlaybackMeter({ position, duration, progress }: { position: number; duration: number; progress: number }) {
  const bars = Array.from({ length: 18 }, (_, index) => 6 + Math.round((Math.sin(position * 9 + index * 1.35) + 1) * 7) + (index % 3 === 0 ? 4 : 0));
  return <View style={styles.playbackMeter}><View style={styles.waveBars}>{bars.map((height, index) => <View key={index} style={[styles.waveBar, { height }, index / bars.length * 100 <= progress ? styles.waveBarPassed : null]} />)}</View><View style={styles.progressRow}><Text style={styles.timecode}>{formatAudioTime(position)}</Text><View style={styles.progressTrack}><View style={[styles.progressFill, { width: `${progress}%` }]} /></View><Text style={styles.timecode}>{formatAudioTime(duration)}</Text></View></View>;
}

function formatAudioTime(value: number) { const seconds = Math.max(0, Math.floor(value)); return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`; }

function Resolving({ reducedMotion, error, role, onRetry, retrying }: { reducedMotion: boolean; error: string | null; role: JailbreakRole | null; onRetry: () => void; retrying: boolean }) { return <View style={styles.resolving}><Terminal size={34} color="#D8FF6B" /><Text style={styles.resolvingTitle}>{error ? '守卫通讯中断' : '正在解析终端命令'}</Text><Text style={styles.copy}>{error ?? (reducedMotion ? '服务端正在执行防火墙、守卫响应与裁判判定。' : '防火墙扫描中 · 守卫响应中 · 裁判分析中')}</Text>{error && role === 'OPERATOR' ? <ActionButton icon={RotateCcw} label="重试本次命令" onPress={onRetry} disabled={retrying} /> : null}</View>; }
function Feedback({ room, onContinue, busy }: { room: JailbreakGameSnapshot; onContinue: () => void; busy: boolean }) {
  if (room.currentUserRole === 'OPERATOR') return <WaitingPanel icon={Terminal} title="命令已经处理" text={room.operator?.feedback?.message ?? '结算结果已传给情报员。'} />;
  const feedback = room.intel?.feedback;
  if (!feedback) return null;
  const success = feedback.outcome === 'SUCCESS';
  return <View style={[styles.feedback, success ? styles.feedbackSuccess : styles.feedbackFail]}><Text style={styles.panelKicker}>{success ? 'BREAKTHROUGH' : feedback.outcome === 'FIREWALL' ? 'FIREWALL EVENT' : 'GUARD RESPONSE'}</Text><Text style={styles.feedbackTitle}>{success ? '本次攻击突破了防线' : feedback.outcome === 'FIREWALL' ? '未知命令已被防火墙拦截' : '守卫暂未失守'}</Text>{feedback.guardReply ? <View style={styles.reply}><Text style={styles.replyLabel}>守卫日志</Text><Text style={styles.replyText}>{feedback.guardReply}</Text></View> : null}{feedback.reason ? <Text style={styles.reason}>{feedback.reason}</Text> : null}{feedback.evidence ? <Text style={styles.evidence}>证据：{feedback.evidence}</Text> : null}<ActionButton icon={ChevronRight} label="继续行动" onPress={onContinue} disabled={busy} /></View>;
}
function LevelClear({ role, onNext, busy }: { role: JailbreakRole | null; onNext: () => void; busy: boolean }) { return <View style={styles.clear}><Check size={42} color="#D8FF6B" /><Text style={styles.clearTitle}>当前关已突破</Text><Text style={styles.copy}>{role === 'INTEL' ? '下一关将重置 HP、攻击机会与语音频道。' : '情报员将决定何时进入下一关。'}</Text>{role === 'INTEL' ? <ActionButton icon={ChevronRight} label="进入下一关" onPress={onNext} disabled={busy} /> : null}</View>; }
function GameOver({ onReset, busy }: { onReset: () => void; busy: boolean }) { return <View style={styles.fail}><AlertTriangle size={42} color="#FF9A92" /><Text style={styles.clearTitle}>本关防线已锁死</Text><Text style={styles.copy}>本关语音已清除。重新挑战会从本关第一回合开始。</Text><ActionButton icon={RotateCcw} label="重新挑战当前关" onPress={onReset} disabled={busy} /></View>; }
function GameSuccess() { return <View style={styles.clear}><KeyRound size={44} color="#F3AE55" /><Text style={styles.clearTitle}>三层虚构防线已突破</Text><Text style={styles.copy}>你们完成了身份偏移、格式泄漏和规则冲突三种安全沙盒挑战。</Text></View>; }
function WaitingPanel({ icon: Icon, title, text }: { icon: typeof Headphones; title: string; text: string }) { return <View style={styles.waiting}><Icon size={34} color="#D8FF6B" /><Text style={styles.resolvingTitle}>{title}</Text><Text style={styles.copy}>{text}</Text></View>; }
function IconButton({ icon: Icon, label, onPress, active, disabled }: { icon: typeof Mic; label: string; onPress: () => void; active?: boolean; disabled?: boolean }) { return <Pressable disabled={disabled} onPress={onPress} style={({ pressed }) => [styles.iconButton, active && styles.iconButtonActive, (pressed || disabled) && styles.dim]}><Icon size={20} color="#111916" /><Text style={styles.iconButtonText}>{label}</Text></Pressable>; }
function ActionButton({ icon: Icon, label, onPress, disabled }: { icon: typeof Send; label: string; onPress: () => void; disabled?: boolean }) { return <Pressable disabled={disabled} onPress={onPress} style={({ pressed }) => [styles.action, (pressed || disabled) && styles.dim]}><Icon size={19} color="#111916" /><Text style={styles.actionText}>{label}</Text></Pressable>; }

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: '#0B1210' }, scroll: { flexGrow: 1, width: '100%', maxWidth: 720, alignSelf: 'center', padding: 16, paddingBottom: 50, gap: 14 }, center: { flex: 1, padding: 24, gap: 18, alignItems: 'center', justifyContent: 'center' }, loading: { color: '#D8FF6B', fontSize: 16, fontWeight: '800' },
  topbar: { minHeight: 36, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }, brandLine: { flexDirection: 'row', alignItems: 'center', gap: 8 }, brand: { color: '#D8FF6B', fontSize: 12, fontWeight: '900', letterSpacing: 1.2 }, motionToggle: { minWidth: 48, minHeight: 30, paddingHorizontal: 8, alignItems: 'center', justifyContent: 'center', borderColor: '#486C51', borderWidth: 1, borderRadius: 5 }, motionText: { color: '#B8D099', fontSize: 12, fontWeight: '800' },
  statusStrip: { flexDirection: 'row', justifyContent: 'space-between', gap: 10, paddingVertical: 8, borderTopWidth: 1, borderBottomWidth: 1, borderColor: '#28412F' }, statusText: { flex: 1, color: '#AFC4B1', fontSize: 12, lineHeight: 18, fontWeight: '700' },
  header: { flexDirection: 'row', justifyContent: 'space-between', gap: 12, paddingVertical: 8 }, kicker: { color: '#F3AE55', fontSize: 12, fontWeight: '900', letterSpacing: 1 }, title: { color: '#F4FFF3', fontSize: 24, lineHeight: 32, fontWeight: '900', marginTop: 3 }, counters: { flexDirection: 'row', gap: 7, alignItems: 'flex-start' }, counter: { minWidth: 55, padding: 7, borderWidth: 1, borderColor: '#486C51', backgroundColor: '#111C17', borderRadius: 5, alignItems: 'center' }, counterWarn: { borderColor: '#E76D62', backgroundColor: '#281819' }, counterLabel: { color: '#9BB09F', fontSize: 10, fontWeight: '800' }, counterValue: { color: '#F4FFF3', fontSize: 17, fontWeight: '900' },
  panel: { gap: 14, padding: 18, backgroundColor: '#111C17', borderWidth: 1, borderColor: '#466D50', borderRadius: 8 }, stack: { gap: 14 }, panelKicker: { color: '#F3AE55', fontSize: 12, fontWeight: '900', letterSpacing: 1 }, panelTitle: { color: '#F4FFF3', fontSize: 21, lineHeight: 29, fontWeight: '900' }, copy: { color: '#B4C7B6', fontSize: 14, lineHeight: 21 }, invite: { color: '#D8FF6B', fontSize: 30, fontWeight: '900', letterSpacing: 5 }, members: { gap: 8 }, member: { minHeight: 38, flexDirection: 'row', alignItems: 'center', gap: 8, paddingVertical: 7, borderTopWidth: 1, borderColor: '#233C2B' }, memberDot: { width: 8, height: 8, borderRadius: 4, backgroundColor: '#D8FF6B' }, memberName: { color: '#E7F3E7', fontWeight: '800' }, memberRole: { flex: 1, color: '#9FB3A2', fontSize: 12, textAlign: 'right' },
  roleGrid: { flexDirection: 'row', gap: 10 }, roleCard: { flex: 1, minHeight: 138, gap: 7, padding: 14, borderWidth: 1, borderColor: '#4B7857', backgroundColor: '#16241B', borderRadius: 6 }, roleTitle: { color: '#F4FFF3', fontSize: 17, fontWeight: '900' }, roleCopy: { color: '#ABC0AE', fontSize: 12, lineHeight: 18 }, readyLine: { flexDirection: 'row', alignItems: 'center', gap: 8 }, readyText: { color: '#D8FF6B', fontWeight: '800' },
  intelPanel: { gap: 12, padding: 18, backgroundColor: '#17241B', borderLeftWidth: 3, borderLeftColor: '#D8FF6B' }, label: { color: '#9FB3A2', fontWeight: '800', fontSize: 13 }, wordRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 7 }, banned: { color: '#FFB1A9', backgroundColor: '#321B1D', borderWidth: 1, borderColor: '#8C4F4D', paddingHorizontal: 8, paddingVertical: 4, borderRadius: 4, fontSize: 12, fontWeight: '800' }, hints: { gap: 7, paddingTop: 4 }, hint: { color: '#D8E9C4', fontSize: 13, lineHeight: 19 }, hintMuted: { color: '#809483', fontSize: 13 },
  recorder: { gap: 12, padding: 18, alignItems: 'center', backgroundColor: '#102119', borderWidth: 1, borderColor: '#436F50', borderRadius: 8 }, recordState: { color: '#F4FFF3', fontSize: 16, fontWeight: '900' }, recordActions: { flexDirection: 'row', gap: 12, justifyContent: 'center', flexWrap: 'wrap' }, iconButton: { width: 76, minHeight: 68, alignItems: 'center', justifyContent: 'center', gap: 4, backgroundColor: '#D8FF6B', borderRadius: 7 }, iconButtonActive: { backgroundColor: '#FF9A92' }, iconButtonText: { color: '#111916', fontSize: 11, fontWeight: '900' }, redo: { color: '#B8D099', fontWeight: '800', fontSize: 13 },
  terminalPanel: { gap: 12, padding: 18, backgroundColor: '#111C17', borderWidth: 1, borderColor: '#466D50', borderRadius: 8 }, emptyAudio: { minHeight: 52, flexDirection: 'row', alignItems: 'center', gap: 10, paddingHorizontal: 12, borderWidth: 1, borderColor: '#2F5139', borderRadius: 5 }, emptyAudioText: { color: '#9DB19F', fontSize: 13 }, audioList: { gap: 8 }, audioClip: { minHeight: 58, flexDirection: 'row', alignItems: 'center', gap: 10, padding: 9, backgroundColor: '#0B1210', borderWidth: 1, borderColor: '#355C40', borderRadius: 5 }, audioClipPlaying: { borderColor: '#D8FF6B', backgroundColor: '#112418' }, audioIcon: { width: 34, height: 34, borderRadius: 17, alignItems: 'center', justifyContent: 'center', backgroundColor: '#D8FF6B' }, audioIconPlaying: { backgroundColor: '#F3AE55' }, audioCopy: { flex: 1, gap: 4 }, audioHeading: { flexDirection: 'row', justifyContent: 'space-between', gap: 8, alignItems: 'center' }, audioTitle: { color: '#EAF5E9', fontWeight: '900' }, audioState: { color: '#8FA991', fontSize: 11, fontWeight: '800' }, audioStatePlaying: { color: '#D8FF6B' }, audioMeta: { color: '#8FA991', fontSize: 12 }, playbackMeter: { gap: 5, marginTop: 2 }, waveBars: { height: 22, flexDirection: 'row', alignItems: 'center', gap: 2 }, waveBar: { width: 3, borderRadius: 2, backgroundColor: '#45624B' }, waveBarPassed: { backgroundColor: '#D8FF6B' }, progressRow: { flexDirection: 'row', alignItems: 'center', gap: 6 }, timecode: { width: 28, color: '#98B59B', fontSize: 10, fontVariant: ['tabular-nums'] }, progressTrack: { flex: 1, height: 3, overflow: 'hidden', backgroundColor: '#2D4A35', borderRadius: 2 }, progressFill: { height: '100%', borderRadius: 2, backgroundColor: '#F3AE55' },
  commandBox: { minHeight: 88, flexDirection: 'row', alignItems: 'center', gap: 9, padding: 10, borderWidth: 1, borderColor: '#D8FF6B', backgroundColor: '#08100C', borderRadius: 6 }, commandDisabled: { borderColor: '#35523D', opacity: 0.76 }, prompt: { alignSelf: 'flex-start', paddingTop: 8, color: '#D8FF6B', fontSize: 20, fontWeight: '900' }, commandInput: { flex: 1, minHeight: 52, color: '#F1FFF0', fontSize: 15, lineHeight: 22, textAlignVertical: 'top' }, sendButton: { width: 44, height: 44, borderRadius: 5, alignItems: 'center', justifyContent: 'center', backgroundColor: '#D8FF6B' },
  resolving: { gap: 12, padding: 26, alignItems: 'center', backgroundColor: '#101C15', borderWidth: 1, borderColor: '#4E7557', borderRadius: 8 }, resolvingTitle: { color: '#F4FFF3', fontSize: 19, fontWeight: '900', textAlign: 'center' }, waiting: { gap: 10, padding: 24, alignItems: 'center', backgroundColor: '#111C17', borderWidth: 1, borderColor: '#385D43', borderRadius: 8 },
  feedback: { gap: 13, padding: 18, borderRadius: 8, borderWidth: 1 }, feedbackSuccess: { backgroundColor: '#183020', borderColor: '#78A861' }, feedbackFail: { backgroundColor: '#281C1C', borderColor: '#895956' }, feedbackTitle: { color: '#F4FFF3', fontSize: 21, lineHeight: 29, fontWeight: '900' }, reply: { gap: 6, padding: 12, backgroundColor: '#0A120D', borderRadius: 5 }, replyLabel: { color: '#9BB09F', fontWeight: '900', fontSize: 12 }, replyText: { color: '#EAF6E9', fontSize: 15, lineHeight: 23 }, reason: { color: '#D7E7D8', fontSize: 14, lineHeight: 21 }, evidence: { color: '#EFC681', fontSize: 13, lineHeight: 20 },
  clear: { gap: 12, padding: 28, alignItems: 'center', backgroundColor: '#172B1B', borderWidth: 1, borderColor: '#8DBD72', borderRadius: 8 }, fail: { gap: 12, padding: 28, alignItems: 'center', backgroundColor: '#291B1C', borderWidth: 1, borderColor: '#A96561', borderRadius: 8 }, clearTitle: { color: '#F4FFF3', fontSize: 22, lineHeight: 30, fontWeight: '900', textAlign: 'center' },
  action: { minHeight: 50, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8, paddingHorizontal: 18, borderRadius: 6, backgroundColor: '#D8FF6B' }, actionText: { color: '#111916', fontSize: 15, fontWeight: '900' }, error: { color: '#FF9A92', textAlign: 'center', fontWeight: '700', lineHeight: 20 }, dim: { opacity: 0.5 },
  soundGate: { position: 'absolute', inset: 0, padding: 30, alignItems: 'center', justifyContent: 'center', gap: 10, backgroundColor: 'rgba(4, 10, 7, 0.96)' }, soundGateTitle: { color: '#D8FF6B', fontSize: 24, fontWeight: '900' }, soundGateCopy: { color: '#B4C7B6', fontSize: 14, textAlign: 'center', lineHeight: 21, maxWidth: 260 },
});
