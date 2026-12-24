import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { expectNoStructuralA11yViolations } from '../../testing/a11y';
import { GAME_ID, fakeApi, gameState, versions } from '../../testing/fakeApi';
import { renderApp } from '../../testing/render';
import { isTutorialGame } from './tutorialMarker';
import { INTRO_STEPS } from './tutorialSteps';

const created = {
    gameId: GAME_ID,
    facilitatorRecoveryCode: 'RC-FACILITATOR-1',
    versions: versions(1, 6),
};

/** プレイの画面（遷移先）が読む状態。体験者は小売業者。 */
const playApi = {
    getGameState: () =>
        Promise.resolve(
            gameState({
                role: 'RETAILER',
                participantId: 'p-1',
                settingsKind: 'SCENARIO',
                scenario: 'LOVERS_BEER',
                commitMode: 'AUTO',
            }),
        ),
    getSessionState: () => new Promise<never>(() => undefined),
};

afterEach(() => sessionStorage.clear());

describe('S16 チュートリアルの導入（US7.6。B22）', () => {
    it('[AC7.6.1] はじめの画面に「チュートリアル」と「立場を選んで体験する」の 2 つの入口がある', async () => {
        renderApp(fakeApi(), '/');

        expect(await screen.findByRole('link', { name: 'チュートリアル' })).toHaveAttribute(
            'href',
            '/tutorial',
        );
        expect(screen.getByRole('link', { name: '立場を選んで体験する' })).toHaveAttribute(
            'href',
            '/experience',
        );
    });

    it('[AC7.6.1] 導入を 4 枚、順に 1 枚ずつ示し、「次へ」「戻る」で行き来できる', async () => {
        const user = userEvent.setup();
        renderApp(fakeApi(), '/tutorial');

        expect(
            await screen.findByRole('heading', { name: 'チュートリアル', level: 1 }),
        ).toBeInTheDocument();
        expect(INTRO_STEPS.map((step) => step.title)).toEqual([
            'この章の問い',
            'ビール・ゲームとは',
            'あなたの立場と前提',
            '画面の見方',
        ]);
        expect(screen.getByText('導入 1 / 4')).toBeInTheDocument();
        expect(screen.getByRole('heading', { name: 'この章の問い', level: 2 })).toBeInTheDocument();
        expect(screen.queryByRole('button', { name: '戻る' })).toBeNull();

        await user.click(screen.getByRole('button', { name: '次へ' }));
        expect(screen.getByText('導入 2 / 4')).toBeInTheDocument();
        expect(
            screen.getByRole('heading', { name: 'ビール・ゲームとは', level: 2 }),
        ).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: '戻る' }));
        expect(screen.getByRole('heading', { name: 'この章の問い', level: 2 })).toBeInTheDocument();

        await user.click(screen.getByRole('button', { name: '次へ' }));
        await user.click(screen.getByRole('button', { name: '次へ' }));
        await user.click(screen.getByRole('button', { name: '次へ' }));
        expect(screen.getByText('導入 4 / 4')).toBeInTheDocument();
        expect(screen.queryByRole('button', { name: '次へ' })).toBeNull();
        expect(screen.getByRole('button', { name: '小売業者としてはじめる' })).toBeInTheDocument();
    });

    it('[AC7.6.1] 小売業者の前提を、シナリオの値（毎週 4 ケース、在庫 12 ケース、届くまで約 4 週）で示す', () => {
        const premise =
            INTRO_STEPS.find((step) => step.title === 'あなたの立場と前提')?.paragraphs.join('') ??
            '';
        expect(premise).toContain('4 ケース');
        expect(premise).toContain('12 ケース');
        expect(premise).toContain('約 4 週');
    });

    it('[AC7.6.2] 最後で始めると、小売業者・在庫を戻す・手がかり有効で体験を作り、チュートリアルのゲームとして覚えてプレイへ進む', async () => {
        const user = userEvent.setup();
        const api = fakeApi({ createExperience: () => Promise.resolve(created), ...playApi });
        renderApp(api, '/tutorial');

        await screen.findByRole('heading', { name: 'チュートリアル', level: 1 });
        for (let i = 1; i < INTRO_STEPS.length; i += 1) {
            await user.click(screen.getByRole('button', { name: '次へ' }));
        }
        await user.click(screen.getByRole('button', { name: '小売業者としてはじめる' }));

        expect(await screen.findByRole('heading', { name: 'プレイ' })).toBeInTheDocument();
        expect(api.createExperience).toHaveBeenCalledWith({
            perspective: 'RETAILER',
            autoPolicy: 'RESTORE_INVENTORY',
        });
        expect(isTutorialGame(GAME_ID)).toBe(true);
    });

    it('構造上のアクセシビリティの違反が無い', async () => {
        const { container } = renderApp(fakeApi(), '/tutorial');
        await screen.findByRole('heading', { name: 'チュートリアル', level: 1 });
        expectNoStructuralA11yViolations(container);
    });
});
