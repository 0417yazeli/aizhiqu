import { Link, router } from 'expo-router';
import BrainCircuit from 'lucide-react-native/icons/brain-circuit';
import UserPlus from 'lucide-react-native/icons/user-plus';
import { useState } from 'react';
import { KeyboardAvoidingView, Platform, StyleSheet, Text, View } from 'react-native';

import { AppButton, Screen, TextField } from '@/components/ui';
import { Colors, Space } from '@/constants/design';
import { ApiClientError } from '@/lib/api';
import { useSession } from '@/providers/session-provider';

export default function RegisterScreen() {
  const { register } = useSession();
  const [username, setUsername] = useState('');
  const [nickname, setNickname] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function submit() {
    setError('');
    if (!/^[A-Za-z0-9_]{4,24}$/.test(username)) {
      setError('用户名须为4-24位字母、数字或下划线');
      return;
    }
    if (nickname.trim().length < 2) {
      setError('昵称至少需要2个字符');
      return;
    }
    if (password.length < 8) {
      setError('密码至少需要8位');
      return;
    }
    if (password !== confirmPassword) {
      setError('两次输入的密码不一致');
      return;
    }
    setSubmitting(true);
    try {
      await register({ username, nickname: nickname.trim(), password });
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
        <View style={styles.heading}>
          <BrainCircuit size={32} color={Colors.primary} />
          <View style={styles.headingCopy}>
            <Text style={styles.title}>创建学习账号</Text>
            <Text style={styles.subtitle}>注册后可以跨设备保存收藏、历史和师徒记录</Text>
          </View>
        </View>
        <View style={styles.form}>
          <TextField label="用户名" value={username} onChangeText={setUsername} autoCapitalize="none" autoCorrect={false} placeholder="4-24位字母、数字或下划线" />
          <TextField label="昵称" value={nickname} onChangeText={setNickname} maxLength={20} placeholder="在师徒任务中显示的名字" />
          <TextField label="密码" value={password} onChangeText={setPassword} secureTextEntry placeholder="至少8位" />
          <TextField label="确认密码" value={confirmPassword} onChangeText={setConfirmPassword} secureTextEntry onSubmitEditing={submit} placeholder="再次输入密码" />
          {error ? <Text style={styles.error}>{error}</Text> : null}
          <AppButton label="注册并进入学堂" icon={UserPlus} onPress={submit} loading={submitting} />
          <Text style={styles.switchText}>已有账号？ <Link href="/login" style={styles.link}>返回登录</Link></Text>
        </View>
      </Screen>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1, backgroundColor: Colors.background },
  content: { paddingVertical: 32, gap: Space.xxl },
  heading: { flexDirection: 'row', alignItems: 'flex-start', gap: Space.md },
  headingCopy: { flex: 1, gap: Space.xs },
  title: { color: Colors.text, fontSize: 26, lineHeight: 33, fontWeight: '800' },
  subtitle: { color: Colors.textMuted, fontSize: 14, lineHeight: 21 },
  form: { gap: Space.lg },
  error: { color: Colors.red, fontSize: 14, lineHeight: 20 },
  switchText: { color: Colors.textMuted, fontSize: 14, textAlign: 'center' },
  link: { color: Colors.primary, fontWeight: '700' },
});
