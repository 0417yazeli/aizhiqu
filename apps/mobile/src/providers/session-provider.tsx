import { createContext, type PropsWithChildren, useContext, useEffect, useMemo, useState } from 'react';

import {
  initializeSession,
  login as loginRequest,
  logout as logoutRequest,
  register as registerRequest,
  subscribeSession,
} from '@/lib/api';
import type { AuthSession } from '@/lib/types';

type SessionContextValue = {
  session: AuthSession | null;
  loading: boolean;
  login: typeof loginRequest;
  register: typeof registerRequest;
  logout: typeof logoutRequest;
};

const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: PropsWithChildren) {
  const [session, setSession] = useState<AuthSession | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const unsubscribe = subscribeSession(setSession);
    void initializeSession()
      .then(setSession)
      .catch(() => setSession(null))
      .finally(() => setLoading(false));
    return unsubscribe;
  }, []);

  const value = useMemo(
    () => ({ session, loading, login: loginRequest, register: registerRequest, logout: logoutRequest }),
    [session, loading]
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) throw new Error('useSession must be used inside SessionProvider');
  return context;
}
