import { Link, router } from 'expo-router';
import BrainCircuit from 'lucide-react-native/icons/brain-circuit';
import LogIn from 'lucide-react-native/icons/log-in';
import { useState } from 'react';
import { KeyboardAvoidingView, Platform, StyleSheet, Text, View } from 'react-native';

import { ApiClientError } from '@/lib/api';
import { AppButton, Screen, TextField } from '@/components/ui';
import { Colors, Space } from '@/constants/design';
import { useSession } from '@/providers/session-provider';

export default function LoginScreen() {
  const { login } = useSession();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function submit() {
    setError('');
    if (!username.trim() || !password) {
      setError('请输入用户名和密码');
      return;
    }
    setSubmitting(true);
    try {
      await login({ username: username.trim(), password });
      router.replace('/(tabs)');
    } catch (caught) {
      setError(caught instanceof ApiClientError ? caught.message : '无法连接服务器，请检查网络');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <Screen contentStyle={styles.content}>
        <View style={styles.brand}>
          <View style={styles.brandMark}><BrainCircuit size={34} color={Colors.surface} /></View>
          <Text style={styles.brandName}>智趣AI学堂</Text>
          <Text style={styles.brandDescription}>学习AI，也学会帮助别人更好地使用AI</Text>
        </View>

        <View style={styles.form}>
          <Text style={styles.formTitle}>登录</Text>
          <TextField
            label="用户名"
            value={username}
            onChangeText={setUsername}
            autoCapitalize="none"
            autoCorrect={false}
            returnKeyType="next"
            placeholder="请输入用户名"
          />
          <TextField
            label="密码"
            value={password}
            onChangeText={setPassword}
            secureTextEntry
            returnKeyType="done"
            onSubmitEditing={submit}
            placeholder="请输入密码"
          />
          {error ? <Text style={styles.error}>{error}</Text> : null}
          <AppButton label="登录" icon={LogIn} onPress={submit} loading={submitting} />
          <Text style={styles.switchText}>
            还没有账号？ <Link href="/register" style={styles.link}>立即注册</Link>
          </Text>
        </View>
      </Screen>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1, backgroundColor: Colors.background },
  content: { flexGrow: 1, justifyContent: 'center', paddingVertical: 40, gap: 36 },
  brand: { alignItems: 'center', gap: Space.sm },
  brandMark: { width: 64, height: 64, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: Colors.primary },
  brandName: { color: Colors.text, fontSize: 32, lineHeight: 40, fontWeight: '800' },
  brandDescription: { color: Colors.textMuted, fontSize: 15, lineHeight: 22, textAlign: 'center' },
  form: { gap: Space.lg },
  formTitle: { color: Colors.text, fontSize: 22, lineHeight: 28, fontWeight: '800' },
  error: { color: Colors.red, fontSize: 14, lineHeight: 20 },
  switchText: { color: Colors.textMuted, fontSize: 14, textAlign: 'center' },
  link: { color: Colors.primary, fontWeight: '700' },
});
