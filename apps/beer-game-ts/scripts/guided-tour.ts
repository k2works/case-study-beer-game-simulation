/**
 * ガイドツアー 3 本と、サイトシーイング・マップ 2 本を、コードのタグから生成する（Living Documentation）。
 * - ガイドツアー: `@guidedTour <ツアー名> <順序> <区分> <説明>`（順序のある、処理の流れの案内）
 * - サイトシーイング・マップ: `@landmark <地図名> <区分> <説明>`（順序のない、見どころの一覧。地図ごとに 5〜7 個に絞る）
 *
 *   npm run docs:tour         生成する（docs/design/beer-game-ts/generated/ を更新）
 *   npm run docs:tour:check   生成物がコードと一致しているか検査する（不一致なら失敗。CI で使う）
 *
 * タグは、宣言の JSDoc に付ける。ツアーの順序は 10 刻みにする（途中に足せるように）。
 * 用語集・イベント一覧・コアのハイライトは `living-docs.ts`。
 */
import {
  existsSync,
  mkdirSync,
  readFileSync,
  readdirSync,
  statSync,
  writeFileSync,
} from 'node:fs';
import { dirname, join } from 'node:path';
import {
  extractLandmarks,
  extractSteps,
  groupTours,
  isUpToDate,
  layerDependencies,
  renderLayerDependencies,
  renderMap,
  renderTour,
  validateLandmarks,
  type Landmark,
  type MapSection,
  type TourMeta,
} from './lib/guided-tour.js';

/** リンクの基点（develop ブランチ）。表示とリンク先のパスは、リポジトリ基点（Kotlin 版・Rust 版と同じ） */
const REPO_BASE =
  'https://github.com/k2works/case-study-beer-game-simulation/blob/develop';
const APP_DIR = 'apps/beer-game-ts';
const SCAN_DIRS = ['src'];
const OUTPUT = '../../docs/design/beer-game-ts/generated';
/** 層（`src/` の直下のディレクトリ）。内側から外側の順 */
const LAYERS = ['domain', 'ports', 'application', 'adapters', 'config'];

interface Config extends TourMeta {
  output: string;
  description: string;
}

const TOURS: Record<string, Config> = {
  'walking-skeleton': {
    title: 'ガイドツアー（生成）: ウォーキングスケルトン',
    description:
      '発注の保存から 1 週が確定するまでの縦の流れ（入口 → ユースケース → ドメイン → 永続化）を、注釈 @guidedTour から動的に選び出し、順序の順に案内する。手で編集しない。',
    output: `${OUTPUT}/walking-skeleton-tour.md`,
    intro: [
      '最初の縦の切片（発注の保存 → 週の確定）を、入口 → ユースケース → ドメイン → 永続化の順に案内する。',
      '初めてコードを読む人は、ここから始めて、各ステップのファイルを開いてください。',
      '',
      '全体の構造は [バックエンドのアーキテクチャ](../architecture-backend.md)、層の依存の理由は [ADR-003](../../../adr/beer-game-ts/003-ports-and-adapters-with-lint.md) を参照してください。',
    ].join('\n'),
  },
  cqrs: {
    title: 'ガイドツアー（生成）: CQRS',
    description:
      'コマンド側・保存と読み取りモデル・問い合わせ側の流れを、注釈 @guidedTour から動的に選び出し、順序の順に案内する。処理の流れを追いたい開発者が、順に読む入口になる。手で編集しない。',
    output: `${OUTPUT}/cqrs-tour.md`,
    intro: [
      '処理の流れを、コマンド側 → 保存と読み取りモデル → 問い合わせ側の順に案内する。',
      '',
      'beer-game-ts の読み取りは、**イベントから投影を作る形ではなく**、確定のときに役割別の週結果を行として書き、問い合わせはその行を SQL で読む（[ADR-005](../../../adr/beer-game-ts/005-role-results-and-sql-read-models.md)）。',
    ].join('\n'),
  },
  'event-sourcing': {
    title: 'ガイドツアー（生成）: イベントソーシング（監査の記録としての事実）',
    description:
      '事実（イベント）を決め、残し、状態を取り戻すまでの流れを、注釈 @guidedTour から動的に選び出し、順序の順に案内する。beer-game-ts は完全なイベントソーシングを採らないので、事実が監査の記録であり、状態は集約の行から読み戻す点を示す。手で編集しない。',
    output: `${OUTPUT}/event-sourcing-tour.md`,
    intro: [
      '事実（イベント）を中心に、事実を決める → 事実を残す → 状態を取り戻すの順に案内する。',
      '',
      '**beer-game-ts は、完全なイベントソーシングを採らない**（[アーキテクチャ設計](../architecture-backend.md)）。事実は追記専用の監査の記録で、現在の状態は事実の再生ではなく、集約の行から読み戻す。このツアーは、beer-game-kotlin・beer-game-rust の同名のツアー（事実が状態の正本）と、その違いを見比べるための案内でもある。',
    ].join('\n'),
  },
};

interface MapConfig extends Config {
  sections: MapSection[];
  withLayers: boolean;
}

const MAPS: Record<string, MapConfig> = {
  architecture: {
    title: 'サイトシーイング・マップ（生成）: アプリケーションアーキテクチャ',
    description:
      'アプリケーションの構造（核の純粋関数と、外側の薄い副作用の層）の見どころを、注釈 @landmark から動的に選び出し、順序なしで層ごとに示す。まず見るべき場所の地図。手で編集しない。',
    output: `${OUTPUT}/architecture-sightseeing-map.md`,
    intro:
      'このアプリケーションの構造は、**核の純粋関数と、外側の薄い副作用の層**（ポートとアダプター）。まず見るべき場所を、層ごとに示す。',
    sections: [
      {
        name: '核',
        description:
          '副作用を持たない純粋な規則。入力から結果を決める。テストが速く、同じ入力は同じ結果になる',
      },
      {
        name: '境界',
        description:
          '核と副作用の層の間の約束。ユースケースが、トランザクション境界（UnitOfWork）を通して外側を呼ぶ',
      },
      {
        name: '組み立て',
        description:
          '本物の実装を束ねて、アプリケーションを起動する唯一の場所。他の層は、ここを知らない',
      },
      {
        name: '副作用',
        description:
          'HTTP・データベースなどの外界との接点。薄く保ち、規則は核へ寄せる',
      },
    ],
    withLayers: true,
  },
  ddd: {
    title: 'サイトシーイング・マップ（生成）: DDD',
    description:
      'ドメイン駆動設計（戦略的設計と戦術的設計）の見どころを、注釈 @landmark から動的に選び出し、順序なしで区分ごとに示す。まず見るべき場所の地図。手で編集しない。',
    output: `${OUTPUT}/ddd-sightseeing-map.md`,
    intro:
      'このアプリケーションの設計は、**戦略的設計（言葉と、力を注ぐ場所）と、戦術的設計（モデルの部品）**で読む。まず見るべき場所を絞って示す。',
    sections: [
      {
        name: '戦略的設計',
        description:
          '業務の言葉をそろえ、力を注ぐ場所（中核）を決める。何を作り込み、何を割り切るかの判断',
      },
      {
        name: '戦術的設計',
        description:
          'モデルの部品。集約が不変条件を守り、操作は新しい集約と事実（イベント）を返す',
      },
    ],
    withLayers: false,
  },
};

function walk(dir: string): string[] {
  if (!existsSync(dir)) return [];
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    if (name === 'node_modules') return [];
    return statSync(path).isDirectory() ? walk(path) : [path];
  });
}

function sources(): { file: string; text: string }[] {
  return SCAN_DIRS.flatMap(walk)
    .map((f) => f.replace(/\\/g, '/'))
    .filter((f) => /\.(ts|tsx)$/.test(f))
    .sort()
    .map((file) => ({
      file: `${APP_DIR}/${file}`,
      text: readFileSync(file, 'utf8'),
    }));
}

function frontMatter(config: Config, by: string, at: string): string {
  return [
    '---',
    'type: Design',
    `title: "${config.title}"`,
    `description: "${config.description}"`,
    'tags: [design, living-documentation, generated]',
    'status: draft',
    `generated: { by: "${by}", at: ${at} }`,
    '---',
    '',
  ].join('\n');
}

const NOTICE = (command: string, tag: string) =>
  `> **自動生成**: このファイルは \`npm run ${command}\` で、コードの \`${tag}\` から生成しています。直接編集せず、コードのタグを直してください（CI が、コードとの一致を検査します）。\n`;

const check = process.argv.includes('--check');
const all = sources();
const tours = groupTours(all.flatMap((f) => extractSteps(f.text, f.file)));
const landmarks: Landmark[] = all.flatMap((f) =>
  extractLandmarks(f.text, f.file),
);
let stale = false;

/** 生成物を書く。または（--check）コードと一致しているかを検査する */
function emit(
  label: string,
  config: Config,
  by: string,
  body: string,
  count: number,
) {
  const existing = existsSync(config.output)
    ? readFileSync(config.output, 'utf8')
    : '';
  const existingAt =
    /at:\s*([^\s,}]+)/.exec(existing)?.[1] ?? new Date().toISOString();
  const generated = `${frontMatter(config, by, existingAt)}${body}`;
  if (existing && isUpToDate(existing, generated)) {
    console.log(`✓ ${label}: 最新（${count} 件）`);
    return;
  }
  if (check) {
    console.error(
      `✗ ${label}: 生成物がコードと一致しません。npm run docs:tour で再生成してください`,
    );
    stale = true;
    return;
  }
  mkdirSync(dirname(config.output), { recursive: true });
  const at = new Date().toISOString();
  writeFileSync(config.output, `${frontMatter(config, by, at)}${body}`);
  console.log(`✓ ${label}: 生成しました（${count} 件）→ ${config.output}`);
}

for (const [name, config] of Object.entries(TOURS)) {
  const steps = tours.get(name);
  if (!steps || steps.length === 0)
    throw new Error(`ツアー ${name} に、タグの付いた宣言がありません`);
  const body = renderTour(
    steps,
    {
      title: config.title,
      intro: `${NOTICE('docs:tour', '@guidedTour')}\n${config.intro}`,
    },
    REPO_BASE,
  );
  emit(
    `ガイドツアー ${name}`,
    config,
    `script:apps/beer-game-ts/scripts/guided-tour.ts (${name})`,
    body,
    steps.length,
  );
}

for (const [name, config] of Object.entries(MAPS)) {
  const marks = landmarks.filter((l) => l.map === name);
  validateLandmarks(
    name,
    marks,
    config.sections.map((s) => s.name),
  );
  const extra = config.withLayers
    ? renderLayerDependencies(
        layerDependencies(all, `${APP_DIR}/src/`, LAYERS),
        LAYERS,
      )
    : [];
  const body = renderMap(
    marks,
    config.sections,
    {
      title: config.title,
      intro: `${NOTICE('docs:tour', '@landmark')}\n${config.intro}`,
    },
    REPO_BASE,
    extra,
  );
  emit(
    `サイトシーイング・マップ ${name}`,
    config,
    `script:apps/beer-game-ts/scripts/guided-tour.ts (${name}-map)`,
    body,
    marks.length,
  );
}

const unknownTours = [...tours.keys()].filter((t) => !(t in TOURS));
const unknownMaps = [
  ...new Set(landmarks.map((l) => l.map).filter((m) => !(m in MAPS))),
];
if (unknownTours.length > 0) {
  console.error(`✗ 設定の無いツアー名: ${unknownTours.join(', ')}`);
  stale = true;
}
if (unknownMaps.length > 0) {
  console.error(`✗ 設定の無い地図名: ${unknownMaps.join(', ')}`);
  stale = true;
}
if (stale) process.exit(1);
