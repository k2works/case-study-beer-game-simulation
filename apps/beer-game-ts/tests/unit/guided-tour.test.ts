import { describe, expect, it } from 'vitest';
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
  type TourStep,
} from '../../scripts/lib/guided-tour.js';

const sample = `
import x from 'y';

/**
 * 使い方の説明（これはツアーとは別の、通常のコメント）。
 * @guidedTour demo 20 中 ユースケースが、集約を呼んで保存する。
 *   ルールは持たない。
 */
export function createApplication() {}

/** 普通のコメント。タグは無い */
export function other() {}

/**
 * @guidedTour demo 10 入口 入口。
 */
export class PlayScreen {}

/**
 * @guidedTour demo 100 最後 最後のステップ。
 */
test('[US2.3] 縦に通る', async () => {});
`;

describe('extractSteps', () => {
  const steps = extractSteps(sample, 'src/app.ts');

  it('[ガイドツアー] タグ付きの宣言だけを、ツアー名・順序・区分・説明つきで取り出す', () => {
    expect(steps.map((s) => [s.tour, s.rank, s.section, s.symbol])).toEqual([
      ['demo', 20, '中', 'createApplication'],
      ['demo', 10, '入口', 'PlayScreen'],
      ['demo', 100, '最後', '[US2.3] 縦に通る'],
    ]);
    expect(steps[0]?.file).toBe('src/app.ts');
  });

  it('[ガイドツアー] 説明は、次のタグまでの続きの行をつなげる', () => {
    expect(steps[0]?.description).toBe(
      'ユースケースが、集約を呼んで保存する。 ルールは持たない。',
    );
  });

  it('[ガイドツアー] 宣言の種類（function、class、const、interface、test、メソッド）に対応する', () => {
    const kinds = `
/** @guidedTour t 10 s a */
export const buildServer = () => {};
/** @guidedTour t 20 s b */
export interface Lobby {}
/** @guidedTour t 30 s c */
export async function review() {}
/** @guidedTour t 40 s d */
class PgUnitOfWork {}
/** @guidedTour t 50 s e */
saveDecision(input: { token: string }) {
  return 1;
}
/** @guidedTour t 60 s f */
  async append(gameId: string) {}
`;
    const steps = extractSteps(kinds, 'f.ts');
    expect(steps.map((s) => s.symbol)).toEqual([
      'buildServer',
      'Lobby',
      'review',
      'PgUnitOfWork',
      'saveDecision',
      'append',
    ]);
    expect(steps.map((s) => s.kind)).toEqual([
      '定数',
      '型',
      '関数',
      'クラス',
      'メソッド',
      'メソッド',
    ]);
  });

  it('[ガイドツアー] 1 つの宣言に、同じタグを複数付けられる（別のツアーに載せる）', () => {
    const multi = `
/**
 * @guidedTour a 10 s 1 つ目の説明。
 *   続き。
 *
 * @guidedTour b 20 t 2 つ目の説明。
 */
export function both() {}
`;
    const steps = extractSteps(multi, 'f.ts');
    expect(steps.map((s) => [s.tour, s.rank, s.section, s.symbol])).toEqual([
      ['a', 10, 's', 'both'],
      ['b', 20, 't', 'both'],
    ]);
    expect(steps[0]?.description).toBe('1 つ目の説明。 続き。');
  });

  it('[ガイドツアー] 制御構文（if など）は、メソッドとして扱わない', () => {
    expect(() =>
      extractSteps('/** @guidedTour t 10 s a */\nif (x) {}\n', 'f.ts'),
    ).toThrow(/f\.ts/);
  });

  it('[ガイドツアー] 宣言が見つからないタグは、エラーにする（黙って捨てない）', () => {
    expect(() =>
      extractSteps('/** @guidedTour t 10 s 説明 */\n\n', 'f.ts'),
    ).toThrow(/f\.ts/);
  });

  it('[ガイドツアー] 順序が数値でないタグは、エラーにする', () => {
    expect(() =>
      extractSteps(
        '/** @guidedTour t abc s 説明 */\nexport function f() {}',
        'f.ts',
      ),
    ).toThrow(/順序/);
  });

  it('[ガイドツアー] 区分が無いタグ（ツアー 順序 だけ）は、エラーにする', () => {
    expect(() =>
      extractSteps('/** @guidedTour t 10 */\nexport function f() {}', 'f.ts'),
    ).toThrow(/区分/);
  });
});

describe('groupTours', () => {
  const step = (tour: string, rank: number, symbol = `s${rank}`): TourStep => ({
    tour,
    rank,
    section: 's',
    symbol,
    kind: '関数',
    description: `${symbol} の説明`,
    file: `src/${symbol}.ts`,
  });

  it('[ガイドツアー] ツアーごとに、順序の数値で並べる（100 は 20 の後）', () => {
    const tours = groupTours([
      step('a', 100),
      step('a', 20),
      step('a', 3),
      step('b', 1),
    ]);
    expect([...tours.keys()]).toEqual(['a', 'b']);
    expect(tours.get('a')?.map((s) => s.rank)).toEqual([3, 20, 100]);
  });

  it('[ガイドツアー] 同じツアーで順序が重複したら、エラーにする', () => {
    expect(() => groupTours([step('a', 10, 'x'), step('a', 10, 'y')])).toThrow(
      /重複/,
    );
  });
});

describe('renderTour', () => {
  const steps: TourStep[] = [
    {
      tour: 't',
      rank: 10,
      section: '入口',
      symbol: 'PlayScreen',
      kind: 'クラス',
      description: '入口。',
      file: 'ui/src/play.tsx',
    },
    {
      tour: 't',
      rank: 20,
      section: '中',
      symbol: 'buildServer',
      kind: '関数',
      description: '次はここ。',
      file: 'src/server.ts',
    },
  ];
  const meta = { title: 'テストのツアー', intro: '導入の文。' };
  const base = 'https://example.test/blob/develop/apps/x';
  const md = renderTour(steps, meta, base);

  it('[ガイドツアー] 見出し・導入・区分・ステップを、順に出力する', () => {
    expect(md).toContain('# テストのツアー');
    expect(md).toContain('導入の文。');
    expect(md.indexOf('PlayScreen')).toBeLessThan(md.indexOf('buildServer'));
    expect(md).toContain('### 入口');
    expect(md).toContain('### 中');
    expect(md).toMatch(/#### 1\. `PlayScreen`（クラス）/);
    expect(md).toMatch(/#### 2\. `buildServer`（関数）/);
    expect(md).toContain('入口。');
  });

  it('[ガイドツアー] 全体の流れを、区分ごとの枠と、順序の矢印の図にする', () => {
    expect(md).toContain('package "入口" {');
    expect(md).toContain('rectangle "1. PlayScreen" as S1');
    expect(md).toContain('S1 --> S2');
  });

  it('[ガイドツアー] 各ステップから、該当ファイルへのリンクを張る（行番号は含めない）', () => {
    expect(md).toContain(
      '場所: [`ui/src/play.tsx`](https://example.test/blob/develop/apps/x/ui/src/play.tsx)',
    );
    expect(md).not.toMatch(/#L\d+/);
  });

  it('[ガイドツアー] 同じ入力なら、同じ出力になる（決定論）', () => {
    expect(renderTour(steps, meta, base)).toBe(md);
  });
});

describe('isUpToDate', () => {
  it('[ガイドツアー] 生成日時（at）だけが違うときは、最新として扱う', () => {
    const a =
      '---\ngenerated: { by: script, at: 2026-11-10T00:00:00Z }\n---\n本文\n';
    const b =
      '---\ngenerated: { by: script, at: 2026-12-01T09:00:00Z }\n---\n本文\n';
    expect(isUpToDate(a, b)).toBe(true);
  });

  it('[ガイドツアー] 本文が違えば、古い', () => {
    const a =
      '---\ngenerated: { by: script, at: 2026-11-10T00:00:00Z }\n---\n本文 A\n';
    const b =
      '---\ngenerated: { by: script, at: 2026-11-10T00:00:00Z }\n---\n本文 B\n';
    expect(isUpToDate(a, b)).toBe(false);
  });
});

describe('サイトシーイング・マップ（@landmark）', () => {
  const source = `
/**
 * 通常の説明。
 * @landmark architecture 核 週次の計算。ここを理解すれば、ゲームのルールが分かる。
 *   時刻・DB に依存しない。
 */
export function simulateWeek() {}

/** タグの無い宣言 */
export function other() {}

/**
 * @guidedTour demo 10 s ツアーのステップ（見どころではない）
 */
export class OnlyTour {}

/**
 * @guidedTour demo 20 s ツアーと見どころの両方
 * @landmark ddd 戦術的設計 見どころでもある。
 */
export interface Session {}
`;

  it('[ガイドツアー] @landmark の付いた宣言だけを、地図・区分・説明つきで取り出す（ツアーのタグとは独立）', () => {
    const marks = extractLandmarks(source, 'src/x.ts');
    expect(marks.map((m) => [m.map, m.section, m.symbol])).toEqual([
      ['architecture', '核', 'simulateWeek'],
      ['ddd', '戦術的設計', 'Session'],
    ]);
    expect(marks[0]?.description).toBe(
      '週次の計算。ここを理解すれば、ゲームのルールが分かる。 時刻・DB に依存しない。',
    );
    expect(marks[1]?.description).toBe('見どころでもある。');
  });

  it('[ガイドツアー] 1 つの宣言に、ツアーと見どころの両方を付けても、互いの説明に混ざらない', () => {
    const steps = extractSteps(source, 'src/x.ts');
    expect(steps.map((s) => s.symbol)).toEqual(['OnlyTour', 'Session']);
    expect(steps[1]?.description).toBe('ツアーと見どころの両方');
  });

  it('[ガイドツアー] 宣言が見つからない @landmark は、エラーにする', () => {
    expect(() =>
      extractLandmarks('/** @landmark a b 説明 */\n\n', 'f.ts'),
    ).toThrow(/f\.ts/);
  });

  it('[ガイドツアー] 区分が無い @landmark（地図だけ）は、エラーにする', () => {
    expect(() =>
      extractLandmarks('/** @landmark a */\nexport function f() {}', 'f.ts'),
    ).toThrow(/地図 区分/);
  });

  const mark = (n: number, section = '核'): Landmark => ({
    map: 'architecture',
    section,
    symbol: `S${n}`,
    kind: '関数',
    description: `説明 ${n}`,
    file: `src/s${n}.ts`,
  });
  const many = (count: number) =>
    Array.from({ length: count }, (_, i) => mark(i));

  it('[ガイドツアー] 見どころは、地図ごとに 3〜10 個。少なすぎても多すぎてもエラー（5〜7 個に絞る）', () => {
    expect(() => validateLandmarks('architecture', many(2), ['核'])).toThrow(
      /少なすぎ/,
    );
    expect(() =>
      validateLandmarks('architecture', many(10), ['核']),
    ).not.toThrow();
    expect(() => validateLandmarks('architecture', many(11), ['核'])).toThrow(
      /10/,
    );
  });

  it('[ガイドツアー] 区分は、地図の定義にあるものだけ。未知の区分はエラー', () => {
    expect(() =>
      validateLandmarks('architecture', [...many(3), mark(9, '空')], ['核']),
    ).toThrow(/未知の区分/);
  });

  const sections = [
    { name: '核', description: '純粋な規則' },
    { name: '副作用', description: '外界との接点' },
  ];
  const meta = { title: '地図', intro: '導入。' };

  it('[ガイドツアー] 区分ごとに出力し、場所へのリンクを張る（行番号なし）。同じ入力なら同じ出力', () => {
    const marks = [mark(1), mark(2, '副作用')];
    const md = renderMap(marks, sections, meta, 'https://e.test/b');
    expect(md).toContain('# 地図');
    expect(md).toContain('### 核');
    expect(md).toContain('純粋な規則');
    expect(md).toContain('### 副作用');
    expect(md).toContain('#### `S1`（関数）');
    expect(md).toContain('場所: [`src/s1.ts`](https://e.test/b/src/s1.ts)');
    expect(md).toContain('package "核" {');
    expect(md).not.toMatch(/#L\d+/);
    expect(renderMap(marks, sections, meta, 'https://e.test/b')).toBe(md);
  });

  it('[ガイドツアー] 見どころの無い区分は、出力しない', () => {
    const md = renderMap([mark(1)], sections, meta, 'https://e.test/b');
    expect(md).not.toContain('### 副作用');
  });

  it('[ガイドツアー] 説明の中の「|」は、表を壊さないようにエスケープする', () => {
    const md = renderMap(
      [{ ...mark(1), description: 'a | b' }],
      sections,
      meta,
      'https://e.test/b',
    );
    expect(md).toContain('a \\| b');
  });
});

describe('層の依存の向き', () => {
  const layers = ['domain', 'application', 'adapters'];
  const sources = [
    { file: 'src/domain/a.ts', text: "import { b } from './b.js';" },
    {
      file: 'src/application/x.ts',
      text: "import { a } from '../domain/a.js';\nexport * from './y.js';",
    },
    {
      file: 'src/adapters/http/s.ts',
      text: "import { x } from '../../application/x.js';\nimport { a } from '../../domain/a.js';\nimport z from 'zod';",
    },
  ];
  const deps = layerDependencies(sources, 'src/', layers);

  it('[ガイドツアー] import から、層の依存を導く（同じ層・外部のライブラリは数えない）', () => {
    expect(deps.get('domain')).toEqual([]);
    expect(deps.get('application')).toEqual(['domain']);
    expect(deps.get('adapters')).toEqual(['domain', 'application']);
  });

  it('[ガイドツアー] 箇条書きにする（依存の無い層は、最も内側として示す）', () => {
    const lines = renderLayerDependencies(deps, layers);
    expect(lines).toContain('- `domain` は、どの層にも依存しない');
    expect(lines).toContain('- `application` は `domain` に依存する');
  });
});
