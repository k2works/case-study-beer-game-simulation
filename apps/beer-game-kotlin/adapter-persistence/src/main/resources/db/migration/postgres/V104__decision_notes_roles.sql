-- 104: 判断メモ（V010。B21）の GRANT（PostgreSQL 専用）。既定の権限は与えない。2026-12-07 に人が承認。
-- ロールは 102 が作る。表の所有者は、マイグレーションを実行する接続のユーザー。

-- 書き込み（api の発注の保存）: 保存と上書き（INSERT・UPDATE）、メモを空にしたときの削除（DELETE）。
GRANT SELECT, INSERT, UPDATE, DELETE ON decision_notes TO beergame_writer;

-- 読み取り（api の問い合わせ。終了後の振り返りだけが読む）。
GRANT SELECT ON decision_notes TO beergame_reader;

-- 観察者には与えない（終了前の観戦の画面に、判断メモが出る経路を権限でも作らない。AC7.3.4）。
-- 削除（retention モード）には与えない。game_roots の連鎖削除で消える（102 の注記と同じ）。
