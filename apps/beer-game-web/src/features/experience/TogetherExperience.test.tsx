import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { SessionState } from '../../api/types';
import { expectNoStructuralA11yViolations } from '../../testing/a11y';
import { GAME_ID, fakeApi, gameState, lobby, roleStatus, versions } from '../../testing/fakeApi';
import { renderApp } from '../../testing/render';

/*
 * みんなで体験（B18。US7.2）の画面: S12 の部屋の作成 → S04 体験のロビー（立場の選択・開始の確認）→ S13 の待っている立場と、
 * 進行役のコンソールの自動への切り替え。値の計算と開示は API の受入（@api）が確かめるので、ここは画面の結線と表示だけ。
 */

const ok = { versions: versions(1, 5) };

/** 体験のゲームの、参加者に返る状態（開始後）。 */
function playerSession(overrides: Partial<SessionState> = {}): SessionState {
    return {
        sessionId: GAME_ID,
        status: 'ACTIVE',
        week: 1,
        submittedRoleCount: 0,
        participantId: 'p-1',
        role: 'RETAILER',
        roleStatus: roleStatus(),
        coHolders: [{ displayName: 'A', isSelf: true }],
        waitingRoles: ['RETAILER', 'WHOLESALER'],
        versions: versions(1, 6),
        ...overrides,
    };
}

const scenarioGame = gameState({
    settingsKind: 'SCENARIO',
    scenario: 'LOVERS_BEER',
    commitMode: 'AUTO',
});

describe('S12 体験の入口: みんなで体験する部屋を作る', () => {
    it('選んだ進め方で部屋を作り、ロビーで参加コードと観戦用の招待コードを示す', async () => {
        const createExperience = vi.fn(() =>
            Promise.resolve({
                gameId: GAME_ID,
                facilitatorRecoveryCode: 'RC-1',
                invitationCode: 'INVITE-1234',
                invitationExpiresAt: '2026-12-08T09:00:00Z',
                versions: versions(null, 3),
            }),
        );
        const api = fakeApi({
            createExperience,
            getLobby: () =>
                Promise.resolve(lobby({ settingsKind: 'SCENARIO', commitMode: 'AUTO' })),
        });
        renderApp(api, '/experience');

        await userEvent.selectOptions(
            await screen.findByLabelText('ほかの立場の進め方'),
            'PASS_THROUGH',
        );
        await userEvent.click(screen.getByRole('button', { name: 'みんなで体験する部屋を作る' }));

        expect(createExperience).toHaveBeenCalledWith({
            mode: 'TOGETHER',
            autoPolicy: 'PASS_THROUGH',
            disclosure: 'TEAM_TOTAL',
        });
        expect(
            await screen.findByRole('heading', { name: 'みんなで体験するロビー' }),
        ).toBeInTheDocument();
        expect(screen.getByText('ABCDEFGH2345')).toBeInTheDocument();
        expect(screen.getByText('INVITE-1234')).toBeInTheDocument();
    });

    it('観戦の公開範囲（既定はチーム合計のみ）を選べ、「全立場を見せる」を選ぶとその値で部屋を作る（B19）', async () => {
        const createExperience = vi.fn(() =>
            Promise.resolve({
                gameId: GAME_ID,
                facilitatorRecoveryCode: 'RC-1',
                invitationCode: 'INVITE-1234',
                versions: versions(null, 3),
            }),
        );
        renderApp(
            fakeApi({
                createExperience,
                getLobby: () =>
                    Promise.resolve(lobby({ settingsKind: 'SCENARIO', commitMode: 'AUTO' })),
            }),
            '/experience',
        );

        const group = await screen.findByRole('radiogroup', { name: '観戦の公開範囲' });
        expect(within(group).getByRole('radio', { name: /チーム合計のみ/ })).toBeChecked();
        await userEvent.click(within(group).getByRole('radio', { name: /全立場を見せる/ }));
        await userEvent.click(screen.getByRole('button', { name: 'みんなで体験する部屋を作る' }));

        expect(createExperience).toHaveBeenCalledWith({
            mode: 'TOGETHER',
            autoPolicy: 'RESTORE_INVENTORY',
            disclosure: 'ALL_ROLES_LIVE',
        });
    });
});

describe('S04 体験のロビー（進行役）', () => {
    const roomLobby = lobby({
        settingsKind: 'SCENARIO',
        commitMode: 'AUTO',
        participants: [
            { participantId: 'p-1', displayName: 'A', role: 'RETAILER' },
            { participantId: 'p-2', displayName: 'B', role: null },
        ],
    });

    it('立場ごとの参加者を示し、一次卸は自動（中継）で固定。役割の割り当ての操作は出さない', async () => {
        renderApp(
            fakeApi({ getLobby: () => Promise.resolve(roomLobby) }),
            `/games/${GAME_ID}/lobby`,
        );

        const table = await screen.findByRole('table', { name: '立場ごとの参加者' });
        const rows = within(table)
            .getAllByRole('row')
            .slice(1)
            .map((row) => row.textContent);
        expect(rows).toEqual([
            '小売業者A',
            '卸売業者まだいません（開始すると自動）',
            '一次卸自動（中継）',
            'ビール工場まだいません（開始すると自動）',
        ]);
        expect(screen.getByText('立場を選んでいない参加者: B')).toBeInTheDocument();
        expect(screen.queryByRole('button', { name: '割り当てる' })).toBeNull();
        await expectNoStructuralA11yViolations();
    });

    it('「はじめる」で、自動で進める立場を確かめてから開始し、コンソールへ進む', async () => {
        const startGame = vi.fn(() => Promise.resolve(ok));
        const api = fakeApi({
            getLobby: () => Promise.resolve(roomLobby),
            startGame,
            getGameState: () => Promise.resolve(scenarioGame),
            getSessionState: () => new Promise<never>(() => undefined),
        });
        renderApp(api, `/games/${GAME_ID}/lobby`);

        await userEvent.click(await screen.findByRole('button', { name: 'はじめる' }));
        const dialog = screen.getByRole('dialog');
        expect(
            within(dialog).getByText(
                '卸売業者、ビール工場は自動で進めます。一次卸はいつも自動（中継）です。',
            ),
        ).toBeInTheDocument();
        expect(startGame).not.toHaveBeenCalled();
        await userEvent.click(within(dialog).getByRole('button', { name: '開始する' }));

        expect(startGame).toHaveBeenCalledWith(GAME_ID);
        expect(await screen.findByText('進行役のコンソールを読み込み中…')).toBeInTheDocument();
    });

    it('立場を選んだ参加者がいなければ、開始できない理由を示し、「はじめる」を押せない', async () => {
        const empty = lobby({ settingsKind: 'SCENARIO', commitMode: 'AUTO' });
        renderApp(fakeApi({ getLobby: () => Promise.resolve(empty) }), `/games/${GAME_ID}/lobby`);

        expect(await screen.findByRole('button', { name: 'はじめる' })).toBeDisabled();
        expect(screen.getByText('参加者が立場を選ぶと、はじめられます。')).toBeInTheDocument();
    });
});

describe('S13 体験のプレイ（参加者）', () => {
    it('準備中は、3 つの立場から自分の立場を選べる（一次卸は選べない）', async () => {
        const chooseRole = vi.fn(() => Promise.resolve(ok));
        const api = fakeApi({
            getGameState: () =>
                Promise.resolve({
                    ...scenarioGame,
                    status: 'PREPARING',
                    sessionId: null,
                    participantId: 'p-1',
                }),
            chooseRole,
        });
        renderApp(api, `/games/${GAME_ID}/play`);

        const group = await screen.findByRole('radiogroup', { name: '立場を選ぶ' });
        expect(
            within(group)
                .getAllByRole('radio')
                .map((r) => r.getAttribute('value')),
        ).toEqual(['RETAILER', 'WHOLESALER', 'FACTORY']);
        await userEvent.click(within(group).getByRole('radio', { name: '卸売業者' }));
        await userEvent.click(screen.getByRole('button', { name: 'この立場で参加する' }));

        expect(chooseRole).toHaveBeenCalledWith(GAME_ID, 'WHOLESALER');
    });

    it('選んだ立場を示し、作成者の開始を待つ', async () => {
        const api = fakeApi({
            getGameState: () =>
                Promise.resolve({
                    ...scenarioGame,
                    status: 'PREPARING',
                    sessionId: null,
                    participantId: 'p-1',
                    role: 'FACTORY',
                }),
        });
        renderApp(api, `/games/${GAME_ID}/play`);

        expect(
            await screen.findByText('選んだ立場: ビール工場（作成者の開始を待っています）'),
        ).toBeInTheDocument();
    });

    it('開始後は、入力を待っている立場の名前を示す（値は示さない）', async () => {
        const api = fakeApi({
            getGameState: () =>
                Promise.resolve({
                    ...scenarioGame,
                    role: 'RETAILER',
                    participantId: 'p-1',
                    autoRoles: { DISTRIBUTOR: 'PASS_THROUGH', FACTORY: 'RESTORE_INVENTORY' },
                }),
            getSessionState: () => Promise.resolve(playerSession()),
        });
        renderApp(api, `/games/${GAME_ID}/play`);

        expect(
            await screen.findByText('入力を待っている立場: 小売業者、卸売業者'),
        ).toBeInTheDocument();
        expect(screen.getByText('全員の発注がそろうと、週が確定します。')).toBeInTheDocument();
    });
});

describe('進行役のコンソール: 立場を自動に切り替える', () => {
    const facilitatorSession: SessionState = {
        sessionId: GAME_ID,
        status: 'ACTIVE',
        week: 3,
        submittedRoleCount: 1,
        finalWeek: 24,
        roles: {
            FACTORY: roleStatus(),
            DISTRIBUTOR: roleStatus(),
            WHOLESALER: roleStatus(),
            RETAILER: roleStatus({ decision: 6 }),
        },
        results: [],
        versions: versions(5, 8),
    };
    const roomGame = {
        ...scenarioGame,
        joinCode: 'ABCDEFGH2345',
        finalWeek: 24,
        autoRoles: { DISTRIBUTOR: 'PASS_THROUGH', FACTORY: 'RESTORE_INVENTORY' } as const,
    };

    it('人の立場ごとに「自動に切り替える」を示し、確認してから切り替える', async () => {
        const switchRoleToAuto = vi.fn(() => Promise.resolve(ok));
        const api = fakeApi({
            getGameState: () => Promise.resolve(roomGame),
            getSessionState: () => Promise.resolve(facilitatorSession),
            switchRoleToAuto,
        });
        renderApp(api, `/games/${GAME_ID}/console`);

        const panel = await screen.findByRole('region', { name: '戻らない参加者の立場' });
        const buttons = within(panel).getAllByRole('button');
        expect(buttons.map((b) => b.textContent)).toEqual([
            '小売業者を自動に切り替える',
            '卸売業者を自動に切り替える',
        ]);
        await userEvent.click(
            within(panel).getByRole('button', { name: '卸売業者を自動に切り替える' }),
        );
        const dialog = screen.getByRole('dialog');
        expect(
            within(dialog).getByText('卸売業者を、第 3 週から自動で進めます。元に戻せません。'),
        ).toBeInTheDocument();
        await userEvent.click(within(dialog).getByRole('button', { name: '切り替える' }));

        await waitFor(() => expect(switchRoleToAuto).toHaveBeenCalledWith(GAME_ID, 'WHOLESALER'));
    });

    it('体験でないゲームには、切り替えを出さない', async () => {
        const api = fakeApi({
            getGameState: () => Promise.resolve(gameState({ joinCode: 'X', finalWeek: 24 })),
            getSessionState: () => Promise.resolve(facilitatorSession),
        });
        renderApp(api, `/games/${GAME_ID}/console`);

        expect(
            await screen.findByRole('heading', { name: '各役割の入力状況' }),
        ).toBeInTheDocument();
        expect(screen.queryByRole('region', { name: '戻らない参加者の立場' })).toBeNull();
    });
});
