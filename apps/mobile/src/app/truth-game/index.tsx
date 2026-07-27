import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import DoorOpen from 'lucide-react-native/icons/door-open';
import Search from 'lucide-react-native/icons/search';
import Sparkles from 'lucide-react-native/icons/sparkles';
import { useState } from 'react';
import { Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { shouldPollTruthGameRoom, truthGameStatusLabels } from '@/lib/truth-game';
import type { TruthGameSnapshot } from '@/lib/types';

type Mode = 'undercover' | 'detective';

export default function TruthGameLobbyScreen() {
  const [mode, setMode] = useState<Mode>('undercover');
  const [inviteCode, setInviteCode] = useState('');
  const [error, setError] = useState('');
  const client = useQueryClient();
  const active = useQuery({ queryKey: ['truth-game-room', 'active'], queryFn: () => apiRequest<TruthGameSnapshot | null>('/api/truth-game-rooms/active'), refetchInterval: query => shouldPollTruthGameRoom(query.state.data) ? 2000 : false });
  const create = useMutation({ mutationFn: () => apiRequest<TruthGameSnapshot>('/api/truth-game-rooms', { method: 'POST', body: { requestId: createRequestId() } }), onSuccess: open, onError: report });
  const join = useMutation({ mutationFn: () => apiRequest<TruthGameSnapshot>('/api/truth-game-rooms/join', { method: 'POST', body: { requestId: createRequestId(), inviteCode } }), onSuccess: open, onError: report });

  function open(room: TruthGameSnapshot) { client.setQueryData(['truth-game-room', 'active'], room); router.replace(`/truth-game/${room.id}`); }
  function report(caught: Error) {
    if (caught instanceof ApiClientError && caught.code === 'ACTIVE_TRUTH_ROOM_EXISTS' && typeof caught.details.activeRoomId === 'string') { router.replace(`/truth-game/${caught.details.activeRoomId}`); return; }
    setError(caught instanceof ApiClientError ? caught.message : '探案连接失败，请检查网络');
  }

  return <SafeAreaView style={styles.safe}><ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
    <View style={styles.texture}><Search size={76} color="rgba(91, 73, 42, 0.08)" /><Search size={42} color="rgba(91, 73, 42, 0.08)" /></View>
    <View style={styles.brand}><View style={styles.emblem}><Search size={38} color="#241F18" /></View><Text style={styles.kicker}>双设备AI推理游戏</Text><Text style={styles.title}>真假孙悟空</Text><Text style={styles.subtitle}>百变角色局</Text></View>
    {active.data ? <View style={styles.panel}><Text style={styles.panelTitle}>继续上一次探案</Text><Text style={styles.copy}>{truthGameStatusLabels[active.data.status]} · {active.data.character?.name || '等待角色抽取'}</Text><Action label="继续探案" icon={Sparkles} onPress={() => router.push(`/truth-game/${active.data?.id}`)} /></View> : <View style={styles.panel}>
      <View style={styles.tabs}><Tab label="我是卧底" active={mode === 'undercover'} onPress={() => { setMode('undercover'); setError(''); }} /><Tab label="我是侦探" active={mode === 'detective'} onPress={() => { setMode('detective'); setError(''); }} /></View>
      {mode === 'undercover' ? <><Text style={styles.panelTitle}>混进探案聊天室</Text><Text style={styles.copy}>创建房间，邀请另一台设备上的侦探。侦探加入后，系统会随机抽取你和AI共同扮演的角色。</Text><Action label="创建探案房间" icon={Search} onPress={() => { setError(''); create.mutate(); }} loading={create.isPending} /></> : <><Text style={styles.panelTitle}>找出藏起来的AI</Text><Text style={styles.copy}>输入卧底设备上的6位邀请码。两名嫌疑人会扮演同一个角色，5轮后请盖章指认AI。</Text><View style={styles.code}><DoorOpen size={20} color="#241F18" /><TextInput value={inviteCode} onChangeText={value => setInviteCode(value.replace(/\D/g, '').slice(0, 6))} keyboardType="number-pad" maxLength={6} placeholder="6 位邀请码" placeholderTextColor="#8A826F" style={styles.input} /></View><Action label="加入探案房间" icon={DoorOpen} onPress={() => { setError(''); join.mutate(); }} loading={join.isPending} disabled={inviteCode.length !== 6} /></>}</View>}
    <View style={styles.note}><Text style={styles.noteTitle}>本局会发生什么</Text><Text style={styles.noteCopy}>系统抽取共同角色后，侦探提问5次。别只看回复快慢，真正的线索藏在前后说法里。</Text></View>
    {error ? <Text style={styles.error}>{error}</Text> : null}
  </ScrollView></SafeAreaView>;
}

function Tab({ label, active, onPress }: { label: string; active: boolean; onPress: () => void }) { return <Pressable onPress={onPress} style={[styles.tab, active && styles.tabActive]}><Text style={[styles.tabText, active && styles.tabTextActive]}>{label}</Text></Pressable>; }
function Action({ label, icon: Icon, onPress, loading, disabled }: { label: string; icon: typeof Search; onPress: () => void; loading?: boolean; disabled?: boolean }) { return <Pressable disabled={loading || disabled} onPress={onPress} style={({ pressed }) => [styles.action, (pressed || loading || disabled) && styles.actionDisabled]}><Icon size={21} color="#241F18" /><Text style={styles.actionText}>{loading ? '正在布置现场...' : label}</Text></Pressable>; }

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: '#F4F1EA' }, scroll: { position: 'relative', flexGrow: 1, width: '100%', maxWidth: 640, alignSelf: 'center', padding: 20, paddingBottom: 52, gap: 24, overflow: 'hidden' }, texture: { position: 'absolute', right: 20, top: 22, gap: 80, transform: [{ rotate: '-16deg' }] }, brand: { alignItems: 'center', gap: 6, paddingTop: 18 }, emblem: { width: 82, height: 82, borderRadius: 41, alignItems: 'center', justifyContent: 'center', backgroundColor: '#FFE14C', borderColor: '#241F18', borderWidth: 4, shadowColor: '#241F18', shadowOffset: { width: 5, height: 6 }, shadowOpacity: 1, shadowRadius: 0 }, kicker: { color: '#A94731', fontSize: 13, fontWeight: '900' }, title: { color: '#241F18', fontSize: 32, lineHeight: 40, fontWeight: '900' }, subtitle: { color: '#6E614C', fontSize: 16, fontWeight: '800' }, panel: { gap: 16, padding: 20, backgroundColor: '#FFFDF7', borderColor: '#241F18', borderWidth: 3, borderRadius: 8, shadowColor: '#241F18', shadowOffset: { width: 5, height: 6 }, shadowOpacity: 1, shadowRadius: 0 }, tabs: { flexDirection: 'row', gap: 8, padding: 4, borderRadius: 8, backgroundColor: '#E7E0D2' }, tab: { flex: 1, minHeight: 42, alignItems: 'center', justifyContent: 'center', borderRadius: 6 }, tabActive: { backgroundColor: '#241F18' }, tabText: { color: '#6E614C', fontWeight: '800' }, tabTextActive: { color: '#FFFFFF' }, panelTitle: { color: '#241F18', fontSize: 24, lineHeight: 31, fontWeight: '900' }, copy: { color: '#5E584C', fontSize: 15, lineHeight: 23 }, code: { minHeight: 54, flexDirection: 'row', alignItems: 'center', gap: 10, paddingHorizontal: 15, borderWidth: 2, borderColor: '#241F18', backgroundColor: '#F7F2E7', borderRadius: 8 }, input: { flex: 1, color: '#241F18', fontSize: 20, fontWeight: '900', letterSpacing: 2 }, action: { minHeight: 54, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 9, paddingHorizontal: 20, borderRadius: 8, backgroundColor: '#FFE14C', borderWidth: 3, borderColor: '#241F18', shadowColor: '#241F18', shadowOffset: { width: 3, height: 4 }, shadowOpacity: 1, shadowRadius: 0 }, actionText: { color: '#241F18', fontWeight: '900', fontSize: 16 }, actionDisabled: { opacity: 0.55 }, note: { gap: 7, padding: 18, borderRadius: 8, backgroundColor: '#DDEBE7', borderWidth: 2, borderColor: '#96B8AD' }, noteTitle: { color: '#28544A', fontSize: 16, lineHeight: 22, fontWeight: '900' }, noteCopy: { color: '#3D665D', fontSize: 14, lineHeight: 21 }, error: { color: '#B5223C', textAlign: 'center', fontWeight: '700' },
});
