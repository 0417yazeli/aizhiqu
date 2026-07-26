import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import DoorOpen from 'lucide-react-native/icons/door-open';
import KeyRound from 'lucide-react-native/icons/key-round';
import Sparkles from 'lucide-react-native/icons/sparkles';
import WandSparkles from 'lucide-react-native/icons/wand-sparkles';
import { useState } from 'react';
import { Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { shouldPollMagicRoom } from '@/lib/magic-game';
import type { MagicGameSnapshot } from '@/lib/types';

type LobbyMode = 'mentor' | 'novice';

export default function MagicLobbyScreen() {
  const [mode, setMode] = useState<LobbyMode>('mentor');
  const [inviteCode, setInviteCode] = useState('');
  const [error, setError] = useState('');
  const queryClient = useQueryClient();
  const active = useQuery({
    queryKey: ['magic-room', 'active'],
    queryFn: () => apiRequest<MagicGameSnapshot | null>('/api/magic-game-rooms/active'),
    refetchInterval: (query) => shouldPollMagicRoom(query.state.data) ? 2000 : false,
  });
  const create = useMutation({
    mutationFn: () => apiRequest<MagicGameSnapshot>('/api/magic-game-rooms', { method: 'POST', body: { requestId: createRequestId() } }),
    onSuccess: openRoom,
    onError: showError,
  });
  const join = useMutation({
    mutationFn: () => apiRequest<MagicGameSnapshot>('/api/magic-game-rooms/join', { method: 'POST', body: { requestId: createRequestId(), inviteCode } }),
    onSuccess: openRoom,
    onError: showError,
  });

  function openRoom(room: MagicGameSnapshot) {
    queryClient.setQueryData(['magic-room', 'active'], room);
    router.replace(`/magic/${room.id}`);
  }

  function showError(caught: Error) {
    if (caught instanceof ApiClientError && caught.code === 'ACTIVE_MAGIC_ROOM_EXISTS' && typeof caught.details.activeRoomId === 'string') {
      router.replace(`/magic/${caught.details.activeRoomId}`);
      return;
    }
    setError(caught instanceof ApiClientError ? caught.message : '魔法连接失败，请检查网络后重试');
  }

  return (
    <SafeAreaView style={styles.safe}>
      <ScrollView contentContainerStyle={styles.scroll} showsVerticalScrollIndicator={false} keyboardShouldPersistTaps="handled">
        <View style={styles.stars}><Sparkles size={24} color="#FFD66B" /><Sparkles size={14} color="#CBB9FF" /></View>
        <View style={styles.brand}>
          <View style={styles.emblem}><WandSparkles size={38} color="#2B164D" /></View>
          <Text style={styles.kicker}>双设备验收小游戏</Text>
          <Text style={styles.title}>AI 魔法传声筒</Text>
          <Text style={styles.subtitle}>用一局图文推理，检查老手、新手、邀请码和同步是否都能正常工作</Text>
        </View>

        {active.isLoading ? <Text style={styles.loading}>正在翻找你的魔法书...</Text> : active.data ? (
          <View style={styles.bookPanel}>
            <Text style={styles.bookEyebrow}>未完成的魔法对局</Text>
            <Text style={styles.bookTitle}>继续刚才的传声筒</Text>
            <MagicButton label="继续对局" icon={WandSparkles} onPress={() => router.push(`/magic/${active.data?.id}`)} />
          </View>
        ) : (
          <View style={styles.bookPanel}>
            <View style={styles.tabs}>
              <RoleTab label="我是老手" active={mode === 'mentor'} onPress={() => { setMode('mentor'); setError(''); }} />
              <RoleTab label="我是新手" active={mode === 'novice'} onPress={() => { setMode('novice'); setError(''); }} />
            </View>
            {mode === 'mentor' ? (
              <>
                <Text style={styles.bookEyebrow}>第一台设备</Text>
                <Text style={styles.bookTitle}>翻开魔法书</Text>
                <Text style={styles.bookCopy}>创建后把 6 位邀请码交给另一台设备上的新手。加入后，只有你能先出题施法。</Text>
                <MagicButton label="翻开魔法书" icon={WandSparkles} onPress={() => { setError(''); create.mutate(); }} loading={create.isPending} />
              </>
            ) : (
              <>
                <Text style={styles.bookEyebrow}>第二台设备</Text>
                <Text style={styles.bookTitle}>输入魔法邀请码</Text>
                <Text style={styles.bookCopy}>新手加入后会收到老手封印的图片，并用自己的词条进行反推。</Text>
                <View style={styles.codeField}>
                  <KeyRound size={20} color="#D7A72C" />
                  <TextInput
                    value={inviteCode}
                    onChangeText={(value) => setInviteCode(value.replace(/\D/g, '').slice(0, 6))}
                    keyboardType="number-pad"
                    maxLength={6}
                    placeholder="6 位邀请码"
                    placeholderTextColor="#A99BC4"
                    style={styles.codeInput}
                  />
                </View>
                <MagicButton label="进入魔法书" icon={DoorOpen} onPress={() => { setError(''); join.mutate(); }} loading={join.isPending} disabled={inviteCode.length !== 6} />
              </>
            )}
            {error ? <Text style={styles.error}>{error}</Text> : null}
          </View>
        )}

        <View style={styles.howTo}>
          <Text style={styles.howToTitle}>两账号自检顺序</Text>
          <Text style={styles.howToText}>1. 两个浏览器窗口或两台设备分别登录不同账号</Text>
          <Text style={styles.howToText}>2. 老手创建房间，把邀请码输入新手设备</Text>
          <Text style={styles.howToText}>3. 老手出词，新手猜词；两端都出现评级书即代表同步通过</Text>
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

function RoleTab({ label, active, onPress }: { label: string; active: boolean; onPress: () => void }) {
  return <Pressable onPress={onPress} style={[styles.roleTab, active && styles.roleTabActive]}><Text style={[styles.roleTabText, active && styles.roleTabTextActive]}>{label}</Text></Pressable>;
}

export function MagicButton({ label, icon: Icon, onPress, loading, disabled }: { label: string; icon: typeof WandSparkles; onPress: () => void; loading?: boolean; disabled?: boolean }) {
  return <Pressable disabled={disabled || loading} onPress={onPress} style={({ pressed }) => [styles.magicButton, (disabled || loading) && styles.magicButtonDisabled, pressed && !(disabled || loading) && styles.magicButtonPressed]}>
    <Icon size={20} color="#2B164D" />
    <Text style={styles.magicButtonText}>{loading ? '魔法施放中...' : label}</Text>
  </Pressable>;
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: '#2B164D' },
  scroll: { flexGrow: 1, width: '100%', maxWidth: 720, alignSelf: 'center', padding: 20, paddingBottom: 48, gap: 24 },
  stars: { flexDirection: 'row', justifyContent: 'space-between', paddingHorizontal: 16, paddingTop: 8 },
  brand: { alignItems: 'center', gap: 8 },
  emblem: { width: 76, height: 76, borderRadius: 38, backgroundColor: '#FFD66B', borderWidth: 4, borderColor: '#FFF0B4', alignItems: 'center', justifyContent: 'center' },
  kicker: { color: '#D8CBFF', fontSize: 13, lineHeight: 18, fontWeight: '700' },
  title: { color: '#FFF8E5', fontSize: 32, lineHeight: 40, fontWeight: '900', textAlign: 'center' },
  subtitle: { maxWidth: 430, color: '#D8CBFF', fontSize: 15, lineHeight: 23, textAlign: 'center' },
  loading: { color: '#FFF8E5', textAlign: 'center', padding: 28 },
  bookPanel: { gap: 16, padding: 20, borderRadius: 8, backgroundColor: '#FFF8E5', borderWidth: 3, borderColor: '#D7A72C', shadowColor: '#120522', shadowOpacity: 0.38, shadowRadius: 10, elevation: 8 },
  tabs: { flexDirection: 'row', gap: 8, padding: 4, borderRadius: 999, backgroundColor: '#E9DDC0' },
  roleTab: { flex: 1, minHeight: 40, alignItems: 'center', justifyContent: 'center', borderRadius: 999, paddingHorizontal: 12 },
  roleTabActive: { backgroundColor: '#2B164D' },
  roleTabText: { color: '#705E83', fontSize: 14, fontWeight: '800' },
  roleTabTextActive: { color: '#FFF8E5' },
  bookEyebrow: { color: '#8A6420', fontSize: 13, lineHeight: 18, fontWeight: '800' },
  bookTitle: { color: '#2B164D', fontSize: 24, lineHeight: 31, fontWeight: '900' },
  bookCopy: { color: '#5C4A6D', fontSize: 15, lineHeight: 23 },
  codeField: { minHeight: 54, flexDirection: 'row', alignItems: 'center', gap: 10, paddingHorizontal: 16, borderWidth: 2, borderColor: '#D7A72C', borderRadius: 8, backgroundColor: '#FFFDF7' },
  codeInput: { flex: 1, color: '#2B164D', fontSize: 20, letterSpacing: 3, fontWeight: '800' },
  magicButton: { minHeight: 52, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 9, paddingHorizontal: 18, borderRadius: 999, backgroundColor: '#FFD66B', borderWidth: 2, borderColor: '#B77D09' },
  magicButtonPressed: { opacity: 0.82, transform: [{ scale: 0.99 }] },
  magicButtonDisabled: { opacity: 0.48 },
  magicButtonText: { color: '#2B164D', fontSize: 16, lineHeight: 21, fontWeight: '900' },
  error: { color: '#B5223C', fontSize: 14, lineHeight: 20, fontWeight: '700' },
  howTo: { gap: 7, padding: 18, borderRadius: 8, backgroundColor: '#3A2163', borderWidth: 1, borderColor: '#70569F' },
  howToTitle: { color: '#FFD66B', fontSize: 16, lineHeight: 22, fontWeight: '900' },
  howToText: { color: '#E0D5FF', fontSize: 14, lineHeight: 21 },
});
