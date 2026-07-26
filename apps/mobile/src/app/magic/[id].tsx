import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Image } from 'expo-image';
import { router, useLocalSearchParams } from 'expo-router';
import BookOpen from 'lucide-react-native/icons/book-open';
import CircleQuestionMark from 'lucide-react-native/icons/circle-question-mark';
import MailOpen from 'lucide-react-native/icons/mail-open';
import RefreshCw from 'lucide-react-native/icons/refresh-cw';
import ScrollText from 'lucide-react-native/icons/scroll-text';
import Sparkles from 'lucide-react-native/icons/sparkles';
import Star from 'lucide-react-native/icons/star';
import UsersRound from 'lucide-react-native/icons/users-round';
import WandSparkles from 'lucide-react-native/icons/wand-sparkles';
import { Animated, Easing, Modal, Pressable, SafeAreaView, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useEffect, useMemo, useRef, useState } from 'react';

import { MagicButton } from '@/app/magic';
import { ApiClientError, apiRequest, createRequestId } from '@/lib/api';
import { defaultMagicTerms, magicPillGroups, magicStatusLabels, shouldPollMagicRoom } from '@/lib/magic-game';
import type { MagicGameSnapshot } from '@/lib/types';

export default function MagicGameRoomScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const queryClient = useQueryClient();
  const [openedImageUrl, setOpenedImageUrl] = useState('');
  const [secretDismissed, setSecretDismissed] = useState(false);
  const [localError, setLocalError] = useState('');
  const glow = useRef(new Animated.Value(0)).current;
  const stamp = useRef(new Animated.Value(0)).current;
  const room = useQuery({
    queryKey: ['magic-room', id],
    enabled: !!id,
    queryFn: () => apiRequest<MagicGameSnapshot>(`/api/magic-game-rooms/${id}`),
    refetchInterval: (query) => query.state.data?.status === 'RESULT' && !query.state.data.nextRoomId ? 2000 : shouldPollMagicRoom(query.state.data) ? 2000 : false,
  });

  const swap = useMutation({
    mutationFn: () => apiRequest<MagicGameSnapshot>(`/api/magic-game-rooms/${id}/swap`, { method: 'POST', body: { requestId: createRequestId() } }),
    onSuccess: (next) => {
      queryClient.setQueryData(['magic-room', 'active'], next);
      router.replace(`/magic/${next.id}`);
    },
    onError: (error) => setLocalError(errorMessage(error)),
  });

  useEffect(() => {
    if (room.data?.status !== 'RESULT') return;
    stamp.setValue(0);
    Animated.sequence([
      Animated.spring(stamp, { toValue: 1.15, useNativeDriver: true, speed: 18, bounciness: 8 }),
      Animated.spring(stamp, { toValue: 1, useNativeDriver: true, speed: 18, bounciness: 5 }),
    ]).start();
  }, [room.data?.status, stamp]);

  function flash() {
    glow.setValue(0);
    Animated.sequence([
      Animated.timing(glow, { toValue: 0.92, duration: 120, useNativeDriver: true }),
      Animated.timing(glow, { toValue: 0, duration: 460, useNativeDriver: true }),
    ]).start();
  }

  if (room.isLoading) return <MagicShell><Text style={styles.loading}>魔法书正在翻页...</Text></MagicShell>;
  if (room.isError || !room.data) return <MagicShell><Text style={styles.error}>{errorMessage(room.error)}</Text><MagicButton label="返回魔法大厅" icon={BookOpen} onPress={() => router.replace('/magic')} /></MagicShell>;

  const snapshot = room.data;
  return (
    <MagicShell>
      <View style={styles.header}>
        <Pressable accessibilityLabel="返回魔法大厅" onPress={() => router.replace('/magic')} style={styles.backButton}><BookOpen size={22} color="#FFD66B" /></Pressable>
        <View style={styles.headerCopy}>
          <Text style={styles.kicker}>AI 魔法传声筒</Text>
          <Text style={styles.status}>{magicStatusLabels[snapshot.status]}</Text>
        </View>
        <View style={styles.roleBadge}><Text style={styles.roleBadgeText}>{snapshot.currentUserRole === 'MENTOR' ? '老手' : '新手'}</Text></View>
      </View>

      <Participants room={snapshot} />

      {snapshot.status === 'LOBBY' ? <LobbyStage room={snapshot} /> : null}
      {snapshot.status === 'ROUND_1' && snapshot.currentUserRole === 'MENTOR' ? <MentorCastStage room={snapshot} onUpdated={(next) => updateRoom(queryClient, id, next)} onFlight={() => runFlight(glow)} /> : null}
      {snapshot.status === 'ROUND_1' && snapshot.currentUserRole === 'NOVICE' ? <WaitingStage title="等待老手施法中..." detail="星星正在转动，老手的四颗魔法药丸会变成一张被封印的图片。" /> : null}
      {snapshot.status === 'ROUND_2' && snapshot.currentUserRole === 'NOVICE' ? <NoviceGuessStage room={snapshot} opened={openedImageUrl === snapshot.mentorImageUrl} onOpen={() => setOpenedImageUrl(snapshot.mentorImageUrl || '')} onUpdated={(next) => updateRoom(queryClient, id, next)} onFlight={() => runFlight(glow)} onImageLoad={flash} /> : null}
      {snapshot.status === 'ROUND_2' && snapshot.currentUserRole === 'MENTOR' ? <WaitingStage title="新手正在反推魔法词" detail="对方会先拆开你的魔法信封，再用自己的词条重新施法。" /> : null}
      {snapshot.status === 'RESULT' ? <ResultStage room={snapshot} stamp={stamp} onImageLoad={flash} onSwap={() => { setLocalError(''); snapshot.nextRoomId ? router.replace(`/magic/${snapshot.nextRoomId}`) : swap.mutate(); }} swapLoading={swap.isPending} /> : null}
      {snapshot.status === 'EXPIRED' || snapshot.status === 'CANCELLED' ? <WaitingStage title={snapshot.status === 'EXPIRED' ? '这本魔法书已过期' : '这本魔法书已合上'} detail="回到大厅重新开始一局即可。" /> : null}

      <Animated.View pointerEvents="none" style={[styles.whiteFlash, { opacity: glow }]} />
      {localError ? <Text style={styles.error}>{localError}</Text> : null}
      <Modal transparent animationType="fade" visible={snapshot.status === 'RESULT' && !secretDismissed} onRequestClose={() => setSecretDismissed(true)}>
        <View style={styles.modalShade}>
          <View style={styles.scrollModal}>
            <ScrollText size={34} color="#D7A72C" />
            <Text style={styles.scrollTitle}>魔法奥秘</Text>
            <Text style={styles.scrollCopy}>AI 画画不是靠猜，而是靠你给的【关键词】。你的描述越细致，AI 的魔法就越精准！</Text>
            <MagicButton label={snapshot.nextRoomId ? '进入对方发起的新一局' : '互换角色再来一局'} icon={RefreshCw} onPress={() => { setLocalError(''); snapshot.nextRoomId ? router.replace(`/magic/${snapshot.nextRoomId}`) : swap.mutate(); }} loading={swap.isPending} />
            <Pressable onPress={() => setSecretDismissed(true)} style={styles.dismiss}><Text style={styles.dismissText}>先看看评级书</Text></Pressable>
          </View>
        </View>
      </Modal>
    </MagicShell>
  );
}

function MagicShell({ children }: { children: React.ReactNode }) {
  return <SafeAreaView style={styles.safe}><ScrollView contentContainerStyle={styles.scroll} showsVerticalScrollIndicator={false}>{children}</ScrollView></SafeAreaView>;
}

function Participants({ room }: { room: MagicGameSnapshot }) {
  return <View style={styles.participants}>
    <Participant label="出题老手" name={room.mentor.nickname} active={room.currentUserRole === 'MENTOR'} />
    <View style={styles.magicLink}><Sparkles size={18} color="#FFD66B" /></View>
    <Participant label="猜词新手" name={room.novice?.nickname || '等待加入'} active={room.currentUserRole === 'NOVICE'} />
  </View>;
}

function Participant({ label, name, active }: { label: string; name: string; active: boolean }) {
  return <View style={styles.participant}><View style={[styles.avatar, active && styles.avatarActive]}><UsersRound size={20} color={active ? '#2B164D' : '#D8CBFF'} /></View><Text style={styles.participantLabel}>{label}</Text><Text numberOfLines={1} style={styles.participantName}>{name}</Text></View>;
}

function LobbyStage({ room }: { room: MagicGameSnapshot }) {
  return <View style={styles.stage}>
    <WandSparkles size={33} color="#FFD66B" />
    <Text style={styles.stageTitle}>把邀请码交给新手</Text>
    <Text style={styles.stageDetail}>新手在另一台设备输入这 6 位数字后，老手的魔法书才会翻到出题页。</Text>
    <View style={styles.codeRow}>{room.inviteCode.split('').map((digit, index) => <View key={`${digit}-${index}`} style={styles.codeDigit}><Text style={styles.codeDigitText}>{digit}</Text></View>)}</View>
  </View>;
}

function WaitingStage({ title, detail }: { title: string; detail: string }) {
  const spin = useRef(new Animated.Value(0)).current;
  useEffect(() => {
    const loop = Animated.loop(Animated.timing(spin, { toValue: 1, duration: 1600, easing: Easing.linear, useNativeDriver: true }));
    loop.start();
    return () => loop.stop();
  }, [spin]);
  const rotate = spin.interpolate({ inputRange: [0, 1], outputRange: ['0deg', '360deg'] });
  return <View style={styles.waiting}><Animated.View style={{ transform: [{ rotate }] }}><Star size={38} color="#FFD66B" fill="#FFD66B" /></Animated.View><Text style={styles.stageTitle}>{title}</Text><Text style={styles.stageDetail}>{detail}</Text></View>;
}

function MentorCastStage({ room, onUpdated, onFlight }: { room: MagicGameSnapshot; onUpdated: (room: MagicGameSnapshot) => void; onFlight: () => void }) {
  return <SpellBook title="选择四颗魔法药丸" detail="把地点、物件、事件和画风组合成一条精细的生图指令。" actionLabel="施法并封印图片" endpoint={`/api/magic-game-rooms/${room.id}/mentor-cast`} onUpdated={onUpdated} onFlight={onFlight} />;
}

function NoviceGuessStage({ room, opened, onOpen, onUpdated, onFlight, onImageLoad }: { room: MagicGameSnapshot; opened: boolean; onOpen: () => void; onUpdated: (room: MagicGameSnapshot) => void; onFlight: () => void; onImageLoad: () => void }) {
  return <View style={styles.gameGap}>
    {!opened ? <Pressable onPress={onOpen} style={styles.envelope}><MailOpen size={44} color="#2B164D" /><Text style={styles.envelopeTitle}>拆开魔法信封</Text><Text style={styles.envelopeText}>查看老手封印的原图，再从词条中反推。</Text></Pressable> : <MagicImage label="老手封印的原图" url={room.mentorImageUrl} onLoad={onImageLoad} />}
    {opened ? <SpellBook title="从魔法书中反推" detail="选择你认为最接近原图的四个词条，施法后生成自己的猜图。" actionLabel="施法生成猜图" endpoint={`/api/magic-game-rooms/${room.id}/novice-cast`} onUpdated={onUpdated} onFlight={onFlight} /> : null}
  </View>;
}

function SpellBook({ title, detail, actionLabel, endpoint, onUpdated, onFlight }: { title: string; detail: string; actionLabel: string; endpoint: string; onUpdated: (room: MagicGameSnapshot) => void; onFlight: () => void }) {
  const initial = useMemo(() => defaultMagicTerms(), []);
  const [terms, setTerms] = useState<string[]>(initial);
  const [error, setError] = useState('');
  const requestId = useRef(createRequestId());
  const flight = useRef(new Animated.Value(0)).current;
  const cast = useMutation({
    mutationFn: () => apiRequest<MagicGameSnapshot>(endpoint, { method: 'POST', body: { requestId: requestId.current, terms } }),
    onSuccess: onUpdated,
    onError: (caught) => setError(errorMessage(caught)),
  });
  function select(index: number, term: string) { setTerms((old) => old.map((value, current) => current === index ? term : value)); }
  function castWithFlight() {
    setError('');
    flight.setValue(0);
    Animated.timing(flight, { toValue: 1, duration: 620, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start(() => {
      onFlight();
      cast.mutate();
    });
  }
  const flightOpacity = flight.interpolate({ inputRange: [0, 0.1, 0.8, 1], outputRange: [0, 1, 1, 0] });
  const flightY = flight.interpolate({ inputRange: [0, 1], outputRange: [38, -210] });
  const flightX = flight.interpolate({ inputRange: [0, 1], outputRange: [-40, 92] });
  const flightScale = flight.interpolate({ inputRange: [0, 1], outputRange: [1, 0.45] });
  return <View style={styles.spellBook}>
    <View style={styles.spellBookHeading}><WandSparkles size={26} color="#D7A72C" /><View style={styles.headingCopy}><Text style={styles.spellBookTitle}>{title}</Text><Text style={styles.spellBookDetail}>{detail}</Text></View></View>
    {magicPillGroups.map((group, index) => <View key={group.label} style={styles.pillGroup}><Text style={styles.pillLabel}>{group.label}</Text><View style={styles.pillRow}>{group.options.map((option) => <Pressable key={option} onPress={() => select(index, option)} style={[styles.pill, terms[index] === option && styles.pillSelected]}><Text style={[styles.pillText, terms[index] === option && styles.pillTextSelected]}>{option}</Text></Pressable>)}</View></View>)}
    <View style={styles.incantation}><Text style={styles.incantationLabel}>本次咒语</Text><Text style={styles.incantationText}>{terms.join(' · ')}</Text></View>
    {error ? <Text style={styles.error}>{error}</Text> : null}
    <MagicButton label={actionLabel} icon={WandSparkles} loading={cast.isPending} onPress={castWithFlight} />
    <Animated.View pointerEvents="none" style={[styles.flyingPill, { opacity: flightOpacity, transform: [{ translateX: flightX }, { translateY: flightY }, { scale: flightScale }] }]}><Sparkles size={18} color="#2B164D" /><Text style={styles.flyingPillText}>药丸施法</Text></Animated.View>
  </View>;
}

function ResultStage({ room, stamp, onImageLoad, onSwap, swapLoading }: { room: MagicGameSnapshot; stamp: Animated.Value; onImageLoad: () => void; onSwap: () => void; swapLoading: boolean }) {
  return <View style={styles.resultWrap}>
    <Text style={styles.resultHeading}>双开门魔法评级书</Text>
    <View style={styles.ratingBook}>
      <ResultPage title="老手的原图" subtitle="出题词条" terms={room.mentorTerms} url={room.mentorImageUrl} onLoad={onImageLoad} />
      <View style={styles.bookSpine} />
      <ResultPage title="新手的猜图" subtitle="猜测词条" terms={room.noviceTerms} url={room.noviceImageUrl} onLoad={onImageLoad} />
    </View>
    <Animated.View style={[styles.stamp, { transform: [{ rotate: '-9deg' }, { scale: stamp }] }]}><Text style={styles.stampTop}>契合度</Text><Text style={styles.stampScore}>{room.matchScore ?? 0}%</Text></Animated.View>
    <View style={styles.resultHelp}><CircleQuestionMark size={21} color="#FFD66B" /><Text style={styles.resultHelpText}>词条重合越多，代表新手越接近老手的出题思路。</Text></View>
    <MagicButton label={room.nextRoomId ? '进入对方发起的新一局' : '互换角色再来一局'} icon={RefreshCw} onPress={onSwap} loading={swapLoading} />
  </View>;
}

function ResultPage({ title, subtitle, terms, url, onLoad }: { title: string; subtitle: string; terms: string[]; url: string | null; onLoad: () => void }) {
  return <View style={styles.resultPage}><Text style={styles.pageTitle}>{title}</Text><MagicImage label={title} url={url} onLoad={onLoad} compact /><Text style={styles.pageSubtitle}>{subtitle}</Text><Text style={styles.termText}>{terms.join(' · ')}</Text></View>;
}

function MagicImage({ label, url, onLoad, compact = false }: { label: string; url: string | null; onLoad: () => void; compact?: boolean }) {
  const [failed, setFailed] = useState(false);
  if (!url || failed) return <View style={[styles.imageFallback, compact && styles.imageFallbackCompact]}><Sparkles size={compact ? 24 : 38} color="#D7A72C" /><Text style={styles.imageFallbackText}>魔法影像暂未抵达</Text><Text style={styles.imageFallbackDetail}>词条和评级仍可继续使用</Text></View>;
  return <View style={[styles.imageFrame, compact && styles.imageFrameCompact]}><Image accessibilityLabel={label} source={{ uri: url }} style={styles.magicImage} contentFit="cover" transition={250} onLoad={onLoad} onError={() => setFailed(true)} /></View>;
}

function runFlight(glow: Animated.Value) {
  glow.setValue(0);
  Animated.sequence([Animated.timing(glow, { toValue: 0.28, duration: 220, useNativeDriver: true }), Animated.timing(glow, { toValue: 0, duration: 420, useNativeDriver: true })]).start();
}

function updateRoom(queryClient: ReturnType<typeof useQueryClient>, roomId: string | undefined, room: MagicGameSnapshot) {
  queryClient.setQueryData(['magic-room', roomId], room);
  queryClient.setQueryData(['magic-room', 'active'], shouldPollMagicRoom(room) ? room : null);
}

function errorMessage(error: unknown) { return error instanceof ApiClientError ? error.message : '魔法连接失败，请检查网络后重试'; }

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: '#2B164D' },
  scroll: { flexGrow: 1, width: '100%', maxWidth: 720, alignSelf: 'center', padding: 16, paddingBottom: 44, gap: 20 },
  loading: { color: '#FFF8E5', textAlign: 'center', paddingVertical: 80, fontSize: 16, fontWeight: '800' },
  header: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  backButton: { width: 44, height: 44, borderRadius: 22, alignItems: 'center', justifyContent: 'center', borderWidth: 1, borderColor: '#70569F', backgroundColor: '#3A2163' },
  headerCopy: { flex: 1, gap: 2 },
  kicker: { color: '#D8CBFF', fontSize: 12, lineHeight: 16, fontWeight: '800' },
  status: { color: '#FFF8E5', fontSize: 19, lineHeight: 25, fontWeight: '900' },
  roleBadge: { borderRadius: 999, paddingHorizontal: 11, paddingVertical: 6, backgroundColor: '#FFD66B' },
  roleBadgeText: { color: '#2B164D', fontSize: 12, lineHeight: 16, fontWeight: '900' },
  participants: { minHeight: 84, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 10 },
  participant: { width: 124, alignItems: 'center', gap: 2 },
  avatar: { width: 38, height: 38, borderRadius: 19, alignItems: 'center', justifyContent: 'center', backgroundColor: '#3A2163', borderWidth: 1, borderColor: '#70569F' },
  avatarActive: { backgroundColor: '#FFD66B', borderColor: '#FFF0B4' },
  participantLabel: { color: '#B7A9D5', fontSize: 11, lineHeight: 15 },
  participantName: { width: '100%', color: '#FFF8E5', fontSize: 13, lineHeight: 18, fontWeight: '800', textAlign: 'center' },
  magicLink: { width: 40, height: 2, alignItems: 'center', justifyContent: 'center', backgroundColor: '#70569F' },
  stage: { alignItems: 'center', gap: 14, padding: 24, borderRadius: 8, backgroundColor: '#3A2163', borderWidth: 2, borderColor: '#D7A72C' },
  stageTitle: { color: '#FFF8E5', fontSize: 22, lineHeight: 29, fontWeight: '900', textAlign: 'center' },
  stageDetail: { color: '#D8CBFF', fontSize: 15, lineHeight: 23, textAlign: 'center' },
  codeRow: { flexDirection: 'row', gap: 7 },
  codeDigit: { width: 42, height: 52, borderRadius: 8, backgroundColor: '#FFF8E5', borderWidth: 2, borderColor: '#FFD66B', alignItems: 'center', justifyContent: 'center' },
  codeDigitText: { color: '#2B164D', fontSize: 25, lineHeight: 31, fontWeight: '900' },
  waiting: { minHeight: 260, alignItems: 'center', justifyContent: 'center', gap: 16, padding: 28, borderRadius: 8, backgroundColor: '#3A2163', borderWidth: 1, borderColor: '#70569F' },
  gameGap: { gap: 18 },
  envelope: { alignItems: 'center', gap: 9, padding: 26, borderRadius: 8, backgroundColor: '#FFD66B', borderWidth: 3, borderColor: '#FFF0B4' },
  envelopeTitle: { color: '#2B164D', fontSize: 22, lineHeight: 29, fontWeight: '900' },
  envelopeText: { color: '#4B365E', fontSize: 14, lineHeight: 21, textAlign: 'center' },
  spellBook: { position: 'relative', gap: 17, padding: 18, borderRadius: 8, backgroundColor: '#FFF8E5', borderWidth: 3, borderColor: '#D7A72C' },
  spellBookHeading: { flexDirection: 'row', gap: 11, alignItems: 'flex-start' },
  headingCopy: { flex: 1, gap: 3 },
  spellBookTitle: { color: '#2B164D', fontSize: 21, lineHeight: 28, fontWeight: '900' },
  spellBookDetail: { color: '#5C4A6D', fontSize: 14, lineHeight: 21 },
  pillGroup: { gap: 8 },
  pillLabel: { color: '#7B5C20', fontSize: 13, lineHeight: 18, fontWeight: '900' },
  pillRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 7 },
  pill: { minHeight: 34, justifyContent: 'center', paddingHorizontal: 11, paddingVertical: 6, borderRadius: 999, backgroundColor: '#EEE3CA', borderWidth: 1, borderColor: '#D6C19A' },
  pillSelected: { backgroundColor: '#2B164D', borderColor: '#2B164D' },
  pillText: { color: '#5C4A6D', fontSize: 12, lineHeight: 16, fontWeight: '700' },
  pillTextSelected: { color: '#FFF8E5' },
  incantation: { gap: 4, padding: 13, borderRadius: 8, backgroundColor: '#F0E9D8', borderLeftWidth: 4, borderLeftColor: '#D7A72C' },
  incantationLabel: { color: '#8A6420', fontSize: 12, lineHeight: 16, fontWeight: '900' },
  incantationText: { color: '#2B164D', fontSize: 14, lineHeight: 21, fontWeight: '700' },
  flyingPill: { position: 'absolute', right: 24, bottom: 38, flexDirection: 'row', alignItems: 'center', gap: 5, borderRadius: 999, paddingHorizontal: 11, paddingVertical: 7, backgroundColor: '#FFD66B', borderWidth: 1, borderColor: '#B77D09' },
  flyingPillText: { color: '#2B164D', fontSize: 12, lineHeight: 16, fontWeight: '900' },
  imageFrame: { overflow: 'hidden', aspectRatio: 1, borderRadius: 8, borderWidth: 4, borderColor: '#D7A72C', backgroundColor: '#3A2163' },
  imageFrameCompact: { width: '100%', aspectRatio: 1, borderWidth: 2 },
  magicImage: { width: '100%', height: '100%' },
  imageFallback: { minHeight: 280, alignItems: 'center', justifyContent: 'center', gap: 8, padding: 22, borderRadius: 8, borderWidth: 3, borderStyle: 'dashed', borderColor: '#D7A72C', backgroundColor: '#3A2163' },
  imageFallbackCompact: { minHeight: 130, borderWidth: 2 },
  imageFallbackText: { color: '#FFF8E5', fontSize: 15, lineHeight: 21, fontWeight: '900', textAlign: 'center' },
  imageFallbackDetail: { color: '#D8CBFF', fontSize: 12, lineHeight: 18, textAlign: 'center' },
  resultWrap: { alignItems: 'center', gap: 16 },
  resultHeading: { color: '#FFD66B', fontSize: 23, lineHeight: 30, fontWeight: '900', textAlign: 'center' },
  ratingBook: { width: '100%', flexDirection: 'row', padding: 8, borderRadius: 8, backgroundColor: '#FFF8E5', borderWidth: 3, borderColor: '#D7A72C' },
  resultPage: { flex: 1, gap: 8, padding: 8 },
  bookSpine: { width: 2, marginVertical: 8, backgroundColor: '#D7A72C' },
  pageTitle: { color: '#2B164D', fontSize: 15, lineHeight: 20, fontWeight: '900', textAlign: 'center' },
  pageSubtitle: { color: '#8A6420', fontSize: 11, lineHeight: 15, fontWeight: '900' },
  termText: { color: '#5C4A6D', fontSize: 12, lineHeight: 18, fontWeight: '700' },
  stamp: { minWidth: 172, alignItems: 'center', paddingHorizontal: 16, paddingVertical: 10, borderRadius: 8, borderWidth: 5, borderColor: '#F05454', backgroundColor: 'rgba(89, 18, 41, 0.55)' },
  stampTop: { color: '#FFE4E4', fontSize: 16, lineHeight: 20, fontWeight: '900' },
  stampScore: { color: '#FFFFFF', fontSize: 35, lineHeight: 41, fontWeight: '900' },
  resultHelp: { flexDirection: 'row', alignItems: 'flex-start', gap: 10, padding: 14, borderRadius: 8, backgroundColor: '#3A2163', borderWidth: 1, borderColor: '#70569F' },
  resultHelpText: { flex: 1, color: '#E0D5FF', fontSize: 13, lineHeight: 20 },
  whiteFlash: { ...StyleSheet.absoluteFill, backgroundColor: '#FFFFFF', borderRadius: 8 },
  error: { color: '#FFB7C1', fontSize: 14, lineHeight: 20, fontWeight: '700', textAlign: 'center' },
  modalShade: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 22, backgroundColor: 'rgba(16, 5, 34, 0.82)' },
  scrollModal: { width: '100%', maxWidth: 460, alignItems: 'center', gap: 14, padding: 26, borderRadius: 8, backgroundColor: '#FFF8E5', borderWidth: 4, borderColor: '#D7A72C' },
  scrollTitle: { color: '#2B164D', fontSize: 25, lineHeight: 32, fontWeight: '900' },
  scrollCopy: { color: '#5C4A6D', fontSize: 16, lineHeight: 25, textAlign: 'center' },
  dismiss: { minHeight: 38, justifyContent: 'center', paddingHorizontal: 14 },
  dismissText: { color: '#74588A', fontSize: 14, lineHeight: 20, fontWeight: '800' },
});
