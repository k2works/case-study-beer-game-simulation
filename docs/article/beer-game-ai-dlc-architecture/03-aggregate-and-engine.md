---
type: Article
title: "第 3 章 集約と計算"
description: "classic の GameService と、ai-dlc-v2 の GameSession と SimulationEngine を、発注の保存・冪等性・認可・週の確定・週の計算の実コードで比べる。"
tags: [article, architecture]
status: stable
generated: { by: claude-code, at: 2026-12-24T11:00:00Z }
---

# 第 3 章 集約と計算

本章は、同じ振る舞い（発注の保存と週の確定）を、classic と ai-dlc-v2 の実コードで並べて読みます。各節は「classic」「ai-dlc-v2」の順に、実ファイルからの引用（パスと行範囲つき）と、読みどころを置きます。省略は `// …` です。

## 3.0 構造と状態の全体図

引用する前に、全体像を図にします。名前はすべて、実ファイルで確かめたものです。

```mermaid
classDiagram
  class GameService {
    -games Map
    +submitDecision(actor, quantity, expectedVersion, key)
    +commitWeek(actor, expectedVersion, key, requestedWeek)
    -idempotent(game, key, request, action)
    -emit(game, eventType, data)
  }
  class simulateWeek {
    <<function>>
    +simulateWeek(prior, decisions, settings)
  }
  GameService ..> simulateWeek : 呼ぶ
```

```mermaid
classDiagram
  class SessionGateway {
    +confirmWeek(principal, gameId, week, key)
    +startGame(principal, gameId)
  }
  class AccessControl {
    +authorize(principal, action, scope)
    +requireDecisionActor(principal, gameId, role)
  }
  class GameSession {
    +submitDecision()
    +confirmWeek()
    -write(gameId, fn)
    -findReplay()
    -saveReplay()
  }
  class Store {
    <<interface>>
    +transact(gameId, fn)
    +readSnapshot(gameId)
  }
  class GameTx {
    <<interface>>
    +updateGame(update, expectedVersion, logs)
    +confirmRecords()
    +replaceSlots()
  }
  class computeWeek {
    <<function>>
  }
  SessionGateway --> AccessControl
  SessionGateway --> GameSession
  GameSession --> Store
  Store --> GameTx : transact の fn に渡す
  GameSession ..> computeWeek : 呼ぶ
```

図の読み方

- classic は、`GameService` が状態（`games`）と規則と通知（`emit`）を持ち、関数 `simulateWeek` を呼びます。クラスは 1 つです。
- ai-dlc-v2 は、`SessionGateway`、`AccessControl`、`GameSession`、`Store`（と `GameTx`）に責務が分かれ、`GameSession` は `Store` の向こうの状態を `GameTx` 経由で触ります。
- 計算の `simulateWeek` と `computeWeek` は、どちらもクラスではなく関数です。違いは入出力で、3.5 で読みます。

ゲームの状態の遷移も並べます。

```mermaid
stateDiagram-v2
  [*] --> LOBBY
  LOBBY --> ACTIVE
  ACTIVE --> ACTIVE : 週の確定
  ACTIVE --> ENDED : 最終週の確定
  ENDED --> [*]
```

```mermaid
stateDiagram-v2
  [*] --> preparing
  preparing --> running : startGame
  running --> paused : pauseGame
  paused --> running : resumeGame
  running --> running : confirmWeek
  running --> ended : 最終週の確定
  ended --> [*] : deleteGame
```

図の読み方

- classic の状態は `LOBBY`、`ACTIVE`、`ENDED`（`sessions.status` の `check` 制約）の 3 つです。ai-dlc-v2 の `GameStatus` は `preparing`、`running`、`paused`、`ended` の 4 つで、一時停止があります（`types.ts` の 30 行目）。
- どちらも、最終週の確定で終了へ進みます。ai-dlc-v2 だけ、終了後の削除（`deleteGame`）で行が消えます（第 4 章）。

## 3.1 発注の保存

参加者が自分の役割の発注数を保存する操作です。

### 判定の流れ

```mermaid
flowchart TD
  subgraph classic
    A1[鍵の有無] --> A2[認可]
    A2 --> A3[役割]
    A3 --> A4[状態 ACTIVE]
    A4 --> A5[数量の範囲]
    A5 --> A6[idempotent で再送の照合]
    A6 --> A7[版の確認]
  end
```

```mermaid
flowchart TD
  subgraph ai-dlc-v2
    B1[認可 requireDecisionActor] --> B2[鍵の有無]
    B2 --> B3[占有の中の再検査 recheckParticipant]
    B3 --> B4[再送の照合 findReplay]
    B4 --> B5[状態の検査]
    B5 --> B6[入力の検証]
    B6 --> B7[setDecision と updateGame]
  end
```

図の読み方

- classic は、数量の範囲の検査が再送の照合より前にあります。ai-dlc-v2 は、再送の照合が状態と入力の検査より前にあり、BR4.8 の順です。
- ai-dlc-v2 は、占有（行のロック）の前に認可、占有の中で再検査をします。classic は占有の外の判定が、認可と入力の検査までです。

### 保存の順序

```mermaid
sequenceDiagram
  participant P as 参加者
  participant H as 入口
  participant G as GameService
  P->>H: PUT decision (Idempotency-Key)
  H->>G: submitDecision(actor, quantity, expectedVersion, key)
  G->>G: authorizeParticipant, 状態と数量の検査
  G->>G: idempotent(…)
  G->>G: game.decisions.set, emit DecisionSubmitted
  G-->>H: role, quantity, version
```

```mermaid
sequenceDiagram
  participant P as 参加者
  participant H as 入口
  participant W as SessionGateway
  participant S as GameSession
  participant T as GameTx
  P->>H: PUT decision (Idempotency-Key)
  H->>W: submitDecision(principal, …)
  W->>S: authorize のあと submitDecision
  S->>T: transact で行を占有
  S->>T: recheckParticipant, findReplay
  S->>T: setDecision, updateGame(logs), saveIdempotency
  S-->>H: DecisionResult
```

図の読み方

- classic の保存は、メモリ上のオブジェクトの更新です。データベースへの書き込みは、このシーケンスの外側（第 4 章）で行われます。
- ai-dlc-v2 は、`GameTx` の操作として、同じ占有の中で保存まで進みます。

詳しくコードを読みます。

### classic: `submitDecision`

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（433〜459 行）

```typescript
  submitDecision(actor: Actor, quantity: number, expectedVersion: number, key: string) {
    if (!key) throw new Problem(400, 'IDEMPOTENCY_REQUIRED', 'Idempotency-Key is required');
    const game = this.authorizeParticipant(actor);
    if (!actor.role) throw new Problem(403, 'ROLE_REQUIRED', 'A role is required');
    if (game.session.status !== 'ACTIVE')
      throw new Problem(409, 'SESSION_NOT_ACTIVE', 'Session is not active');
    if (
      !Number.isSafeInteger(quantity) ||
      quantity < 0 ||
      quantity > DEFAULT_SETTINGS.quantityUpperBound
    )
      throw new Problem(400, 'INVALID_QUANTITY', 'Quantity must be a bounded integer');
    return this.idempotent(
      game,
      `decision:${actor.id}:${key}`,
      { quantity, expectedVersion },
      () => {
        const current = game.decisions.get(actor.role!);
        const version = current?.version ?? 0;
        if (expectedVersion !== version)
          throw new Problem(412, 'VERSION_CONFLICT', 'Decision version is stale', { version });
        game.decisions.set(actor.role!, { quantity, version: version + 1 });
        this.emit(game, 'DecisionSubmitted', { role: actor.role });
        return { role: actor.role, quantity, version: version + 1 };
      },
    );
  }
```

読みどころ

- 判定の順は「鍵の有無 → 認可 → 役割 → 状態（`ACTIVE`）→ 数量の範囲 → 冪等の照合（`this.idempotent`）→ 版の確認」です。数量と状態の検査が、冪等の照合より前にあります。
- 版は 2 種類あります。この操作は「意思決定の版」（`decisions` の `version`）を `If-Match` 相当の `expectedVersion` と突き合わせ、週の確定は「セッションの版」を突き合わせます（3.4）。
- 副作用は、メモリ上の `game.decisions` の更新と、イベントの追加（`this.emit`）だけです。保存はこの関数の外側が行います（第 4 章）。
- 数量の上限は `DEFAULT_SETTINGS.quantityUpperBound`（定数）です。ゲームごとには変えられません。

### ai-dlc-v2: `submitDecision`

`apps/beer-game-ai-dlc-v2/src/server/session/game-session.ts`（481〜506 行、525〜546 行、553〜564 行）

```typescript
    // 1. 認可
    const roleValue = ROLES.find((r) => r === role);
    if (!roleValue) {
      // 存在しない役割の指定も、権限のない操作と同じ形で拒否する
      throw forbiddenError(
        '自分の役割以外の操作はできません',
        '自分の役割の画面から操作してください',
      );
    }
    const actor = this.access.requireDecisionActor(principal, gameId, roleValue);
    const key = requireIdempotencyKey(idempotencyKey);
    const digest = digestOf({ operation: 'submitDecision', week, role: roleValue, body });
    const requesterId = actor.kind === 'facilitator' ? 'facilitator' : actor.participantId;

    return this.write(gameId, async (tx) => {
      // 2. 入口の認可のあとに入れ替えがコミットされた競合を防ぐ（NFR6.3）。
      //    占有の中で、入力者が今もその役割に就いていて、token が失効していないことを再検査する。
      //    認可が先なので、失効した旧担当者は、前に成功した識別子の再送でも前回の結果を受け取れない
      if (actor.kind === 'participant') {
        await this.recheckParticipant(tx, actor.participantId, roleValue);
      }
      // 3. 再送の照合
      const replay = await this.findReplay(tx, 'submitDecision', requesterId, key, digest);
      if (replay) {
        return replay as DecisionResult;
      }
      // 4. 状態の検査（BR4.5、BR9.3、BR9.5）
      const game = tx.game();
      // …
      await tx.setDecision(
        week,
        roleValue,
        quantity,
        actor.kind === 'facilitator'
          ? { kind: 'facilitator', participantId: null }
          : { kind: 'participant', participantId: actor.participantId },
        this.clock.now(),
      );
      // 代理入力のたびに履歴を残す。参加者の通常の入力は履歴に含めない（BR11.3）
      const logs =
        actor.kind === 'facilitator'
          ? [
              this.logEntry(
                'proxyInput',
                'facilitator',
                { value: quantity },
                { week, role: roleValue },
              ),
            ]
          : [];
      const updated = await tx.updateGame({}, game.version, logs);
```

```typescript
  /** 入力者が今もその役割の担当者で、復帰用 token が有効であることを、占有の中で確かめる（NFR6.3）。 */
  private async recheckParticipant(tx: GameTx, participantId: string, role: Role): Promise<void> {
    const assigned = (await tx.assignments()).some(
      (a) => a.participantId === participantId && a.role === role,
    );
    if (!assigned || !(await tx.hasActiveToken(participantId))) {
      throw forbiddenError(
        '自分の役割以外の操作はできません',
        '担当者が入れ替わった可能性があります。進行役に確かめてください',
      );
    }
  }
```

読みどころ

- 番号つきのコメント（1 認可、2 再検査、3 再送の照合、4 状態の検査、5 入力の検証）が、クラスの説明にある判定の順（BR4.8）と対応しています。順序が、コードを読むだけで追えます。
- 認可は 2 段です。入口の外側（`SessionGateway`）で `authorize` し、ここでは `requireDecisionActor` で役割まで確かめたうえで、占有の中で `recheckParticipant` が「今も担当か、token は有効か」を再検査します。入れ替えの機能（進行役が担当者を替える）があるため、認可のあとにコミットされた入れ替えとの競合を防ぐ必要があるからです。
- 進行役の代理入力だけ、履歴（`proxyInput`）を残し、`updateGame` の `logs` に渡します。参加者の通常の入力は空配列で、履歴に入りません。
- 版の更新は `tx.updateGame({}, game.version, logs)` で、`update` が空でも行の版を 1 進めます。classic が「意思決定ごとの版」を持つのに対し、ai-dlc-v2 は「ゲームの版」（`games.version`）を保存のたびに 1 増やし、画面はこれを見て描画し直します（第 4 章）。

## 3.2 冪等性

同じ鍵の再送が、結果を変えないための仕組みです。

### classic: ゲームの中のマップで照合する

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（582〜595 行）

```typescript
  private idempotent<T>(game: Game, key: string, request: unknown, action: () => T): T {
    if (!key) throw new Problem(400, 'IDEMPOTENCY_REQUIRED', 'Idempotency-Key is required');
    const requestDigest = digest(request);
    const keyDigest = digest(key);
    const existing = game.idempotency.get(keyDigest);
    if (existing) {
      if (existing.requestDigest !== requestDigest)
        throw new Problem(409, 'IDEMPOTENCY_CONFLICT', 'Key was used with a different request');
      return existing.value as T;
    }
    const value = action();
    game.idempotency.set(keyDigest, { requestDigest, value });
    return value;
  }
```

読みどころ

- 照合と実行が 1 つの関数にまとまっています。鍵が既にあれば、要求の要約が同じなら前回の値、違えば `409` です。なければ `action()` を実行して記録します。
- 記録の置き場は `game.idempotency`（メモリ上のマップ）です。保存の側が差分を `idempotency_records` に書きます（第 4 章）。
- 鍵は `decision:${actor.id}:${key}` や `commit:${key}` のように、呼び出し側が操作の種類を付けて名前空間を分けます。

### ai-dlc-v2: `findReplay` と `saveReplay` に分ける

`apps/beer-game-ai-dlc-v2/src/server/session/game-session.ts`（995〜1014 行）

```typescript
  /** 再送の照合（BR4.7）。同じ組で内容が違えば conflict。 */
  private async findReplay(
    tx: GameTx,
    operation: IdempotencyRow['operation'],
    requesterId: string,
    key: string,
    digest: string,
  ): Promise<unknown | null> {
    const record = await tx.findIdempotency(operation, requesterId, key);
    if (!record) {
      return null;
    }
    if (record.requestDigest !== digest) {
      throw conflictError(
        '同じ識別子で内容の違う要求が届きました',
        '新しい Idempotency-Key を付けて、もう一度操作してください',
      );
    }
    return record.responseBody;
  }
```

読みどころ

- 「照合」と「保存」（`saveReplay`、1016〜1035 行）が別の関数です。呼び出し側が、状態の検査や入力の検証を、照合のあとに置けます。これが 3.1 の判定の順を実現します。
- 照合の組は「操作の種類 + 要求者の識別 + 鍵」です。鍵だけでなく操作と要求者でも分けるため、別の人が同じ鍵を偶然使っても衝突しません。
- 保存先は `tx.findIdempotency`（`idempotency_records` の行）で、メモリ上のマップではありません。応答の本体（`responseBody`）も保存します。
- エラーは `conflictError(…, '新しい Idempotency-Key を付けて、もう一度操作してください')` のように、利用者がとる行動までメッセージに含みます。classic は `Problem` のコードと英語の短い文です。

## 3.3 認可

誰が何をできるかの判定です。

### classic: 2 つの `authorize` と、入口の `scopedActor`

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（570〜581 行）、`apps/beer-game-ai-dlc-classic/src/api/app.ts`（125〜132 行）

```typescript
  private authorizeFacilitator(actor: Actor) {
    const game = this.game(actor.gameId);
    if (actor.kind !== 'FACILITATOR')
      throw new Problem(403, 'FORBIDDEN', 'Facilitator access required');
    return game;
  }
  private authorizeParticipant(actor: Actor) {
    const game = this.game(actor.gameId);
    if (actor.kind !== 'PARTICIPANT' || !actor.role)
      throw new Problem(403, 'FORBIDDEN', 'Participant access required');
    return game;
  }
```

```typescript
  const scopedActor = async (
    request: { cookies: Record<string, string | undefined> },
    gameId: string,
  ) => {
    const value = await actor(request);
    if (value.gameId !== gameId) throw new Problem(403, 'FORBIDDEN', 'Access denied');
    return value;
  };
```

読みどころ

- 判定は「進行役か」「役割つきの参加者か」の 2 通りだけで、観察者の概念は `GameService` に出てきません（学習の閲覧者は `learning/` が別に扱います）。
- 「別のゲームの資格情報」は入口の `scopedActor` が `gameId` を突き合わせて弾きます。判定が入口と `GameService` に 2 か所に分かれています。
- 認可の入口が各ハンドラで呼ばれるため、ハンドラの書き忘れを機械的に防ぐ仕組みはありません（網羅の検査は試験が担います）。
- `403` のメッセージは「Facilitator access required」と「Access denied」で、資格の無いもの・別のゲームのものを同じ形にする規則はありません。

### ai-dlc-v2: `AccessControl.authorize` が操作の表に従って判定する

`apps/beer-game-ai-dlc-v2/src/server/access/access-control.ts`（267〜303 行）

```typescript
  authorize(principal: Principal | null, action: Action, scope: ActionScope): Principal {
    const denied = invalidCredentialError();
    if (!principal) {
      throw denied;
    }
    if (action === 'identify') {
      return principal;
    }
    if (scope.gameId === undefined || principal.gameId !== scope.gameId) {
      throw denied;
    }
    switch (principal.kind) {
      case 'facilitator':
        return principal;
      case 'observer':
        if (OBSERVER_ACTIONS.has(action)) {
          return principal;
        }
        throw denied;
      case 'participant': {
        if (!PARTICIPANT_ACTIONS.has(action)) {
          throw denied;
        }
        if (action === 'submitDecision') {
          const role = ROLES.find((candidate) => candidate === scope.role);
          if (!role || principal.role !== role) {
            throw denied;
          }
        }
        // 結果を見られる参加者は、役割が割り当てられている人（BR21.2）
        if (action === 'viewResults' && principal.role === null) {
          throw denied;
        }
        return principal;
      }
    }
  }
```

読みどころ

- 判定が 1 つの関数に集まり、`principal.kind`（進行役・観察者・参加者）で `switch` します。TypeScript の網羅性の検査（`switch` の全ケース）が、種類の増減に追従させます。
- 無資格、別のゲーム、許されない操作、すべて同じ `denied`（`invalidCredentialError()`）を投げます。「存在しないゲームも別のゲームも同じ 403 で、存在を明かさない」という直前のコメントどおりです。classic の `scopedActor` の `403` との違いは、同じ形の応答にする規則を、型と関数が持つ点です。
- 観察者に許す操作は `OBSERVER_ACTIONS`（状態の取得だけ）、参加者は `PARTICIPANT_ACTIONS`（状態の取得、自分の役割の入力、結果の閲覧）という集合で表されます。操作を足したら、どの集合に入れるかを決めることになります。
- 第 2 章で読んだ `routeCatalog` の各行の `action` が、この `authorize` の第 2 引数になります。表、判定、網羅試験が 1 本に繋がっています。

## 3.4 週の確定

進行役が、4 役割の入力がそろった週を確定する操作です。

### classic: `commitWeek`

`apps/beer-game-ai-dlc-classic/src/application/game-service.ts`（461〜478 行）

```typescript
  commitWeek(actor: Actor, expectedVersion: number, key: string, requestedWeek?: number) {
    if (!key) throw new Problem(400, 'IDEMPOTENCY_REQUIRED', 'Idempotency-Key is required');
    const game = this.authorizeFacilitator(actor);
    return this.idempotent(game, `commit:${key}`, { expectedVersion, requestedWeek }, () => {
      if (requestedWeek !== undefined && game.session.week !== requestedWeek)
        throw new Problem(409, 'WEEK_MISMATCH', 'Requested week is not current');
      if (game.session.version !== expectedVersion)
        throw new Problem(412, 'VERSION_CONFLICT', 'Session version is stale');
      const missing = ROLES.filter((role) => !game.decisions.has(role));
      if (missing.length)
        throw new Problem(409, 'DECISIONS_MISSING', `Missing decisions: ${missing.join(', ')}`);
      const decisions = Object.fromEntries(
        ROLES.map((r) => [r, game.decisions.get(r)!.quantity]),
      ) as Record<Role, number>;
      const transition = simulateWeek(game.session, decisions, DEFAULT_SETTINGS);
      game.session = transition.snapshot;
      game.results.push(transition.result);
      game.decisions.clear();
      this.emit(game, 'WeekCommitted', {
```

読みどころ

- 認可（進行役）→ 冪等の照合（`this.idempotent`）→ 週と版の確認 → 全役割の入力の確認 → 計算、の順です。冪等の照合が先なので、同じ鍵の再送は、状態が変わっていても前回の結果を返します。
- 計算は `simulateWeek(game.session, decisions, DEFAULT_SETTINGS)` の 1 行です。結果の `snapshot` で `game.session` を差し替え、`game.results` に結果を足し、`game.decisions.clear()` で入力を空にします。
- 「確定の保存」はこの関数の中にありません。メモリ上のオブジェクトを書き換えるだけで、データベースへの反映は外側（`PostgresGameRepository.write`）が差分として行います。部分的な更新を防ぐのは、トランザクションとこの外側の保存です。
- 最終週かどうかの判定は、`simulateWeek` が返す `snapshot.status`（`ENDED`）に任されています（3.5）。

### ai-dlc-v2: `confirmWeek`

`apps/beer-game-ai-dlc-v2/src/server/session/game-session.ts`（612〜654 行）

```typescript
      // BR5.1
      const records = await tx.weekRecords();
      const current = records.filter((r) => r.week === week);
      const missing = ROLES.filter(
        (role) => (current.find((r) => r.role === role)?.decision ?? null) === null,
      );
      if (missing.length > 0) {
        throw stateError(
          '4 役割の入力がそろっていないため確定できません',
          '未入力の役割の入力を待ってください',
          missing,
        );
      }
      // 計算（副作用なし）
      const slots = await tx.slots();
      const state: EngineState = engineStateAtWeekStart(settings, week, records, slots);
      const decisions = Object.fromEntries(
        ROLES.map((role) => [role, current.find((r) => r.role === role)!.decision!]),
      ) as Decisions;
      const output = computeWeek({
        settings: settings,
        state,
        customerDemand: settings.demandSeries[week - 1] ?? 0,
        decisions,
      });
      const confirmed: ConfirmedRecord[] = ROLES.map((role) => ({ role, ...output.perRole[role] }));
      await tx.confirmRecords(week, confirmed);
      await tx.replaceSlots(slotRowsOf(output.state));
      const logs: NewLogEntry[] = [this.logEntry('weekConfirm', 'facilitator', { week }, { week })];
      let updated: GameRow;
      if (week === game.weekCount) {
        // BR5.10、BR9.7: 最終週の確定でゲームを終了にする。currentWeek は weekCount のまま。
        // 履歴は weekConfirm に続けて end（system）を、同じ保存の中で残す
        logs.push(this.logEntry('end', 'system', { reason: 'finalWeek', week }, { week }));
        updated = await tx.updateGame(
          { status: 'ended', endedAt: this.clock.now(), endReason: 'finalWeek' },
          game.version,
          logs,
        );
      } else {
        await tx.insertWeekRecords(this.newWeekRecords(gameId, week + 1));
        updated = await tx.updateGame({ currentWeek: week + 1 }, game.version, logs);
      }
```

読みどころ

- 前半（`confirmWeek` の冒頭、573〜611 行）は、進行役の認可、再送の照合、`ended` / `paused` / `running` / 週の番号の検査を、1 つずつ別のメッセージで拒否します。classic の `WEEK_MISMATCH`・`VERSION_CONFLICT` のような版の突き合わせはなく、`tx.updateGame(…, game.version, …)` の版の確認が、最後の防壁になります。
- 計算は、`engineStateAtWeekStart` で保存済みの行から週の初めの状態を組み立て、`computeWeek` に渡します。結果は `tx.confirmRecords`（役割別の週の記録）と `tx.replaceSlots`（遅延の枠）に書きます。classic の「`game.session` の差し替え」に相当する書き込みが、行単位の操作になっています。
- 最終週のときは、`weekConfirm` に続けて `end`（実行者は `system`）の履歴を、同じ `updateGame` の `logs` に積みます。確定と終了が 1 回の保存で行われ、片方だけが残ることはありません。
- 最終週でないときは、次の週の空の記録（`insertWeekRecords`）を足して `currentWeek` を進めます。classic が `simulateWeek` の戻り値に週の進行と終了の判定を持たせていたのに対し、こちらは進行を `GameSession` が決め、計算は結果だけを返します。

## 3.5 週の計算

両実装とも、週の計算は副作用のない関数です。何を入力にし、何を返すかが違います。

### classic: `simulateWeek`

`apps/beer-game-ai-dlc-classic/src/domain/simulation-engine.ts`（28〜55 行、86〜98 行）

```typescript
/** Pure JSD weekly calculation. Array shifts make the two-period delays explicit. */
export function simulateWeek(
  prior: SessionSnapshot,
  decisions: Record<Role, number>,
  settings: SimulationSettings,
): { snapshot: SessionSnapshot; result: WeekResult } {
  if (prior.status !== 'ACTIVE') throw new Error('session is not active');
  const customerDemand = prior.demand[prior.week - 1];
  if (customerDemand === undefined) throw new Error('demand is missing for current week');
  for (const role of ROLES) assertQuantity(decisions[role], settings.quantityUpperBound);

  // JSD order: receive inventory; receive order; ship; update backlog/inventory;
  // place order; advance order delay; advance shipment delay; schedule production;
  // advance production delay; calculate cost; accumulate cost; advance week.
  const nextRoles = {} as Record<Role, RoleState>;
  const results = {} as WeekResult['roles'];
  for (const role of ROLES) {
    const state = prior.roles[role];
    const received = state.incomingShipments[0] ?? 0;
    const requested = downstream[role]
      ? (prior.roles[downstream[role]!].incomingOrders[0] ?? 0)
      : customerDemand;
    const available = state.inventory + received;
    const totalDemand = state.backlog + requested;
    const shipped = Math.min(available, totalDemand);
    const endingInventory = available - shipped;
    const endingBacklog = totalDemand - shipped;
    const incomingOrders = [...state.incomingOrders.slice(1), decisions[role]];
    // …
  // Shipments flow upstream-to-downstream with the configured two-week delay.
  for (const role of ROLES) {
    const target = downstream[role];
    if (target) nextRoles[target].incomingShipments[1] = results[role].shipped;
  }
  const nextWeek = prior.week + 1;
  const snapshot: SessionSnapshot = {
    ...prior,
    week: nextWeek,
    status: prior.week >= prior.finalWeek ? 'ENDED' : 'ACTIVE',
    version: prior.version + 1,
    roles: nextRoles,
  };
```

読みどころ

- 入力の `SessionSnapshot` は、週・最終週・状態（`ACTIVE` か）・版・需要系列を含みます。関数の先頭で `prior.status !== 'ACTIVE'` を検査し、末尾で `status` と `version` を更新して返します。計算が、セッションの状態遷移と版の管理まで受け持っています。
- 役割ごとのループのあと、別のループで `nextRoles[target].incomingShipments[1]` を書き換えます。ある役割の出荷を、下流の役割の次の週の枠へ入れる処理です。結果は同じになる作りですが、読み手は「配列を後から書き換えている」ことを意識して読む必要があります。
- 欠けた値は `?? 0` で 0 とみなします（`state.incomingShipments[0] ?? 0`）。
- 関数の説明（英語のコメント）が、JSD の手順（受け取り、出荷、…、週を進める）を並べています。設計の根拠は、このコメントとテストに閉じています。

### ai-dlc-v2: `computeWeek`

`apps/beer-game-ai-dlc-v2/src/server/domain/engine.ts`（9〜13 行、153〜175 行、189〜208 行）

```typescript
/**
 * 遅延の枠（2 週）。[当週に届く, 次の週に届く]。
 * 確定のたびに、先頭を消費し、末尾を先頭へ前進させ、新しい末尾を入れる。
 */
export type Pipe = readonly [number, number];
```

```typescript
  const perRole = {} as Record<Role, RoleResult>;
  for (const role of ROLES) {
    const roleState = state.roles[role];
    const receipt = receiptOf(role, roleState);
    const ordersReceived = ordersReceivedOf(role, roleState, customerDemand);
    // BR5.3
    const available = roleState.inventory + receipt;
    const target = roleState.backlog + ordersReceived;
    const shipped = Math.min(available, target);
    const inventory = Math.max(0, available - target);
    const backlog = Math.max(0, target - available);
    // BR5.8
    const weeklyCost = inventory * settings.inventoryUnitCost + backlog * settings.backlogUnitCost;
    perRole[role] = {
      receipt,
      ordersReceived,
      shipped,
      inventory,
      backlog,
      weeklyCost,
      cumulativeCost: roleState.cumulativeCost + weeklyCost,
    };
  }
```

```typescript
    if (role === 'factory') {
      // 工場の生産要請は、自身の生産の枠の末尾へ入る（2 週後に工場の入荷になる）
      nextState.productionPipeline = [
        pipeOf(roleState.productionPipeline, 'factory 生産')[1],
        decisions.factory,
      ];
    } else if (upstream) {
      // 上流の出荷は、同じ週に自分の配送の枠の末尾へ入り、自分の同じ週の入荷には加わらない
      nextState.deliveryPipeline = [
        pipeOf(roleState.deliveryPipeline, `${role} 配送`)[1],
        perRole[upstream].shipped,
      ];
    }
    if (downstream) {
      // 下流の発注は、同じ週に自分の注文の枠の末尾へ入り、2 週後の受注になる
      nextState.orderPipeline = [
        pipeOf(roleState.orderPipeline, `${role} 注文`)[1],
        decisions[downstream],
      ];
    }
```

読みどころ

- 遅延の枠は `readonly [number, number]` のタプルです。「先頭が当週に届く分、末尾が次の週に届く分」と型のコメントに書かれ、更新は新しいタプルを作って代入します（既存の配列を書き換えません）。
- 計算が 2 段に分かれています。第 1 段（`perRole`）は、週の初めの状態だけから 4 役割の結果を出します。第 2 段は、その結果を使って次の週の枠を組み立てます。出荷と在庫の式（BR5.3）と費用の式（BR5.8）が、規則の番号つきで並びます。
- 在庫と受注残は `Math.max(0, …)` で、classic の `available - shipped` と同じ値になりますが、「負にならない」ことが式に現れます。
- 入力に週の番号・状態・版がなく、`engine.ts` は `GameSession` を import しません。進行（`currentWeek`、終了）は `GameSession`、計算は `computeWeek`、という責務の線が、入出力の型で引かれています。
- 欠けた枠は、`pipeOf` が例外にします。classic の `?? 0` と違い、静かに 0 にはしません。

## 3.6 この章のまとめ

- 判定の順は、classic では関数ごとに異なり暗黙ですが、ai-dlc-v2 では「認可 → 再送の照合 → 状態の検査 → 入力の検証」に統一され、コメントの番号で追えます。
- classic の集約は、メモリ上のオブジェクトを書き換える同期の関数群です。ai-dlc-v2 の集約は、`GameTx` の操作を `await` で呼ぶ非同期の関数で、行単位の保存と一体です。
- 計算は、classic が状態遷移まで持つのに対し、ai-dlc-v2 は「週の初めの状態から次の週の状態と結果を返す」だけです。
- classic の設計記録（`aidlc/spaces/default/intents/261027-beer-game-development/inception/domain-design/decisions.md` の ADR-001）は、`GameSession` と `SimulationEngine` に分けると決めていましたが、classic の実装にはその名前も golden test もなく、ai-dlc-v2 で実現しました（第 1 章、第 6 章）。
