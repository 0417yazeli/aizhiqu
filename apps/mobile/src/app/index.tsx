import { Redirect } from 'expo-router';

import { LoadingState, Screen } from '@/components/ui';
import { useSession } from '@/providers/session-provider';

export default function IndexScreen() {
  const { loading, session } = useSession();
  if (loading) {
    return (
      <Screen scroll={false} contentStyle={{ flex: 1, justifyContent: 'center' }}>
        <LoadingState label="正在打开智趣AI学堂" />
      </Screen>
    );
  }
  return <Redirect href={session ? '/(tabs)' : '/login'} />;
}
