import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { GestureHandlerRootView } from 'react-native-gesture-handler';
import { SafeAreaProvider } from 'react-native-safe-area-context';

import { Colors } from '@/constants/design';
import { SessionProvider } from '@/providers/session-provider';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: { staleTime: 30_000, retry: 1 },
    mutations: { retry: 0 },
  },
});

export default function RootLayout() {
  return (
    <GestureHandlerRootView style={{ flex: 1 }}>
      <SafeAreaProvider>
        <QueryClientProvider client={queryClient}>
          <SessionProvider>
            <StatusBar style="dark" />
            <Stack
              screenOptions={{
                contentStyle: { backgroundColor: Colors.background },
                headerStyle: { backgroundColor: Colors.surface },
                headerTintColor: Colors.text,
                headerTitleStyle: { fontWeight: '700' },
                headerShadowVisible: false,
              }}>
              <Stack.Screen name="index" options={{ headerShown: false }} />
              <Stack.Screen name="login" options={{ headerShown: false }} />
              <Stack.Screen name="register" options={{ headerShown: false }} />
              <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
              <Stack.Screen name="content/[id]" options={{ title: '学习内容' }} />
              <Stack.Screen name="mentor/[id]" options={{ title: '师徒任务' }} />
              <Stack.Screen name="magic/index" options={{ headerShown: false }} />
              <Stack.Screen name="magic/[id]" options={{ headerShown: false }} />
              <Stack.Screen name="blind-box/index" options={{ headerShown: false }} />
              <Stack.Screen name="blind-box/[id]" options={{ headerShown: false }} />
              <Stack.Screen name="truth-game/index" options={{ headerShown: false }} />
              <Stack.Screen name="truth-game/[id]" options={{ headerShown: false }} />
              <Stack.Screen name="jailbreak-game/index" options={{ headerShown: false }} />
              <Stack.Screen name="jailbreak-game/[id]" options={{ headerShown: false }} />
            </Stack>
          </SessionProvider>
        </QueryClientProvider>
      </SafeAreaProvider>
    </GestureHandlerRootView>
  );
}
