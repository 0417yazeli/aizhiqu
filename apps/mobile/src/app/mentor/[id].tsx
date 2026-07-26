import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { router, useLocalSearchParams } from 'expo-router';
import BadgeCheck from 'lucide-react-native/icons/badge-check';
import CheckSquare2 from 'lucide-react-native/icons/square-check-big';
import Clock3 from 'lucide-react-native/icons/clock-3';
import Dices from 'lucide-react-native/icons/dices';
import RefreshCw from 'lucide-react-native/icons/refresh-cw';
import Send from 'lucide-react-native/icons/send';
import Square from 'lucide-react-native/icons/square';
import UserRoundCheck from 'lucide-react-native/icons/user-round-check';
import UsersRound from 'lucide-react-native/icons/users-round';
import X from 'lucide-react-native/icons/x';
import { useMemo, useRef, useState } from 'react';
import { Alert, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';

import { AppButton, ErrorState, LoadingState, Screen, StatusBadge, TextField } from '@/components/ui';
import { Colors, Radius, Space } from '@/constants/design';
import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { roomStatusLabels, roomStatusTone, shouldPollRoom } from '@/lib/mentor';
import type { LearningTask, RoomSnapshot } from '@/lib/types';

type DiceSelection = {
  roleItem: string;
  sceneItem: string;
  toneItem: string;
  requirementItem: string;
};

export default function MentorRoomScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const queryClient = useQueryClient();
  const room = useQuery({
    queryKey: ['mentor-room', id],
    enabled: !!id,
    queryFn: () => apiRequest<RoomSnapshot>(`/api/mentor-rooms/${id}`),
    refetchInterval: (query) => shouldPollRoom(query.state.data) ? 2000 : false,
  });
  const tasks = useQuery({ queryKey: ['learning-tasks'], queryFn: () => apiRequest<LearningTask[]>('/api/learning-tasks') });
  const currentTask = tasks.data?.find((task) => task.id === room.data?.taskId);

  const cancelRoom = useMutation({
    mutationFn: () => apiRequest<RoomSnapshot>(`/api/mentor-rooms/${id}`, { method: 'DELETE' }),
    onSuccess: (snapshot) => {
      queryClient.setQueryData(['mentor-room', id], snapshot);
      queryClient.setQueryData(['mentor-room', 'active'], null);
      router.replace('/(tabs)/mentor');
    },
  });

  if (room.isLoading || tasks.isLoading) return <Screen><LoadingState label="正在同步师徒任务" /></Screen>;
  if (room.isError || !room.data) return <Screen><ErrorState message={errorMessage(room.error)} onRetry={() => room.refetch()} /></Screen>;

  const snapshot = room.data;
  const active = shouldPollRoom(snapshot);

  function confirmCancel() {
    Alert.alert('取消房间', '取消后双方不能继续本次任务，确认取消吗？', [
      { text: '继续任务', style: 'cancel' },
      { text: '取消房间', style: 'destructive', onPress: () => cancelRoom.mutate() },
    ]);
  }

  return (
    <Screen>
      <View style={styles.roomHeader}>
        <View style={styles.roomHeaderCopy}>
          <Text style={styles.taskTitle}>{snapshot.taskTitle}</Text>
          <View style={styles.statusRow}>
            <StatusBadge label={snapshot.currentUserRole === 'MENTOR' ? '本次老手' : '本次新手'} tone={snapshot.currentUserRole === 'MENTOR' ? 'blue' : 'green'} />
            <StatusBadge label={roomStatusLabels[snapshot.status]} tone={roomStatusTone(snapshot.status)} />
          </View>
        </View>
        {active && snapshot.currentUserRole === 'MENTOR' ? (
          <Pressable accessibilityLabel="取消房间" onPress={confirmCancel} style={styles.closeButton}>
            <X size={21} color={Colors.red} />
          </Pressable>
        ) : null}
      </View>

      <Participants room={snapshot} />

      {snapshot.status === 'WAITING_FOR_NOVICE' ? <WaitingForNovice room={snapshot} /> : null}
      {snapshot.status === 'NOVICE_WORKING' && snapshot.currentUserRole === 'NOVICE' && currentTask ? (
        <NoviceTask room={snapshot} task={currentTask} onUpdated={(next) => updateRoom(queryClient, id, next)} />
      ) : null}
      {snapshot.status === 'NOVICE_WORKING' && snapshot.currentUserRole === 'MENTOR' ? (
        <WaitingPanel title="新手正在拼装指令" detail="保持页面打开，提交后会自动出现检查表。" />
      ) : null}
      {snapshot.status === 'WAITING_FOR_MENTOR' && snapshot.currentUserRole === 'MENTOR' ? (
        <MentorReview room={snapshot} onUpdated={(next) => updateRoom(queryClient, id, next)} />
      ) : null}
      {snapshot.status === 'WAITING_FOR_MENTOR' && snapshot.currentUserRole === 'NOVICE' ? (
        <WaitingPanel title="答案已经交给老手" detail="老手正在检查目标、背景、格式和限制条件。" />
      ) : null}
      {snapshot.status === 'WAITING_FOR_NOVICE_CONFIRM' ? (
        <ResultComparison room={snapshot} onUpdated={(next) => updateRoom(queryClient, id, next)} />
      ) : null}
      {snapshot.status === 'COMPLETED' ? <CompletedResult room={snapshot} /> : null}
      {snapshot.status === 'EXPIRED' ? <TerminalState title="房间已过期" detail="返回师徒页重新创建房间。" /> : null}
      {snapshot.status === 'CANCELLED' ? <TerminalState title="房间已取消" detail="本次任务没有生成学习记录。" /> : null}
    </Screen>
  );
}

function Participants({ room }: { room: RoomSnapshot }) {
  return (
    <View style={styles.participants}>
      <Participant label="老手" name={room.mentor.nickname} active={room.currentUserRole === 'MENTOR'} />
      <View style={styles.connectionLine} />
      <Participant label="新手" name={room.novice?.nickname || '等待加入'} active={room.currentUserRole === 'NOVICE'} />
    </View>
  );
}

function Participant({ label, name, active }: { label: string; name: string; active: boolean }) {
  return (
    <View style={styles.participant}>
      <View style={[styles.participantIcon, active && styles.participantIconActive]}>
        <UsersRound size={21} color={active ? Colors.surface : Colors.textMuted} />
      </View>
      <Text style={styles.participantLabel}>{label}</Text>
      <Text style={styles.participantName} numberOfLines={1}>{name}</Text>
    </View>
  );
}

function WaitingForNovice({ room }: { room: RoomSnapshot }) {
  return (
    <View style={styles.stage}>
      <View style={styles.stageHeading}>
        <Clock3 size={24} color={Colors.primary} />
        <View style={styles.stageHeadingCopy}>
          <Text style={styles.stageTitle}>等待新手加入</Text>
          <Text style={styles.stageDetail}>让新手在另一台设备登录后输入下面的邀请码</Text>
        </View>
      </View>
      <View style={styles.codeRow}>
        {room.inviteCode.split('').map((digit, index) => <View key={`${digit}-${index}`} style={styles.codeDigit}><Text style={styles.codeText}>{digit}</Text></View>)}
      </View>
      <Text style={styles.expiry}>邀请码有效至 {new Date(room.expiresAt).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })}</Text>
    </View>
  );
}

function NoviceTask({ room, task, onUpdated }: { room: RoomSnapshot; task: LearningTask; onUpdated: (room: RoomSnapshot) => void }) {
  const initial = useMemo<DiceSelection>(() => ({
    roleItem: task.items.roles[0] || '',
    sceneItem: task.items.scenes[0] || '',
    toneItem: task.items.tones[0] || '',
    requirementItem: task.items.requirements[0] || '',
  }), [task]);
  const [selection, setSelection] = useState(initial);
  const [promptText, setPromptText] = useState(buildPrompt(initial));
  const [error, setError] = useState('');
  const requestId = useRef(createRequestId());
  const submit = useMutation({
    mutationFn: () => apiRequest<RoomSnapshot>(`/api/mentor-rooms/${room.id}/submission`, {
      method: 'POST', body: { requestId: requestId.current, ...selection, promptText: promptText.trim() },
    }),
    onSuccess: onUpdated,
    onError: (caught) => setError(errorMessage(caught)),
  });

  function choose(key: keyof DiceSelection, value: string) {
    const next = { ...selection, [key]: value };
    setSelection(next);
    setPromptText(buildPrompt(next));
  }

  function rollAll() {
    const next = {
      roleItem: randomItem(task.items.roles),
      sceneItem: randomItem(task.items.scenes),
      toneItem: randomItem(task.items.tones),
      requirementItem: randomItem(task.items.requirements),
    };
    setSelection(next);
    setPromptText(buildPrompt(next));
  }

  return (
    <View style={styles.stage}>
      <View style={styles.stageHeading}>
        <Dices size={25} color={Colors.primary} />
        <View style={styles.stageHeadingCopy}>
          <Text style={styles.stageTitle}>拼装一条清楚的AI指令</Text>
          <Text style={styles.stageDetail}>选择四类信息，也可以一次摇出新的组合</Text>
        </View>
      </View>
      <AppButton label="摇动四颗骰子" icon={Dices} onPress={rollAll} variant="secondary" />
      <DiceRow label="角色" options={task.items.roles} selected={selection.roleItem} onSelect={(value) => choose('roleItem', value)} />
      <DiceRow label="场景" options={task.items.scenes} selected={selection.sceneItem} onSelect={(value) => choose('sceneItem', value)} />
      <DiceRow label="语气" options={task.items.tones} selected={selection.toneItem} onSelect={(value) => choose('toneItem', value)} />
      <DiceRow label="要求" options={task.items.requirements} selected={selection.requirementItem} onSelect={(value) => choose('requirementItem', value)} />
      <TextField label="拼装后的指令" value={promptText} onChangeText={setPromptText} multiline maxLength={2000} />
      {error ? <Text style={styles.error}>{error}</Text> : null}
      <AppButton label="提交给老手" icon={Send} onPress={() => { setError(''); submit.mutate(); }} loading={submit.isPending} disabled={!promptText.trim()} />
    </View>
  );
}

function DiceRow({ label, options, selected, onSelect }: { label: string; options: string[]; selected: string; onSelect: (value: string) => void }) {
  return (
    <View style={styles.diceGroup}>
      <Text style={styles.diceLabel}>{label}</Text>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.optionRow}>
        {options.map((option) => (
          <Pressable key={option} onPress={() => onSelect(option)} style={[styles.option, option === selected && styles.optionSelected]}>
            <Text style={[styles.optionText, option === selected && styles.optionTextSelected]}>{option}</Text>
          </Pressable>
        ))}
      </ScrollView>
    </View>
  );
}

function MentorReview({ room, onUpdated }: { room: RoomSnapshot; onUpdated: (room: RoomSnapshot) => void }) {
  const [checks, setChecks] = useState({ goalChecked: true, contextChecked: false, formatChecked: false, constraintChecked: false });
  const [suggestion, setSuggestion] = useState('');
  const [optimizedPrompt, setOptimizedPrompt] = useState(room.submission?.promptText || '');
  const [error, setError] = useState('');
  const requestId = useRef(createRequestId());
  const review = useMutation({
    mutationFn: () => apiRequest<RoomSnapshot>(`/api/mentor-rooms/${room.id}/review`, {
      method: 'POST', body: { requestId: requestId.current, ...checks, suggestion: suggestion.trim(), optimizedPrompt: optimizedPrompt.trim() },
    }),
    onSuccess: onUpdated,
    onError: (caught) => setError(errorMessage(caught)),
  });
  const checkOptions = [
    ['goalChecked', '目标是否明确'],
    ['contextChecked', '背景是否充分'],
    ['formatChecked', '输出格式是否明确'],
    ['constraintChecked', '限制条件是否明确'],
  ] as const;

  return (
    <View style={styles.stage}>
      <View style={styles.stageHeading}>
        <UserRoundCheck size={25} color={Colors.primary} />
        <View style={styles.stageHeadingCopy}>
          <Text style={styles.stageTitle}>检查新手的AI指令</Text>
          <Text style={styles.stageDetail}>指出需要改进的地方，并给出一个更清楚的版本</Text>
        </View>
      </View>
      <View style={styles.promptPanel}>
        <Text style={styles.panelLabel}>新手提交</Text>
        <Text style={styles.promptText}>{room.submission?.promptText}</Text>
      </View>
      <View style={styles.checkList}>
        {checkOptions.map(([key, label]) => (
          <Pressable key={key} onPress={() => setChecks((old) => ({ ...old, [key]: !old[key] }))} style={styles.checkRow}>
            {checks[key] ? <CheckSquare2 size={22} color={Colors.primary} /> : <Square size={22} color={Colors.textMuted} />}
            <Text style={styles.checkText}>{label}</Text>
          </Pressable>
        ))}
      </View>
      <TextField label="给新手的指导" value={suggestion} onChangeText={setSuggestion} multiline maxLength={1000} placeholder="说明为什么需要修改" />
      <TextField label="优化后的指令" value={optimizedPrompt} onChangeText={setOptimizedPrompt} multiline maxLength={2000} />
      {error ? <Text style={styles.error}>{error}</Text> : null}
      <AppButton label="发送指导" icon={Send} onPress={() => { setError(''); review.mutate(); }} loading={review.isPending} disabled={!suggestion.trim() || !optimizedPrompt.trim()} />
    </View>
  );
}

function ResultComparison({ room, onUpdated }: { room: RoomSnapshot; onUpdated: (room: RoomSnapshot) => void }) {
  const [error, setError] = useState('');
  const requestId = useRef(createRequestId());
  const confirm = useMutation({
    mutationFn: () => apiRequest<RoomSnapshot>(`/api/mentor-rooms/${room.id}/confirm`, { method: 'POST', body: { requestId: requestId.current } }),
    onSuccess: onUpdated,
    onError: (caught) => setError(errorMessage(caught)),
  });
  return (
    <View style={styles.stage}>
      <View style={styles.stageHeading}>
        <RefreshCw size={24} color={Colors.green} />
        <View style={styles.stageHeadingCopy}>
          <Text style={styles.stageTitle}>比较修改前后</Text>
          <Text style={styles.stageDetail}>重点观察老手补充了哪些信息</Text>
        </View>
      </View>
      <ComparisonBlock label="新手原始指令" text={room.submission?.promptText || ''} tone="muted" />
      <ComparisonBlock label="老手优化后的指令" text={room.review?.optimizedPrompt || ''} tone="green" />
      <View style={styles.guidance}>
        <Text style={styles.panelLabel}>老手说明</Text>
        <Text style={styles.promptText}>{room.review?.suggestion}</Text>
      </View>
      {error ? <Text style={styles.error}>{error}</Text> : null}
      {room.currentUserRole === 'NOVICE' ? (
        <AppButton label="我明白了，完成任务" icon={BadgeCheck} onPress={() => confirm.mutate()} loading={confirm.isPending} />
      ) : (
        <WaitingPanel title="等待新手确认" detail="新手确认理解后，双方都会获得完成记录。" />
      )}
    </View>
  );
}

function CompletedResult({ room }: { room: RoomSnapshot }) {
  return (
    <View style={styles.completed}>
      <View style={styles.badgeIcon}><BadgeCheck size={42} color={Colors.surface} /></View>
      <Text style={styles.completedTitle}>师徒共同完成</Text>
      <Text style={styles.completedDetail}>{room.mentor.nickname} 和 {room.novice?.nickname} 已完成提示词协作试炼</Text>
      <StatusBadge label="指令搭档徽章" tone="green" />
      <ComparisonBlock label="最终优化指令" text={room.review?.optimizedPrompt || ''} tone="green" />
      <AppButton label="返回师徒首页" icon={UsersRound} onPress={() => router.replace('/(tabs)/mentor')} variant="secondary" />
    </View>
  );
}

function ComparisonBlock({ label, text, tone }: { label: string; text: string; tone: 'muted' | 'green' }) {
  return (
    <View style={[styles.comparison, tone === 'green' && styles.comparisonGreen]}>
      <Text style={[styles.panelLabel, tone === 'green' && styles.panelLabelGreen]}>{label}</Text>
      <Text style={styles.promptText}>{text}</Text>
    </View>
  );
}

function WaitingPanel({ title, detail }: { title: string; detail: string }) {
  return (
    <View style={styles.waiting}>
      <Clock3 size={28} color={Colors.primary} />
      <Text style={styles.waitingTitle}>{title}</Text>
      <Text style={styles.waitingDetail}>{detail}</Text>
    </View>
  );
}

function TerminalState({ title, detail }: { title: string; detail: string }) {
  return (
    <View style={styles.waiting}>
      <Text style={styles.waitingTitle}>{title}</Text>
      <Text style={styles.waitingDetail}>{detail}</Text>
      <AppButton label="返回师徒首页" icon={UsersRound} onPress={() => router.replace('/(tabs)/mentor')} variant="secondary" />
    </View>
  );
}

function updateRoom(queryClient: ReturnType<typeof useQueryClient>, roomId: string | undefined, room: RoomSnapshot) {
  queryClient.setQueryData(['mentor-room', roomId], room);
  queryClient.setQueryData(['mentor-room', 'active'], room.status === 'COMPLETED' ? null : room);
}

function buildPrompt(selection: DiceSelection) {
  return `请作为${selection.roleItem}，${selection.sceneItem}。${selection.toneItem}，并且${selection.requirementItem}。`;
}

function randomItem(items: string[]) {
  return items[Math.floor(Math.random() * items.length)] || '';
}

function errorMessage(error: unknown) {
  return error instanceof ApiClientError ? error.message : '操作失败，请检查网络后重试';
}

const styles = StyleSheet.create({
  roomHeader: { flexDirection: 'row', alignItems: 'flex-start', gap: Space.md },
  roomHeaderCopy: { flex: 1, gap: Space.sm },
  taskTitle: { color: Colors.text, fontSize: 26, lineHeight: 34, fontWeight: '800' },
  statusRow: { flexDirection: 'row', flexWrap: 'wrap', gap: Space.sm },
  closeButton: { width: 44, height: 44, borderRadius: 22, alignItems: 'center', justifyContent: 'center', backgroundColor: Colors.redSoft },
  participants: { minHeight: 100, flexDirection: 'row', alignItems: 'center', justifyContent: 'center' },
  participant: { width: 120, alignItems: 'center', gap: 3 },
  participantIcon: { width: 44, height: 44, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: Colors.surfaceMuted },
  participantIconActive: { backgroundColor: Colors.primary },
  participantLabel: { color: Colors.textMuted, fontSize: 12, lineHeight: 16 },
  participantName: { width: '100%', color: Colors.text, fontSize: 14, lineHeight: 20, fontWeight: '700', textAlign: 'center' },
  connectionLine: { width: 48, height: 2, backgroundColor: Colors.border },
  stage: { gap: Space.lg },
  stageHeading: { flexDirection: 'row', alignItems: 'flex-start', gap: Space.md },
  stageHeadingCopy: { flex: 1, gap: 3 },
  stageTitle: { color: Colors.text, fontSize: 20, lineHeight: 27, fontWeight: '800' },
  stageDetail: { color: Colors.textMuted, fontSize: 14, lineHeight: 20 },
  codeRow: { flexDirection: 'row', justifyContent: 'center', gap: 7 },
  codeDigit: { width: 43, height: 54, borderRadius: Radius.md, alignItems: 'center', justifyContent: 'center', backgroundColor: Colors.surface, borderWidth: 1, borderColor: Colors.primary },
  codeText: { color: Colors.primary, fontSize: 26, lineHeight: 32, fontWeight: '800' },
  expiry: { color: Colors.textMuted, fontSize: 13, textAlign: 'center' },
  diceGroup: { gap: Space.sm },
  diceLabel: { color: Colors.text, fontSize: 15, lineHeight: 20, fontWeight: '700' },
  optionRow: { gap: Space.sm, paddingRight: Space.md },
  option: { minHeight: 42, maxWidth: 220, justifyContent: 'center', paddingHorizontal: Space.md, borderRadius: Radius.md, borderWidth: 1, borderColor: Colors.border, backgroundColor: Colors.surface },
  optionSelected: { borderColor: Colors.primary, backgroundColor: Colors.primarySoft },
  optionText: { color: Colors.textMuted, fontSize: 13, lineHeight: 18 },
  optionTextSelected: { color: Colors.primary, fontWeight: '700' },
  promptPanel: { gap: Space.sm, padding: Space.lg, borderRadius: Radius.md, backgroundColor: Colors.surfaceMuted },
  panelLabel: { color: Colors.textMuted, fontSize: 12, lineHeight: 16, fontWeight: '700' },
  panelLabelGreen: { color: Colors.green },
  promptText: { color: Colors.text, fontSize: 15, lineHeight: 24 },
  checkList: { gap: Space.sm },
  checkRow: { minHeight: 44, flexDirection: 'row', alignItems: 'center', gap: Space.md, paddingVertical: Space.sm, borderBottomWidth: 1, borderBottomColor: Colors.border },
  checkText: { flex: 1, color: Colors.text, fontSize: 15, lineHeight: 21, fontWeight: '600' },
  guidance: { gap: Space.sm, paddingVertical: Space.lg, borderTopWidth: 1, borderBottomWidth: 1, borderColor: Colors.border },
  comparison: { gap: Space.sm, padding: Space.lg, borderRadius: Radius.md, backgroundColor: Colors.surfaceMuted, borderWidth: 1, borderColor: Colors.border },
  comparisonGreen: { backgroundColor: Colors.greenSoft, borderColor: '#A9D9C8' },
  waiting: { minHeight: 220, alignItems: 'center', justifyContent: 'center', gap: Space.md, padding: Space.xl },
  waitingTitle: { color: Colors.text, fontSize: 19, lineHeight: 25, fontWeight: '800', textAlign: 'center' },
  waitingDetail: { color: Colors.textMuted, fontSize: 14, lineHeight: 21, textAlign: 'center' },
  completed: { alignItems: 'center', gap: Space.lg },
  badgeIcon: { width: 72, height: 72, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: Colors.green },
  completedTitle: { color: Colors.text, fontSize: 24, lineHeight: 31, fontWeight: '800' },
  completedDetail: { color: Colors.textMuted, fontSize: 15, lineHeight: 22, textAlign: 'center' },
  error: { color: Colors.red, fontSize: 14, lineHeight: 20 },
});
