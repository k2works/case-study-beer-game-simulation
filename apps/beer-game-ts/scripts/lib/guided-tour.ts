/**
 * ガイドツアーとサイトシーイング・マップの生成（Living Documentation）。
 *
 * - ガイドツアー: コードの JSDoc に付けた `@guidedTour <ツアー名> <順序> <区分> <説明>` を集め、順序どおりに案内する。
 * - サイトシーイング・マップ: `@landmark <地図名> <区分> <説明>` を集め、区分ごとに示す（順序なし）。
 *
 * 順序は 10 刻みで付ける（途中に足せるように）。説明は、次のタグまでの続きの行をつなげる。
 * 区分は空白を含まない 1 語にする（例: コマンド側、核、境界）。
 */

export interface TourStep {
  tour: string;
  rank: number;
  /** ツアーの中の区分（案内の小見出し） */
  section: string;
  /** 宣言の名前（関数・クラスなど）。テストは題名 */
  symbol: string;
  /** 宣言の種別（関数・クラス・定数・型・テスト・メソッド） */
  kind: string;
  description: string;
  /** apps/beer-game-ts からの相対パス */
  file: string;
}

export interface TourMeta {
  title: string;
  intro: string;
}

const COMMENT = /\/\*\*([\s\S]*?)\*\//g;
const NOT_METHODS = new Set([
  'if',
  'for',
  'while',
  'switch',
  'return',
  'await',
  'new',
  'catch',
  'function',
]);
const DECLARATION: [RegExp, string][] = [
  [/^export\s+(?:default\s+)?(?:async\s+)?function\s+([A-Za-z0-9_]+)/, '関数'],
  [/^(?:async\s+)?function\s+([A-Za-z0-9_]+)/, '関数'],
  [/^export\s+(?:abstract\s+)?class\s+([A-Za-z0-9_]+)/, 'クラス'],
  [/^(?:abstract\s+)?class\s+([A-Za-z0-9_]+)/, 'クラス'],
  [/^export\s+(?:const|let)\s+([A-Za-z0-9_]+)/, '定数'],
  [/^export\s+(?:interface|type)\s+([A-Za-z0-9_]+)/, '型'],
  [/^(?:test|it|describe)\(\s*['"`]([^'"`]+)['"`]/, 'テスト'],
  // オブジェクトやクラスの中のメソッド（`saveDecision(input) {` や `async append(...) {`）
  [/^(?:async\s+)?([A-Za-z0-9_]+)\s*\(/, 'メソッド'],
];

interface Declared {
  symbol: string;
  kind: string;
}

function declarationAfter(source: string, index: number): Declared | null {
  const rest = source.slice(index).split('\n');
  const next = rest.map((l) => l.trim()).find((l) => l.length > 0);
  if (!next) return null;
  for (const [pattern, kind] of DECLARATION) {
    const m = pattern.exec(next);
    if (m && !NOT_METHODS.has(m[1]!)) return { symbol: m[1]!, kind };
  }
  return null;
}

export interface Tagged {
  /** タグの行（`@guidedTour` や `@landmark` を除いた残り） */
  head: string;
  /** 次の `@` タグまでの続きの行 */
  rest: string[];
  /** 直後の宣言 */
  declared: Declared | null;
  /** 直後の宣言の名前（`declared.symbol` と同じ。用語・コアの生成で使う） */
  symbol: string | null;
}

/** JSDoc から、指定したタグ（例: `@guidedTour`）の付いたものを集める（出現順） */
export function findTagged(source: string, tag: string): Tagged[] {
  const out: Tagged[] = [];
  for (const match of source.matchAll(COMMENT)) {
    const lines = match[1]!
      .split('\n')
      .map((l) => l.replace(/^\s*\*?\s?/, '').trim());
    const declared = declarationAfter(source, match.index! + match[0].length);
    // 1 つの宣言に、同じタグを複数付けられる（別のツアーや地図に載せるため）
    lines.forEach((line, at) => {
      if (line !== tag && !line.startsWith(`${tag} `)) return;
      out.push({
        head: line.slice(tag.length).trim(),
        rest: takeContinuation(lines.slice(at + 1)),
        declared,
        symbol: declared?.symbol ?? null,
      });
    });
  }
  return out;
}

export const joinDescription = (head: string, rest: string[]) =>
  [head, ...rest].filter((l) => l.length > 0).join(' ');

/** ソースから、`@guidedTour` の付いた宣言を取り出す（出現順） */
export function extractSteps(source: string, file: string): TourStep[] {
  return findTagged(source, '@guidedTour').map((t) => {
    const tag = /^(\S+)\s+(\S+)\s+(\S+)\s*(.*)$/.exec(t.head);
    if (!tag) {
      throw new Error(
        `${file}: @guidedTour は「ツアー 順序 区分 説明」の形にします: ${t.head}`,
      );
    }
    const [, tour, rankText, section, first] = tag as unknown as [
      string,
      string,
      string,
      string,
      string,
    ];
    if (!/^\d+$/.test(rankText)) {
      throw new Error(`${file}: @guidedTour の順序は数値です（${rankText}）`);
    }
    if (!t.declared) {
      throw new Error(
        `${file}: @guidedTour（${tour} ${rankText}）の直後に宣言が見つかりません`,
      );
    }
    return {
      tour,
      rank: Number(rankText),
      section,
      symbol: t.declared.symbol,
      kind: t.declared.kind,
      description: joinDescription(first, t.rest),
      file,
    };
  });
}

function takeContinuation(lines: string[]): string[] {
  const out: string[] = [];
  for (const l of lines) {
    if (l.startsWith('@')) break;
    out.push(l);
  }
  return out;
}

/** ツアーごとにまとめ、順序（数値）で並べる。同じツアーの順序の重複は不正 */
export function groupTours(steps: TourStep[]): Map<string, TourStep[]> {
  const tours = new Map<string, TourStep[]>();
  for (const step of steps) {
    const list = tours.get(step.tour) ?? [];
    list.push(step);
    tours.set(step.tour, list);
  }
  for (const [name, list] of tours) {
    list.sort((a, b) => a.rank - b.rank);
    list.forEach((s, i) => {
      if (i > 0 && list[i - 1]!.rank === s.rank) {
        throw new Error(
          `ツアー ${name} の順序が重複しています: ${s.rank}（${list[i - 1]!.symbol} と ${s.symbol}）`,
        );
      }
    });
  }
  return tours;
}

/** 区分を、初めて現れる順に並べる */
const sectionsOf = (items: { section: string }[]): string[] => [
  ...new Set(items.map((i) => i.section)),
];

const link = (file: string, repoBase: string) =>
  `[\`${file}\`](${repoBase}/${file})`;

/**
 * 1 本のツアーを Markdown の本文にする。区分ごとの小見出しと、全体の流れの図を付ける。
 * リンクは、行番号を含めない（行が動いても壊れない）。
 */
export function renderTour(
  steps: TourStep[],
  meta: TourMeta,
  repoBase: string,
): string {
  const sections = sectionsOf(steps);
  const out: string[] = [`# ${meta.title}`, '', meta.intro, ''];
  out.push(
    `（${steps.length} ステップ）ステップは、タグ \`@guidedTour\` を付けた宣言を、ソースの走査で集めて、順序の順に並べたもの（名前や場所は名指ししない）。`,
    '',
    '## 全体の流れ',
    '',
    '図の矢印は、読む順序を示す（実行時の呼び出しの順とは限らない）。',
    '',
    '```plantuml',
    '@startuml',
    'left to right direction',
  );
  for (const section of sections) {
    out.push(`package "${section}" {`);
    steps.forEach((s, i) => {
      if (s.section === section)
        out.push(`  rectangle "${i + 1}. ${s.symbol}" as S${i + 1}`);
    });
    out.push('}');
  }
  for (let i = 1; i < steps.length; i += 1) out.push(`S${i} --> S${i + 1}`);
  out.push('@enduml', '```', '');
  let number = 0;
  for (const section of sections) {
    out.push(`### ${section}`, '');
    for (const s of steps.filter((x) => x.section === section)) {
      number += 1;
      out.push(`#### ${number}. \`${s.symbol}\`（${s.kind}）`, '');
      out.push(s.description, '');
      out.push(`場所: ${link(s.file, repoBase)}`, '');
    }
  }
  return out.join('\n');
}

export interface Landmark {
  map: string;
  section: string;
  symbol: string;
  kind: string;
  description: string;
  file: string;
}

/** 見どころは、地図ごとに少数に絞る（5〜7 個が目安。多くても 10 個） */
export const MAX_LANDMARKS = 10;
/** 見どころの最小の個数（地図ごと） */
export const MIN_LANDMARKS = 3;

/** ソースから、`@landmark` の付いた宣言を取り出す（出現順）。ツアーのタグとは独立 */
export function extractLandmarks(source: string, file: string): Landmark[] {
  return findTagged(source, '@landmark').map((t) => {
    const tag = /^(\S+)\s+(\S+)\s*(.*)$/.exec(t.head);
    if (!tag) {
      throw new Error(
        `${file}: @landmark は「地図 区分 説明」の形にします: ${t.head}`,
      );
    }
    const [, map, section, first] = tag as unknown as [
      string,
      string,
      string,
      string,
    ];
    if (!t.declared)
      throw new Error(`${file}: @landmark の直後に宣言が見つかりません`);
    return {
      map,
      section,
      symbol: t.declared.symbol,
      kind: t.declared.kind,
      description: joinDescription(first, t.rest),
      file,
    };
  });
}

/** 1 つの地図の見どころを検証する（個数と、区分が定義の中にあること） */
export function validateLandmarks(
  map: string,
  landmarks: Landmark[],
  sections: readonly string[],
): void {
  if (landmarks.length < MIN_LANDMARKS) {
    throw new Error(
      `地図 ${map} の見どころが少なすぎます（${landmarks.length} 個）。${MIN_LANDMARKS} 個以上、5〜7 個に絞って選んでください`,
    );
  }
  if (landmarks.length > MAX_LANDMARKS) {
    throw new Error(
      `地図 ${map} の見どころが多すぎます（${landmarks.length} 個）。${MAX_LANDMARKS} 個以下、できれば 5〜7 個に絞ってください`,
    );
  }
  for (const m of landmarks) {
    if (!sections.includes(m.section)) {
      throw new Error(
        `${m.file}: 地図 ${map} に、未知の区分 ${m.section} があります（${sections.join('・')}）`,
      );
    }
  }
}

export interface MapSection {
  name: string;
  /** 区分の説明（その区分が何を示すか） */
  description: string;
}

const escapeCell = (text: string) => text.replace(/\|/g, '\\|');

/**
 * 見どころの一覧（順序なし）を、区分ごとの Markdown にする。リンクは行番号を含めない。
 * `extra`（任意）は、全体の構成の図の後に置く追加の本文（例: 層の依存の向き）。
 */
export function renderMap(
  landmarks: Landmark[],
  sections: readonly MapSection[],
  meta: TourMeta,
  repoBase: string,
  extra: string[] = [],
): string {
  const out: string[] = [`# ${meta.title}`, '', meta.intro, ''];
  out.push(
    `見どころは、タグ \`@landmark\` を付けた宣言を、ソースの走査で集めたもの（名前や場所は名指ししない）。順序は付けない（処理の流れを順にたどるには、ガイドツアーを使う）。`,
    '',
    '## 全体の構成',
    '',
    '見どころを、区分ごとの枠に並べる（順序は付けない。枠の間に矢印は引かない）。',
    '',
    '```plantuml',
    '@startuml',
    'left to right direction',
  );
  let n = 0;
  for (const section of sections) {
    const items = landmarks.filter((l) => l.section === section.name);
    if (items.length === 0) continue;
    out.push(`package "${section.name}" {`);
    for (const l of items) {
      n += 1;
      out.push(`  [${l.symbol}] as L${n}`);
    }
    out.push('}');
  }
  out.push('@enduml', '```', '');
  out.push(...extra);
  for (const section of sections) {
    const items = landmarks.filter((l) => l.section === section.name);
    if (items.length === 0) continue;
    out.push(`### ${section.name}`, '', section.description, '');
    for (const l of items) {
      out.push(`#### \`${l.symbol}\`（${l.kind}）`, '');
      out.push(escapeCell(l.description), '');
      out.push(`場所: ${link(l.file, repoBase)}`, '');
    }
  }
  return out.join('\n');
}

/**
 * 層の依存の向きを、ソースの import から導く。層は `src/` の直下のディレクトリ（domain・ports・application・adapters・config）。
 * 返す値: 層 → 依存先の層の一覧（自分自身は含めない）。
 */
export function layerDependencies(
  sources: { file: string; text: string }[],
  srcPrefix: string,
  layers: readonly string[],
): Map<string, string[]> {
  const result = new Map<string, Set<string>>(
    layers.map((l) => [l, new Set<string>()]),
  );
  const layerOf = (path: string): string | undefined => {
    const rest = path.startsWith(srcPrefix)
      ? path.slice(srcPrefix.length)
      : undefined;
    const top = rest?.split('/')[0];
    return top && layers.includes(top) ? top : undefined;
  };
  const IMPORT = /(?:from|import)\s+['"](\.{1,2}\/[^'"]+)['"]/g;
  for (const { file, text } of sources) {
    const from = layerOf(file);
    if (!from) continue;
    const dir = file.split('/').slice(0, -1);
    for (const m of text.matchAll(IMPORT)) {
      const parts = [...dir];
      for (const seg of m[1]!.split('/')) {
        if (seg === '..') parts.pop();
        else if (seg !== '.') parts.push(seg);
      }
      const to = layerOf(parts.join('/'));
      if (to && to !== from) result.get(from)!.add(to);
    }
  }
  return new Map(
    [...result].map(([layer, deps]) => [
      layer,
      layers.filter((l) => deps.has(l)),
    ]),
  );
}

/** 層の依存の向きを、箇条書きの Markdown にする（内側は、外側を知らない） */
export function renderLayerDependencies(
  deps: Map<string, string[]>,
  layers: readonly string[],
): string[] {
  const out = [
    '### 層の間の依存の向き',
    '',
    'ソースの import から導いた、層の依存（`src/` の直下のディレクトリ）。内側は、外側を知らない。',
    '',
  ];
  for (const layer of layers) {
    const to = deps.get(layer) ?? [];
    out.push(
      to.length === 0
        ? `- \`${layer}\` は、どの層にも依存しない`
        : `- \`${layer}\` は ${to.map((t) => `\`${t}\``).join('、')} に依存する`,
    );
  }
  out.push('');
  return out;
}

const GENERATED_AT = /(generated:\s*\{[^}]*?at:\s*)[^\s,}]+/;

/** 生成日時（at）を除いて、内容が同じか比べる */
export function isUpToDate(existing: string, generated: string): boolean {
  const normalize = (s: string) => s.replace(GENERATED_AT, '$1<at>');
  return normalize(existing) === normalize(generated);
}
