import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import BriefcaseBusiness from 'lucide-react-native/icons/briefcase-business';
import DoorOpen from 'lucide-react-native/icons/door-open';
import Sparkles from 'lucide-react-native/icons/sparkles';
import { useState } from 'react';
import { Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { blindBoxStatusLabels, shouldPollBlindBoxRoom } from '@/lib/blind-box';
import type { BlindBoxSnapshot } from '@/lib/types';

type Mode = 'boss' | 'designer';
type TaskMode = 'SEED' | 'AI';

export default function BlindBoxLobbyScreen() {
  const [mode, setMode] = useState<Mode>('boss');
  const [taskMode, setTaskMode] = useState<TaskMode>('SEED');
  const [inviteCode, setInviteCode] = useState('');
  const [error, setError] = useState('');
  const client = useQueryClient();
  const active = useQuery({ queryKey: ['blind-box-room', 'active'], queryFn: () => apiRequest<BlindBoxSnapshot | null>('/api/blind-box-rooms/active'), refetchInterval: query => shouldPollBlindBoxRoom(query.state.data) ? 2000 : false });
  const create = useMutation({ mutationFn: () => apiRequest<BlindBoxSnapshot>('/api/blind-box-rooms', { method: 'POST', body: { requestId: createRequestId(), taskMode } }), onSuccess: open, onError: report });
  const join = useMutation({ mutationFn: () => apiRequest<BlindBoxSnapshot>('/api/blind-box-rooms/join', { method: 'POST', body: { requestId: createRequestId(), inviteCode } }), onSuccess: open, onError: report });
  function open(room: BlindBoxSnapshot) { client.setQueryData(['blind-box-room', 'active'], room); router.replace(`/blind-box/${room.id}`); }
  function report(caught: Error) { if (caught instanceof ApiClientError && caught.code === 'ACTIVE_BLIND_BOX_ROOM_EXISTS' && typeof caught.details.activeRoomId === 'string') { router.replace(`/blind-box/${caught.details.activeRoomId}`); return; } setError(caught instanceof ApiClientError ? caught.message : '连接盲盒流水线失败'); }

  return <SafeAreaView style={styles.safe}><ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
    <View style={styles.brand}><View style={styles.logo}><BriefcaseBusiness size={38} color="#1D2129" /></View><Text style={styles.kicker}>双设备 AI 沟通游戏</Text><Text style={styles.title}>AI 盲盒流水线</Text><Text style={styles.subtitle}>甲方面试官</Text></View>
    {active.data ? <View style={styles.panel}><Text style={styles.panelTitle}>继续上一单</Text><Text style={styles.copy}>{blindBoxStatusLabels[active.data.status]}</Text><Action label="继续对局" icon={Sparkles} onPress={() => router.push(`/blind-box/${active.data?.id}`)} /></View> : <View style={styles.panel}>
      <View style={styles.tabs}><Tab label="成立工作室" active={mode === 'boss'} onPress={() => { setMode('boss'); setError(''); }} /><Tab label="去打工" active={mode === 'designer'} onPress={() => { setMode('designer'); setError(''); }} /></View>
      {mode === 'boss' ? <><Text style={styles.panelTitle}>我是老板</Text><Text style={styles.copy}>开一间工作室，和另一台设备上的设计师完成一张甲方盲盒单。</Text><View style={styles.modeRow}><ModeChip label="内置任务池" active={taskMode === 'SEED'} onPress={() => setTaskMode('SEED')} /><ModeChip label="AI 即兴出题" active={taskMode === 'AI'} onPress={() => setTaskMode('AI')} /></View><Action label="成立工作室" icon={BriefcaseBusiness} onPress={() => { setError(''); create.mutate(); }} loading={create.isPending} /></> : <><Text style={styles.panelTitle}>我是设计师</Text><Text style={styles.copy}>输入老板显示的 6 位邀请码，接收需求并写出 Prompt。</Text><View style={styles.code}><DoorOpen size={20} color="#1D2129" /><TextInput value={inviteCode} onChangeText={value => setInviteCode(value.replace(/\D/g, '').slice(0, 6))} keyboardType="number-pad" maxLength={6} placeholder="6 位邀请码" placeholderTextColor="#8B8478" style={styles.input} /></View><Action label="加入工作室" icon={DoorOpen} onPress={() => { setError(''); join.mutate(); }} loading={join.isPending} disabled={inviteCode.length !== 6} /></>}</View>}
    {error ? <Text style={styles.error}>{error}</Text> : null}
  </ScrollView></SafeAreaView>;
}

function Tab({ label, active, onPress }: { label: string; active: boolean; onPress: () => void }) { return <Pressable onPress={onPress} style={[styles.tab, active && styles.tabActive]}><Text style={[styles.tabText, active && styles.tabTextActive]}>{label}</Text></Pressable>; }
function ModeChip({ label, active, onPress }: { label: string; active: boolean; onPress: () => void }) { return <Pressable onPress={onPress} style={[styles.chip, active && styles.chipActive]}><Text style={styles.chipText}>{label}</Text></Pressable>; }
function Action({ label, icon: Icon, onPress, loading, disabled }: { label: string; icon: typeof Sparkles; onPress: () => void; loading?: boolean; disabled?: boolean }) { return <Pressable disabled={loading || disabled} onPress={onPress} style={({ pressed }) => [styles.action, (pressed || loading || disabled) && styles.disabled]}><Icon size={21} color="#1D2129" /><Text style={styles.actionText}>{loading ? '盲盒准备中...' : label}</Text></Pressable>; }

const styles = StyleSheet.create({ safe: { flex: 1, backgroundColor: '#FFF8E7' }, scroll: { flexGrow: 1, width: '100%', maxWidth: 640, alignSelf: 'center', padding: 20, paddingBottom: 52, gap: 24 }, brand: { alignItems: 'center', gap: 6, paddingTop: 18 }, logo: { width: 82, height: 82, borderRadius: 41, alignItems: 'center', justifyContent: 'center', backgroundColor: '#E69A9A', borderColor: '#1D2129', borderWidth: 4, shadowColor: '#1D2129', shadowOffset: { width: 5, height: 6 }, shadowOpacity: 1, shadowRadius: 0 }, kicker: { color: '#358B53', fontSize: 13, fontWeight: '900' }, title: { color: '#1D2129', fontSize: 32, lineHeight: 40, fontWeight: '900' }, subtitle: { color: '#8A554F', fontSize: 16, fontWeight: '800' }, panel: { gap: 16, padding: 20, backgroundColor: '#FFFFFF', borderColor: '#1D2129', borderWidth: 3, borderRadius: 8, shadowColor: '#1D2129', shadowOffset: { width: 5, height: 6 }, shadowOpacity: 1, shadowRadius: 0 }, tabs: { flexDirection: 'row', gap: 8, padding: 4, borderRadius: 999, backgroundColor: '#F2DFCD' }, tab: { flex: 1, minHeight: 42, alignItems: 'center', justifyContent: 'center', borderRadius: 999 }, tabActive: { backgroundColor: '#358B53' }, tabText: { color: '#6D665B', fontWeight: '800' }, tabTextActive: { color: '#FFFFFF' }, panelTitle: { color: '#1D2129', fontSize: 24, fontWeight: '900' }, copy: { color: '#5C594F', fontSize: 15, lineHeight: 23 }, modeRow: { flexDirection: 'row', gap: 8, flexWrap: 'wrap' }, chip: { minHeight: 38, paddingHorizontal: 13, alignItems: 'center', justifyContent: 'center', borderRadius: 999, borderWidth: 2, borderColor: '#1D2129', backgroundColor: '#FFF8E7' }, chipActive: { backgroundColor: '#E69A9A' }, chipText: { color: '#1D2129', fontWeight: '800', fontSize: 13 }, code: { minHeight: 54, flexDirection: 'row', alignItems: 'center', gap: 10, paddingHorizontal: 15, borderWidth: 2, borderColor: '#1D2129', backgroundColor: '#FFF8E7', borderRadius: 8 }, input: { flex: 1, color: '#1D2129', fontSize: 20, fontWeight: '900', letterSpacing: 2 }, action: { minHeight: 54, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 9, paddingHorizontal: 20, borderRadius: 999, backgroundColor: '#FFD66B', borderWidth: 3, borderColor: '#1D2129', shadowColor: '#1D2129', shadowOffset: { width: 3, height: 4 }, shadowOpacity: 1, shadowRadius: 0 }, actionText: { color: '#1D2129', fontWeight: '900', fontSize: 16 }, disabled: { opacity: 0.55 }, error: { color: '#B5223C', textAlign: 'center', fontWeight: '700' } });
