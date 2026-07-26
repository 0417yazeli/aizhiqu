import { Redirect, Tabs } from 'expo-router';
import BookOpen from 'lucide-react-native/icons/book-open';
import Home from 'lucide-react-native/icons/house';
import UserRound from 'lucide-react-native/icons/user-round';
import UsersRound from 'lucide-react-native/icons/users-round';

import { LoadingState, Screen } from '@/components/ui';
import { Colors, Layout } from '@/constants/design';
import { useSession } from '@/providers/session-provider';

export default function TabsLayout() {
  const { loading, session } = useSession();
  if (loading) return <Screen scroll={false}><LoadingState /></Screen>;
  if (!session) return <Redirect href="/login" />;

  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: Colors.primary,
        tabBarInactiveTintColor: Colors.textMuted,
        tabBarStyle: { height: Layout.tabBarHeight, backgroundColor: Colors.surface, borderTopColor: Colors.border },
        tabBarLabelStyle: { fontSize: 12, fontWeight: '600', paddingBottom: 6 },
        tabBarItemStyle: { paddingTop: 7 },
      }}>
      <Tabs.Screen name="index" options={{ title: '首页', tabBarIcon: ({ color }) => <Home size={22} color={color} /> }} />
      <Tabs.Screen name="categories" options={{ title: '分类', tabBarIcon: ({ color }) => <BookOpen size={22} color={color} /> }} />
      <Tabs.Screen name="mentor" options={{ title: '师徒', tabBarIcon: ({ color }) => <UsersRound size={22} color={color} /> }} />
      <Tabs.Screen name="profile" options={{ title: '我的', tabBarIcon: ({ color }) => <UserRound size={22} color={color} /> }} />
    </Tabs>
  );
}
