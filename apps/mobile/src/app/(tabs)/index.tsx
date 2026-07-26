import { useQuery } from '@tanstack/react-query';
import { router } from 'expo-router';
import ArrowRight from 'lucide-react-native/icons/arrow-right';
import Sparkles from 'lucide-react-native/icons/sparkles';
import UsersRound from 'lucide-react-native/icons/users-round';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { ContentCard, ErrorState, LoadingState, PageHeader, Screen, SectionHeader, StatusBadge } from '@/components/ui';
import { Colors, Radius, Space } from '@/constants/design';
import { apiRequest } from '@/lib/api';
import { roomStatusLabels, roomStatusTone } from '@/lib/mentor';
import type { ContentSummary, RoomSnapshot } from '@/lib/types';
import { useSession } from '@/providers/session-provider';

export default function HomeScreen() {
  const { session } = useSession();
  const contents = useQuery({
    queryKey: ['contents', 'recommended'],
    queryFn: () => apiRequest<ContentSummary[]>('/api/contents?sort=recommended', { auth: 'optional' }),
  });
  const popular = useQuery({
    queryKey: ['contents', 'popular'],
    queryFn: () => apiRequest<ContentSummary[]>('/api/contents?sort=popular', { auth: 'optional' }),
  });
  const activeRoom = useQuery({
    queryKey: ['mentor-room', 'active'],
    queryFn: () => apiRequest<RoomSnapshot | null>('/api/mentor-rooms/active'),
  });

  return (
    <Screen>
      <PageHeader
        title="智趣AI学堂"
        subtitle={`${session?.user.nickname || '同学'}，今天从一个具体问题开始学习`}
      />

      <Pressable
        onPress={() => activeRoom.data ? router.push(`/mentor/${activeRoom.data.id}`) : router.push('/(tabs)/mentor')}
        style={({ pressed }) => [styles.mentorBand, pressed && styles.pressed]}>
        <View style={styles.mentorIcon}><UsersRound size={26} color={Colors.surface} /></View>
        <View style={styles.mentorCopy}>
          <Text style={styles.mentorEyebrow}>师徒协作</Text>
          <Text style={styles.mentorTitle}>{activeRoom.data ? activeRoom.data.taskTitle : '和伙伴一起完成AI试炼'}</Text>
          <Text style={styles.mentorDetail}>
            {activeRoom.data ? roomStatusLabels[activeRoom.data.status] : '新手实践，老手检查，一起比较修改前后的结果'}
          </Text>
        </View>
        {activeRoom.data ? <StatusBadge label="进行中" tone={roomStatusTone(activeRoom.data.status)} /> : <ArrowRight size={22} color={Colors.surface} />}
      </Pressable>

      <View style={styles.section}>
        <SectionHeader title="为你推荐" action={<Sparkles size={20} color={Colors.primary} />} />
        {contents.isLoading ? <LoadingState /> : contents.isError ? (
          <ErrorState onRetry={() => contents.refetch()} />
        ) : (
          contents.data?.slice(0, 3).map((item) => (
            <ContentCard key={item.id} item={item} onPress={() => router.push(`/content/${item.id}`)} />
          ))
        )}
      </View>

      <View style={styles.section}>
        <SectionHeader title="本周热门" />
        {popular.data?.slice(0, 3).map((item) => (
          <ContentCard key={item.id} item={item} onPress={() => router.push(`/content/${item.id}`)} />
        ))}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  section: { gap: Space.md },
  mentorBand: {
    minHeight: 132,
    flexDirection: 'row',
    alignItems: 'center',
    gap: Space.md,
    padding: Space.lg,
    borderRadius: Radius.md,
    backgroundColor: Colors.primary,
  },
  mentorIcon: { width: 48, height: 48, borderRadius: 8, backgroundColor: 'rgba(255,255,255,0.16)', alignItems: 'center', justifyContent: 'center' },
  mentorCopy: { flex: 1, gap: 3 },
  mentorEyebrow: { color: '#DDE7FF', fontSize: 12, lineHeight: 16, fontWeight: '700' },
  mentorTitle: { color: Colors.surface, fontSize: 18, lineHeight: 24, fontWeight: '800' },
  mentorDetail: { color: '#E7EDFF', fontSize: 13, lineHeight: 19 },
  pressed: { opacity: 0.84 },
});
