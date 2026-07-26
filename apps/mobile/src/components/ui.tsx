import { Image } from 'expo-image';
import type { LucideIcon } from 'lucide-react-native';
import AlertCircle from 'lucide-react-native/icons/circle-alert';
import BookOpen from 'lucide-react-native/icons/book-open';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import LoaderCircle from 'lucide-react-native/icons/loader-circle';
import RefreshCw from 'lucide-react-native/icons/refresh-cw';
import Video from 'lucide-react-native/icons/video';
import { useState, type PropsWithChildren, type ReactNode } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  type TextInputProps,
  View,
  type ViewStyle,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { Colors, Layout, Radius, Space } from '@/constants/design';
import type { ContentSummary } from '@/lib/types';

export function Screen({
  children,
  scroll = true,
  contentStyle,
}: PropsWithChildren<{ scroll?: boolean; contentStyle?: ViewStyle }>) {
  const content = <View style={[styles.screenContent, contentStyle]}>{children}</View>;
  return (
    <SafeAreaView style={styles.safeArea} edges={['top']}>
      {scroll ? (
        <ScrollView
          contentContainerStyle={styles.scrollContent}
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}>
          {content}
        </ScrollView>
      ) : (
        content
      )}
    </SafeAreaView>
  );
}

export function PageHeader({ title, subtitle, action }: { title: string; subtitle?: string; action?: ReactNode }) {
  return (
    <View style={styles.pageHeader}>
      <View style={styles.pageHeaderCopy}>
        <Text style={styles.pageTitle}>{title}</Text>
        {subtitle ? <Text style={styles.pageSubtitle}>{subtitle}</Text> : null}
      </View>
      {action}
    </View>
  );
}

export function SectionHeader({ title, action }: { title: string; action?: ReactNode }) {
  return (
    <View style={styles.sectionHeader}>
      <Text style={styles.sectionTitle}>{title}</Text>
      {action}
    </View>
  );
}

export function AppButton({
  label,
  onPress,
  icon: Icon,
  loading,
  disabled,
  variant = 'primary',
}: {
  label: string;
  onPress: () => void;
  icon?: LucideIcon;
  loading?: boolean;
  disabled?: boolean;
  variant?: 'primary' | 'secondary' | 'danger';
}) {
  const inactive = disabled || loading;
  return (
    <Pressable
      accessibilityRole="button"
      disabled={inactive}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        variant === 'primary' && styles.buttonPrimary,
        variant === 'secondary' && styles.buttonSecondary,
        variant === 'danger' && styles.buttonDanger,
        pressed && !inactive && styles.buttonPressed,
        inactive && styles.buttonDisabled,
      ]}>
      {loading ? (
        <ActivityIndicator color={variant === 'secondary' ? Colors.primary : Colors.surface} />
      ) : Icon ? (
        <Icon size={19} color={variant === 'secondary' ? Colors.primary : Colors.surface} />
      ) : null}
      <Text style={[styles.buttonLabel, variant === 'secondary' && styles.buttonLabelSecondary]}>{label}</Text>
    </Pressable>
  );
}

export function TextField({ label, error, ...props }: TextInputProps & { label: string; error?: string }) {
  return (
    <View style={styles.fieldGroup}>
      <Text style={styles.fieldLabel}>{label}</Text>
      <TextInput
        {...props}
        placeholderTextColor={Colors.textMuted}
        style={[styles.textInput, props.multiline && styles.textArea, error && styles.textInputError, props.style]}
      />
      {error ? <Text style={styles.fieldError}>{error}</Text> : null}
    </View>
  );
}

export function SegmentedControl<T extends string>({
  value,
  options,
  onChange,
}: {
  value: T;
  options: { value: T; label: string }[];
  onChange: (value: T) => void;
}) {
  return (
    <View style={styles.segmented}>
      {options.map((option) => {
        const selected = value === option.value;
        return (
          <Pressable
            accessibilityRole="button"
            key={option.value}
            onPress={() => onChange(option.value)}
            style={[styles.segment, selected && styles.segmentSelected]}>
            <Text style={[styles.segmentLabel, selected && styles.segmentLabelSelected]}>{option.label}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}

export function ContentCard({ item, onPress }: { item: ContentSummary; onPress: () => void }) {
  const TypeIcon = item.type === 'VIDEO' ? Video : BookOpen;
  const [imageFailed, setImageFailed] = useState(false);

  return (
    <Pressable onPress={onPress} style={({ pressed }) => [styles.contentCard, pressed && styles.cardPressed]}>
      {item.coverUrl && !imageFailed ? (
        <Image
          source={{ uri: item.coverUrl }}
          style={styles.contentImage}
          contentFit="cover"
          transition={150}
          onError={() => setImageFailed(true)}
        />
      ) : (
        <View style={styles.contentImageFallback}>
          <TypeIcon size={28} color={Colors.primary} />
        </View>
      )}
      <View style={styles.contentCopy}>
        <View style={styles.contentMetaRow}>
          <TypeIcon size={14} color={Colors.primary} />
          <Text style={styles.contentMeta}>{item.categoryName} · {item.durationMinutes}分钟</Text>
        </View>
        <Text style={styles.contentTitle} numberOfLines={2}>{item.title}</Text>
        <Text style={styles.contentSummary} numberOfLines={2}>{item.summary}</Text>
      </View>
      <ChevronRight size={20} color={Colors.textMuted} />
    </Pressable>
  );
}

export function LoadingState({ label = '正在加载' }: { label?: string }) {
  return (
    <View style={styles.stateBox}>
      <LoaderCircle size={24} color={Colors.primary} />
      <Text style={styles.stateTitle}>{label}</Text>
    </View>
  );
}

export function ErrorState({ message, onRetry }: { message?: string; onRetry?: () => void }) {
  return (
    <View style={styles.stateBox}>
      <AlertCircle size={28} color={Colors.red} />
      <Text style={styles.stateTitle}>{message || '加载失败，请稍后重试'}</Text>
      {onRetry ? <AppButton label="重新加载" icon={RefreshCw} onPress={onRetry} variant="secondary" /> : null}
    </View>
  );
}

export function EmptyState({ title, detail }: { title: string; detail?: string }) {
  return (
    <View style={styles.stateBox}>
      <Text style={styles.stateTitle}>{title}</Text>
      {detail ? <Text style={styles.stateDetail}>{detail}</Text> : null}
    </View>
  );
}

export function StatusBadge({ label, tone = 'blue' }: { label: string; tone?: 'blue' | 'green' | 'amber' | 'red' }) {
  const toneStyle = {
    blue: { backgroundColor: Colors.primarySoft, color: Colors.primary },
    green: { backgroundColor: Colors.greenSoft, color: Colors.green },
    amber: { backgroundColor: Colors.amberSoft, color: Colors.amber },
    red: { backgroundColor: Colors.redSoft, color: Colors.red },
  }[tone];
  return (
    <View style={[styles.badge, { backgroundColor: toneStyle.backgroundColor }]}>
      <Text style={[styles.badgeText, { color: toneStyle.color }]}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: Colors.background },
  scrollContent: { flexGrow: 1, alignItems: 'center' },
  screenContent: {
    width: '100%',
    maxWidth: Layout.maxWidth,
    paddingHorizontal: Layout.pagePadding,
    paddingTop: Space.md,
    paddingBottom: 96,
    gap: Space.xl,
  },
  pageHeader: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: Space.lg },
  pageHeaderCopy: { flex: 1, gap: Space.xs },
  pageTitle: { color: Colors.text, fontSize: 28, lineHeight: 34, fontWeight: '800' },
  pageSubtitle: { color: Colors.textMuted, fontSize: 14, lineHeight: 21 },
  sectionHeader: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  sectionTitle: { color: Colors.text, fontSize: 19, lineHeight: 24, fontWeight: '700' },
  button: {
    minHeight: Layout.controlHeight,
    borderRadius: Radius.md,
    paddingHorizontal: Space.lg,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: Space.sm,
    borderWidth: 1,
  },
  buttonPrimary: { backgroundColor: Colors.primary, borderColor: Colors.primary },
  buttonSecondary: { backgroundColor: Colors.surface, borderColor: Colors.primary },
  buttonDanger: { backgroundColor: Colors.red, borderColor: Colors.red },
  buttonPressed: { opacity: 0.82 },
  buttonDisabled: { opacity: 0.5 },
  buttonLabel: { color: Colors.surface, fontSize: 16, lineHeight: 20, fontWeight: '700' },
  buttonLabelSecondary: { color: Colors.primary },
  fieldGroup: { gap: Space.sm },
  fieldLabel: { color: Colors.text, fontSize: 14, lineHeight: 18, fontWeight: '700' },
  textInput: {
    minHeight: Layout.controlHeight,
    borderRadius: Radius.md,
    borderWidth: 1,
    borderColor: Colors.border,
    backgroundColor: Colors.surface,
    color: Colors.text,
    fontSize: 16,
    paddingHorizontal: Space.md,
    paddingVertical: Space.sm,
  },
  textArea: { minHeight: 112, textAlignVertical: 'top', paddingTop: Space.md },
  textInputError: { borderColor: Colors.red },
  fieldError: { color: Colors.red, fontSize: 13, lineHeight: 18 },
  segmented: {
    minHeight: 44,
    flexDirection: 'row',
    padding: 3,
    borderRadius: Radius.md,
    backgroundColor: Colors.surfaceMuted,
  },
  segment: { flex: 1, minHeight: 38, alignItems: 'center', justifyContent: 'center', borderRadius: 6, paddingHorizontal: 6 },
  segmentSelected: { backgroundColor: Colors.surface },
  segmentLabel: { color: Colors.textMuted, fontSize: 14, fontWeight: '600' },
  segmentLabelSelected: { color: Colors.primary },
  contentCard: {
    minHeight: 110,
    flexDirection: 'row',
    alignItems: 'center',
    gap: Space.md,
    padding: Space.md,
    backgroundColor: Colors.surface,
    borderRadius: Radius.md,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  cardPressed: { opacity: 0.82 },
  contentImage: { width: 86, height: 86, borderRadius: 6, backgroundColor: Colors.surfaceMuted },
  contentImageFallback: { width: 86, height: 86, borderRadius: 6, backgroundColor: Colors.primarySoft, alignItems: 'center', justifyContent: 'center' },
  contentCopy: { flex: 1, gap: 4 },
  contentMetaRow: { flexDirection: 'row', alignItems: 'center', gap: 5 },
  contentMeta: { color: Colors.primary, fontSize: 12, lineHeight: 16, fontWeight: '600' },
  contentTitle: { color: Colors.text, fontSize: 16, lineHeight: 21, fontWeight: '700' },
  contentSummary: { color: Colors.textMuted, fontSize: 13, lineHeight: 18 },
  stateBox: { minHeight: 160, alignItems: 'center', justifyContent: 'center', gap: Space.md, padding: Space.xl },
  stateTitle: { color: Colors.text, fontSize: 16, lineHeight: 22, fontWeight: '700', textAlign: 'center' },
  stateDetail: { color: Colors.textMuted, fontSize: 14, lineHeight: 20, textAlign: 'center' },
  badge: { alignSelf: 'flex-start', borderRadius: 999, paddingHorizontal: 10, paddingVertical: 5 },
  badgeText: { fontSize: 12, lineHeight: 16, fontWeight: '700' },
});
