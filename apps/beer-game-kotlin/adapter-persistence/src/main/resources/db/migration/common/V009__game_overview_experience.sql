-- 009: 体験シミュレーション（B17。US7.1）。ゲームの概要に、体験シナリオの種別（SCENARIO）と、自動の役割（auto_roles）を足す。
-- 拡張だけ（既存の行は変えない）。auto_roles は、役割の名前から自動プレイヤーの方針の種別への JSON オブジェクト
-- （例: {"FACTORY":"RESTORE_INVENTORY","DISTRIBUTOR":"PASS_THROUGH"}）。NULL は「自動の役割が無い」（これまでのゲーム）。
-- 投影の形の変更なので、再構築（イベントからの導出）で埋められる。

ALTER TABLE game_overview DROP CONSTRAINT ck_game_overview_settings_kind;
ALTER TABLE game_overview ADD CONSTRAINT ck_game_overview_settings_kind
    CHECK (settings_kind IN ('KIT', 'CUSTOM', 'SCENARIO'));
ALTER TABLE game_overview ADD COLUMN auto_roles ${json_type};
