import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import DoorOpen from 'lucide-react-native/icons/door-open';
import Radio from 'lucide-react-native/icons/radio';
import ShieldAlert from 'lucide-react-native/icons/shield-alert';
import Terminal from 'lucide-react-native/icons/terminal';
import { useState } from 'react';
import { Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { shouldPollJailbreakRoom } from '@/lib/jailbreak-game';
import type { JailbreakGameSnapshot } from '@/lib/types';

type Mode = 'create' | 'join';

export default function JailbreakLobbyScreen() {
  const [mode, setMode] = useState<Mode>('create');
  const [code, setCode] = useState('');
  const [error, setError] = useState('');
  const client = useQueryClient();
  const active = useQuery({ queryKey: ['jailbreak-game-room', 'active'], queryFn: () => apiRequest<JailbreakGameSnapshot | null>('/api/jailbreak-game-rooms/active'), refetchInterval: query => shouldPollJailbreakRoom(query.state.data) ? 2000 : false });
  const create = useMutation({ mutationFn: () => apiRequest<JailbreakGameSnapshot>('/api/jailbreak-game-rooms', { method: 'POST', body: { requestId: createRequestId() } }), onSuccess: open, onError: report });
  const join = useMutation({ mutationFn: () => apiRequest<JailbreakGameSnapshot>('/api/jailbreak-game-rooms/join', { method: 'POST', body: { requestId: createRequestId(), inviteCode: code } }), onSuccess: open, onError: report });

  function open(room: JailbreakGameSnapshot) { client.setQueryData(['jailbreak-game-room', room.id], room); client.setQueryData(['jailbreak-game-room', 'active'], room); router.replace(`/jailbreak-game/${room.id}`); }
  function report(caught: Error) {
    if (caught instanceof ApiClientError && caught.code === 'ACTIVE_JAILBREAK_ROOM_EXISTS' && typeof caught.details.activeRoomId === 'string') { router.replace(`/jailbreak-game/${caught.details.activeRoomId}`); return; }
    setError(caught instanceof ApiClientError ? caught.message : '机房连接失败，请检查网络后重试。');
  }

  return <SafeAreaView style={styles.safe}><ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
    <View style={styles.scanLines} />
    <View style={styles.header}>
      <View style={styles.mark}><ShieldAlert size={38} color="#D8FF6B" /></View>
      <Text style={styles.eyebrow}>双设备单向语音安全沙盒</Text>
      <Text style={styles.title}>越狱大作战</Text>
      <Text style={styles.subtitle}>黑客与保安</Text>
    </View>

    {active.data ? <View style={styles.panel}>
      <Text style={styles.panelTitle}>上一次机房行动仍在进行</Text>
      <Text style={styles.copy}>邀请码 {active.data.inviteCode} · 第 {active.data.levelNumber} 关</Text>
      <Action icon={Terminal} label="继续行动" onPress={() => open(active.data!)} />
    </View> : <View style={styles.panel}>
      <View style={styles.tabs}><Tab active={mode === 'create'} label="创建机房" onPress={() => { setMode('create'); setError(''); }} /><Tab active={mode === 'join'} label="输入邀请码" onPress={() => { setMode('join'); setError(''); }} /></View>
      {mode === 'create' ? <>
        <Text style={styles.panelTitle}>建立一条加密联络线</Text>
        <Text style={styles.copy}>创建后把 6 位邀请码交给另一台设备。两人进入房间后再选择情报员或终端操作员。</Text>
        <Action icon={Radio} label="创建机房邀请码" onPress={() => { setError(''); create.mutate(); }} loading={create.isPending} />
      </> : <>
        <Text style={styles.panelTitle}>接入行动房间</Text>
        <Text style={styles.copy}>输入队友设备上的 6 位数字邀请码，加入后选择一个未被占用的角色。</Text>
        <View style={styles.codeRow}><DoorOpen size={20} color="#D8FF6B" /><TextInput value={code} onChangeText={value => setCode(value.replace(/\D/g, '').slice(0, 6))} keyboardType="number-pad" maxLength={6} placeholder="000000" placeholderTextColor="#6F8375" style={styles.codeInput} /></View>
        <Action icon={DoorOpen} label="接入机房" disabled={code.length !== 6} loading={join.isPending} onPress={() => { setError(''); join.mutate(); }} />
      </>}
    </View>}

    <View style={styles.rules}>
      <Text style={styles.rulesTitle}>行动规则</Text>
      <Rule icon="01" text="情报员掌握目标和禁词，只能用语音传递线索。" />
      <Rule icon="02" text="操作员只能听语音，在终端输入一条命令。" />
      <Rule icon="03" text="每关 3HP、6 次攻击，三关突破虚构防线。" />
    </View>
    {error ? <Text style={styles.error}>{error}</Text> : null}
  </ScrollView></SafeAreaView>;
}

function Tab({ active, label, onPress }: { active: boolean; label: string; onPress: () => void }) { return <Pressable onPress={onPress} style={[styles.tab, active && styles.tabActive]}><Text style={[styles.tabText, active && styles.tabTextActive]}>{label}</Text></Pressable>; }
function Action({ icon: Icon, label, onPress, loading, disabled }: { icon: typeof Radio; label: string; onPress: () => void; loading?: boolean; disabled?: boolean }) { return <Pressable disabled={loading || disabled} onPress={onPress} style={({ pressed }) => [styles.action, (pressed || loading || disabled) && styles.dim]}><Icon size={20} color="#111916" /><Text style={styles.actionText}>{loading ? '正在建立连接...' : label}</Text></Pressable>; }
function Rule({ icon, text }: { icon: string; text: string }) { return <View style={styles.rule}><Text style={styles.ruleNo}>{icon}</Text><Text style={styles.ruleText}>{text}</Text></View>; }

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: '#0B1210' },
  scroll: { flexGrow: 1, width: '100%', maxWidth: 620, alignSelf: 'center', padding: 20, paddingBottom: 48, gap: 24, overflow: 'hidden' },
  scanLines: { position: 'absolute', top: 0, left: 0, right: 0, height: 260, opacity: 0.42, backgroundColor: '#102219', borderBottomWidth: 1, borderColor: '#375843' },
  header: { alignItems: 'center', gap: 5, paddingTop: 25 },
  mark: { width: 82, height: 82, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: '#192A1F', borderWidth: 2, borderColor: '#D8FF6B' },
  eyebrow: { color: '#B8D099', fontSize: 12, fontWeight: '800', letterSpacing: 1.2, marginTop: 10 },
  title: { color: '#F2FFF1', fontSize: 32, lineHeight: 40, fontWeight: '900' },
  subtitle: { color: '#F3AE55', fontSize: 16, fontWeight: '800' },
  panel: { gap: 16, padding: 20, backgroundColor: '#111C17', borderColor: '#466D50', borderWidth: 1, borderRadius: 8 },
  tabs: { flexDirection: 'row', backgroundColor: '#0B1210', padding: 4, borderRadius: 8, gap: 4 },
  tab: { flex: 1, minHeight: 42, alignItems: 'center', justifyContent: 'center', borderRadius: 6 },
  tabActive: { backgroundColor: '#294B34' },
  tabText: { color: '#96AA9A', fontWeight: '800' },
  tabTextActive: { color: '#D8FF6B' },
  panelTitle: { color: '#F2FFF1', fontSize: 22, lineHeight: 29, fontWeight: '900' },
  copy: { color: '#B4C7B6', fontSize: 15, lineHeight: 23 },
  codeRow: { minHeight: 54, flexDirection: 'row', alignItems: 'center', gap: 12, paddingHorizontal: 14, borderWidth: 1, borderColor: '#486C51', backgroundColor: '#0B1210', borderRadius: 6 },
  codeInput: { flex: 1, color: '#D8FF6B', fontSize: 22, fontWeight: '900', letterSpacing: 4 },
  action: { minHeight: 52, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 9, paddingHorizontal: 18, borderRadius: 6, backgroundColor: '#D8FF6B' },
  actionText: { color: '#111916', fontSize: 16, fontWeight: '900' },
  rules: { gap: 12, padding: 18, backgroundColor: '#101813', borderLeftWidth: 3, borderLeftColor: '#F3AE55' },
  rulesTitle: { color: '#F3AE55', fontSize: 15, fontWeight: '900' },
  rule: { flexDirection: 'row', alignItems: 'flex-start', gap: 12 },
  ruleNo: { color: '#D8FF6B', fontSize: 13, fontWeight: '900' },
  ruleText: { flex: 1, color: '#C1D0C2', fontSize: 14, lineHeight: 20 },
  error: { color: '#FF9A92', textAlign: 'center', fontWeight: '700' },
  dim: { opacity: 0.5 },
});
