---
type: Plan
title: "記事 B: AI-DLC 2 実装のアーキテクチャ比較 — 執筆計画"
description: "apps/beer-game-ai-dlc-classic と apps/beer-game-ai-dlc-v2 の構成・集約・永続化・検証を比べ、設計判断の変化を読む記事の計画。"
tags: [article, architecture]
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-12-24T10:30:00Z }
---

# 記事 B: AI-DLC 2 実装のアーキテクチャ比較 — 執筆計画

## 位置づけ

- **読者**: 同じ題材を作り直すときに、何を引き継ぎ何を変えるかを知りたい開発者。
- **対象**: `apps/beer-game-ai-dlc-classic`（旧 `apps/beer-game`）と `apps/beer-game-ai-dlc-v2`（旧 `apps/beer-game3`）。
- **注意**: 設計書の「v2」は `apps/beer-game-ts` を指し、`apps/beer-game-ai-dlc-v2` とは別である。先頭に、classic → `beer-game-ts` → ai-dlc-v2 の系譜を図で示す。

## 章構成

| 章 | 題 | 焦点 |
| :--- | :--- | :--- |
| 1 | 2 つの実装の位置づけ | 系譜の図。作り直した理由と、引き継いだもの |
| 2 | 構成の比較 | classic は `api`・`application`・`domain`・`infrastructure` の層。v2 は `server/`（`domain`・`access`・`session`・`http`）と `web/` |
| 3 | 集約と計算 | ゲームと進行の持ち方。v2 は `GameSession` が進行と永続状態を所有し、計算を `SimulationEngine` に分ける |
| 4 | 永続化と読み取り | classic の outbox と投影。v2 の役割別の投影と保存 |
| 5 | 検証 | CI の構成、BDD、golden test、境界の検査の違い |
| 6 | 設計判断の履歴 | ADR と AI-DLC の成果物（`aidlc/`）を、設計の変化の根拠として読む |
| 7 | レーダーチャートによる比較調査 | 8 軸で classic と v2 を採点し（beer-game-ts を参考に加える）、根拠を実コードで確かめる |

## 執筆のルール

- 構成は、`ls` と実際のソースから確かめて書く。設計書の記述だけで書かない。
- 両実装の行数・ファイル数・テスト数は、同じコマンドで数える。
- ディレクトリ名は変更後（`apps/beer-game-ai-dlc-*`）で書き、旧名は系譜の説明にだけ出す。

## 前提の確認（着手前）

- [ ] classic の ADR 001〜008 と、ai-dlc-v2 の設計（`aidlc/` の成果物）を通読する
- [ ] 両実装で、同じ振る舞い（発注の保存と週の確定）の経路をたどる
- [ ] CI の構成を、両方のワークフローで突き合わせる

## 進捗

| 章 | 状態 |
| :--- | :--- |
| 1〜7 | 執筆完了（実コードの引用と mermaid 図を含む） |
