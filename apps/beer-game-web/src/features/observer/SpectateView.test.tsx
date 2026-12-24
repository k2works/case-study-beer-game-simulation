import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { Observation } from '../../api/types';
import { expectNoStructuralA11yViolations } from '../../testing/a11y';
import { GAME_ID, fakeApi, versions } from '../../testing/fakeApi';
import { renderApp } from '../../testing/render';
import { OBSERVATION_POLL_MS, SPECTATE_POLL_MS } from './ObservationPage';

const PATH = `/games/${GAME_ID}/observation`;

/** 全立場を見せる部屋の観察（B19）。小売業者と卸売業者が人、一次卸と工場が自動。第 2 週まで確定し、第 3 週は小売業者だけが入力済み。 */
function spectate(overrides: Partial<Observation> = {}): Observation {
    return {
        gameId: GAME_ID,
        status: 'STARTED',
        finalWeek: 24,
        sessionStatus: 'ACTIVE',
        week: 3,
        submittedRoleCount: 3,
        totals: {
            policy: 'ALL_ROLES_LIVE',
            weeks: [
                { week: 1, order: 16, inventory: 48, backlog: 0 },
                { week: 2, order: 20, inventory: 44, backlog: 4 },
            ],
        },
        versions: versions(5, 9),
        roles: [
            { role: 'RETAILER', auto: false, inventory: 0, backlog: 11, lastOrder: 16 },
            { role: 'WHOLESALER', auto: false, inventory: 0, backlog: 43, lastOrder: 30 },
            { role: 'DISTRIBUTOR', auto: true, inventory: 0, backlog: 20, lastOrder: 30 },
            { role: 'FACTORY', auto: true, inventory: 0, backlog: 35, lastOrder: 40 },
        ],
        history: [
            { week: 1, role: 'RETAILER', order: 4 },
            { week: 1, role: 'WHOLESALER', order: 4 },
            { week: 1, role: 'DISTRIBUTOR', order: 4 },
            { week: 1, role: 'FACTORY', order: 4 },
            { week: 2, role: 'RETAILER', order: 16 },
            { week: 2, role: 'WHOLESALER', order: 30 },
            { week: 2, role: 'DISTRIBUTOR', order: 30 },
            { week: 2, role: 'FACTORY', order: 40 },
        ],
        submittedRoles: ['RETAILER'],
        ...overrides,
    };
}

const valuesOf = (region: HTMLElement) =>
    within(region)
        .getAllByRole('definition')
        .map((cell) => cell.textContent);

describe('S14 観戦（全立場を見せる）', () => {
    it('4 つの立場の在庫・受注残・直近の注文を並べ、自動の立場と入力の状況を示す。需要は示さない', async () => {
        renderApp(fakeApi({ getObservation: () => Promise.resolve(spectate()) }), PATH);

        expect(await screen.findByRole('heading', { name: '観戦' })).toBeInTheDocument();
        expect(screen.getByText('第 3 週（全 24 週） 進行中')).toBeInTheDocument();
        const grid = screen.getByRole('group', { name: '4 つの立場の値' });
        const regions = within(grid).getAllByRole('region');
        expect(regions.map((region) => region.getAttribute('aria-label'))).toEqual([
            '小売業者',
            '卸売業者',
            '一次卸（自動）',
            'ビール工場（自動）',
        ]);
        expect(valuesOf(regions[0] as HTMLElement)).toEqual(['0', '11', '16']);
        expect(valuesOf(regions[3] as HTMLElement)).toEqual(['0', '35', '40']);
        expect(
            within(regions[0] as HTMLElement)
                .getAllByRole('term')
                .map((term) => term.textContent),
        ).toEqual(['在庫', '受注残', '直近の注文（第 2 週）']);
        const status = screen.getByRole('list', { name: '入力の状況' });
        expect(
            within(status)
                .getAllByRole('listitem')
                .map((item) => item.textContent),
        ).toEqual(['小売業者: 入力済み', '卸売業者: 入力中']);
        expect(screen.queryByText(/需要/)).not.toBeInTheDocument();
        expectNoStructuralA11yViolations();
    });

    it('注文の推移を、4 つの立場の折れ線で示し、「表で見る」で同じ値の表に切り替えられる', async () => {
        renderApp(fakeApi({ getObservation: () => Promise.resolve(spectate()) }), PATH);

        expect(
            await screen.findByRole('img', {
                name: /注文の週次推移（小売業者、卸売業者、一次卸、ビール工場）/,
            }),
        ).toBeInTheDocument();
        await userEvent.click(screen.getByRole('button', { name: '表で見る' }));
        const table = screen.getByRole('table', { name: '注文の推移の表' });
        expect(
            within(table)
                .getAllByRole('columnheader')
                .map((h) => h.textContent),
        ).toEqual(['週', '小売業者', '卸売業者', '一次卸', 'ビール工場']);
        const rows = within(table).getAllByRole('row');
        expect(
            within(rows[2] as HTMLElement)
                .getAllByRole('cell')
                .map((c) => c.textContent),
        ).toEqual(['2', '16', '30', '30', '40']);
        await userEvent.click(screen.getByRole('button', { name: 'グラフで見る' }));
        expect(screen.queryByRole('table', { name: '注文の推移の表' })).not.toBeInTheDocument();
    });

    it('確定した週がまだ無ければ、直近の注文は「—」で、推移の代わりに案内を示す', async () => {
        renderApp(
            fakeApi({
                getObservation: () =>
                    Promise.resolve(
                        spectate({
                            week: 1,
                            history: [],
                            submittedRoles: [],
                            roles: spectate().roles?.map(({ role, auto, inventory, backlog }) => ({
                                role,
                                auto,
                                inventory,
                                backlog,
                            })),
                        }),
                    ),
            }),
            PATH,
        );

        const grid = await screen.findByRole('group', { name: '4 つの立場の値' });
        const first = within(grid).getAllByRole('region')[0] as HTMLElement;
        expect(valuesOf(first)).toEqual(['0', '11', '—']);
        expect(within(first).getAllByRole('term')[2]).toHaveTextContent('直近の注文');
        expect(screen.getByText('まだ確定した週はありません。')).toBeInTheDocument();
    });

    it('「文字を大きくする」で、画面の文字を 1 段大きくできる（押した状態を伝える）', async () => {
        renderApp(fakeApi({ getObservation: () => Promise.resolve(spectate()) }), PATH);

        const toggle = await screen.findByRole('button', { name: '文字を大きくする' });
        expect(toggle).toHaveAttribute('aria-pressed', 'false');
        await userEvent.click(toggle);
        expect(toggle).toHaveAttribute('aria-pressed', 'true');
        expect(screen.getByTestId('spectate')).toHaveClass('spectate-large');
    });

    it('観戦は、観察より短い間隔で取り直す（週の確定から 2 秒以内に反映する。AC7.4.2）', async () => {
        expect(SPECTATE_POLL_MS).toBeLessThan(OBSERVATION_POLL_MS);
        expect(SPECTATE_POLL_MS).toBeLessThanOrEqual(1000);
        vi.useFakeTimers();
        try {
            const getObservation = vi
                .fn<() => Promise<Observation>>()
                .mockResolvedValueOnce(spectate())
                .mockResolvedValue(spectate({ week: 4, submittedRoles: [] }));
            renderApp(fakeApi({ getObservation }), PATH);
            await act(() => vi.advanceTimersByTimeAsync(0));
            expect(screen.getByText('第 3 週（全 24 週） 進行中')).toBeInTheDocument();

            await act(() => vi.advanceTimersByTimeAsync(SPECTATE_POLL_MS));
            expect(getObservation).toHaveBeenCalledTimes(2);
            expect(screen.getByText('第 4 週（全 24 週） 進行中')).toBeInTheDocument();
        } finally {
            vi.useRealTimers();
        }
    });
});
