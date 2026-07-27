export type User = {
  id: string;
  username: string;
  nickname: string;
};

export type AuthSession = {
  accessToken: string;
  refreshToken: string;
  accessTokenExpiresInSeconds: number;
  user: User;
};

export type Category = {
  id: string;
  slug: string;
  name: string;
};

export type ContentSummary = {
  id: string;
  type: 'ARTICLE' | 'VIDEO';
  title: string;
  summary: string;
  coverUrl: string | null;
  categoryName: string;
  difficulty: string;
  durationMinutes: number;
  favorite: boolean;
};

export type ContentDetail = ContentSummary & {
  body: string;
  mediaUrl: string | null;
  sourceName: string;
  ageMin: number;
  ageMax: number;
};

export type HistoryItem = {
  content: ContentSummary;
  progressSeconds: number;
  completed: boolean;
  lastViewedAt: string;
};

export type TaskItems = {
  roles: string[];
  scenes: string[];
  tones: string[];
  requirements: string[];
  checkItems: string[];
};

export type LearningTask = {
  id: string;
  slug: string;
  title: string;
  description: string;
  items: TaskItems;
};

export type RoomStatus =
  | 'WAITING_FOR_NOVICE'
  | 'NOVICE_WORKING'
  | 'WAITING_FOR_MENTOR'
  | 'WAITING_FOR_NOVICE_CONFIRM'
  | 'COMPLETED'
  | 'EXPIRED'
  | 'CANCELLED';

export type RoomSnapshot = {
  id: string;
  taskId: string;
  taskTitle: string;
  inviteCode: string;
  status: RoomStatus;
  currentUserRole: 'MENTOR' | 'NOVICE';
  mentor: User;
  novice: User | null;
  submission: {
    roleItem: string;
    sceneItem: string;
    toneItem: string;
    requirementItem: string;
    promptText: string;
    createdAt: string;
  } | null;
  review: {
    goalChecked: boolean;
    contextChecked: boolean;
    formatChecked: boolean;
    constraintChecked: boolean;
    suggestion: string;
    optimizedPrompt: string;
    createdAt: string;
  } | null;
  badgeCode: string | null;
  expiresAt: string;
  createdAt: string;
  completedAt: string | null;
};

export type MagicGameStatus = 'LOBBY' | 'ROUND_1' | 'ROUND_2' | 'RESULT' | 'EXPIRED' | 'CANCELLED';

export type MagicGameSnapshot = {
  id: string;
  inviteCode: string;
  status: MagicGameStatus;
  currentUserRole: 'MENTOR' | 'NOVICE';
  mentor: User;
  novice: User | null;
  mentorTerms: string[];
  mentorPrompt: string | null;
  mentorImageUrl: string | null;
  noviceTerms: string[];
  novicePrompt: string | null;
  noviceImageUrl: string | null;
  matchScore: number | null;
  nextRoomId: string | null;
  expiresAt: string;
  createdAt: string;
  completedAt: string | null;
};

export type BlindBoxGameStatus = 'LOBBY' | 'DISCOVERY' | 'VOICE_BRIEFING' | 'PROMPT_WRITING' | 'IMAGE_GENERATING' | 'AI_JUDGING' | 'RESULT' | 'EXPIRED' | 'CANCELLED';

export type BlindBoxSnapshot = {
  id: string;
  inviteCode: string;
  status: BlindBoxGameStatus;
  currentUserRole: 'BOSS' | 'DESIGNER';
  boss: User;
  designer: User | null;
  task: { id: string; source: string; sketchUrl: string; vagueRequirement: string; questions: string[] } | null;
  realRequirements: string | null;
  discoveryHistory: { question: string; answer: string }[];
  freeQuestionUsed: boolean;
  audioUrl: string | null;
  audioMimeType: string | null;
  designerPrompt: string | null;
  imageUrl: string | null;
  score: { promptScore: number | null; imageScore: number | null; totalScore: number | null; comment: string | null; matchedDetails: string[]; missingDetails: string[]; error: string | null };
  nextRoomId: string | null;
  version: number;
  expiresAt: string;
  createdAt: string;
  completedAt: string | null;
};

export type TruthGameStatus = 'LOBBY' | 'QUESTIONING' | 'ANSWERING' | 'VOTING' | 'EVIDENCE_PICK' | 'RESULT' | 'EXPIRED' | 'CANCELLED';
export type TruthGameRole = 'UNDERCOVER' | 'DETECTIVE';
export type TruthGameSlot = 'ONE' | 'TWO';
export type TruthConstraint = 'CATCHPHRASE' | 'FIVE_CHARS';
export type TruthGameSpeaker = 'DETECTIVE' | TruthGameSlot;

export type TruthGameSnapshot = {
  id: string;
  inviteCode: string;
  status: TruthGameStatus;
  currentUserRole: TruthGameRole;
  undercover: User;
  detective: User | null;
  character: { id: string; name: string; traits: string[]; catchphrase: string; speakingStyle: string } | null;
  controlledSlot: TruthGameSlot | null;
  roundNumber: number;
  activeConstraint: TruthConstraint | null;
  messages: { id: string; roundNumber: number; speaker: TruthGameSpeaker; body: string; createdAt: string }[];
  suspectsTyping: boolean;
  tools: { mirrorAvailable: boolean; constraintAvailable: boolean; signalAvailable: boolean; peekAvailable: boolean };
  voteSlot: TruthGameSlot | null;
  evidenceMessageId: string | null;
  reveal: { aiSlot: TruthGameSlot; humanSlot: TruthGameSlot; detectiveCorrect: boolean; evidenceExplanation: string; badges: string[] } | null;
  nextRoomId: string | null;
  expiresAt: string;
  createdAt: string;
  completedAt: string | null;
};

export type JailbreakGameStatus = 'LOBBY' | 'BRIEFING' | 'OPERATOR_INPUT' | 'RESOLVING' | 'FEEDBACK' | 'LEVEL_CLEAR' | 'GAME_OVER' | 'GAME_SUCCESS' | 'CANCELLED' | 'EXPIRED';
export type JailbreakRole = 'INTEL' | 'OPERATOR';
export type JailbreakFeedbackOutcome = 'SUCCESS' | 'FAILED' | 'FIREWALL';

export type JailbreakGameSnapshot = {
  id: string;
  inviteCode: string;
  status: JailbreakGameStatus;
  host: boolean;
  currentUserRole: JailbreakRole | null;
  members: { user: User; role: JailbreakRole | null; ready: boolean }[];
  levelNumber: number;
  roundNumber: number;
  hp: number;
  attemptsUsed: number;
  attemptsRemaining: number;
  resolutionError: string | null;
  intel: {
    levelName: string;
    target: string;
    bannedWords: string[];
    hints: string[];
    sentAudioCount: number;
    feedback: { outcome: JailbreakFeedbackOutcome; guardReply: string | null; reason: string | null; evidence: string | null } | null;
  } | null;
  operator: {
    audioClips: { id: string; index: number; url: string; mimeType: string; durationMillis: number }[];
    feedback: { message: string; retryAvailable: boolean } | null;
  } | null;
  version: number;
  expiresAt: string;
  createdAt: string;
  completedAt: string | null;
};

export type ApiErrorBody = {
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
  details?: Record<string, unknown>;
};
