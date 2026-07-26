import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Image } from 'expo-image';
import { useAudioPlayer } from 'expo-audio';
import { router, useLocalSearchParams } from 'expo-router';
import ArrowLeft from 'lucide-react-native/icons/arrow-left';
import Box from 'lucide-react-native/icons/box';
import ClipboardCheck from 'lucide-react-native/icons/clipboard-check';
import CircleQuestionMark from 'lucide-react-native/icons/circle-question-mark';
import RefreshCw from 'lucide-react-native/icons/refresh-cw';
import Sparkles from 'lucide-react-native/icons/sparkles';
import WandSparkles from 'lucide-react-native/icons/wand-sparkles';
import { useCallback, useState } from 'react';
import { ActivityIndicator, Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { VoicePlayer, VoiceRecorder } from '@/components/blind-box-audio';
import { BlindBoxSoundscape } from '@/components/blind-box-soundscape';
import { ApiClientError, apiRequest, apiUrl, createRequestId, getSession } from '@/lib/api';
import { blindBoxStatusLabels, shouldPollBlindBoxRoom, useBlindBoxSocket } from '@/lib/blind-box';
import type { BlindBoxSnapshot } from '@/lib/types';

export default function BlindBoxRoomScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const client = useQueryClient();
  const [error, setError] = useState('');
  const room = useQuery({ queryKey: ['blind-box-room', id], enabled: !!id, queryFn: () => apiRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${id}`), refetchInterval: query => shouldPollBlindBoxRoom(query.state.data) ? 2000 : false });
  const onSocket = useCallback(() => { room.refetch(); }, [room]);
  useBlindBoxSocket(id, onSocket);
  const update = useCallback((next: BlindBoxSnapshot) => { client.setQueryData(['blind-box-room', id], next); client.setQueryData(['blind-box-room', 'active'], next.status === 'RESULT' ? null : next); }, [client, id]);
  const swap = useMutation({ mutationFn: () => apiRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${id}/swap`, { method: 'POST', body: { requestId: createRequestId() } }), onSuccess: next => { update(next); router.replace(`/blind-box/${next.id}`); }, onError: report });
  function report(caught: Error) { setError(caught instanceof ApiClientError ? caught.message : '操作失败，请重试。'); }

  if (room.isLoading) return <Shell><Loading label="盲盒流水线正在接单..." /></Shell>;
  if (room.isError || !room.data) return <Shell><Text style={styles.error}>{error || '房间暂时无法连接'}</Text><GameButton label="回到大厅" icon={ArrowLeft} onPress={() => router.replace('/blind-box')} /></Shell>;
  const snapshot = room.data;
  return <Shell>
    <BlindBoxSoundscape status={snapshot.status} score={snapshot.score.totalScore} />
    <View style={styles.header}><Pressable onPress={() => router.replace('/blind-box')} style={styles.back}><ArrowLeft size={22} color="#1D2129" /></Pressable><View style={styles.headerCopy}><Text style={styles.kicker}>AI 盲盒流水线</Text><Text style={styles.status}>{blindBoxStatusLabels[snapshot.status]}</Text></View><View style={styles.role}><Text style={styles.roleText}>{snapshot.currentUserRole === 'BOSS' ? '老板' : '设计师'}</Text></View></View>
    <Participants room={snapshot} />
    {snapshot.status === 'LOBBY' ? <Lobby room={snapshot} /> : null}
    {snapshot.status === 'DISCOVERY' ? <Discovery room={snapshot} onUpdated={update} onError={report} /> : null}
    {snapshot.status === 'VOICE_BRIEFING' ? <VoiceBriefing room={snapshot} onUpdated={update} /> : null}
    {snapshot.status === 'PROMPT_WRITING' ? <PromptWriting room={snapshot} onUpdated={update} onError={report} /> : null}
    {snapshot.status === 'IMAGE_GENERATING' ? <Loading label="盲盒正在摇晃，AI 正在出图..." box /> : null}
    {snapshot.status === 'AI_JUDGING' ? <Judging room={snapshot} onUpdated={update} onError={report} /> : null}
    {snapshot.status === 'RESULT' ? <Result room={snapshot} onSwap={() => swap.mutate()} swapLoading={swap.isPending} /> : null}
    {snapshot.status === 'EXPIRED' || snapshot.status === 'CANCELLED' ? <Loading label={snapshot.status === 'EXPIRED' ? '这张订单已过期' : '这张订单已取消'} /> : null}
    {error ? <Text style={styles.error}>{error}</Text> : null}
  </Shell>;
}

function Shell({ children }: { children: React.ReactNode }) { return <SafeAreaView style={styles.safe}><ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">{children}</ScrollView></SafeAreaView>; }
function Participants({ room }: { room: BlindBoxSnapshot }) { return <View style={styles.people}><Person label="需求沟通师" name={room.boss.nickname} active={room.currentUserRole === 'BOSS'} /><View style={styles.link}><Sparkles size={18} color="#E69A9A" /></View><Person label="AI 咒语师" name={room.designer?.nickname || '等待加入'} active={room.currentUserRole === 'DESIGNER'} /></View>; }
function Person({ label, name, active }: { label: string; name: string; active: boolean }) { return <View style={styles.person}><View style={[styles.avatar, active && styles.avatarActive]}><Text style={styles.avatarText}>{name.slice(0, 1)}</Text></View><Text style={styles.personLabel}>{label}</Text><Text numberOfLines={1} style={styles.personName}>{name}</Text></View>; }
function Lobby({ room }: { room: BlindBoxSnapshot }) { return <View style={styles.card}><Box size={42} color="#E69A9A" /><Text style={styles.title}>把邀请码交给设计师</Text><Text style={styles.detail}>另一台设备加入后，老板才能开始挖掘真实需求。</Text><View style={styles.codeRow}>{room.inviteCode.split('').map((digit, index) => <View key={`${digit}-${index}`} style={styles.digit}><Text style={styles.digitText}>{digit}</Text></View>)}</View></View>; }

function Discovery({ room, onUpdated, onError }: { room: BlindBoxSnapshot; onUpdated: (room: BlindBoxSnapshot) => void; onError: (error: Error) => void }) {
  const [freeQuestion, setFreeQuestion] = useState('');
  const ask = useMutation({ mutationFn: (input: { questionIndex?: number; freeQuestion?: string }) => apiRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${room.id}/questions`, { method: 'POST', body: { requestId: createRequestId(), ...input } }), onSuccess: onUpdated, onError });
  const finish = useMutation({ mutationFn: () => apiRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${room.id}/finish-discovery`, { method: 'POST', body: { requestId: createRequestId() } }), onSuccess: onUpdated, onError });
  if (room.currentUserRole !== 'BOSS') return <Waiting label="老板正在和内置甲方激烈沟通中..." />;
  const asked = new Set(room.discoveryHistory.map(entry => entry.question));
  return <View style={styles.stack}>
    <View style={styles.taskCard}>{room.task?.sketchUrl ? <Image source={room.task.sketchUrl} style={styles.sketch} contentFit="cover" /> : null}<Text style={styles.taskLabel}>甲方表面需求</Text><Text style={styles.requirement}>{room.task?.vagueRequirement}</Text></View>
      <View style={styles.card}><Text style={styles.sectionTitle}>追问内置甲方</Text>{room.task?.questions.map((question, index) => <Pressable key={question} disabled={asked.has(question) || ask.isPending} onPress={() => ask.mutate({ questionIndex: index })} style={[styles.question, asked.has(question) && styles.questionDone]}><CircleQuestionMark size={18} color="#1D2129" /><Text style={styles.questionText}>{asked.has(question) ? '已追问：' : ''}{question}</Text></Pressable>)}
      {!room.freeQuestionUsed ? <View style={styles.freeRow}><TextInput value={freeQuestion} onChangeText={setFreeQuestion} maxLength={100} placeholder="再问一次自定义问题" placeholderTextColor="#81796D" style={styles.freeInput} /><Pressable disabled={!freeQuestion.trim() || ask.isPending} onPress={() => { ask.mutate({ freeQuestion }); setFreeQuestion(''); }} style={styles.smallAction}><Text style={styles.smallActionText}>问</Text></Pressable></View> : null}
      {room.discoveryHistory.map((entry, index) => <View key={`${entry.question}-${index}`} style={styles.answer}><Text style={styles.answerQuestion}>问：{entry.question}</Text><Text style={styles.answerText}>甲方：{entry.answer}</Text></View>)}
      <GameButton label="结束沟通，录音传达" icon={WandSparkles} onPress={() => finish.mutate()} loading={finish.isPending} />
    </View>
  </View>;
}

function VoiceBriefing({ room, onUpdated }: { room: BlindBoxSnapshot; onUpdated: (room: BlindBoxSnapshot) => void }) { return room.currentUserRole === 'BOSS' ? <View style={styles.stack}><View style={styles.card}><Text style={styles.title}>按住麦克风，把需求传达给设计师</Text><Text style={styles.detail}>一段不超过 30 秒的语音，会成为设计师的工作简报。</Text></View><VoiceRecorder room={room} onUpdated={onUpdated} /></View> : <Waiting label="老板正在录制需求简报..." />; }

function PromptWriting({ room, onUpdated, onError }: { room: BlindBoxSnapshot; onUpdated: (room: BlindBoxSnapshot) => void; onError: (error: Error) => void }) {
  const [prompt, setPrompt] = useState('');
  const submit = useMutation({ mutationFn: () => apiRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${room.id}/prompt`, { method: 'POST', body: { requestId: createRequestId(), prompt } }), onSuccess: onUpdated, onError });
  if (room.currentUserRole !== 'DESIGNER') return <View style={styles.stack}><VoicePlayer path={room.audioUrl} /><Waiting label="设计师正在把口头需求写成 AI Prompt..." /></View>;
  return <View style={styles.stack}><View style={styles.card}><Text style={styles.sectionTitle}>老板的语音需求</Text><VoicePlayer path={room.audioUrl} /></View><View style={styles.card}><Text style={styles.sectionTitle}>魔法打字机</Text><TextInput value={prompt} onChangeText={setPrompt} multiline maxLength={1000} placeholder="把听到的细节组织成生图 Prompt..." placeholderTextColor="#81796D" style={styles.promptInput} textAlignVertical="top" /><GameButton label="召唤 AI" icon={WandSparkles} onPress={() => submit.mutate()} loading={submit.isPending} disabled={!prompt.trim()} /></View></View>;
}

function Judging({ room, onUpdated, onError }: { room: BlindBoxSnapshot; onUpdated: (room: BlindBoxSnapshot) => void; onError: (error: Error) => void }) {
  const retry = useMutation({ mutationFn: () => apiRequest<BlindBoxSnapshot>(`/api/blind-box-rooms/${room.id}/retry-judge`, { method: 'POST', body: { requestId: createRequestId() } }), onSuccess: onUpdated, onError });
  return <View style={styles.stack}><Loading label="甲方正在逐条验收 Prompt 和成图..." />{room.score.error ? <View style={styles.card}><Text style={styles.error}>{room.score.error}</Text><GameButton label="重新评分" icon={RefreshCw} onPress={() => retry.mutate()} loading={retry.isPending} /></View> : null}</View>;
}

function Result({ room, onSwap, swapLoading }: { room: BlindBoxSnapshot; onSwap: () => void; swapLoading: boolean }) { return <View style={styles.stack}><View style={styles.receipt}><ClipboardCheck size={34} color="#358B53" /><Text style={styles.title}>甲方验收单</Text><Score label="Prompt 完整度" value={room.score.promptScore} /><Score label="成图符合度" value={room.score.imageScore} /><View style={styles.total}><Text style={styles.totalLabel}>总分</Text><Text style={styles.totalValue}>{room.score.totalScore ?? '--'}</Text></View><Text style={styles.comment}>{room.score.comment}</Text></View><View style={styles.resultGrid}><View style={styles.card}><Text style={styles.taskLabel}>系统真实要求</Text><Text style={styles.requirement}>{room.realRequirements}</Text><Text style={styles.listText}>命中：{room.score.matchedDetails.join('、') || '等待判定'}</Text><Text style={styles.listText}>遗漏：{room.score.missingDetails.join('、') || '无'}</Text></View><View style={styles.card}><AuthenticatedResultImage path={room.imageUrl} /><Text style={styles.taskLabel}>设计师 Prompt</Text><Text style={styles.promptText}>{room.designerPrompt}</Text></View></View><GameButton label="角色互换，再接一单" icon={RefreshCw} onPress={onSwap} loading={swapLoading} /></View>; }
function AuthenticatedResultImage({ path }: { path: string | null }) {
  const [failed, setFailed] = useState(false);
  const session = getSession();
  if (!path || !session || failed) return <View style={styles.resultImageFallback}><Text style={styles.detail}>生成图加载失败</Text></View>;
  return <Image source={{ uri: apiUrl(path), headers: { Authorization: `Bearer ${session.accessToken}` } }} style={styles.resultImage} contentFit="cover" onError={() => setFailed(true)} />;
}
function Score({ label, value }: { label: string; value: number | null }) { return <View style={styles.scoreRow}><Text style={styles.scoreLabel}>{label}</Text><Text style={styles.scoreValue}>{value ?? '--'}</Text></View>; }
function Waiting({ label }: { label: string }) { return <View style={styles.waiting}><ActivityIndicator size="large" color="#E69A9A" /><Text style={styles.title}>{label}</Text></View>; }
function Loading({ label, box }: { label: string; box?: boolean }) { return <View style={styles.waiting}>{box ? <Box size={54} color="#E69A9A" /> : <ActivityIndicator size="large" color="#E69A9A" />}<Text style={styles.title}>{label}</Text></View>; }
function GameButton({ label, icon: Icon, onPress, loading, disabled }: { label: string; icon: typeof Sparkles; onPress: () => void; loading?: boolean; disabled?: boolean }) { const pop = useAudioPlayer(require('../../../assets/audio/sfx-pop.wav')); return <Pressable disabled={loading || disabled} onPress={() => { pop.seekTo(0); pop.play(); onPress(); }} style={({ pressed }) => [styles.button, (pressed || loading || disabled) && styles.buttonDisabled]}><Icon size={20} color="#1D2129" /><Text style={styles.buttonText}>{loading ? '处理中...' : label}</Text></Pressable>; }

const styles = StyleSheet.create({ safe: { flex: 1, backgroundColor: '#FFF8E7' }, scroll: { flexGrow: 1, maxWidth: 720, width: '100%', alignSelf: 'center', padding: 16, paddingBottom: 52, gap: 18 }, header: { minHeight: 50, flexDirection: 'row', alignItems: 'center', gap: 10 }, back: { width: 42, height: 42, alignItems: 'center', justifyContent: 'center', borderRadius: 21, backgroundColor: '#FFFFFF', borderWidth: 2, borderColor: '#1D2129' }, headerCopy: { flex: 1, gap: 2 }, kicker: { color: '#8A554F', fontSize: 12, fontWeight: '900' }, status: { color: '#1D2129', fontSize: 16, fontWeight: '900' }, role: { borderRadius: 999, borderWidth: 2, borderColor: '#1D2129', backgroundColor: '#E69A9A', paddingHorizontal: 12, paddingVertical: 6 }, roleText: { color: '#1D2129', fontWeight: '900' }, people: { minHeight: 86, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 10, backgroundColor: '#FFFFFF', borderRadius: 8, borderWidth: 2, borderColor: '#1D2129', padding: 10 }, person: { flex: 1, alignItems: 'center', gap: 2 }, avatar: { width: 34, height: 34, borderRadius: 17, alignItems: 'center', justifyContent: 'center', backgroundColor: '#F2DFCD', borderWidth: 2, borderColor: '#1D2129' }, avatarActive: { backgroundColor: '#FFD66B' }, avatarText: { color: '#1D2129', fontWeight: '900' }, personLabel: { color: '#766F64', fontSize: 11, fontWeight: '700' }, personName: { color: '#1D2129', fontSize: 13, fontWeight: '800', maxWidth: 112 }, link: { width: 26, alignItems: 'center' }, stack: { gap: 16 }, card: { gap: 13, padding: 17, backgroundColor: '#FFFFFF', borderWidth: 3, borderColor: '#1D2129', borderRadius: 8, shadowColor: '#1D2129', shadowOffset: { width: 3, height: 4 }, shadowOpacity: 1, shadowRadius: 0 }, taskCard: { gap: 10, padding: 12, backgroundColor: '#FFFFFF', borderWidth: 3, borderColor: '#1D2129', borderRadius: 8 }, sketch: { width: '100%', height: 230, borderRadius: 5, backgroundColor: '#F3E9DD' }, taskLabel: { color: '#358B53', fontSize: 13, fontWeight: '900' }, requirement: { color: '#1D2129', fontSize: 18, lineHeight: 26, fontWeight: '900' }, title: { color: '#1D2129', fontSize: 21, lineHeight: 29, fontWeight: '900', textAlign: 'center' }, detail: { color: '#666054', fontSize: 15, lineHeight: 22, textAlign: 'center' }, sectionTitle: { color: '#1D2129', fontSize: 18, fontWeight: '900' }, codeRow: { flexDirection: 'row', justifyContent: 'center', gap: 7, flexWrap: 'wrap' }, digit: { width: 40, height: 50, borderRadius: 7, backgroundColor: '#FFD66B', borderWidth: 2, borderColor: '#1D2129', alignItems: 'center', justifyContent: 'center' }, digitText: { color: '#1D2129', fontSize: 23, fontWeight: '900' }, question: { minHeight: 46, flexDirection: 'row', alignItems: 'center', gap: 9, paddingHorizontal: 12, backgroundColor: '#FFF8E7', borderRadius: 999, borderWidth: 2, borderColor: '#1D2129' }, questionDone: { opacity: 0.55, backgroundColor: '#E6F5EF' }, questionText: { flex: 1, color: '#1D2129', fontSize: 14, fontWeight: '800' }, freeRow: { minHeight: 48, flexDirection: 'row', gap: 8 }, freeInput: { flex: 1, borderWidth: 2, borderColor: '#1D2129', borderRadius: 8, paddingHorizontal: 11, color: '#1D2129', backgroundColor: '#FFF8E7' }, smallAction: { width: 48, borderRadius: 999, alignItems: 'center', justifyContent: 'center', backgroundColor: '#E69A9A', borderWidth: 2, borderColor: '#1D2129' }, smallActionText: { color: '#1D2129', fontWeight: '900' }, answer: { gap: 4, padding: 12, backgroundColor: '#E6F5EF', borderRadius: 8 }, answerQuestion: { color: '#376C4B', fontSize: 13, fontWeight: '800' }, answerText: { color: '#1D2129', fontSize: 14, lineHeight: 20 }, promptInput: { minHeight: 150, padding: 12, borderRadius: 8, borderWidth: 2, borderColor: '#1D2129', backgroundColor: '#FFF8E7', color: '#1D2129', fontSize: 15, lineHeight: 22 }, waiting: { gap: 16, minHeight: 220, padding: 24, alignItems: 'center', justifyContent: 'center', backgroundColor: '#FFFFFF', borderRadius: 8, borderColor: '#1D2129', borderWidth: 3 }, receipt: { gap: 11, padding: 20, alignItems: 'center', backgroundColor: '#E6F5EF', borderRadius: 8, borderWidth: 3, borderColor: '#1D2129' }, scoreRow: { width: '100%', flexDirection: 'row', justifyContent: 'space-between', borderBottomWidth: 1, borderColor: '#A9D6B9', paddingVertical: 6 }, scoreLabel: { color: '#376C4B', fontWeight: '800' }, scoreValue: { color: '#1D2129', fontWeight: '900', fontSize: 18 }, total: { flexDirection: 'row', alignItems: 'baseline', gap: 10, paddingTop: 4 }, totalLabel: { color: '#1D2129', fontWeight: '900' }, totalValue: { color: '#358B53', fontSize: 38, fontWeight: '900' }, comment: { color: '#1D2129', fontWeight: '800', textAlign: 'center', lineHeight: 21 }, resultGrid: { gap: 14 }, resultImage: { width: '100%', aspectRatio: 1, borderRadius: 5, backgroundColor: '#F2DFCD' }, resultImageFallback: { width: '100%', aspectRatio: 1, borderRadius: 5, backgroundColor: '#F2DFCD', alignItems: 'center', justifyContent: 'center' }, listText: { color: '#5A554B', lineHeight: 21, fontSize: 14 }, promptText: { color: '#1D2129', lineHeight: 21, fontSize: 14 }, button: { minHeight: 54, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 9, paddingHorizontal: 18, borderRadius: 999, backgroundColor: '#FFD66B', borderColor: '#1D2129', borderWidth: 3, shadowColor: '#1D2129', shadowOffset: { width: 3, height: 4 }, shadowOpacity: 1, shadowRadius: 0 }, buttonText: { color: '#1D2129', fontWeight: '900', fontSize: 16 }, buttonDisabled: { opacity: 0.55 }, error: { color: '#B5223C', fontWeight: '800', textAlign: 'center' } });
