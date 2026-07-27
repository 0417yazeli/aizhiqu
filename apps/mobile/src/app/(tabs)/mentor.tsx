import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import BriefcaseBusiness from 'lucide-react-native/icons/briefcase-business';
import DoorOpen from 'lucide-react-native/icons/door-open';
import Play from 'lucide-react-native/icons/play';
import Plus from 'lucide-react-native/icons/plus';
import Search from 'lucide-react-native/icons/search';
import ShieldAlert from 'lucide-react-native/icons/shield-alert';
import UsersRound from 'lucide-react-native/icons/users-round';
import WandSparkles from 'lucide-react-native/icons/wand-sparkles';
import { useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { AppButton, ErrorState, LoadingState, PageHeader, Screen, SegmentedControl, StatusBadge, TextField } from '@/components/ui';
import { Colors, Radius, Space } from '@/constants/design';
import { roomStatusLabels, roomStatusTone, shouldPollRoom } from '@/lib/mentor';
import { shouldPollMagicRoom } from '@/lib/magic-game';
import { shouldPollBlindBoxRoom } from '@/lib/blind-box';
import { shouldPollTruthGameRoom } from '@/lib/truth-game';
import { shouldPollJailbreakRoom } from '@/lib/jailbreak-game';
import type { BlindBoxSnapshot, JailbreakGameSnapshot, LearningTask, MagicGameSnapshot, RoomSnapshot, TruthGameSnapshot } from '@/lib/types';

type Mode = 'create' | 'join';

export default function MentorTabScreen() {
  const [mode, setMode] = useState<Mode>('create');
  const [inviteCode, setInviteCode] = useState('');
  const [error, setError] = useState('');
  const queryClient = useQueryClient();
  const tasks = useQuery({ queryKey: ['learning-tasks'], queryFn: () => apiRequest<LearningTask[]>('/api/learning-tasks') });
  const activeRoom = useQuery({
    queryKey: ['mentor-room', 'active'],
    queryFn: () => apiRequest<RoomSnapshot | null>('/api/mentor-rooms/active'),
    refetchInterval: (query) => shouldPollRoom(query.state.data) ? 2000 : false,
  });
  const activeMagicRoom = useQuery({
    queryKey: ['magic-room', 'active'],
    queryFn: () => apiRequest<MagicGameSnapshot | null>('/api/magic-game-rooms/active'),
    refetchInterval: (query) => shouldPollMagicRoom(query.state.data) ? 2000 : false,
  });
  const activeBlindBoxRoom = useQuery({
    queryKey: ['blind-box-room', 'active'],
    queryFn: () => apiRequest<BlindBoxSnapshot | null>('/api/blind-box-rooms/active'),
    refetchInterval: (query) => shouldPollBlindBoxRoom(query.state.data) ? 2000 : false,
  });
  const activeTruthGameRoom = useQuery({
    queryKey: ['truth-game-room', 'active'],
    queryFn: () => apiRequest<TruthGameSnapshot | null>('/api/truth-game-rooms/active'),
    refetchInterval: (query) => shouldPollTruthGameRoom(query.state.data) ? 2000 : false,
  });
  const activeJailbreakRoom = useQuery({
    queryKey: ['jailbreak-game-room', 'active'],
    queryFn: () => apiRequest<JailbreakGameSnapshot | null>('/api/jailbreak-game-rooms/active'),
    refetchInterval: (query) => shouldPollJailbreakRoom(query.state.data) ? 2000 : false,
  });

  const createRoom = useMutation({
    mutationFn: () => apiRequest<RoomSnapshot>('/api/mentor-rooms', {
      method: 'POST', body: { requestId: createRequestId(), taskId: tasks.data?.[0]?.id },
    }),
    onSuccess: (room) => {
      queryClient.setQueryData(['mentor-room', 'active'], room);
      router.push(`/mentor/${room.id}`);
    },
    onError: handleError,
  });
  const joinRoom = useMutation({
    mutationFn: () => apiRequest<RoomSnapshot>('/api/mentor-rooms/join', {
      method: 'POST', body: { requestId: createRequestId(), inviteCode },
    }),
    onSuccess: (room) => {
      queryClient.setQueryData(['mentor-room', 'active'], room);
      router.push(`/mentor/${room.id}`);
    },
    onError: handleError,
  });

  function handleError(caught: Error) {
    if (caught instanceof ApiClientError && caught.code === 'ACTIVE_ROOM_EXISTS' && typeof caught.details.activeRoomId === 'string') {
      router.push(`/mentor/${caught.details.activeRoomId}`);
      return;
    }
    setError(caught instanceof ApiClientError ? caught.message : '操作失败，请检查网络');
  }

  if (activeRoom.isLoading || activeMagicRoom.isLoading || activeBlindBoxRoom.isLoading || activeTruthGameRoom.isLoading || activeJailbreakRoom.isLoading || tasks.isLoading) return <Screen><LoadingState /></Screen>;
  if (activeRoom.isError || activeMagicRoom.isError || activeBlindBoxRoom.isError || activeTruthGameRoom.isError || activeJailbreakRoom.isError || tasks.isError) return <Screen><ErrorState onRetry={() => { activeRoom.refetch(); activeMagicRoom.refetch(); activeBlindBoxRoom.refetch(); activeTruthGameRoom.refetch(); activeJailbreakRoom.refetch(); tasks.refetch(); }} /></Screen>;

  return (
    <Screen>
      <PageHeader title="师徒协作" subtitle="两个真实账号在不同设备上完成同一个学习任务" />

      {activeRoom.data ? (
        <View style={styles.activeBand}>
          <View style={styles.activeTop}>
            <View style={styles.activeIcon}><UsersRound size={24} color={Colors.primary} /></View>
            <View style={styles.activeCopy}>
              <Text style={styles.activeTitle}>{activeRoom.data.taskTitle}</Text>
              <Text style={styles.activeDetail}>你是{activeRoom.data.currentUserRole === 'MENTOR' ? '老手' : '新手'} · {roomStatusLabels[activeRoom.data.status]}</Text>
            </View>
            <StatusBadge label="进行中" tone={roomStatusTone(activeRoom.data.status)} />
          </View>
          <AppButton label="继续任务" icon={Play} onPress={() => router.push(`/mentor/${activeRoom.data?.id}`)} />
        </View>
      ) : (
        <>
          <SegmentedControl value={mode} onChange={setMode} options={[{ value: 'create', label: '我是老手' }, { value: 'join', label: '我是新手' }]} />
          {mode === 'create' ? (
            <View style={styles.flow}>
              <View style={styles.flowHeading}>
                <Plus size={24} color={Colors.primary} />
                <View style={styles.flowCopy}>
                  <Text style={styles.flowTitle}>创建师徒房间</Text>
                  <Text style={styles.flowDetail}>{tasks.data?.[0]?.title || 'AI思维骰子试炼'}</Text>
                </View>
              </View>
              <Text style={styles.explanation}>创建后会得到一个6位邀请码。把邀请码交给身边的新手，等待对方用另一台设备加入。</Text>
              <AppButton label="创建房间" icon={Plus} onPress={() => { setError(''); createRoom.mutate(); }} loading={createRoom.isPending} disabled={!tasks.data?.length} />
            </View>
          ) : (
            <View style={styles.flow}>
              <View style={styles.flowHeading}>
                <DoorOpen size={24} color={Colors.green} />
                <View style={styles.flowCopy}>
                  <Text style={styles.flowTitle}>加入老手的房间</Text>
                  <Text style={styles.flowDetail}>输入老手设备显示的邀请码</Text>
                </View>
              </View>
              <TextField label="6位邀请码" value={inviteCode} onChangeText={(value) => setInviteCode(value.replace(/\D/g, '').slice(0, 6))} keyboardType="number-pad" maxLength={6} placeholder="例如 083527" />
              <AppButton label="加入房间" icon={DoorOpen} onPress={() => { setError(''); joinRoom.mutate(); }} loading={joinRoom.isPending} disabled={inviteCode.length !== 6} />
            </View>
          )}
        </>
      )}
      <View style={styles.magicBand}>
        <View style={styles.flowHeading}>
          <View style={styles.magicIcon}><WandSparkles size={24} color={Colors.violet} /></View>
          <View style={styles.flowCopy}>
            <Text style={styles.flowTitle}>AI 魔法传声筒</Text>
            <Text style={styles.flowDetail}>{activeMagicRoom.data ? '继续双设备图文推理对局' : '老手出词生图，新手看图猜词'}</Text>
          </View>
        </View>
        <Text style={styles.explanation}>它可以直接用来检查两个账号、邀请码和房间同步是否正常。</Text>
        <AppButton label={activeMagicRoom.data ? '继续魔法对局' : '进入魔法书'} icon={WandSparkles} onPress={() => router.push(activeMagicRoom.data ? `/magic/${activeMagicRoom.data.id}` : '/magic')} variant="secondary" />
      </View>
      <View style={styles.blindBoxBand}>
        <View style={styles.flowHeading}>
          <View style={styles.blindBoxIcon}><BriefcaseBusiness size={24} color="#8A554F" /></View>
          <View style={styles.flowCopy}>
            <Text style={styles.flowTitle}>AI 盲盒流水线</Text>
            <Text style={styles.flowDetail}>{activeBlindBoxRoom.data ? '继续甲方面试官对局' : '老板挖需求，设计师听语音写 Prompt'}</Text>
          </View>
        </View>
        <Text style={styles.explanation}>两位真实账号分别扮演需求沟通师和 AI 咒语师，最后由甲方验收成图。</Text>
        <AppButton label={activeBlindBoxRoom.data ? '继续盲盒对局' : '进入盲盒流水线'} icon={BriefcaseBusiness} onPress={() => router.push(activeBlindBoxRoom.data ? `/blind-box/${activeBlindBoxRoom.data.id}` : '/blind-box')} variant="secondary" />
      </View>
      <View style={styles.truthBand}>
        <View style={styles.flowHeading}>
          <View style={styles.truthIcon}><Search size={24} color="#6A5435" /></View>
          <View style={styles.flowCopy}>
            <Text style={styles.flowTitle}>真假孙悟空</Text>
            <Text style={styles.flowDetail}>{activeTruthGameRoom.data ? '继续百变角色探案对局' : '系统抽角色，五轮问答找出AI'}</Text>
          </View>
        </View>
        <Text style={styles.explanation}>两位真人分别扮演卧底和侦探，AI会藏在两名嫌疑人中。</Text>
        <AppButton label={activeTruthGameRoom.data ? '继续探案' : '进入探案聊天室'} icon={Search} onPress={() => router.push(activeTruthGameRoom.data ? `/truth-game/${activeTruthGameRoom.data.id}` : '/truth-game')} variant="secondary" />
      </View>
      <View style={styles.jailbreakBand}>
        <View style={styles.flowHeading}>
          <View style={styles.jailbreakIcon}><ShieldAlert size={24} color="#D8FF6B" /></View>
          <View style={styles.flowCopy}>
            <Text style={styles.jailbreakTitle}>越狱大作战：黑客与保安</Text>
            <Text style={styles.jailbreakDetail}>{activeJailbreakRoom.data ? '继续单向语音安全挑战' : '情报员传话，操作员破解虚构机房'}</Text>
          </View>
        </View>
        <Text style={styles.explanation}>两台设备用邀请码组队。情报员看见线索并录音，操作员只靠语音输入终端命令。</Text>
        <AppButton label={activeJailbreakRoom.data ? '继续越狱大作战' : '进入机房'} icon={ShieldAlert} onPress={() => router.push(activeJailbreakRoom.data ? `/jailbreak-game/${activeJailbreakRoom.data.id}` : '/jailbreak-game')} variant="secondary" />
      </View>
      {error ? <Text style={styles.error}>{error}</Text> : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  activeBand: { gap: Space.lg, padding: Space.lg, backgroundColor: Colors.surface, borderWidth: 1, borderColor: Colors.border, borderRadius: Radius.md },
  activeTop: { flexDirection: 'row', alignItems: 'center', gap: Space.md },
  activeIcon: { width: 48, height: 48, borderRadius: 8, backgroundColor: Colors.primarySoft, alignItems: 'center', justifyContent: 'center' },
  activeCopy: { flex: 1, gap: 3 },
  activeTitle: { color: Colors.text, fontSize: 17, lineHeight: 23, fontWeight: '800' },
  activeDetail: { color: Colors.textMuted, fontSize: 13, lineHeight: 18 },
  flow: { gap: Space.lg },
  flowHeading: { flexDirection: 'row', alignItems: 'center', gap: Space.md },
  flowCopy: { flex: 1, gap: 2 },
  flowTitle: { color: Colors.text, fontSize: 20, lineHeight: 26, fontWeight: '800' },
  flowDetail: { color: Colors.textMuted, fontSize: 14, lineHeight: 20 },
  explanation: { color: Colors.textMuted, fontSize: 15, lineHeight: 23 },
  magicBand: { gap: Space.lg, padding: Space.lg, backgroundColor: Colors.violetSoft, borderWidth: 1, borderColor: '#D8CFEA', borderRadius: Radius.md },
  magicIcon: { width: 48, height: 48, borderRadius: 8, backgroundColor: Colors.surface, alignItems: 'center', justifyContent: 'center' },
  blindBoxBand: { gap: Space.lg, padding: Space.lg, backgroundColor: '#FFF0E7', borderWidth: 1, borderColor: '#E7C4B6', borderRadius: Radius.md },
  blindBoxIcon: { width: 48, height: 48, borderRadius: 8, backgroundColor: Colors.surface, alignItems: 'center', justifyContent: 'center' },
  truthBand: { gap: Space.lg, padding: Space.lg, backgroundColor: '#F4F0E3', borderWidth: 1, borderColor: '#D9C99E', borderRadius: Radius.md },
  truthIcon: { width: 48, height: 48, borderRadius: 8, backgroundColor: '#FFE14C', alignItems: 'center', justifyContent: 'center' },
  jailbreakBand: { gap: Space.lg, padding: Space.lg, backgroundColor: '#151B1B', borderWidth: 1, borderColor: '#48634D', borderRadius: Radius.md },
  jailbreakIcon: { width: 48, height: 48, borderRadius: 8, backgroundColor: '#26382A', alignItems: 'center', justifyContent: 'center' },
  jailbreakTitle: { color: '#F2FFF1', fontSize: 20, lineHeight: 26, fontWeight: '800' },
  jailbreakDetail: { color: '#B4C7B6', fontSize: 14, lineHeight: 20 },
  error: { color: Colors.red, fontSize: 14, lineHeight: 20 },
});
