import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../api/errors';
import { expectNoStructuralA11yViolations } from '../../testing/a11y';
import { GAME_ID, fakeApi, gameState, versions } from '../../testing/fakeApi';
import { renderApp } from '../../testing/render';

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

describe('S12 体験の入口', () => {
    it('3 つの立場と、ほかの立場の進め方を選べる。一次卸は選べず、既定は小売業者と「在庫を戻す」', async () => {
        renderApp(fakeApi(), '/experience');

        expect(
            await screen.findByRole('heading', { name: '物語の立場で体験する' }),
        ).toBeInTheDocument();
        const group = screen.getByRole('radiogroup', { name: '立場を選ぶ' });
        const radios = within(group).getAllByRole('radio');
        expect(group).toBeInTheDocument();
        expect(radios.map((r) => r.getAttribute('value'))).toEqual([
            'RETAILER',
            'WHOLESALER',
            'FACTORY',
        ]);
        expect(screen.getByRole('radio', { name: /^小売業者/ })).toBeChecked();
        expect(screen.queryByRole('radio', { name: /^一次卸/ })).not.toBeInTheDocument();
        expect(screen.getByLabelText('ほかの立場の進め方')).toHaveValue('RESTORE_INVENTORY');
        expect(
            screen.getByText(/一次卸は、いつも自動で受注と同じ数を発注します/),
        ).toBeInTheDocument();
    });

    it('立場と進め方を選んで「一人ではじめる」と、体験を作成し、プレイの画面へ進む', async () => {
        const user = userEvent.setup();
        const createExperience = vi.fn(() => Promise.resolve(created));
        renderApp(fakeApi({ createExperience, ...playApi }), '/experience');

        await user.click(await screen.findByRole('radio', { name: /^ビール工場/ }));
        await user.selectOptions(screen.getByLabelText('ほかの立場の進め方'), 'PASS_THROUGH');
        await user.click(screen.getByRole('button', { name: '一人ではじめる' }));

        expect(createExperience).toHaveBeenCalledWith({
            perspective: 'FACTORY',
            autoPolicy: 'PASS_THROUGH',
        });
        expect(await screen.findByRole('heading', { name: 'プレイ' })).toBeInTheDocument();
    });

    it('[AC7.3.3] 物語の手がかりの表示は既定でオン。外して始めると、手がかりを切って作成する', async () => {
        const user = userEvent.setup();
        const createExperience = vi.fn(() => Promise.resolve(created));
        renderApp(fakeApi({ createExperience, ...playApi }), '/experience');

        const cues = await screen.findByRole('checkbox', {
            name: 'その週の出来事（物語の手がかり）を表示する',
        });
        expect(cues).toBeChecked();
        await user.click(cues);
        await user.click(screen.getByRole('button', { name: '一人ではじめる' }));

        expect(createExperience).toHaveBeenCalledWith({
            perspective: 'RETAILER',
            autoPolicy: 'RESTORE_INVENTORY',
            storyCues: false,
        });
    });

    it('作成に失敗すると、エラーを示し、この画面に留まる', async () => {
        const user = userEvent.setup();
        const api = fakeApi({
            createExperience: () =>
                Promise.reject(new ApiError(503, { code: 'app.retry_exhausted', title: 't' })),
        });
        renderApp(api, '/experience');

        await user.click(await screen.findByRole('button', { name: '一人ではじめる' }));

        await waitFor(() =>
            expect(
                screen.getByText('操作が混み合っています。もう一度お試しください。'),
            ).toBeInTheDocument(),
        );
        expect(screen.getByRole('heading', { name: '物語の立場で体験する' })).toBeInTheDocument();
    });

    it('構造上のアクセシビリティの違反が無い', async () => {
        const { container } = renderApp(fakeApi(), '/experience');
        await screen.findByRole('heading', { name: '物語の立場で体験する' });
        expectNoStructuralA11yViolations(container);
    });
});
