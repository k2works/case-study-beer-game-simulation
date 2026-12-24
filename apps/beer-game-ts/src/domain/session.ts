import type { Actor } from './actor.js';
import type { CommitMode, Game, GameSettings } from './game.js';
import { ROLES, type Role } from './role.js';
import {
  initialRoleStates,
  simulateWeek,
  type RoleStates,
  type RoleWeekResult,
} from './simulate-week.js';
import {
  DecisionConflictError,
  DecisionsChangedError,
  DomainError,
  IncompleteDecisionsError,
  NotPausedError,
  PermissionError,
  Quantity,
  SAVE_LIMIT,
  SaveLimitReachedError,
  SessionEndedError,
  SessionPausedError,
  StaleError,
  WeekAdvancedError,
} from './values.js';

export type SessionStatus = 'ACTIVE' | 'PAUSED' | 'ENDED';

/** 代理入力の保存者 */
export const PROXY_OPERATOR = 'FACILITATOR';

export interface Decision {
  quantity: number;
  /** 役割ごとの版。古い版の更新を拒否し、変更を黙って失わない */
  version: number;
  /** 保存した参加者 ID。代理入力なら `PROXY_OPERATOR` */
  savedBy: string;
  /**
   * 保存の時刻。集約は設定せず（時計を持たない）、永続化が、新しく保存された入力に保存の時刻を付ける。
   * 既に保存されている入力は、読み込んだ時刻のまま引き継がれる。未保存（まだ永続化していない）なら無い。
   */
  savedAt?: Date;
}

/** 役割別の週結果（その週の発注を含む） */
export interface RoleWeekRecord extends RoleWeekResult {
  order: number;
}
export interface WeekRecord {
  week: number;
  /** 手動（進行役）か自動（全役割の保存）か */
  commitKind: 'MANUAL' | 'AUTO';
  roles: Readonly<Record<Role, RoleWeekRecord>>;
}

/** Session 集約（進行）。不変。操作は新しい Session とイベントを返す。
 *
 * @term セッション | ゲームの進行状態（週・状態・版・役割の状態・意思決定）を持つ実行単位 | ドメインモデル ユビキタス言語
 *
 * @core 進行（プレイ） | 4 役割の意思決定を揃えて週を一度だけ確定する整合性の土台。週・役割別の状態・発注・履歴を持ち、共同入力と自動確定の不変条件を守る
 *
 * @landmark ddd 戦術的設計 進行の集約。週・役割別の状態・発注・履歴を持ち、確定と自動確定の不変条件を守る。Game とは別の集約にして、更新の競合を小さくしている。
 */
export interface Session {
  id: string;
  gameId: string;
  status: SessionStatus;
  /** 週の確定と、入力の変更のたびに増える */
  version: number;
  week: number;
  settings: GameSettings;
  /** 役割 → 担当の参加者 ID の一覧（開始時点の写し。共同担当を含む） */
  holders: Readonly<Record<Role, readonly string[]>>;
  states: RoleStates;
  decisions: Readonly<Partial<Record<Role, Decision>>>;
  history: readonly WeekRecord[];
}

/**
 * 進行で起きた事実の一覧。過去形の名前で、起きたことだけを表す。
 *
 * @guidedTour event-sourcing 20 事実を決める 進行で起きた事実の一覧（過去形）。現在の状態の正本ではなく、操作者と入力値を残す監査の記録として追記される。状態は集約の行から読み戻す（完全なイベントソーシングはしない）。
 */
export type SessionEvent =
  | { type: 'SessionStarted'; gameId: string; sessionId: string }
  | {
      type: 'DecisionSaved';
      sessionId: string;
      /** 入力した週（出力で、週ごとの意思決定を識別する） */
      week: number;
      role: Role;
      quantity: number;
      savedBy: string;
      version: number;
    }
  | {
      type: 'ProxyDecisionSubmitted';
      sessionId: string;
      week: number;
      role: Role;
      quantity: number;
      version: number;
      operator: typeof PROXY_OPERATOR;
      /** 操作の時刻（ISO 8601）。監査の記録 */
      at: string;
    }
  | { type: 'WeekCommitted'; sessionId: string; record: WeekRecord }
  | { type: 'AutoCommitChanged'; sessionId: string; commitMode: CommitMode }
  | { type: 'SessionPaused'; sessionId: string }
  | { type: 'SessionResumed'; sessionId: string }
  | { type: 'SessionEnded'; sessionId: string };

export interface SessionOutcome {
  session: Session;
  events: SessionEvent[];
}

export function startSession(game: Game, sessionId: string): SessionOutcome {
  if (game.status !== 'STARTED')
    throw new DomainError('開始済みのゲームからだけ、進行を始められます');
  const holders = {} as Record<Role, readonly string[]>;
  for (const role of ROLES) {
    const ids = game.assignments[role] ?? [];
    if (ids.length === 0) throw new DomainError(`${role} に参加者がいません`);
    holders[role] = ids;
  }
  const session: Session = {
    id: sessionId,
    gameId: game.id,
    status: 'ACTIVE',
    version: 0,
    week: 1,
    settings: game.settings,
    holders,
    states: initialRoleStates(game.settings),
    decisions: {},
    history: [],
  };
  return {
    session,
    events: [{ type: 'SessionStarted', gameId: game.id, sessionId }],
  };
}

/**
 * 役割の入れ替え（H4）に合わせて、その役割の担当者を差し替える。版を進める。
 * 入れ替えの記録（`RoleReplaced`）は Game 側のイベントが持つので、ここはイベントを足さない。
 * 旧担当者が保存した入力（`decisions[role].savedBy`）は、入力者のラベルのために、そのまま残す。
 */
export function replaceHolders(
  session: Session,
  role: Role,
  participantId: string,
): Session {
  requireNotEnded(session);
  return {
    ...session,
    version: session.version + 1,
    holders: { ...session.holders, [role]: [participantId] },
  };
}

function requireNotEnded(session: Session): void {
  if (session.status === 'ENDED') throw new SessionEndedError();
}

function requireActive(session: Session): void {
  requireNotEnded(session);
  if (session.status === 'PAUSED') throw new SessionPausedError();
}

/** 要求した週が現在の週と違えば、拒否する（版が違っても、週の判定が先） */
function requireCurrentWeek(session: Session, requestedWeek?: number): void {
  if (requestedWeek !== undefined && requestedWeek !== session.week)
    throw new WeekAdvancedError(requestedWeek, session.week);
}

function requireFacilitator(actor: Actor, operation: string): void {
  if (actor.kind !== 'FACILITATOR')
    throw new PermissionError(`${operation}は進行役だけができます`);
}

/** 進行役が停止する。停止中は、参加者の保存と週の確定を拒否する */
export function pauseSession(session: Session, actor: Actor): SessionOutcome {
  requireFacilitator(actor, '停止');
  requireActive(session);
  return {
    session: { ...session, status: 'PAUSED', version: session.version + 1 },
    events: [{ type: 'SessionPaused', sessionId: session.id }],
  };
}

/**
 * 進行役が再開する。最後の確定済みの週の次から、入力を続けられる。
 * 自動確定のゲームで、停止中に入力がそろっていれば、再開と同じ操作の中で確定する。
 */
export function resumeSession(session: Session, actor: Actor): SessionOutcome {
  requireFacilitator(actor, '再開');
  requireNotEnded(session);
  if (session.status !== 'PAUSED') throw new NotPausedError();
  return withAutoCommit(
    { ...session, status: 'ACTIVE', version: session.version + 1 },
    [{ type: 'SessionResumed', sessionId: session.id }],
  );
}

/**
 * 進行役が確定方式を変える（いつでも。停止中も）。自動へ切り替えたとき、進行中で入力がそろっていれば、同じ操作の中で確定する。
 */
export function changeCommitMode(
  session: Session,
  actor: Actor,
  commitMode: CommitMode,
): SessionOutcome {
  requireFacilitator(actor, '確定方式の変更');
  requireNotEnded(session);
  if (session.settings.commitMode === commitMode)
    throw new DomainError('すでにその確定方式です');
  return withAutoCommit(
    {
      ...session,
      version: session.version + 1,
      settings: { ...session.settings, commitMode },
    },
    [{ type: 'AutoCommitChanged', sessionId: session.id, commitMode }],
  );
}

/**
 * @core 進行（プレイ） | 入力の保存の規則。担当の役割・進行中・範囲・版の一致を確かめ、古い画面からの上書きを拒否する。自動確定のときは、最後の保存と同じ操作で週を確定する
 *
 * @guidedTour cqrs 30 コマンド側 進行の規則（入力の保存）を判断し、新しい集約と事実（イベント）を返す。引数の集約を書き換えず、時刻も DB も知らない。返した集約と事実が、次に保存される。
 *
 * @guidedTour event-sourcing 10 事実を決める 規則を判断して、起きた事実（`DecisionSaved` など）を決める。集約は書き換えず、新しい集約と事実の組を返す。
 *
 * @landmark architecture 核 進行の規則。入力の保存・週の確定などを、集約と引数から結果を決める純粋な関数に集める。外側の層は、これを呼んで保存するだけ。
 *
 * @guidedTour walking-skeleton 50 ドメイン ルールの本体その 1。担当の役割だけが、進行中に、範囲内の数量を、版が一致するときだけ保存できる。自動確定のゲームでは、最後の保存で、同じ操作の中で週を確定する。
 */
export function saveDecision(
  session: Session,
  actor: Actor,
  role: Role,
  quantity: number,
  expectedVersion: number,
  /** 保存する週（画面が見ている週）。現在の週と違えば `WeekAdvancedError`。省略時は確かめない */
  requestedWeek?: number,
): SessionOutcome {
  requireActive(session);
  if (actor.kind !== 'PARTICIPANT') {
    throw new PermissionError(
      '進行役は、参加者の保存ではなく代理入力を使ってください',
    );
  }
  if (!session.holders[role].includes(actor.participantId)) {
    throw new PermissionError(
      `${role} の担当ではないため、発注を保存できません`,
    );
  }
  requireCurrentWeek(session, requestedWeek);
  const { saved, decision } = storeDecision(
    session,
    role,
    quantity,
    expectedVersion,
    actor.participantId,
  );
  return withAutoCommit(saved, [
    {
      type: 'DecisionSaved',
      sessionId: session.id,
      week: session.week,
      role,
      quantity: decision.quantity,
      savedBy: actor.participantId,
      version: decision.version,
    },
  ]);
}

/**
 * 進行役の代理入力。進行中・停止中のどちらでもでき、操作者・役割・時刻・値をイベント（監査の記録）に残す。
 *
 * @term 代理入力 | 進行役が参加者に代わって入力する意思決定。入力値を履歴に残す | ドメインモデル ユビキタス言語
 */
export function proxyDecision(
  session: Session,
  actor: Actor,
  role: Role,
  quantity: number,
  expectedVersion: number,
  at: Date,
  /** 代理入力する週（画面が見ている週）。現在の週と違えば `WeekAdvancedError`。省略時は確かめない */
  requestedWeek?: number,
): SessionOutcome {
  requireFacilitator(actor, '代理入力');
  requireNotEnded(session);
  requireCurrentWeek(session, requestedWeek);
  const { saved, decision } = storeDecision(
    session,
    role,
    quantity,
    expectedVersion,
    PROXY_OPERATOR,
  );
  return withAutoCommit(saved, [
    {
      type: 'ProxyDecisionSubmitted',
      sessionId: session.id,
      week: session.week,
      role,
      quantity: decision.quantity,
      version: decision.version,
      operator: PROXY_OPERATOR,
      at: at.toISOString(),
    },
  ]);
}

/** 範囲と版を検査して、役割の意思決定を保存する（参加者・代理で共通） */
function storeDecision(
  session: Session,
  role: Role,
  quantity: number,
  expectedVersion: number,
  savedBy: string,
): { saved: Session; decision: Decision } {
  const value = Quantity.of(quantity, session.settings.quantityMax);
  const current = session.decisions[role];
  if ((current?.version ?? 0) !== expectedVersion) {
    throw new DecisionConflictError(
      `他の操作で更新されています。最新の発注は ${current?.quantity ?? '未入力'} です`,
      current ? { ...current } : null,
    );
  }
  // 保存回数の上限（NF-C8。1 役割・1 週あたり。代理入力を含む）。版は受理された保存だけが進めるので、版が回数になる
  if ((current?.version ?? 0) >= SAVE_LIMIT) throw new SaveLimitReachedError();
  const decision: Decision = {
    quantity: value,
    version: expectedVersion + 1,
    savedBy,
  };
  return {
    decision,
    saved: {
      ...session,
      version: session.version + 1,
      decisions: { ...session.decisions, [role]: decision },
    },
  };
}

/** 自動確定: 最後の入力を保存した同じ操作の中で確定する（保存と確定の間に隙間を作らない）。停止中は確定しない */
function withAutoCommit(
  saved: Session,
  events: SessionEvent[],
): SessionOutcome {
  if (
    saved.status === 'ACTIVE' &&
    saved.settings.commitMode === 'AUTO' &&
    allDecided(saved)
  ) {
    const committed = applyCommit(saved, 'AUTO');
    return {
      session: committed.session,
      events: [...events, ...committed.events],
    };
  }
  return { session: saved, events };
}

const allDecided = (session: Session) =>
  ROLES.every((r) => session.decisions[r] !== undefined);

/**
 * @term 週確定 | 4 役割の意思決定から次週の状態を計算して確定する操作。一度だけ成立する | ドメインモデル ユビキタス言語
 *
 * @core 進行（プレイ） | 週を一度だけ確定する規則。4 役割がそろい、週と版が一致するときだけ確定し、計算は simulateWeek に任せて、役割別の週結果を履歴に積む
 *
 * @guidedTour walking-skeleton 60 ドメイン ルールの本体その 2。進行役だけが、4 役割の発注がそろい、週と版が一致するときだけ確定できる（確認した後に入力が変わったら拒否）。計算は `simulateWeek` に任せ、役割別の週結果を履歴に積む。
 */
export function commitWeek(
  session: Session,
  actor: Actor,
  request: { week: number; version: number },
): SessionOutcome {
  requireFacilitator(actor, '週の確定');
  requireActive(session);
  requireCurrentWeek(session, request.week);
  if (request.version !== session.version) {
    throw new StaleError(
      '確認した後に入力が変更されました（版が一致しません）。再読み込みしてください',
    );
  }
  requireAllDecided(session);
  return applyCommit(session, 'MANUAL');
}

/**
 * 共有の契約の確定。確認の時点で見ていた、役割ごとの入力の版（`basis`）が、現在と同じときだけ確定できる。
 * 判定の順は「週が違う → `WeekAdvancedError`」「週が同じで `basis` が現在と違う → `DecisionsChangedError`」「入力が揃っていない →
 * `IncompleteDecisionsError`」。
 */
export function commitWeekWithBasis(
  session: Session,
  actor: Actor,
  request: { requestedWeek: number; basis: Readonly<Record<Role, number>> },
): SessionOutcome {
  requireFacilitator(actor, '週の確定');
  requireActive(session);
  requireCurrentWeek(session, request.requestedWeek);
  if (
    ROLES.some((r) => (session.decisions[r]?.version ?? 0) !== request.basis[r])
  )
    throw new DecisionsChangedError(session.week, session.decisions);
  requireAllDecided(session);
  return applyCommit(session, 'MANUAL');
}

/** 4 役割の発注がそろっていなければ、不足する役割を示して拒否する */
function requireAllDecided(session: Session): void {
  const missing = ROLES.filter((r) => session.decisions[r] === undefined);
  if (missing.length > 0) {
    throw new IncompleteDecisionsError(
      '4 役割の発注がそろっていないため、確定できません',
      missing,
      missing.map((r) => ({
        problem: `${r} の発注がありません`,
        fix: `${r} の発注を入力してください`,
      })),
    );
  }
}

/** 4 役割の発注がそろっている前提で、週を確定する（手動・自動で共通） */
function applyCommit(
  session: Session,
  kind: 'MANUAL' | 'AUTO',
): SessionOutcome {
  const orders = Object.fromEntries(
    ROLES.map((r) => [r, session.decisions[r]!.quantity]),
  ) as Record<Role, number>;
  const demand = session.settings.demand[session.week - 1] ?? 0;
  const { states, results } = simulateWeek(
    session.states,
    demand,
    orders,
    session.settings,
  );
  const record: WeekRecord = {
    week: session.week,
    commitKind: kind,
    roles: Object.fromEntries(
      ROLES.map((r) => [r, { ...results[r], order: orders[r] }]),
    ) as Record<Role, RoleWeekRecord>,
  };
  const ended = session.week >= session.settings.finalWeek;
  const next: Session = {
    ...session,
    status: ended ? 'ENDED' : 'ACTIVE',
    version: session.version + 1,
    week: ended ? session.week : session.week + 1,
    states,
    decisions: {},
    history: [...session.history, record],
  };
  const events: SessionEvent[] = [
    { type: 'WeekCommitted', sessionId: session.id, record },
  ];
  if (ended) events.push({ type: 'SessionEnded', sessionId: session.id });
  return { session: next, events };
}
