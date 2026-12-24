---
type: Design
title: "イベント一覧（生成）"
description: "ドメインイベントの一覧。コードの注釈とソースから生成した。手で編集しない。"
tags: [design, generated]
status: draft
---

# イベント一覧（生成）

この文書は、コードの注釈とソースから生成した。手で編集しない（試験 `LivingDocsSpec` が、コードとの不一致で失敗する）。再生成: `just livingdoc`（`apps/beer-game-scala` で実行）。

実装済みのドメインイベント 18 種類。ID は[ドメインモデル設計](../domain-model.md)の「ドメインイベント」の表と同じで、
名前が違うとき（注釈で、設計書の名前を明示したものを除く）、または実装にあって設計書の表に無いときは、試験が失敗する。
ストリームとペイロードの項目は `enum` の宣言から、発生する条件は注釈 `// @event` から作る。
Scala 版は投影の表を持たず、読み取りはイベントの再生で状態を作る（[CQRS のツアー](./cqrs-tour.md)）。

| ID | イベント | ストリーム | 発生する条件（コマンド） | ペイロードの項目 |
| :--- | :--- | :--- | :--- | :--- |
| EV-G01 | `GameCreated` | game | CreateGame。ストリームが空。進行役の資格を発行する | `gameId`、`joinCode`、`settings`、`retentionDays`、`facilitatorCredentialExpiresAt` |
| EV-G02 | `ParticipantJoined` | game | JoinGame。準備中。参加コードで、新しい参加者として加わる | `participantId`、`credentialExpiresAt` |
| EV-G03 | `RoleAssigned` | game | AssignRole。進行役、役割が変わる（準備中の割り当てと付け替えの先） | `participantId`、`role` |
| EV-G04 | `RoleUnassigned` | game | AssignRole による付け替え（解除の側）。単独の解除のコマンドは無い | `participantId`、`role` |
| EV-G05 | `ObserverInvited` | game | InviteObserver。進行役が、観察者を招く招待を発行する | `invitationId`、`expiresAt` |
| EV-G06 | `InvitationRevoked`（設計書: `ObserverInvitationRevoked`） | game | RevokeObserverInvitation。進行役が、失効していない招待を失効させる | `invitationId` |
| EV-G07 | `ObserverJoined` | game | JoinAsObserver。有効な招待で、観察者として加わる | `observerId`、`invitationId` |
| EV-G08 | `CredentialRevoked` | game | RevokeCredential。進行役が、未失効の参加者の資格を失効させる | `participantId` |
| EV-G09 | `CredentialReissued` | game | ReissueCredential。進行役が、失効した参加者の資格を再発行する（新しい有効期限） | `participantId`、`credentialExpiresAt` |
| EV-G11 | `GameStarted` | game | StartGame。進行役、準備中、各役割に 1 人以上。session ストリームの SessionStarted と同じ追記で残る | `gameId` |
| EV-S01 | `SessionStarted` | session | StartGame と同じ追記。設定と役割の割り当ての写しを運び、session が始まる | `gameId`、`settings`、`assignments`、`initialStates`、`commitMode` |
| EV-S02 | `SessionPaused` | session | PauseSession。進行役が進行を止める（入力の保存と週の確定を受け付けなくなる） | なし |
| EV-S03 | `SessionResumed` | session | ResumeSession。進行役が進行を再開する | なし |
| EV-S04 | `SessionEnded` | session | 最終週の WeekCommitted と同じ追記で、session が終わる（終了の理由を持つ） | `reason` |
| EV-S05 | `DecisionSaved` | session | SaveDecision。進行中の週に、役割の発注量を保存する（進行役の代理入力も同じイベント。入力した人は editor で区別する） | `week`、`role`、`quantity`、`decisionVersion`、`editor`、`submittedRoleCount` |
| EV-S08 | `WeekCommitted` | session | CommitWeek。4 役割の入力がそろった週を確定する（手動と自動の確定を含む）。結果と次週の状態を事実として一度だけ残す | `week`、`commitKind`、`decisions`、`results`、`nextStates`、`contributors` |
| EV-S09 | `AssignmentsReplaced`（設計書: `RoleHolderReplaced`） | session | 開始後の役割の入れ替え（AssignRole の開始後）。役割ごとの担当者の全体を置き換える | `assignments` |
| EV-S10 | `CommitModeChanged` | session | SetCommitMode。進行役が、確定方式（手動・自動）を変える。停止中も受け付ける | `mode` |

## 設計書にあり、まだ実装が無いイベント

- EV-G10 `ParticipationRecovered`
- EV-G12 `ParticipantReplaced`
- EV-S06 `ProxyDecisionSubmitted`
- EV-S07 `AutoCommitChanged`
