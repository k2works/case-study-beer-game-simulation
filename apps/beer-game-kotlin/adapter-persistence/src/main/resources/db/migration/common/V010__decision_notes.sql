-- 010: 物語の手がかりと判断メモ（B21。US7.3・AC7.5.4）。拡張だけ（既存の行は変えない）。2026-12-07 に人が承認。
--
-- (a) 判断メモ（decision_notes）。体験者が発注に付ける任意の文（140 文字以内。長さはアプリケーションが検査する。
--     H2 と PostgreSQL で文字数の数え方が違うので、DB では長さを制約しない）。個人の記述を含みうるため、イベントに入れず
--     周辺ストアに置く（D7）。同じゲーム・役割・週は 1 行で、保存し直すと上書きする。記入者（participant_id）は、
--     共同担当の誰が書いたかの記録で、振り返りには出さない。終了後の振り返りでだけ読む（GRANT は観察者に与えない。V104）。
--     game_roots の連鎖削除の対象（保持期限後の削除で消える。AC7.3.5）。
-- (b) ゲームの概要に、物語の手がかりを示すか（story_cues）。切ったときだけ false。NULL は示す（体験でないゲームと、
--     この列より前のゲーム）。投影の形の変更なので、再構築（イベントからの導出）で埋められる。

CREATE TABLE decision_notes (
    game_id        uuid                     NOT NULL,
    role           text                     NOT NULL,
    week           integer                  NOT NULL,
    participant_id uuid                     NOT NULL,
    note           text                     NOT NULL,
    written_at     timestamp with time zone NOT NULL,
    CONSTRAINT pk_decision_notes PRIMARY KEY (game_id, role, week),
    CONSTRAINT fk_decision_notes_game FOREIGN KEY (game_id) REFERENCES game_roots (game_id) ON DELETE CASCADE,
    CONSTRAINT ck_decision_notes_role CHECK (role IN ('RETAILER', 'WHOLESALER', 'DISTRIBUTOR', 'FACTORY')),
    CONSTRAINT ck_decision_notes_week CHECK (week BETWEEN 1 AND 50)
);

ALTER TABLE game_overview ADD COLUMN story_cues boolean;
