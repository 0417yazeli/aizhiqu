import { useQuery, useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import Bookmark from 'lucide-react-native/icons/bookmark';
import Clock3 from 'lucide-react-native/icons/clock-3';
import LogOut from 'lucide-react-native/icons/log-out';
import UserRound from 'lucide-react-native/icons/user-round';
import { useState } from 'react';
import { Alert, Platform, Pressable, StyleSheet, Text, View } from 'react-native';

import { ContentCard, EmptyState, ErrorState, LoadingState, PageHeader, Screen, SectionHeader } from '@/components/ui';
import { Colors, Space } from '@/constants/design';
import { apiRequest } from '@/lib/api';
import type { ContentSummary, HistoryItem, User } from '@/lib/types';
import { useSession } from '@/providers/session-provider';

export default function ProfileScreen() {
  const { logout } = useSession();
  const [loggingOut, setLoggingOut] = useState(false);
  const queryClient = useQueryClient();
  const me = useQuery({ queryKey: ['me'], queryFn: () => apiRequest<User>('/api/users/me') });
  const favorites = useQuery({ queryKey: ['favorites'], queryFn: () => apiRequest<ContentSummary[]>('/api/favorites') });
  const history = useQuery({ queryKey: ['history'], queryFn: () => apiRequest<HistoryItem[]>('/api/history') });

  async function performLogout() {
    if (loggingOut) return;
    setLoggingOut(true);
    try {
      await logout();
      queryClient.clear();
      router.replace('/login');
    } finally {
      setLoggingOut(false);
    }
  }

  function confirmLogout() {
    if (Platform.OS === 'web') {
      if (window.confirm('确认退出当前账号吗？')) void performLogout();
      return;
    }
    Alert.alert('退出登录', '确认退出当前账号吗？', [
      { text: '取消', style: 'cancel' },
      { text: '退出', style: 'destructive', onPress: () => void performLogout() },
    ]);
  }

  return (
    <Screen>
      <PageHeader title="我的" subtitle="学习记录会跟随账号在不同设备同步" action={
        <Pressable accessibilityRole="button" accessibilityLabel="退出登录" disabled={loggingOut} onPress={confirmLogout} style={({ pressed }) => [styles.logoutButton, (pressed || loggingOut) && styles.logoutButtonPressed]}>
          <LogOut size={20} color={Colors.red} />
        </Pressable>
      } />
      <View style={styles.profileBand}>
        <View style={styles.avatar}><UserRound size={28} color={Colors.primary} /></View>
        <View style={styles.profileCopy}>
          <Text style={styles.nickname}>{me.data?.nickname || '加载中'}</Text>
          <Text style={styles.username}>@{me.data?.username || '...'}</Text>
        </View>
      </View>

      <View style={styles.section}>
        <SectionHeader title="收藏" action={<Bookmark size={19} color={Colors.primary} />} />
        {favorites.isLoading ? <LoadingState /> : favorites.isError ? <ErrorState onRetry={() => favorites.refetch()} /> : favorites.data?.length ? (
          favorites.data.slice(0, 3).map((item) => <ContentCard key={item.id} item={item} onPress={() => router.push(`/content/${item.id}`)} />)
        ) : <EmptyState title="还没有收藏" detail="在内容详情页点击收藏即可保存" />}
      </View>

      <View style={styles.section}>
        <SectionHeader title="最近学习" action={<Clock3 size={19} color={Colors.green} />} />
        {history.data?.length ? history.data.slice(0, 3).map((entry) => (
          <ContentCard key={entry.content.id} item={entry.content} onPress={() => router.push(`/content/${entry.content.id}`)} />
        )) : <EmptyState title="暂无学习记录" />}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  section: { gap: Space.md },
  profileBand: { flexDirection: 'row', alignItems: 'center', gap: Space.md, paddingVertical: Space.md, borderBottomWidth: 1, borderBottomColor: Colors.border },
  avatar: { width: 52, height: 52, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: Colors.primarySoft },
  profileCopy: { flex: 1, gap: 2 },
  nickname: { color: Colors.text, fontSize: 20, lineHeight: 26, fontWeight: '800' },
  username: { color: Colors.textMuted, fontSize: 14, lineHeight: 20 },
  logoutButton: { width: 42, height: 42, borderRadius: 8, alignItems: 'center', justifyContent: 'center', borderWidth: 1, borderColor: Colors.red, backgroundColor: Colors.redSoft },
  logoutButtonPressed: { opacity: 0.55 },
});
