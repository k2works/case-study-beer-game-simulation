import {
    ROLES,
    type AutoPlayerPolicy,
    type DecisionEditor,
    type Role,
    type SessionStatus,
    type SettingsField,
    type SettingsKind,
} from './api/types';

/** 利用者に見せる語は、日本語の表示名の辞書から取る（英語の列挙値を直接表示しない）。 */
export const ROLE_LABELS: Record<Role, string> = {
    RETAILER: '小売店',
    WHOLESALER: '二次卸',
    DISTRIBUTOR: '一次卸',
    FACTORY: '工場',
};

/** 体験（体験シナリオ）での立場の名前（D12 案 A）。一次卸は常に自動の中継。 */
export const EXPERIENCE_ROLE_LABELS: Record<Role, string> = {
    RETAILER: '小売業者',
    WHOLESALER: '卸売業者',
    DISTRIBUTOR: '一次卸',
    FACTORY: 'ビール工場',
};

/** ほかの立場（自動プレイヤー）の進め方の名前。 */
export const AUTO_POLICY_LABELS: Record<AutoPlayerPolicy, string> = {
    RESTORE_INVENTORY: '在庫を戻す（物語に近い）',
    PASS_THROUGH: '中継（受注と同じ数を発注）',
};

/** 画面に並べる順（小売店から工場へ。画面イメージの順）。 */
export const ROLE_ORDER: readonly Role[] = ROLES;

export const SESSION_STATUS_LABELS: Record<SessionStatus, string> = {
    ACTIVE: '進行中',
    PAUSED: '停止中',
    ENDED: '終了',
};

/** 「第 3 週」と役割・状態の区切り（画面イメージの全角の空白）。ソースに全角の空白を直接書かない（lint）。 */
export const WEEK_SEPARATOR = String.fromCodePoint(0x3000);

/**
 * 保存の時刻を「時:分」（24 時間）で示す。[timeZone] を省くと、ブラウザの時刻帯。
 * 例: 「鈴木さんが 10:42 に保存」。秒と日付は、共同入力の判断に要らないので出さない。
 */
export const formatClock = (iso: string, timeZone?: string): string =>
    new Intl.DateTimeFormat('ja-JP', {
        hour: '2-digit',
        minute: '2-digit',
        hourCycle: 'h23',
        ...(timeZone === undefined ? {} : { timeZone }),
    }).format(new Date(iso));

/**
 * 保存した人の呼び名。自分なら「あなた」、進行役の代理入力なら「進行役（代理入力）」、共同担当なら「○○さん」。
 * 表示名はサーバーが、同じ役割の共同担当と進行役にだけ返す（無いときは「共同担当」）。
 */
export const editorName = (editor: DecisionEditor): string => {
    if (editor.isSelf) return 'あなた';
    if (editor.kind === 'FACILITATOR_PROXY') return '進行役（代理入力）';
    return `${editor.displayName ?? '共同担当'}さん`;
};

/** 招待の期限などの日時を「月/日 時:分」（24 時間）で示す。[timeZone] を省くと、ブラウザの時刻帯。 */
export const formatDateTime = (iso: string, timeZone?: string): string =>
    new Intl.DateTimeFormat('ja-JP', {
        month: 'numeric',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hourCycle: 'h23',
        ...(timeZone === undefined ? {} : { timeZone }),
    }).format(new Date(iso));

/** 入力欄の名称。工場は「生産要請数」、流通役は「発注数」。 */
export const decisionFieldLabel = (role: Role): string =>
    role === 'FACTORY' ? '生産要請数' : '発注数';

/** 設定の種別と、変更した項目の呼び名（B7）。 */
export const SETTINGS_FIELD_LABELS: Record<SettingsField, string> = {
    INITIAL_INVENTORY: '初期在庫',
    INITIAL_FLOW: '初期の流れ',
    ORDER_DELAY: '注文の遅延',
    SHIPMENT_DELAY: '配送の遅延',
    PRODUCTION_DELAY: '生産の遅延',
    HOLDING_COST: '在庫の単価',
    BACKLOG_COST: '受注残の単価',
    DISCLOSURE: '公開範囲',
};

/** 「キット準拠」か、「カスタム（変更: 初期在庫、配送の遅延）」か、「体験シナリオ: ラバーズ・ビール」（B17）。 */
export const settingsText = (kind: SettingsKind, changed: readonly SettingsField[]): string => {
    if (kind === 'KIT') return 'キット準拠';
    if (kind === 'SCENARIO') return '体験シナリオ: ラバーズ・ビール';
    return `カスタム（変更: ${changed.map((field) => SETTINGS_FIELD_LABELS[field]).join('、')}）`;
};

/**
 * 体験のチェーンの行（小売業者から工場へ）。自分の立場に「あなた」、自動の立場に「自動」を添える。
 * 例: 「チェーン: 小売業者（あなた）→ 卸売業者（自動）→ 一次卸（自動）→ ビール工場（自動）」
 */
export const experienceChainText = (
    self: Role,
    autoRoles: Partial<Record<Role, unknown>>,
): string =>
    `チェーン: ${ROLE_ORDER.map((role) => {
        const note = role === self ? '（あなた）' : role in autoRoles ? '（自動）' : '';
        return `${EXPERIENCE_ROLE_LABELS[role]}${note}`;
    }).join('→ ')}`;

/** 体験の週の確定の案内。一人で体験（人の立場が 1 つ）はすぐ確定し、みんなで体験は全員の発注がそろうと確定する（B18）。 */
export const experienceCommitText = (autoRoles: Partial<Record<Role, unknown>>): string =>
    Object.keys(autoRoles).length >= ROLE_ORDER.length - 1
        ? '発注を保存すると、すぐに週が確定します。'
        : '全員の発注がそろうと、週が確定します。';

/** 入力を待っている人の立場の名前（みんなで体験。値は含めない。AC7.2.3）。 */
export const waitingRolesText = (roles: readonly Role[]): string =>
    `入力を待っている立場: ${roles.map((role) => EXPERIENCE_ROLE_LABELS[role]).join('、')}`;
