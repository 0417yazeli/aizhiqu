import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Image } from 'expo-image';
import { useLocalSearchParams } from 'expo-router';
import BookOpen from 'lucide-react-native/icons/book-open';
import Heart from 'lucide-react-native/icons/heart';
import PlayCircle from 'lucide-react-native/icons/circle-play';
import ShieldCheck from 'lucide-react-native/icons/shield-check';
import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { ErrorState, LoadingState, Screen, StatusBadge } from '@/components/ui';
import { Colors, Radius, Space } from '@/constants/design';
import { apiRequest } from '@/lib/api';
import type { ContentDetail } from '@/lib/types';

export default function ContentDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [failedCoverId, setFailedCoverId] = useState<string | null>(null);
  const queryClient = useQueryClient();
  const content = useQuery({
    queryKey: ['content', id],
    enabled: !!id,
    queryFn: () => apiRequest<ContentDetail>(`/api/contents/${id}`, { auth: 'optional' }),
  });

  const favorite = useMutation({
    mutationFn: async () => {
      if (content.data?.favorite) {
        await apiRequest<void>(`/api/favorites/${id}`, { method: 'DELETE' });
      } else {
        await apiRequest<void>(`/api/favorites/${id}`, { method: 'PUT' });
      }
    },
    onSuccess: () => {
      queryClient.setQueryData<ContentDetail>(['content', id], (old) => old ? { ...old, favorite: !old.favorite } : old);
      queryClient.invalidateQueries({ queryKey: ['favorites'] });
      queryClient.invalidateQueries({ queryKey: ['contents'] });
    },
  });

  useEffect(() => {
    if (!id || !content.data) return;
    apiRequest<void>(`/api/history/${id}`, {
      method: 'PUT',
      body: { progressSeconds: 0, completed: content.data.type === 'ARTICLE' },
    }).then(() => queryClient.invalidateQueries({ queryKey: ['history'] })).catch(() => undefined);
  }, [content.data, id, queryClient]);

  if (content.isLoading) return <Screen><LoadingState label="正在打开学习内容" /></Screen>;
  if (content.isError || !content.data) return <Screen><ErrorState onRetry={() => content.refetch()} /></Screen>;

  const item = content.data;
  return (
    <Screen>
      {item.coverUrl && failedCoverId !== item.id ? (
        <Image
          source={{ uri: item.coverUrl }}
          style={styles.cover}
          contentFit="cover"
          transition={150}
          onError={() => setFailedCoverId(item.id)}
        />
      ) : null}
      <View style={styles.heading}>
        <View style={styles.metaRow}>
          <StatusBadge label={item.type === 'VIDEO' ? '视频' : '图文'} tone={item.type === 'VIDEO' ? 'blue' : 'green'} />
          <Text style={styles.meta}>{item.categoryName} · {item.durationMinutes}分钟 · {item.ageMin}-{item.ageMax}岁</Text>
        </View>
        <View style={styles.titleRow}>
          <Text style={styles.title}>{item.title}</Text>
          <Pressable
            accessibilityLabel={item.favorite ? '取消收藏' : '收藏'}
            onPress={() => favorite.mutate()}
            style={({ pressed }) => [styles.iconButton, pressed && styles.pressed]}>
            <Heart size={22} color={item.favorite ? Colors.red : Colors.textMuted} fill={item.favorite ? Colors.red : 'transparent'} />
          </Pressable>
        </View>
        <Text style={styles.summary}>{item.summary}</Text>
      </View>

      {item.type === 'VIDEO' ? (
        <View style={styles.videoPlaceholder}>
          <PlayCircle size={36} color={Colors.primary} />
          <View style={styles.videoCopy}>
            <Text style={styles.videoTitle}>{item.mediaUrl ? '视频资源已准备' : '比赛版视频资源待接入'}</Text>
            <Text style={styles.videoDetail}>即使视频暂时不可用，也可以阅读下方知识内容继续学习。</Text>
          </View>
        </View>
      ) : null}

      <View style={styles.bodySection}>
        <View style={styles.sectionHeading}>
          <BookOpen size={20} color={Colors.primary} />
          <Text style={styles.sectionTitle}>学习内容</Text>
        </View>
        {item.body.split('\n').filter(Boolean).map((paragraph, index) => (
          <Text style={styles.body} key={`${index}-${paragraph.slice(0, 12)}`}>{paragraph}</Text>
        ))}
      </View>

      <View style={styles.sourceBand}>
        <ShieldCheck size={20} color={Colors.green} />
        <View style={styles.sourceCopy}>
          <Text style={styles.sourceLabel}>内容来源</Text>
          <Text style={styles.sourceValue}>{item.sourceName}</Text>
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  cover: { width: '100%', aspectRatio: 16 / 9, borderRadius: Radius.md, backgroundColor: Colors.surfaceMuted },
  heading: { gap: Space.md },
  metaRow: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: Space.sm },
  meta: { color: Colors.textMuted, fontSize: 13, lineHeight: 18 },
  titleRow: { flexDirection: 'row', alignItems: 'flex-start', gap: Space.md },
  title: { flex: 1, color: Colors.text, fontSize: 27, lineHeight: 35, fontWeight: '800' },
  iconButton: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center', borderRadius: 22, backgroundColor: Colors.surface, borderWidth: 1, borderColor: Colors.border },
  pressed: { opacity: 0.7 },
  summary: { color: Colors.textMuted, fontSize: 16, lineHeight: 25 },
  videoPlaceholder: { flexDirection: 'row', alignItems: 'center', gap: Space.md, paddingVertical: Space.lg, borderTopWidth: 1, borderBottomWidth: 1, borderColor: Colors.border },
  videoCopy: { flex: 1, gap: 3 },
  videoTitle: { color: Colors.text, fontSize: 16, lineHeight: 22, fontWeight: '700' },
  videoDetail: { color: Colors.textMuted, fontSize: 13, lineHeight: 19 },
  bodySection: { gap: Space.md },
  sectionHeading: { flexDirection: 'row', alignItems: 'center', gap: Space.sm },
  sectionTitle: { color: Colors.text, fontSize: 20, lineHeight: 26, fontWeight: '800' },
  body: { color: Colors.text, fontSize: 16, lineHeight: 28 },
  sourceBand: { flexDirection: 'row', alignItems: 'center', gap: Space.md, paddingVertical: Space.lg, borderTopWidth: 1, borderTopColor: Colors.border },
  sourceCopy: { flex: 1, gap: 2 },
  sourceLabel: { color: Colors.textMuted, fontSize: 12, lineHeight: 16 },
  sourceValue: { color: Colors.text, fontSize: 14, lineHeight: 20, fontWeight: '700' },
});
