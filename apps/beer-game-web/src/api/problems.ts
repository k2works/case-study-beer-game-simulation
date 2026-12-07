import { ApiError, NetworkError } from './errors';
import type { DecisionEditor, DecisionEntry, ErrorCode } from './types';

/**
 * エラーの code から、画面の文言を引く辞書。正本は docs/design/beer-game-kotlin/ui-design.md の
 * 「エラーの code と表示の辞書」。`Record<ErrorCode, ...>` なので、code が増えると型エラーで漏れが分かる。
 * null は、設計書が文言を定めていない code（一般の文言と相関 ID を示す）。
 */
export const DECISIONS_CHANGED_TEXT = '確定の前に入力が変わりました。最新の値を確認してください。';

/** 競合の見出し（同じ役割の共同担当が先に保存した）。 */
export const DECISION_CONFLICT_TEXT = '他の人が先に保存しました。';

const TEXTS: Record<ErrorCode, string | null> = {
    'session.decision_conflict': DECISION_CONFLICT_TEXT,
    'session.week_advanced': null, // 週が要るので、下で組み立てる
    'session.decisions_changed': DECISIONS_CHANGED_TEXT,
    'session.already_started': 'すでに開始されています。',
    'session.already_ended': '終了しました。入力できません。',
    // 未開始の入力。停止中は session.paused と区別する（B5 の判断項目 6）。文言は提案（ui-design に定めが無かった）
    'session.not_active': 'ゲームはまだ開始されていません。',
    // B5 の追加。session.paused の文言は ui-design の競合の表（停止中の保存）。以降は提案の文言（Step 7）
    'session.paused': '停止中です。進行役の再開を待ってください。',
    'session.not_paused': '停止中ではありません。',
    'session.save_limit_reached': 'この週の保存回数の上限に達しました。進行役に確認してください。',
    // 資格の失効・再発行の画面は B6 以降。code の辞書だけ先に定める（提案の文言）
    'game.credential_already_revoked': 'この資格はすでに失効しています。',
    'game.credential_not_revoked': '失効していない資格は再発行できません。',
    'game.not_ended': 'ゲームが終了するまで、振り返りは開けません。',
    'game.invitation_not_found': '観察用の招待が見つかりません。',
    // 体験（B17）。画面は一次卸を選ばせず、自動の役割へ代理入力もしないので、ふだんは出ない
    'game.role_not_playable_in_scenario': '一次卸は自動で進むため、立場として選べません。',
    'session.role_is_auto': 'この立場は自動で進むため、代わりに入力できません。',
    'session.scenario_requires_auto_commit': '体験のゲームは、自動確定のまま進みます。',
    // みんなで体験（B18）
    'game.no_human_role_in_experience':
        '人の立場が 1 つもありません。参加者が立場を選んでから開始してください。',
    'session.last_human_role': '最後の人の立場は、自動に切り替えられません。',
    'session.incomplete_decisions': null,
    'game.invitation_invalid': null, // 送った資格の種類から選ぶので、下で組み立てる
    // 設計書に文言が無い。受付の終了という理由（Gherkin AC1.2.2）を示す仮置き
    'game.not_preparing': '参加の受付は終了しています。',
    'game.already_created': null,
    'game.participant_not_found': null,
    'game.start_condition_not_met': '各役割に 1 人以上が必要です。',
    'validation.invalid_input': null,
    'app.retry_exhausted': '操作が混み合っています。もう一度お試しください。',
    'app.idempotency_key_reused': '操作を確認できませんでした。もう一度操作してください。',
    'app.unauthorized': 'この画面を開く権限がありません。',
    'app.internal': '問題が発生しました。時間をおいて、もう一度お試しください。',
    'app.not_ready': null,
    // 参加・復帰の専用のレート制限（B5 Step 5）。文言は提案（ui-design は「未決」）
    'app.rate_limited': '試行が多すぎます。しばらく待って、もう一度お試しください。',
    'request.too_large': null,
    'request.not_found': null,
    'request.method_not_allowed': null,
};

const INVITATION_TEXTS = {
    joinCode: '参加コードが無効です。進行役に確認してください。',
    observerInvitation: '招待が無効です（失効または期限切れ）。進行役に確認してください。',
    returnCredential: '復帰用の資格が無効です。進行役に確認してください。',
} as const;

/** 失敗の文言を選ぶときの文脈。 */
export interface ProblemContext {
    /** 要求した週（session.week_advanced の文言に入れる）。 */
    week?: number;
    /** 画面が送った資格の種類（game.invitation_invalid の文言を選ぶ）。 */
    credential?: keyof typeof INVITATION_TEXTS;
}

export interface ShownProblem {
    text: string;
    correlationId?: string;
    /** 権限が無い（参加の画面への導線を出す）。 */
    unauthorized: boolean;
}

/** 競合の見出し。最新の値の保存者が進行役の代理入力のとき（ui-design「代理入力が上書きした場合」）。 */
export const PROXY_OVERWRITE_TEXT = '進行役が代理で入力しました。';

/**
 * 競合（session.decision_conflict）の本文の `latest`（最新の入力）を、形を確かめて取り出す。
 * 応答は信頼できない入力なので、数量・版・保存者の種別・保存の時刻が揃っていなければ null（一般の失敗として扱う）。
 */
export function latestOf(error: ApiError): DecisionEntry | null {
    const latest: unknown = error.body['latest'];
    if (typeof latest !== 'object' || latest === null) return null;
    const entry = latest as Partial<DecisionEntry>;
    const editor = entry.editor as Partial<DecisionEditor> | undefined;
    const valid =
        typeof entry.quantity === 'number' &&
        typeof entry.version === 'number' &&
        typeof entry.savedAt === 'string' &&
        typeof editor === 'object' &&
        editor !== null &&
        (editor.kind === 'PARTICIPANT' || editor.kind === 'FACILITATOR_PROXY') &&
        typeof editor.isSelf === 'boolean';
    return valid ? (entry as DecisionEntry) : null;
}

export const weekAdvancedText = (week: number): string => `第 ${week} 週はすでに確定されています。`;

function isErrorCode(code: string | undefined): code is ErrorCode {
    return code !== undefined && Object.hasOwn(TEXTS, code);
}

function fallbackText(status: number | undefined): string {
    if (status === undefined) return '通信に失敗しました。接続を確認して、もう一度お試しください。';
    if (status === 401 || status === 403) return '権限がありません。';
    if (status >= 500)
        return 'サーバーで問題が発生しました。時間をおいて、もう一度お試しください。';
    return '処理できませんでした。';
}

/**
 * 失敗を、利用者に見せる文言にする。辞書に無い code や、code の無い応答は、HTTP の区分（通信、権限、サーバー）の
 * 一般の文言にし、相関 ID を返す。想定外の例外も、握りつぶさず一般の文言にする。
 */
export function describeProblem(error: unknown, context: ProblemContext = {}): ShownProblem {
    if (error instanceof ApiError) {
        const code = error.code;
        const unauthorized =
            code === 'app.unauthorized' || error.status === 401 || error.status === 403;
        let text: string | null = null;
        if (code === 'session.week_advanced' && context.week !== undefined) {
            text = weekAdvancedText(context.week);
        } else if (
            context.credential &&
            (code === 'game.invitation_invalid' || code === 'app.unauthorized')
        ) {
            // 資格を送った操作（参加・復帰）の 403 は、不明・失効・期限切れ・別のゲームを区別しない同じ本文。
            // 復帰は app.unauthorized で返る。どちらも、送った資格の種類から文言を選ぶ（ui-design）
            text = INVITATION_TEXTS[context.credential];
        } else if (code === 'game.invitation_invalid') {
            text = '無効な資格です。進行役に確認してください。';
        } else if (isErrorCode(code)) {
            text = TEXTS[code];
        }
        return {
            text: text ?? fallbackText(error.status),
            correlationId: error.correlationId,
            unauthorized,
        };
    }
    if (error instanceof NetworkError) {
        return { text: fallbackText(undefined), unauthorized: false };
    }
    return { text: '予期しない問題が発生しました。', unauthorized: false };
}
