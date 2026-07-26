import { useQuery } from '@tanstack/react-query';
import { router } from 'expo-router';
import { useMemo, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { ContentCard, EmptyState, ErrorState, LoadingState, PageHeader, Screen, SegmentedControl } from '@/components/ui';
import { Colors, Space } from '@/constants/design';
import { apiRequest } from '@/lib/api';
import type { Category, ContentSummary } from '@/lib/types';

type ContentFilter = 'ALL' | 'ARTICLE' | 'VIDEO';

export default function CategoriesScreen() {
  const [type, setType] = useState<ContentFilter>('ALL');
  const [category, setCategory] = useState<string>('all');
  const categories = useQuery({ queryKey: ['categories'], queryFn: () => apiRequest<Category[]>('/api/categories', { auth: 'none' }) });
  const contents = useQuery({ queryKey: ['contents', 'all'], queryFn: () => apiRequest<ContentSummary[]>('/api/contents?sort=newest', { auth: 'optional' }) });

  const filtered = useMemo(() => (contents.data || []).filter((item) => {
    const typeMatches = type === 'ALL' || item.type === type;
    const categoryName = categories.data?.find((itemCategory) => itemCategory.slug === category)?.name;
    return typeMatches && (category === 'all' || item.categoryName === categoryName);
  }), [categories.data, category, contents.data, type]);

  return (
    <Screen>
      <PageHeader title="内容分类" subtitle="按内容形式和AI主题寻找学习材料" />
      <SegmentedControl
        value={type}
        onChange={setType}
        options={[{ value: 'ALL', label: '全部' }, { value: 'ARTICLE', label: '图文' }, { value: 'VIDEO', label: '视频' }]}
      />
      <View style={styles.chips}>
        <CategoryChip label="全部主题" selected={category === 'all'} onPress={() => setCategory('all')} />
        {categories.data?.map((item) => (
          <CategoryChip key={item.id} label={item.name} selected={category === item.slug} onPress={() => setCategory(item.slug)} />
        ))}
      </View>
      <View style={styles.list}>
        {contents.isLoading ? <LoadingState /> : contents.isError ? <ErrorState onRetry={() => contents.refetch()} /> : filtered.length === 0 ? (
          <EmptyState title="没有符合条件的内容" detail="换一个分类继续看看" />
        ) : filtered.map((item) => (
          <ContentCard key={item.id} item={item} onPress={() => router.push(`/content/${item.id}`)} />
        ))}
      </View>
    </Screen>
  );
}

function CategoryChip({ label, selected, onPress }: { label: string; selected: boolean; onPress: () => void }) {
  return (
    <Pressable onPress={onPress} style={[styles.chip, selected && styles.chipSelected]}>
      <Text style={[styles.chipText, selected && styles.chipTextSelected]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: Space.sm },
  chip: { minHeight: 36, justifyContent: 'center', paddingHorizontal: Space.md, borderRadius: 18, backgroundColor: Colors.surface, borderWidth: 1, borderColor: Colors.border },
  chipSelected: { backgroundColor: Colors.primarySoft, borderColor: Colors.primary },
  chipText: { color: Colors.textMuted, fontSize: 13, fontWeight: '600' },
  chipTextSelected: { color: Colors.primary },
  list: { gap: Space.md },
});
