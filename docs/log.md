# Docs Update Log

## 2026-12-07
* **Update**: チュートリアルにおまかせ入力（書籍の値）を追加。[ユーザーストーリー](/requirements/beer-game-ts/user_story.md) に AC7.6.6、[UI 設計](/design/beer-game-kotlin/ui-design.md) の S16 チュートリアルの S13 の行、[Bolt 22 終了報告](/development/beer-game-kotlin/bolt_22_report.md)・[リリース計画](/development/beer-game-kotlin/release_plan.md) を更新。第 9 週以降は書籍の値が無いので出さない（ユーザーが判断）。verified は未変更（claude-code/claude-opus-5-5）
* **Update**: [技術スタック（Rust 版）](/design/beer-game-rust/tech-stack.md) の serde_json の版を 1.0.157 に（RUSTSEC-2026-0649・0650 の修正版。develop の依存の検査の失敗への対応）（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 22 計画](/development/beer-game-kotlin/bolt_22_plan.md)（承認済み）と [Bolt 22 終了報告](/development/beer-game-kotlin/bolt_22_report.md) を作成（第 3 章をたどるチュートリアル）。[ユーザーストーリー](/requirements/beer-game-ts/user_story.md) に US7.6、[Unit 定義](/requirements/beer-game-ts/unit_definition.md) の U7 に US7.6 を追加（ユーザーが承認。verified は未変更）。[UI 設計](/design/beer-game-kotlin/ui-design.md) に S16 とチュートリアルの案内・まとめ、S01 の 2 つの入口、[リリース計画](/development/beer-game-kotlin/release_plan.md)・[開発の索引](/development/beer-game-kotlin/index.md) に B22 を追加（claude-code/claude-opus-5-5）
* **Update**: [UI 設計](/design/beer-game-kotlin/ui-design.md) の S01 の導線と S12 の見出しの文言を「物語の立場で体験する」から「チュートリアル」に変更（ユーザーの依頼）（claude-code/claude-opus-5-5）
* **Update**: [Bolt 21 終了報告](/development/beer-game-kotlin/bolt_21_report.md) に「CI の失敗と根本の修正（PR #7）」を追記（参加・復帰の回数の窓の境目の競合と、永続化の失敗のログの診断）（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 21 終了報告](/development/beer-game-kotlin/bolt_21_report.md) を作成（手がかりと判断メモの実装の結果、計画との違い、Living Documentation の判断）。[ドメインモデル](/design/beer-game-kotlin/domain-model.md) に「B21 での実装」と API・イベントの表、[データモデル](/design/beer-game-kotlin/data-model.md) に `decision_notes` と V010・V104、[UI 設計](/design/beer-game-kotlin/ui-design.md) に B21 の実装との違い、[開発の索引](/development/beer-game-kotlin/index.md)・[リリース計画](/development/beer-game-kotlin/release_plan.md) を更新。verified は未変更（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 21 計画](/development/beer-game-kotlin/bolt_21_plan.md) を作成（手がかりと判断メモ。スキーマの変更 V010・V104 を含む。承認待ち）。[リリース計画](/development/beer-game-kotlin/release_plan.md) の B21 に計画へのリンクを足した（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 20 終了報告](/development/beer-game-kotlin/bolt_20_report.md) を作成（体験の振り返りの実装の結果、計画との違い、Living Documentation の判断）。[Bolt 20 計画](/development/beer-game-kotlin/bolt_20_plan.md) を承認済みに、[ドメインモデル](/design/beer-game-kotlin/domain-model.md) に「B20 での実装」と API・用語の表、[UI 設計](/design/beer-game-kotlin/ui-design.md) に B20 の実装との違い、[バックエンドのアーキテクチャ](/design/beer-game-kotlin/architecture-backend.md) の BD8 に要求の上限の設定、[開発の索引](/development/beer-game-kotlin/index.md)・[リリース計画](/development/beer-game-kotlin/release_plan.md) を更新。verified は未変更（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 20 計画](/development/beer-game-kotlin/bolt_20_plan.md) を作成（体験の振り返り。承認待ち）。[リリース計画](/development/beer-game-kotlin/release_plan.md) の B20 に計画へのリンクを足した（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 19 終了報告](/development/beer-game-kotlin/bolt_19_report.md) を作成（観戦の実装の結果、計画との違い、Living Documentation の判断）。[Bolt 19 計画](/development/beer-game-kotlin/bolt_19_plan.md) を承認済みに、[ドメインモデル](/design/beer-game-kotlin/domain-model.md) に「B19 での実装」と API の表、[UI 設計](/design/beer-game-kotlin/ui-design.md) に B19 の実装との違い、[開発の索引](/development/beer-game-kotlin/index.md)・[リリース計画](/development/beer-game-kotlin/release_plan.md) を更新。verified は未変更（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 19 計画](/development/beer-game-kotlin/bolt_19_plan.md) を作成（観戦。承認待ち）。[リリース計画](/development/beer-game-kotlin/release_plan.md) の B19 に計画へのリンクを足した（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 18 終了報告](/development/beer-game-kotlin/bolt_18_report.md) を作成（みんなで体験の実装の結果、計画との違い、Living Documentation の判断）。[ドメインモデル](/design/beer-game-kotlin/domain-model.md) に「B18 での実装」と EV-S11、[データモデル](/design/beer-game-kotlin/data-model.md) の `auto_roles` を書くイベント、[UI 設計](/design/beer-game-kotlin/ui-design.md) に B18 の実装との違い、[開発の索引](/development/beer-game-kotlin/index.md)・[リリース計画](/development/beer-game-kotlin/release_plan.md) を更新。verified は未変更（claude-code/claude-opus-5-5）

## 2026-12-06
* **Creation**: [Bolt 17 終了報告](/development/beer-game-kotlin/bolt_17_report.md) を作成（一人で体験の実装の結果、計画との違い、Living Documentation の判断）。[ドメインモデル](/design/beer-game-kotlin/domain-model.md) に「B17 での実装」、[データモデル](/design/beer-game-kotlin/data-model.md) に V009 と `auto_roles`、[開発の索引](/development/beer-game-kotlin/index.md)・[リリース計画](/development/beer-game-kotlin/release_plan.md) を更新。verified は未変更（claude-code/claude-opus-5-5）
* **Creation**: [Bolt 17 計画](/development/beer-game-kotlin/bolt_17_plan.md) を作成（一人で体験。承認待ち）。[Unit 定義](/requirements/beer-game-ts/unit_definition.md) に U7、[リリース計画（Kotlin 版）](/development/beer-game-kotlin/release_plan.md) に B17〜B21 を追加（claude-code/claude-opus-5-5）
* **Update**: 体験シミュレーション（『学習する組織』第 3 章の物語を、小売業者・卸売業者・ビール工場の立場で体験し、複数人で同時に遊び・観戦する）を追記。[要件定義](/requirements/beer-game-ts/requirements_definition.md)（SRC-11、SR-09・10、FR-19〜23、BR-18〜23、ASM-06・07）、[システムユースケース](/requirements/beer-game-ts/system_usecase.md)（UC-17〜20）、[ユーザーストーリー](/requirements/beer-game-ts/user_story.md)（Epic 7、US7.1〜7.5）、[UI 設計](/design/beer-game-kotlin/ui-design.md)（S12〜S15）、[ドメインモデル](/design/beer-game-kotlin/domain-model.md)（体験の設計の提案、D12）。verified は未変更（claude-code/claude-opus-5-5）

## 2026-11-25
* **Approval**: ユーザーが [beer-game-scala](/design/beer-game-scala/index.md) の D1〜D5 を承認し、設計書 10 本の `stable` への昇格を指示（D1 統合・受け入れテストを U1 に、D2 US6.1 は AC6.1.1・6.1.2・6.1.4、D3 未失効の旧担当者にだけ `CredentialRevoked`、D4 H2 版ロックは Kotlin 版と同じ構造、D5 規約の対象範囲の確認と例外の記録は人の承認の場で。D5 は手順のみで、例外の承認と project.md への記録は未実施。ADR-001 のステータスは「提案中」のまま。claude-code/claude-sonnet-5-5）
* **Update**: 設計書 10 本・[ADR-001](/adr/beer-game-scala/001-scala-version-of-beer-game-kotlin.md)・[index](/design/beer-game-scala/index.md) の D1〜D5 の記述を、承認済みに直した（claude-code/claude-sonnet-5-5）
* **Verification**: [ui-design](/design/beer-game-scala/ui-design.md) を human:kakimomokuri が検証
* **Verification**: [test-strategy](/design/beer-game-scala/test-strategy.md) を human:kakimomokuri が検証
* **Verification**: [tech-stack](/design/beer-game-scala/tech-stack.md) を human:kakimomokuri が検証
* **Verification**: [operation](/design/beer-game-scala/operation.md) を human:kakimomokuri が検証
* **Verification**: [non-functional](/design/beer-game-scala/non-functional.md) を human:kakimomokuri が検証
* **Verification**: [domain-model](/design/beer-game-scala/domain-model.md) を human:kakimomokuri が検証
* **Verification**: [data-model](/design/beer-game-scala/data-model.md) を human:kakimomokuri が検証
* **Verification**: [architecture-infrastructure](/design/beer-game-scala/architecture-infrastructure.md) を human:kakimomokuri が検証
* **Verification**: [architecture-frontend](/design/beer-game-scala/architecture-frontend.md) を human:kakimomokuri が検証
* **Verification**: [architecture-backend](/design/beer-game-scala/architecture-backend.md) を human:kakimomokuri が検証
* **Update**: [beer-game-scala の設計書](/design/beer-game-scala/index.md) 10 本と [ADR-001](/adr/beer-game-scala/001-scala-version-of-beer-game-kotlin.md) を更新（再々レビューの高 10 件の反映。論点 1〜5 は、ユーザーの指示「決定を行い」に基づき AI が推奨案で決めた D1〜D5 で、ユーザー本人の決定ではなく確認は未了。US6.1 の取り違えと B1 確認項目の旧文言の訂正、許す組の表の修正と D3、H2 版ロックの `StampedLock` 系、`lock_timeout` と SQLSTATE の写像、`.transact(` の受入条件の統一、パターン 17・18 の依頼文言と紙で続ける手順。status は draft のまま。claude-code/claude-sonnet-5-5）
* **Update**: [設計書の再々レビュー（beer-game-scala）](/review/beer-game-scala/design_rereview2_20261125.md) に対応状況を追記（claude-code/claude-sonnet-5-5）
* **Creation**: [設計書の再々レビュー（beer-game-scala）](/review/beer-game-scala/design_rereview2_20261125.md) を作成（再レビューの高 8 件の反映後の 5 視点の再々レビュー。前回の高は解消 3・一部 5。新たな指摘は高 10・中 17・低 11。事実の誤りは US6.1 の取り違えと B1 確認項目 (e) の旧文言。対応方針は案で未確定。設計書への反映は未実施。claude-code/claude-sonnet-5-5）
* **Update**: [beer-game-scala の設計書](/design/beer-game-scala/index.md) 10 本と [ADR-001](/adr/beer-game-scala/001-scala-version-of-beer-game-kotlin.md) を更新（再レビューの高 8 件の反映。ユーザーの決定は N-H4 検証用の CI は U1・N-H6 `domain` 97% は目安・N-H7 止まったゲームの読み取りは返す・N-H8 U1〜U3 は研修に使わない。他は AI の案で未承認。遷移の許す組の表、`ProjectionLock` の `ConnectionIO` 変換、`.transact(` の入口の一覧、ui-design #16、team 規約の例外の記録（案）。status は draft のまま。claude-code/claude-sonnet-5-5）
* **Update**: [設計書の再レビュー（beer-game-scala）](/review/beer-game-scala/design_rereview_20261125.md)・[設計書レビュー](/review/beer-game-scala/design_review_20261125.md) に対応状況を追記・訂正（claude-code/claude-sonnet-5-5）
* **Creation**: [設計書の再レビュー（beer-game-scala）](/review/beer-game-scala/design_rereview_20261125.md) を作成（高 10 件の反映後の 5 視点の再レビュー。前回の高は解消 2・一部 8。新たな指摘は高 8・中 20・低 11。対応方針は案で未確定。設計書への反映は未実施。claude-code/claude-sonnet-5-5）
* **Update**: [beer-game-scala の設計書](/design/beer-game-scala/index.md) 10 本と [ADR-001](/adr/beer-game-scala/001-scala-version-of-beer-game-kotlin.md) を更新（レビューの高 10 件の反映。ユーザーの決定は H3 止める設計の維持・H6 行率を算出する案 C・H7 U1〜U3 を約束・H9 NF-P2 を p95 4 秒。他は AI の案で未承認。確認状況の一覧 K1〜K23 を tech-stack に新設、`Tx.run` と `Started` の自己遷移、パターン 18。status は draft のまま。claude-code/claude-sonnet-5-5）
* **Update**: [設計書レビュー（beer-game-scala）](/review/beer-game-scala/design_review_20261125.md) に対応状況を追記（claude-code/claude-sonnet-5-5）
* **Creation**: [設計書レビュー（beer-game-scala）](/review/beer-game-scala/design_review_20261125.md)・[review index](/review/beer-game-scala/index.md) を作成（5 視点。高 10・中 17・低 11。対応方針は案で未確定。設計書への反映は未実施。claude-code/claude-sonnet-5-5）
* **Creation**: [beer-game-scala の設計](/design/beer-game-scala/index.md)（index・ドメインモデル・バックエンド・技術スタックほか 10 本）と [ADR-001](/adr/beer-game-scala/001-scala-version-of-beer-game-kotlin.md) を作成（beer-game-kotlin を正本とする Scala 版。関数型プログラミングガイド Scala 編に準拠。status: draft、判断は未承認。claude-code/claude-sonnet-5-5）
* **Update**: [設計の索引](/design/index.md)・[ADR の索引](/adr/index.md)・mkdocs.yml に beer-game-scala を登録（claude-code/claude-sonnet-5-5）
* **Update**: [beer-game-scala の設計](/design/beer-game-scala/index.md)・[ADR-001](/adr/beer-game-scala/001-scala-version-of-beer-game-kotlin.md) を更新（ローカル開発の DB を、ユーザーの決定で PostgreSQL のみから H2 の PostgreSQL モード（Kotlin 版 T7 と同じ）へ変更。tech-stack・data-model・architecture-backend・architecture-infrastructure・test-strategy・non-functional・operation・architecture-frontend。claude-code/claude-sonnet-5-5）

## 2026-11-24
* **Creation**: [ADR-014](/adr/beer-game-ts/014-shared-api-contract-and-web.md) を作成（TS 版は共有の API 契約と共有の画面を使う。claude-code/claude-sonnet-5-5）
* **Update**: [ADR-006](/adr/beer-game-ts/006-sse-version-only.md)・[ADR-010](/adr/beer-game-ts/010-url-router-and-features.md) を更新（ADR-014 で置き換えた旨）、[ADR 索引](/adr/beer-game-ts/index.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-ts/architecture-frontend.md)・[architecture-backend](/design/beer-game-ts/architecture-backend.md)・[test-strategy](/design/beer-game-ts/test-strategy.md)・[tech-stack](/design/beer-game-ts/tech-stack.md)・[non-functional](/design/beer-game-ts/non-functional.md)・[operation](/design/beer-game-ts/operation.md)・[architecture-infrastructure](/design/beer-game-ts/architecture-infrastructure.md)・[ui-design](/design/beer-game-ts/ui-design.md) を更新（現状の注記。verified は未変更。claude-code/claude-sonnet-5-5）
* **Update**: [application_dev_setup](/operation/beer-game-ts/application_dev_setup.md)・[aws_staging_setup](/operation/beer-game-ts/aws_staging_setup.md) を更新（共有の画面の起動、`/api/v1`。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 7 ドキュメントの完了。全段階の完了。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 6 `apps/beer-game-ts/ui` の削除と整理の完了。ガイドツアーの第 10 ステップを `src/` へ。claude-code/claude-sonnet-5-5）
* **Update**: [guided-tour-walking-skeleton](/design/beer-game-ts/guided-tour-walking-skeleton.md) を再生成（第 1 ステップを HTTP の発注の保存の入口へ。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 4 旧 API の撤去とテストの付け替えの完了。claude-code/claude-sonnet-5-5）
* **Update**: [application_dev_setup](/operation/beer-game-ts/application_dev_setup.md) を更新（環境変数 `ALLOWED_ORIGIN` を `ALLOWED_ORIGINS`（複数可）に。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 5 を先行: 共有 UI の `@ui` 27/27 を TS バックエンドで通した。CI の e2e ジョブとデプロイの静的ファイルを共有の画面へ。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（小段階 3e H4 開始後の役割の入れ替えの完了。マイグレーション 010。段階 3 の完了。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（小段階 3d 進行中のコマンド 6 操作と業務の失敗の `code` の完了。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（小段階 3c-2 復帰・観察者・資格の失効と再発行の完了。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（小段階 3c-1 準備中のコマンド 4 操作の完了。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（小段階 3b `createGame` の冪等の完了。マイグレーション 009。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（小段階 3a カスタム条件の完了。マイグレーション 008。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 3 の前の確認事項 3 案の承認の記録。マイグレーション 008・009・010。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 2 の完了。読み取り 7 操作、マイグレーション 007 の承認、段階 3 へ持ち越す差。claude-code/claude-sonnet-5-5）
* **Update**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を更新（段階 1 の完了と、持ち越しの一覧。claude-code/claude-sonnet-5-5）
* **Creation**: [api_alignment_plan](/development/beer-game-ts/api_alignment_plan.md) を作成（beer-game-ts の API を共有の契約に合わせ、ui を削除する計画。差分表と段階。claude-code/claude-sonnet-5-5）

## 2026-11-23
* **Update**: `apps/beer-game2` と `docs/*/beer-game2` を `beer-game-ts` に改名（リンク・パス・ナビ・運用手順書・ワークフロー名・インフラ定義の名前。過去の記録の呼び名は残した。[ADR 索引の記録](/adr/beer-game-ts/index.md)。claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend（Rust）](/design/beer-game-rust/architecture-frontend.md)・[tech-stack（Rust）](/design/beer-game-rust/tech-stack.md)・[index（Rust）](/design/beer-game-rust/index.md)・[architecture-backend（Kotlin）](/design/beer-game-kotlin/architecture-backend.md)・[ADR-008](/adr/beer-game-kotlin/008-api-contract-and-error-codes.md) を更新（契約を `apps/beer-game-contracts/` へ移動。claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend（Rust）](/design/beer-game-rust/architecture-frontend.md)・[architecture-frontend（Kotlin）](/design/beer-game-kotlin/architecture-frontend.md)・[deploy（Rust）](/operation/beer-game-rust/deploy.md) を更新（web を `apps/beer-game-web/` へ移動。claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-rust/non-functional.md)・[index](/design/beer-game-rust/index.md)・[architecture-frontend](/design/beer-game-rust/architecture-frontend.md)・[ui-design](/design/beer-game-rust/ui-design.md) を更新（NF-P2 の目標を p95 4 秒以下へ再定義。verified は人の再確認待ち）。[release_readiness](/development/beer-game-rust/release_readiness.md)・[nfr_results](/development/beer-game-rust/nfr_results.md) の該当行も更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_readiness](/development/beer-game-rust/release_readiness.md) を更新（承認の記録: Release 1.0 の完了。B7・B8・B14 のゲートの状態を反映。claude-code/claude-sonnet-5-5）
* **Update**: [bolt_7_report](/development/beer-game-rust/bolt_7_report.md) を更新（承認の記録: B7 のゲート。claude-code/claude-sonnet-5-5）
* **Update**: [bolt_8_report](/development/beer-game-rust/bolt_8_report.md) を更新（承認の記録: B8 のゲート。claude-code/claude-sonnet-5-5）
* **Update**: [bolt_14_report](/development/beer-game-rust/bolt_14_report.md) を更新（承認の記録: B14 のゲート。claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy（Rust）](/design/beer-game-rust/test-strategy.md)・[test-strategy（Kotlin）](/design/beer-game-kotlin/test-strategy.md)・[development_strategy](/development/beer-game-kotlin/development_strategy.md)・[ADR-012](/adr/beer-game-kotlin/012-gherkin-and-cucumber.md) を更新（フィーチャーの配置を `apps/beer-game-features/` へ移動。claude-code/claude-sonnet-5-5）
* **Update**: [bolt_16_report](/development/beer-game-rust/bolt_16_report.md) を更新（承認の記録: B16 の報告。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_16_report](/development/beer-game-rust/bolt_16_report.md)・[nfr_results](/development/beer-game-rust/nfr_results.md)・[release_readiness](/development/beer-game-rust/release_readiness.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_16_plan](/development/beer-game-rust/bolt_16_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_16_plan](/development/beer-game-rust/bolt_16_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_15_report](/development/beer-game-rust/bolt_15_report.md) を更新（承認の記録: B15 の報告と U5 の完了。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_15_report](/development/beer-game-rust/bolt_15_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_15_plan](/development/beer-game-rust/bolt_15_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: beer-game-rust の運用手順書（production・deploy・rollback・restore・observability）を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_15_plan](/development/beer-game-rust/bolt_15_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_14_report](/development/beer-game-rust/bolt_14_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_14_plan](/development/beer-game-rust/bolt_14_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_14_plan](/development/beer-game-rust/bolt_14_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_13_report](/development/beer-game-rust/bolt_13_report.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_13_report](/development/beer-game-rust/bolt_13_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_13_plan](/development/beer-game-rust/bolt_13_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_13_plan](/development/beer-game-rust/bolt_13_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_12_report](/development/beer-game-rust/bolt_12_report.md) を更新（@ui 27/27、資格の接頭辞の不具合、承認の記録。claude-code/claude-sonnet-5-5）

## 2026-11-22
* **Creation**: [bolt_12_report](/development/beer-game-rust/bolt_12_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_12_plan](/development/beer-game-rust/bolt_12_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [guard_plan](/development/beer-game-rust/guard_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_11_report](/development/beer-game-rust/bolt_11_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_10_report](/development/beer-game-rust/bolt_10_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [guard_plan](/development/beer-game-rust/guard_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_9_report](/development/beer-game-rust/bolt_9_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_8_report](/development/beer-game-rust/bolt_8_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_8_plan](/development/beer-game-rust/bolt_8_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_8_plan](/development/beer-game-rust/bolt_8_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_7_report](/development/beer-game-rust/bolt_7_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_7_plan](/development/beer-game-rust/bolt_7_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_7_plan](/development/beer-game-rust/bolt_7_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_6_report](/development/beer-game-rust/bolt_6_report.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_6_report](/development/beer-game-rust/bolt_6_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_6_plan](/development/beer-game-rust/bolt_6_plan.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_6_plan](/development/beer-game-rust/bolt_6_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_report](/development/beer-game-rust/bolt_5_report.md) を更新（承認の記録。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_5_report](/development/beer-game-rust/bolt_5_report.md) を作成（claude-code/claude-sonnet-5-5）

## 2026-11-21
* **Update**: [bolt_4_report](/development/beer-game-rust/bolt_4_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_3_report](/development/beer-game-rust/bolt_3_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_report](/development/beer-game-rust/bolt_2_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_plan](/development/beer-game-rust/bolt_2_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_plan](/development/beer-game-rust/bolt_2_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_plan](/development/beer-game-rust/bolt_2_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_plan](/development/beer-game-rust/bolt_2_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_report](/development/beer-game-rust/bolt_1_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-rust/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-rust/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-rust/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-rust/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-rust/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-rust/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-rust/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [development_strategy](/development/beer-game-rust/development_strategy.md) を human:kakimomokuri が検証
* **Verification**: [release_plan](/development/beer-game-rust/release_plan.md) を human:kakimomokuri が検証
* **Update**: [development_strategy](/development/beer-game-rust/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-rust/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-rust/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-rust/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [ui-design](/design/beer-game-rust/ui-design.md) を human:kakimomokuri が検証
* **Verification**: [test-strategy](/design/beer-game-rust/test-strategy.md) を human:kakimomokuri が検証
* **Verification**: [tech-stack](/design/beer-game-rust/tech-stack.md) を human:kakimomokuri が検証
* **Verification**: [operation](/design/beer-game-rust/operation.md) を human:kakimomokuri が検証
* **Verification**: [non-functional](/design/beer-game-rust/non-functional.md) を human:kakimomokuri が検証
* **Verification**: [domain-model](/design/beer-game-rust/domain-model.md) を human:kakimomokuri が検証
* **Verification**: [data-model](/design/beer-game-rust/data-model.md) を human:kakimomokuri が検証
* **Verification**: [architecture-infrastructure](/design/beer-game-rust/architecture-infrastructure.md) を human:kakimomokuri が検証
* **Verification**: [architecture-frontend](/design/beer-game-rust/architecture-frontend.md) を human:kakimomokuri が検証
* **Verification**: [architecture-backend](/design/beer-game-rust/architecture-backend.md) を human:kakimomokuri が検証
* **Update**: [001-rust-version-of-beer-game-kotlin](/adr/beer-game-rust/001-rust-version-of-beer-game-kotlin.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-rust/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-rust/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-rust/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-rust/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-rust/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-rust/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-rust/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-rust/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-rust/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-rust/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [design_review_20261121](/review/beer-game-rust/design_review_20261121.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [001-rust-version-of-beer-game-kotlin](/adr/beer-game-rust/001-rust-version-of-beer-game-kotlin.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-rust/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-rust/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-rust/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-rust/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-rust/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-rust/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-rust/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-rust/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-rust/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-rust/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [design_review_20261121](/review/beer-game-rust/design_review_20261121.md) を更新（claude-code/claude-sonnet-5-5）

## 2026-11-19
* **Update**: [001-rust-version-of-beer-game-kotlin](/adr/beer-game-rust/001-rust-version-of-beer-game-kotlin.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-rust/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-rust/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-rust/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-rust/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-rust/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-rust/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-rust/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-rust/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-rust/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-rust/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-rust/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-rust/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-rust/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-rust/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-rust/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-rust/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-rust/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-rust/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [001-rust-version-of-beer-game-kotlin](/adr/beer-game-rust/001-rust-version-of-beer-game-kotlin.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-rust/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-rust/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [001-rust-version-of-beer-game-kotlin](/adr/beer-game-rust/001-rust-version-of-beer-game-kotlin.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-rust/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-rust/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [001-rust-version-of-beer-game-kotlin](/adr/beer-game-rust/001-rust-version-of-beer-game-kotlin.md) を更新（claude-code/claude-sonnet-5-5）

## 2026-11-15
* **Update**: [bolt_6_plan](/development/beer-game-kotlin/bolt_6_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_6_plan](/development/beer-game-kotlin/bolt_6_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: bolt_6_plan: Step 1（1.1〜1.3）の実施結果を記録（ゲート 1 は未承認）
* **Verification**: [bolt_6_plan](/development/beer-game-kotlin/bolt_6_plan.md) を human:kakimomokuri が検証
* **Update**: [bolt_5_report](/development/beer-game-kotlin/bolt_5_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_6_plan](/development/beer-game-kotlin/bolt_6_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: bolt_6_plan: Step 0（0.1〜0.4）の実施結果を記録（ゲート 0 は未承認）
* **Verification**: [bolt_6_plan](/development/beer-game-kotlin/bolt_6_plan.md) を human:kakimomokuri が検証
* **Update**: B6 計画の承認と判断項目 17 件の決定を記録
* **Update**: [bolt_5_report](/development/beer-game-kotlin/bolt_5_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_6_plan](/development/beer-game-kotlin/bolt_6_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [018-living-documentation-annotations](/adr/beer-game-kotlin/018-living-documentation-annotations.md) を human:kakimomokuri が検証
* **Verification**: [017-attempt-window-in-database](/adr/beer-game-kotlin/017-attempt-window-in-database.md) を human:kakimomokuri が検証
* **Verification**: [016-credential-key-versions](/adr/beer-game-kotlin/016-credential-key-versions.md) を human:kakimomokuri が検証
* **Verification**: [015-credential-handover-and-session-revocation](/adr/beer-game-kotlin/015-credential-handover-and-session-revocation.md) を human:kakimomokuri が検証
* **Verification**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を human:kakimomokuri が検証
* **Update**: B5 ゲート 8 と ADR-015〜018 の承認を記録
* **Update**: B5 ゲート 8 と ADR-015〜018 の承認を記録
* **Update**: B5 ゲート 8 と ADR-015〜018 の承認を記録
* **Update**: B5 ゲート 8 と ADR-015〜018 の承認を記録
* **Update**: B5 ゲート 8 と ADR-015〜018 の承認を記録
* **Update**: B5 ゲート 8 と ADR-015〜018 の承認を記録
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: B5 Step 8: 終了報告、ADR-016〜018（提案）、生成した用語集・イベント一覧、設計書の変更表、計画・進捗の更新（ゲート 8 は未承認）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-kotlin/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-kotlin/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: B5 Step 6（アプリケーションと HTTP）の実施結果・設計書の例外 2 つ・ADR-015 の確認を反映（ゲート 6 は未承認）
* **Update**: B5 Step 6（アプリケーションと HTTP）の実施結果・設計書の例外 2 つ・ADR-015 の確認を反映（ゲート 6 は未承認）
* **Update**: B5 Step 6（アプリケーションと HTTP）の実施結果・設計書の例外 2 つ・ADR-015 の確認を反映（ゲート 6 は未承認）
* **Update**: B5 Step 6（アプリケーションと HTTP）の実施結果・設計書の例外 2 つ・ADR-015 の確認を反映（ゲート 6 は未承認）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: B5 Step 5（参加・復帰のレート制限、マイグレーション 007・008、101・102 の付け替え）の設計書・計画の更新
* **Update**: B5 Step 5（参加・復帰のレート制限、マイグレーション 007・008、101・102 の付け替え）の設計書・計画の更新
* **Update**: B5 Step 5（参加・復帰のレート制限、マイグレーション 007・008、101・102 の付け替え）の設計書・計画の更新
* **Update**: B5 Step 5（参加・復帰のレート制限、マイグレーション 007・008、101・102 の付け替え）の設計書・計画の更新
* **Update**: B5 Step 5（参加・復帰のレート制限、マイグレーション 007・008、101・102 の付け替え）の設計書・計画の更新
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-kotlin/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-kotlin/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-kotlin/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: B5 ゲート 1 承認と判断を記録
* **Update**: B5 ゲート 1 承認と判断を記録
* **Update**: [015-credential-handover-and-session-revocation](/adr/beer-game-kotlin/015-credential-handover-and-session-revocation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を human:kakimomokuri が検証
* **Update**: B5 ゲート 0 承認を記録
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を human:kakimomokuri が検証
* **Update**: B5 計画の承認と判断項目 16 件の決定を記録
* **Update**: [bolt_5_plan](/development/beer-game-kotlin/bolt_5_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: コードの全行理解と U1 判断項目の承認を記録
* **Update**: コードの全行理解と U1 判断項目の承認を記録
* **Update**: コードの全行理解と U1 判断項目の承認を記録
* **Update**: コードの全行理解と U1 判断項目の承認を記録
* **Verification**: [bolt_3_plan](/development/beer-game-kotlin/bolt_3_plan.md) を human:kakimomokuri が検証
* **Verification**: [bolt_2_plan](/development/beer-game-kotlin/bolt_2_plan.md) を human:kakimomokuri が検証
* **Verification**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を human:kakimomokuri が検証
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: B1〜B3 のゲート承認（ユーザー指示の範囲）を記録
* **Update**: [unit_u1_summary](/development/beer-game-kotlin/unit_u1_summary.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [unit_u1_review_guide](/development/beer-game-kotlin/unit_u1_review_guide.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [bolt_3_plan](/development/beer-game-kotlin/bolt_3_plan.md) を human:kakimomokuri が検証
* **Verification**: [bolt_2_plan](/development/beer-game-kotlin/bolt_2_plan.md) を human:kakimomokuri が検証
* **Update**: [bolt_3_plan](/development/beer-game-kotlin/bolt_3_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_plan](/development/beer-game-kotlin/bolt_2_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_3_plan](/development/beer-game-kotlin/bolt_3_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [unit_u1_summary](/development/beer-game-kotlin/unit_u1_summary.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_3_report](/development/beer-game-kotlin/bolt_3_report.md) を更新（claude-code/claude-sonnet-5-5）

## 2026-11-14
* **Update**: [20261115](/journal/beer-game-kotlin/20261115.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_3_plan](/development/beer-game-kotlin/bolt_3_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_plan](/development/beer-game-kotlin/bolt_2_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_2_report](/development/beer-game-kotlin/bolt_2_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [20261114](/journal/beer-game-kotlin/20261114.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_report](/development/beer-game-kotlin/bolt_1_report.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [014-h2-for-local-development](/adr/beer-game-kotlin/014-h2-for-local-development.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Verification**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を human:kakimomokuri が検証
* **Verification**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を human:kakimomokuri が検証
* **Verification**: [release_plan](/development/beer-game-kotlin/release_plan.md) を human:kakimomokuri が検証
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-kotlin/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-kotlin/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [008-api-contract-and-error-codes](/adr/beer-game-kotlin/008-api-contract-and-error-codes.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-kotlin/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-kotlin/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-kotlin/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-kotlin/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [014-h2-for-local-development](/adr/beer-game-kotlin/014-h2-for-local-development.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [013-tech-stack-versions](/adr/beer-game-kotlin/013-tech-stack-versions.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [010-retention-deletion-with-append-only](/adr/beer-game-kotlin/010-retention-deletion-with-append-only.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [005-optimistic-concurrency-and-advisory-lock](/adr/beer-game-kotlin/005-optimistic-concurrency-and-advisory-lock.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [013-tech-stack-versions](/adr/beer-game-kotlin/013-tech-stack-versions.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [012-gherkin-and-cucumber](/adr/beer-game-kotlin/012-gherkin-and-cucumber.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [011-strict-static-analysis](/adr/beer-game-kotlin/011-strict-static-analysis.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [010-retention-deletion-with-append-only](/adr/beer-game-kotlin/010-retention-deletion-with-append-only.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [009-observer-access-control](/adr/beer-game-kotlin/009-observer-access-control.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [008-api-contract-and-error-codes](/adr/beer-game-kotlin/008-api-contract-and-error-codes.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [007-functional-core-with-arrow](/adr/beer-game-kotlin/007-functional-core-with-arrow.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [006-event-schema-evolution](/adr/beer-game-kotlin/006-event-schema-evolution.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [005-optimistic-concurrency-and-advisory-lock](/adr/beer-game-kotlin/005-optimistic-concurrency-and-advisory-lock.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [004-idempotency-after-authorization](/adr/beer-game-kotlin/004-idempotency-after-authorization.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [003-synchronous-projections](/adr/beer-game-kotlin/003-synchronous-projections.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [002-event-sourcing-and-cqrs](/adr/beer-game-kotlin/002-event-sourcing-and-cqrs.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [001-kotlin-version-of-beer-game2](/adr/beer-game-kotlin/001-kotlin-version-of-beer-game2.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-kotlin/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [development_strategy](/development/beer-game-kotlin/development_strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [release_plan](/development/beer-game-kotlin/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-kotlin/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-kotlin/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-kotlin/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-kotlin/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-kotlin/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-kotlin/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-kotlin/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-kotlin/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-kotlin/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-kotlin/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-kotlin/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [design_review_20261114](/review/beer-game-kotlin/design_review_20261114.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-kotlin/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-kotlin/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-kotlin/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-kotlin/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-kotlin/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-kotlin/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-kotlin/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-kotlin/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-kotlin/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-kotlin/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）

## 2026-11-11
* **Creation**: [release_report-0_2_0](/development/beer-game-ts/release_report-0_2_0.md) を作成（claude-code/claude-opus-5-5）
* **Update**: [ui-design](/design/beer-game-ts/ui-design.md) を更新（進行役のコンソールの 4 分割。claude-code/claude-opus-5-5）
* **Verification**: [bolt_12_plan](/development/beer-game-ts/bolt_12_plan.md) を human:kakimomokuri が検証（「すべて承認」。コードと定義まで。AWS は未適用）
* **Verification**: [bolt_11_plan](/development/beer-game-ts/bolt_11_plan.md) を human:kakimomokuri が検証（「すべて承認」。コードと定義まで。AWS は未適用）
* **Creation**: [bolt_12_report](/development/beer-game-ts/bolt_12_report.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [aws_production_setup](/operation/beer-game-ts/aws_production_setup.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_12_plan](/development/beer-game-ts/bolt_12_plan.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_11_report](/development/beer-game-ts/bolt_11_report.md) を作成（claude-code/claude-opus-5-5）
* **Update**: [operation](/design/beer-game-ts/operation.md) を更新（実装済みのアラーム。claude-code/claude-opus-5-5）
* **Creation**: [bolt_11_plan](/development/beer-game-ts/bolt_11_plan.md) を作成（claude-code/claude-opus-5-5）
* **Verification**: [bolt_10_plan](/development/beer-game-ts/bolt_10_plan.md) を human:kakimomokuri が検証（「すべて承認」。マイグレーション 006 を含む）
* **Creation**: [bolt_10_report](/development/beer-game-ts/bolt_10_report.md) を作成（claude-code/claude-opus-5-5）
* **Update**: [operation](/design/beer-game-ts/operation.md) を更新（出力の成果物を保存しないこと、保持の定期タスク。claude-code/claude-opus-5-5）
* **Update**: [application_dev_setup](/operation/beer-game-ts/application_dev_setup.md) を更新（保持の削除の実行。claude-code/claude-opus-5-5）
* **Creation**: [bolt_10_plan](/development/beer-game-ts/bolt_10_plan.md) を作成（claude-code/claude-opus-5-5）
* **Verification**: [bolt_9_plan](/development/beer-game-ts/bolt_9_plan.md) を human:kakimomokuri が検証（「すべて承認」。U4 完了）
* **Verification**: [bolt_8_plan](/development/beer-game-ts/bolt_8_plan.md) を human:kakimomokuri が検証（「すべて承認」。マイグレーション 005 を含む）
* **Creation**: [bolt_9_report](/development/beer-game-ts/bolt_9_report.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_9_plan](/development/beer-game-ts/bolt_9_plan.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_8_report](/development/beer-game-ts/bolt_8_report.md) を作成（claude-code/claude-opus-5-5）
* **Update**: [sightseeing-map](/design/beer-game-ts/sightseeing-map.md) を生成（観察の開示の判定を追加。script:apps/beer-game-ts/scripts/guided-tour.ts）
* **Creation**: [bolt_8_plan](/development/beer-game-ts/bolt_8_plan.md) を作成（claude-code/claude-opus-5-5）
* **Verification**: [bolt_7_plan](/development/beer-game-ts/bolt_7_plan.md) を human:kakimomokuri が検証（「すべて承認」。U3 完了）
* **Verification**: [bolt_6_plan](/development/beer-game-ts/bolt_6_plan.md) を human:kakimomokuri が検証（「すべて承認」。マイグレーション 004 を含む）
* **Creation**: [bolt_7_report](/development/beer-game-ts/bolt_7_report.md) を作成（claude-code/claude-opus-5-5）
* **Update**: [bolt_6_report](/development/beer-game-ts/bolt_6_report.md) を更新（学び 2 の見立ての訂正。claude-code/claude-opus-5-5）
* **Creation**: [bolt_7_plan](/development/beer-game-ts/bolt_7_plan.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_6_report](/development/beer-game-ts/bolt_6_report.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_6_plan](/development/beer-game-ts/bolt_6_plan.md) を作成（claude-code/claude-opus-5-5）
* **Verification**: [bolt_5_plan](/development/beer-game-ts/bolt_5_plan.md) を human:kakimomokuri が検証（「すべて承認」。U2 完了）
* **Verification**: [bolt_4_plan](/development/beer-game-ts/bolt_4_plan.md) を human:kakimomokuri が検証（「すべて承認」。マイグレーション 003 を含む）
* **Creation**: [bolt_5_report](/development/beer-game-ts/bolt_5_report.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_5_plan](/development/beer-game-ts/bolt_5_plan.md) を作成（claude-code/claude-opus-5-5）
* **Creation**: [bolt_4_report](/development/beer-game-ts/bolt_4_report.md) を作成（claude-code/claude-opus-5-5）
* **Update**: [application_dev_setup](/operation/beer-game-ts/application_dev_setup.md) を更新（鍵の版とレート制限の設定。claude-code/claude-opus-5-5）
* **Creation**: [bolt_4_plan](/development/beer-game-ts/bolt_4_plan.md) を作成（claude-code/claude-opus-5-5）
* **Verification**: [bolt_1_plan](/development/beer-game-ts/bolt_1_plan.md) を human:kakimomokuri が検証（「B1 とマイグレーション 001・002 の承認です」）
* **Update**: [release_plan](/development/beer-game-ts/release_plan.md) を更新（進捗。claude-code/claude-opus-5-5）

## 2026-11-10
* **Creation**: [sightseeing-map](/design/beer-game-ts/sightseeing-map.md) を生成（script:apps/beer-game-ts/scripts/guided-tour.ts）
* **Creation**: [guided-tour-walking-skeleton](/design/beer-game-ts/guided-tour-walking-skeleton.md) を生成（script:apps/beer-game-ts/scripts/guided-tour.ts）
* **Verification**: [bolt_3_plan](/development/beer-game-ts/bolt_3_plan.md) を human:kakimomokuri が検証（「承認」の一言）
* **Creation**: [bolt_3_report](/development/beer-game-ts/bolt_3_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_3_plan](/development/beer-game-ts/bolt_3_plan.md) を更新（進捗。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_3_plan](/development/beer-game-ts/bolt_3_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Verification**: [bolt_2_plan](/development/beer-game-ts/bolt_2_plan.md) を human:kakimomokuri が検証
* **Creation**: [aws_staging_setup](/operation/beer-game-ts/aws_staging_setup.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-ts/architecture-infrastructure.md) を更新（PostgreSQL 17 → 18。claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_2_plan](/development/beer-game-ts/bolt_2_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [journal/beer-game-ts/20261110](/journal/beer-game-ts/20261110.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [bolt_1_report](/development/beer-game-ts/bolt_1_report.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [application_dev_setup](/operation/beer-game-ts/application_dev_setup.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [bolt_1_plan](/development/beer-game-ts/bolt_1_plan.md) を更新（claude-code/claude-sonnet-5-5）

## 2026-11-09
* **Creation**: [bolt_1_plan](/development/beer-game-ts/bolt_1_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Verification**: [unit_definition](/requirements/beer-game-ts/unit_definition.md) を human:kakimomokuri が検証
* **Verification**: [release_plan](/development/beer-game-ts/release_plan.md) を human:kakimomokuri が検証
* **Update**: [release_plan](/development/beer-game-ts/release_plan.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [release_plan](/development/beer-game-ts/release_plan.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [unit_definition](/requirements/beer-game-ts/unit_definition.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [system_usecase](/requirements/beer-game-ts/system_usecase.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [business_usecase](/requirements/beer-game-ts/business_usecase.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [requirements_definition](/requirements/beer-game-ts/requirements_definition.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-ts/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-ts/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [test-strategy](/design/beer-game-ts/test-strategy.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [ui-design](/design/beer-game-ts/ui-design.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-ts/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-ts/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-ts/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-ts/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [013-tech-stack-versions](/adr/beer-game-ts/013-tech-stack-versions.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [012-delivery-pipeline-and-terraform](/adr/beer-game-ts/012-delivery-pipeline-and-terraform.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [011-cloudfront-domain-tls-headers](/adr/beer-game-ts/011-cloudfront-domain-tls-headers.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [010-url-router-and-features](/adr/beer-game-ts/010-url-router-and-features.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [009-credential-key-versions](/adr/beer-game-ts/009-credential-key-versions.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [008-auto-commit-and-event-audit](/adr/beer-game-ts/008-auto-commit-and-event-audit.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [007-cascade-deletion-without-queues](/adr/beer-game-ts/007-cascade-deletion-without-queues.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [006-sse-version-only](/adr/beer-game-ts/006-sse-version-only.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [005-role-results-and-sql-read-models](/adr/beer-game-ts/005-role-results-and-sql-read-models.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [004-separate-game-and-session-aggregates](/adr/beer-game-ts/004-separate-game-and-session-aggregates.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [003-ports-and-adapters-with-lint](/adr/beer-game-ts/003-ports-and-adapters-with-lint.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [002-adopt-v1-adrs](/adr/beer-game-ts/002-adopt-v1-adrs.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-ts/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [tech-stack](/design/beer-game-ts/tech-stack.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [001-rebuild-as-beer-game2](/adr/beer-game-ts/001-rebuild-as-beer-game2.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [013-tech-stack-versions](/adr/beer-game-ts/013-tech-stack-versions.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [012-delivery-pipeline-and-terraform](/adr/beer-game-ts/012-delivery-pipeline-and-terraform.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [011-cloudfront-domain-tls-headers](/adr/beer-game-ts/011-cloudfront-domain-tls-headers.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [010-url-router-and-features](/adr/beer-game-ts/010-url-router-and-features.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [009-credential-key-versions](/adr/beer-game-ts/009-credential-key-versions.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [008-auto-commit-and-event-audit](/adr/beer-game-ts/008-auto-commit-and-event-audit.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [007-cascade-deletion-without-queues](/adr/beer-game-ts/007-cascade-deletion-without-queues.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [006-sse-version-only](/adr/beer-game-ts/006-sse-version-only.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [005-role-results-and-sql-read-models](/adr/beer-game-ts/005-role-results-and-sql-read-models.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [004-separate-game-and-session-aggregates](/adr/beer-game-ts/004-separate-game-and-session-aggregates.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [003-ports-and-adapters-with-lint](/adr/beer-game-ts/003-ports-and-adapters-with-lint.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [002-adopt-v1-adrs](/adr/beer-game-ts/002-adopt-v1-adrs.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [architecture-infrastructure](/design/beer-game-ts/architecture-infrastructure.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [architecture-frontend](/design/beer-game-ts/architecture-frontend.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [architecture-backend](/design/beer-game-ts/architecture-backend.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [data-model](/design/beer-game-ts/data-model.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [domain-model](/design/beer-game-ts/domain-model.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [user_story](/requirements/beer-game-ts/user_story.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [system_usecase](/requirements/beer-game-ts/system_usecase.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [business_usecase](/requirements/beer-game-ts/business_usecase.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [001-rebuild-as-beer-game2](/adr/beer-game-ts/001-rebuild-as-beer-game2.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [operation](/design/beer-game-ts/operation.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [non-functional](/design/beer-game-ts/non-functional.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [test-strategy](/design/beer-game-ts/test-strategy.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [ui-design](/design/beer-game-ts/ui-design.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game-ts/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game-ts/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game-ts/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game-ts/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [data-model](/design/beer-game-ts/data-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [domain-model](/design/beer-game-ts/domain-model.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [user_story](/requirements/beer-game-ts/user_story.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [system_usecase](/requirements/beer-game-ts/system_usecase.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [business_usecase](/requirements/beer-game-ts/business_usecase.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [requirements_definition](/requirements/beer-game-ts/requirements_definition.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [operation](/design/beer-game/operation.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [non-functional](/design/beer-game/non-functional.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [test-strategy](/design/beer-game/test-strategy.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [ui-design](/design/beer-game/ui-design.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [tech-stack](/design/beer-game/tech-stack.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [tech-stack](/design/beer-game/tech-stack.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [requirements_definition](/requirements/beer-game/requirements_definition.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [user_story](/requirements/beer-game/user_story.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [system_usecase](/requirements/beer-game/system_usecase.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [business_usecase](/requirements/beer-game/business_usecase.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [008-retention-saga](/adr/beer-game/008-retention-saga.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [007-cloudfront-single-origin](/adr/beer-game/007-cloudfront-single-origin.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [006-spa-without-router-or-store](/adr/beer-game/006-spa-without-router-or-store.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [005-credential-digest-only](/adr/beer-game/005-credential-digest-only.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [004-sse-version-notification](/adr/beer-game/004-sse-version-notification.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [003-outbox-projection-over-event-sourcing](/adr/beer-game/003-outbox-projection-over-event-sourcing.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [002-stateless-api-row-lock](/adr/beer-game/002-stateless-api-row-lock.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [001-pure-weekly-simulation](/adr/beer-game/001-pure-weekly-simulation.md) を作成（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-infrastructure](/design/beer-game/architecture-infrastructure.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-frontend](/design/beer-game/architecture-frontend.md) を更新（claude-code/claude-sonnet-5-5）
* **Update**: [architecture-backend](/design/beer-game/architecture-backend.md) を更新（claude-code/claude-sonnet-5-5）
* **Creation**: [architecture-infrastructure](/design/beer-game/architecture-infrastructure.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [architecture-frontend](/design/beer-game/architecture-frontend.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [architecture-backend](/design/beer-game/architecture-backend.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [data-model](/design/beer-game/data-model.md) を作成（claude-code/claude-sonnet-5-5）
* **Creation**: [domain-model](/design/beer-game/domain-model.md) を作成（claude-code/claude-sonnet-5-5）

## 2026-10-27
* **Creation**: JSD 改訂版ビールゲームキットを根拠に、システム価値・外部環境・境界・内部構造を定義

## 2026-10-03
* **Update**: プロジェクト別 7 カテゴリ（requirements/design/development/operation/adr/journal/review）のカテゴリ索引を「プロジェクト一覧」表の形式に変更し、ドキュメント一覧は `apply-docs-structure` のテンプレートから作る `<category>/<project>/index.md` に移動。[ジャーナル](/journal/index.md) の索引を新規作成し、[ドキュメント構成ガイド](/reference/ドキュメント構成ガイド.md) の追加手順を更新（claude-code/claude-opus-5-5）
* **Update**: MkDocs のナビゲーションをプロジェクト単位で折りたためるように変更（`navigation.sections` を外し、add-project が nav にプロジェクトのグループを追加）。[ドキュメント構成ガイド](/reference/ドキュメント構成ガイド.md) に nav の規約を追記（claude-code/claude-opus-5-5）

## 2026-09-26
* **Creation**: [BDD導入ガイド](/reference/BDD導入ガイド.md) を作成（claude-code/claude-opus-5）

## 2026-09-12
* **Verification**: [AI-DLC用語集](/reference/AI-DLC用語集.md) を human:kakimomokuri が検証
* **Verification**: [コーディングとテストガイド_AI-DLC版](/reference/コーディングとテストガイド_AI-DLC版.md) を human:kakimomokuri が検証
* **Verification**: [ユースケース作成ガイド_AI-DLC版](/reference/ユースケース作成ガイド_AI-DLC版.md) を human:kakimomokuri が検証
* **Verification**: [リリース・イテレーション計画ガイド_AI-DLC版](/reference/リリース・イテレーション計画ガイド_AI-DLC版.md) を human:kakimomokuri が検証
* **Verification**: [開発ガイド_AI-DLC版](/reference/開発ガイド_AI-DLC版.md) を human:kakimomokuri が検証
* **Verification**: [AI-DLC導入ガイド](/reference/AI-DLC導入ガイド.md) を human:kakimomokuri が検証
* **Creation**: [AI-DLC 用語集](/reference/AI-DLC用語集.md) を新規作成。論文・参照実装・本プロジェクトの AI-DLC 版ガイドの用語を 6 区分で定義し、XP・Scrum との対応表と参照先を追加。`CLAUDE.md` の参照表にも登録。
* **Creation**: [開発ガイド（AI-DLC 版）](/reference/開発ガイド_AI-DLC版.md) を新規作成。XP 版の開発ライフサイクル（分析・開発・運用・構築・配置）を AI-DLC の 3 フェーズで読み替え、各活動で AI が生成し人が検証するものを定義。AI-DLC 版ガイド 4 本と XP 版ガイドの対応表を追加。あわせて `CLAUDE.md` に AI-DLC を採用する旨と守るべき 6 原則を明記し、ペルソナの参照先を開発ガイド（AI-DLC 版）に変更。
* **Creation**: [コーディングとテストガイド（AI-DLC 版）](/reference/コーディングとテストガイド_AI-DLC版.md) を新規作成。XP 版の章構成を保ちながら、TDD の三原則を AI に守らせる Bolt 開発フロー、承認ゲートの密度選択、AI 向けのアプローチ指示、ステップ計画、Red/Green/Refactor 各フェーズの人の検証観点、AI 生成コード固有の品質観点、ソース束縛レビュー、テスト戦略の水準、ガードレール化、quick-cement としての技術的負債、開発スキルの読み替え表を定義。
* **Creation**: [ユースケース作成ガイド（AI-DLC 版）](/reference/ユースケース作成ガイド_AI-DLC版.md) を新規作成。XP 版の章構成を保ちながら、Mob Elaboration によるユースケース作成手順、12 ステップの AI と人の分担、トレーサビリティ項目を加えたテンプレート、セマンティクス密度、AI 生成ユースケースの検証観点、ブラウンフィールドのリバースエンジニアリング、プロンプトパターン、分析スキルの読み替え表を定義。
* **Creation**: [リリース・イテレーション計画ガイド（AI-DLC 版）](/reference/リリース・イテレーション計画ガイド_AI-DLC版.md) を新規作成。XP 版の章構成を保ちながら、Intent → Unit → Bolt の計画階層、承認駆動の Bolt 計画、エントロピー評価による見積もり、完了 Unit 数・ゲート通過数・リードタイムによる進捗管理、リスク台帳、Bolt 終了報告テンプレート、計画スキルの読み替え表を定義。
* **Update**: [AI-DLC 導入ガイド](/reference/AI-DLC導入ガイド.md) を一次情報（Method Definition Paper・aidlc-workflows ユーザーガイド）で精査し拡充。10 の基本原則、成果物定義（Intent・Unit・Bolt・Domain/Logical Design・Deployment Unit）、Inception の 6 成果物、グリーンフィールド／ブラウンフィールド実践例、付録 A のプロンプトパターン、参照実装の 5 フェーズ 33 ステージ・スコープ・エージェント・承認ゲート・監査ログ、33 ステージと Skills の対応表を追加。
* **Creation**: [AI-DLC 導入ガイド](/reference/AI-DLC導入ガイド.md) を新規作成。AI-DLC の概要・コア原則・3 フェーズ・ベストプラクティスを整理し、XP と Skills 体系への対応表と段階的な導入ステップを定義。

## 2026-08-26
* **Verification**: [ドキュメント構成ガイド](/reference/ドキュメント構成ガイド.md) を human:kakimomokuri が検証
* **Update**: ドキュメント構成ガイドを更新。docs/review を共通からプロジェクト別カテゴリに変更（プロジェクト別は 7 カテゴリに）。
* **Creation**: ドキュメント構成ガイドを新規作成。単一企業・統合戦略・複数プロジェクトのコンセプトと apps/ との対応規約を定義。

## 2026-08-25
* **Update**: リンク切れ 53 件を修正。`grokking-concurrency` のサンプルコード参照をインラインコード表記に統一、`functional-desgin-ppp/elixir` の目次 6〜10 章を実際の章構成に合わせて書き直し、[Codex CLI MCP アプリケーション開発フロー](/reference/CodexCLIMCPアプリケーション開発フロー.md) の関連ドキュメントを実在ガイドに付け替え、未執筆の付録は「未作成」と明記。`template/まずこれを読もうリスト.md` の 10 件はコピー先基準のパスのため据え置き。
* **Migration**: `docs/` を OKF v0.2 の知識バンドルに移行。601 件のコンセプト（Article 552 件・Reference 31 件・Template 18 件）に `type`・`title`・`description`・`tags`・`generated` を付与し、ルート `index.md` に `okf_version: "0.2"` を宣言。本文は変更していない。Wiki.js 由来のフロントマターは OKF 形式に併合した。
