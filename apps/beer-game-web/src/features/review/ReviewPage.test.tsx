import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { ApiError } from '../../api/errors';
import type { Review, Role, RoleWeekResult } from '../../api/types';
import { expectNoStructuralA11yViolations } from '../../testing/a11y';
import { GAME_ID, fakeApi, versions } from '../../testing/fakeApi';
import { renderApp } from '../../testing/render';
import { markTutorialGame } from '../tutorial/tutorialMarker';
import { SUMMARY_STEPS } from '../tutorial/tutorialSteps';

const PATH = `/games/${GAME_ID}/review`;
const ROLES: Role[] = ['RETAILER', 'WHOLESALER', 'DISTRIBUTOR', 'FACTORY'];

/** 週 w、役割 r の値が、他と紛れない形（注文: 役割の添字 × 10 + 週）になる結果。 */
function resultOf(role: Role, week: number): RoleWeekResult {
    const base = (ROLES.indexOf(role) + 1) * 10 + week;
    return {
        role,
        week,
        orders: role === 'RETAILER' ? 4 : base,
        order: base,
        inventory: 100 + base,
        backlog: 200 + base,
        shipment: 300 + base,
        cost: 400 + base,
        cumulativeCost: 500 + base,
    };
}

function review(overrides: Partial<Review> = {}): Review {
    return {
        gameId: GAME_ID,
        finalWeek: 3,
        settingsKind: 'KIT',
        changedSettings: [],
        commitMode: 'MANUAL',
        results: [1, 2, 3].flatMap((week) => ROLES.map((role) => resultOf(role, week))),
        versions: versions(5, 30),
        ...overrides,
    };
}

/** 表の最初のデータ行（週 1）のセルの文字列。 */
function firstRowCells(table: HTMLElement): (string | null)[] {
    const row = within(table).getAllByRole('row')[1];
    if (row === undefined) throw new Error('データ行がない');
    return within(row)
        .getAllByRole('cell')
        .map((c) => c.textContent);
}

describe('S08 振り返り（役割別）', () => {
    it('既定は「注文」の役割別の推移。グラフと同じ値の表を併記し、需要と 4 役割の列を週の軸で並べる', async () => {
        const api = fakeApi({ getReview: () => Promise.resolve(review()) });
        renderApp(api, PATH);

        const table = await screen.findByRole('table', { name: '週次推移の表' });
        expect(screen.getByRole('radio', { name: '注文' })).toBeChecked();
        const headers = within(table)
            .getAllByRole('columnheader')
            .map((h) => h.textContent);
        expect(headers).toEqual(['週', '需要', '小売店', '二次卸', '一次卸', '工場']);
        expect(firstRowCells(table)).toEqual(['1', '4', '11', '21', '31', '41']);
        expect(screen.getByRole('img', { name: /注文の週次推移/ })).toBeVisible();
        expect(api.getReview).toHaveBeenCalledWith(GAME_ID);
    });

    it('折れ線に、累計（表示中の 4 役割の合計の累計）の棒グラフを重ねる。値は、累計の表と同じ。役割を外すと、累計も変わる', async () => {
        const user = userEvent.setup();
        renderApp(fakeApi({ getReview: () => Promise.resolve(review()) }), PATH);

        const chart = await screen.findByRole('img', { name: /注文の週次推移/ });
        expect(chart.querySelectorAll('rect.cumulative-bar')).toHaveLength(3);
        expect(chart).toHaveAccessibleName(/累計の棒グラフ/);
        const table = screen.getByRole('table', { name: '累計の表' });
        const cumulative = () =>
            within(table)
                .getAllByRole('row')
                .slice(1)
                .map((row) => within(row).getAllByRole('cell')[1]?.textContent);
        // 週 1 は 11+21+31+41、週 2 はそれに 12+22+32+42、週 3 はさらに 13+23+33+43
        expect(cumulative()).toEqual(['104', '212', '324']);

        await user.click(screen.getByRole('checkbox', { name: '二次卸' }));
        await user.click(screen.getByRole('checkbox', { name: '需要' }));
        expect(cumulative()).toEqual(['83', '169', '258']);
        expect(chart.querySelectorAll('rect.cumulative-bar')).toHaveLength(3);
    });

    it('指標を切り替えると、表の値が、その指標の値になる（グラフと同じ値）', async () => {
        const user = userEvent.setup();
        renderApp(fakeApi({ getReview: () => Promise.resolve(review()) }), PATH);

        await user.click(await screen.findByRole('radio', { name: '在庫' }));

        const table = screen.getByRole('table', { name: '週次推移の表' });
        expect(firstRowCells(table)).toEqual(['1', '4', '111', '121', '131', '141']);
        expect(screen.getByRole('img', { name: /在庫の週次推移/ })).toBeVisible();
    });

    it('役割のチェックを外すと、その役割の列が表から消える。需要の列も外せる', async () => {
        const user = userEvent.setup();
        renderApp(fakeApi({ getReview: () => Promise.resolve(review()) }), PATH);

        await user.click(await screen.findByRole('checkbox', { name: '二次卸' }));
        await user.click(screen.getByRole('checkbox', { name: '需要' }));

        const table = screen.getByRole('table', { name: '週次推移の表' });
        expect(
            within(table)
                .getAllByRole('columnheader')
                .map((h) => h.textContent),
        ).toEqual(['週', '小売店', '一次卸', '工場']);
    });

    it('全指標の結果を、週の昇順・小売店から工場の順の表でも示す（指標や役割の切り替えに左右されない）', async () => {
        const user = userEvent.setup();
        renderApp(fakeApi({ getReview: () => Promise.resolve(review()) }), PATH);

        await user.click(await screen.findByRole('radio', { name: '費用' }));
        await user.click(screen.getByRole('checkbox', { name: '二次卸' }));

        const table = screen.getByRole('table', { name: '全週の結果の表' });
        expect(
            within(table)
                .getAllByRole('columnheader')
                .map((h) => h.textContent),
        ).toEqual(['週', '役割', '受注', '発注', '在庫', '受注残', '出荷', '費用', '累計費用']);
        const rows = within(table).getAllByRole('row').slice(1);
        expect(rows).toHaveLength(12);
        const keys = rows.map(
            (row) =>
                `${within(row).getAllByRole('cell')[0]?.textContent}:${within(row).getByRole('rowheader').textContent}`,
        );
        expect(keys.slice(0, 5)).toEqual([
            '1:小売店',
            '1:二次卸',
            '1:一次卸',
            '1:工場',
            '2:小売店',
        ]);
        expect(keys.at(-1)).toBe('3:工場');
        const first = rows[0];
        if (first === undefined) throw new Error('行がない');
        expect(
            within(first)
                .getAllByRole('cell')
                .map((c) => c.textContent),
        ).toEqual(['1', '4', '11', '111', '211', '311', '411', '511']);
    });

    it('ゲームが終了していない（game.not_ended）ときは、失敗でなく、終了後に開く旨を示す', async () => {
        renderApp(
            fakeApi({
                getReview: () => Promise.reject(new ApiError(409, { code: 'game.not_ended' })),
            }),
            PATH,
        );

        expect(
            await screen.findByText('ゲームが終了するまで、振り返りは開けません。'),
        ).toBeVisible();
    });

    it('結果が 0 件のときは「データなし」を示し、読み込みの失敗とは区別する（AC4.2.3）', async () => {
        renderApp(fakeApi({ getReview: () => Promise.resolve(review({ results: [] })) }), PATH);

        expect(await screen.findByText('データなし')).toBeVisible();
        expect(screen.queryByRole('alert')).not.toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    it('読み込みの失敗は、原因の区分と相関 ID を role="alert" で示す（「データなし」とは別）', async () => {
        renderApp(
            fakeApi({
                getReview: () => Promise.reject(new ApiError(503, { correlationId: 'abc-123' })),
            }),
            PATH,
        );

        expect(await screen.findByRole('alert')).toHaveTextContent('abc-123');
        expect(screen.queryByText('データなし')).not.toBeInTheDocument();
    });

    it('構造のアクセシビリティの検査に通る', async () => {
        renderApp(fakeApi({ getReview: () => Promise.resolve(review()) }), PATH);
        await screen.findByRole('table', { name: '週次推移の表' });
        expectNoStructuralA11yViolations();
    });
});

/** 体験シナリオのゲームの振り返り（B20）。需要は第 1 週 4、第 2・3 週 8。 */
function experienceReview(notes: NonNullable<Review['experience']>['notes'] = []): Review {
    return review({
        settingsKind: 'SCENARIO',
        commitMode: 'AUTO',
        scenario: 'LOVERS_BEER',
        experience: {
            scenario: 'LOVERS_BEER',
            demand: [
                { week: 1, quantity: 4 },
                { week: 2, quantity: 8 },
                { week: 3, quantity: 8 },
            ],
            amplification: [
                { role: 'RETAILER', maxOrder: 13, ratio: 1.6 },
                { role: 'WHOLESALER', maxOrder: 23, ratio: 2.9 },
                { role: 'DISTRIBUTOR', maxOrder: 33, ratio: 4.1 },
                { role: 'FACTORY', maxOrder: 0, ratio: null },
            ],
            bookReferences: [
                { role: 'RETAILER', week: 2, inventory: 8 },
                { role: 'FACTORY', week: 3, inventory: 135 },
            ],
            notes,
        },
    } as Partial<Review>);
}

describe('S15 体験の振り返り（US7.5。B20）', () => {
    it('冒頭に需要の要約、倍率（数字）、書籍の参考値と自分たちの在庫、3 つの問いを示す', async () => {
        renderApp(fakeApi({ getReview: () => Promise.resolve(experienceReview()) }), PATH);

        const section = await screen.findByRole('region', { name: '体験の振り返り' });
        expect(section).toHaveTextContent(
            '実際の消費者需要: 第 1 週は 4、第 2 週に 8 に増え、その後は最後まで 8 のままでした。',
        );
        const ratios = within(screen.getByRole('table', { name: '増幅の倍率' }))
            .getAllByRole('row')
            .slice(1)
            .map((row) => row.textContent);
        expect(ratios).toEqual([
            '小売業者131.6 倍',
            '卸売業者232.9 倍',
            '一次卸334.1 倍',
            'ビール工場0—',
        ]);
        const references = within(screen.getByRole('table', { name: '書籍の参考値の表' }))
            .getAllByRole('row')
            .slice(1)
            .map((row) => row.textContent);
        // 自分たちの在庫は 在庫 − 受注残（小売店の週 2: 112 − 212、工場の週 3: 143 − 243）
        expect(references).toEqual(['小売業者28-100', 'ビール工場3135-100']);
        expect(
            within(screen.getByRole('list', { name: '考えるための問い' })).getAllByRole('listitem'),
        ).toHaveLength(3);
        // 既存の役割別の推移（需要 + 4 役割）も、その下に残る
        expect(screen.getByRole('table', { name: '週次推移の表' })).toBeVisible();
    });

    it('[AC7.5.4] 判断メモは、立場を選ぶと週の順に並ぶ。最初はメモのある最初の立場を示す', async () => {
        const user = userEvent.setup();
        const notes = [
            { role: 'RETAILER' as const, week: 1, note: '最初は様子見' },
            { role: 'FACTORY' as const, week: 2, note: '生産を増やす' },
            { role: 'RETAILER' as const, week: 3, note: '在庫が減ってきた' },
        ];
        renderApp(fakeApi({ getReview: () => Promise.resolve(experienceReview(notes)) }), PATH);

        const list = await screen.findByRole('list', { name: '判断メモ' });
        expect(
            within(list)
                .getAllByRole('listitem')
                .map((item) => item.textContent),
        ).toEqual(['第 1 週: 最初は様子見', '第 3 週: 在庫が減ってきた']);
        const select = screen.getByLabelText('判断メモの立場');
        expect(
            within(select)
                .getAllByRole('option')
                .map((option) => option.textContent),
        ).toEqual(['小売業者', 'ビール工場']);
        await user.selectOptions(select, 'FACTORY');
        expect(
            within(screen.getByRole('list', { name: '判断メモ' }))
                .getAllByRole('listitem')
                .map((item) => item.textContent),
        ).toEqual(['第 2 週: 生産を増やす']);
    });

    it('[AC7.5.4] 判断メモが 1 件も無ければ、その旨を示す', async () => {
        renderApp(fakeApi({ getReview: () => Promise.resolve(experienceReview()) }), PATH);

        await screen.findByRole('region', { name: '体験の振り返り' });
        expect(screen.getByText('判断メモはありません。')).toBeInTheDocument();
        expect(screen.queryByRole('list', { name: '判断メモ' })).toBeNull();
    });

    it('体験でないゲームには、体験の振り返りを出さない', async () => {
        renderApp(fakeApi({ getReview: () => Promise.resolve(review()) }), PATH);

        await screen.findByRole('table', { name: '週次推移の表' });
        expect(screen.queryByRole('region', { name: '体験の振り返り' })).toBeNull();
    });
});

describe('S15 チュートリアルのまとめ（US7.6。B22）', () => {
    it('[AC7.6.4][AC7.6.5] チュートリアルのゲームは、振り返りの先頭に、需要・上流の物語・教訓のまとめと、次の体験への導線を示す', async () => {
        markTutorialGame(GAME_ID);
        renderApp(fakeApi({ getReview: () => Promise.resolve(experienceReview()) }), PATH);

        const summary = await screen.findByRole('region', { name: 'チュートリアルのまとめ' });
        expect(
            within(summary)
                .getAllByRole('heading', { level: 3 })
                .map((heading) => heading.textContent),
        ).toEqual(SUMMARY_STEPS.map((step) => step.title));
        expect(within(summary).getByRole('link', { name: '立場を選んで体験する' })).toHaveAttribute(
            'href',
            '/experience',
        );
        expect(within(summary).getByRole('link', { name: 'みんなで体験する' })).toHaveAttribute(
            'href',
            '/experience#together-heading',
        );
        // まとめは、体験の振り返り（需要の要約・倍率・問い）より前に置く
        const experience = screen.getByRole('region', { name: '体験の振り返り' });
        expect(
            summary.compareDocumentPosition(experience) & Node.DOCUMENT_POSITION_FOLLOWING,
        ).toBeTruthy();
        sessionStorage.clear();
    });

    it('[AC7.6.4] チュートリアルでない体験の振り返りには、まとめを出さない', async () => {
        renderApp(fakeApi({ getReview: () => Promise.resolve(experienceReview()) }), PATH);

        await screen.findByRole('region', { name: '体験の振り返り' });
        expect(screen.queryByRole('region', { name: 'チュートリアルのまとめ' })).toBeNull();
    });
});
