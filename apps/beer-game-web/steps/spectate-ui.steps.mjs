// 観戦の画面のシナリオ（apps/beer-game-features/experience/spectate-experience.feature の @ui）のステップ定義。
// 業務ロジックを持たず、画面（S12 体験の入口 → S04 体験のロビー → S07 観察の中の観戦）を操作して、表示を確かめるだけにする。
// 参加者の参加と開始は、みんなで体験のステップ（together-experience-ui.steps.mjs）をそのまま使う。
import assert from 'node:assert/strict';
import { Given, When, Then } from '@cucumber/cucumber';

const WAIT_MS = 10_000;
/** 受入条件 AC7.4.2 の「2 秒以内」。観戦の画面は 1 秒ごとに取り直す。 */
const REFLECT_MS = 2_000;
const PLAYER = 'TOGETHER_PLAYER';
const SPECTATOR = 'SPECTATOR';

Given(
    '作成者が、体験の入口の画面で、観戦の公開範囲「{}」を選んで、みんなで体験する部屋を作っている',
    async function (label) {
        const page = this.console.page;
        await page.goto('/');
        await page.getByRole('link', { name: '物語の立場で体験する' }).click({ timeout: WAIT_MS });
        await page
            .getByRole('radiogroup', { name: '観戦の公開範囲' })
            .getByRole('radio', { name: label })
            .check({ timeout: WAIT_MS });
        await page
            .getByRole('button', { name: 'みんなで体験する部屋を作る' })
            .click({ timeout: WAIT_MS });
        await page
            .getByRole('heading', { name: 'みんなで体験するロビー' })
            .waitFor({ timeout: WAIT_MS });
        const join = await page.getByText(/^参加コード:/).textContent({ timeout: WAIT_MS });
        this.joinCode = (join ?? '').replace(/^参加コード:\s*/, '').trim();
        const invitation = await page
            .getByText(/^観戦用の招待コード:/)
            .textContent({ timeout: WAIT_MS });
        this.spectateCode = (invitation ?? '').replace(/^観戦用の招待コード:\s*/, '').trim();
    },
);

Given('観戦者が、画面で観戦用の招待コードを入れて、観戦の画面を開いている', async function () {
    const context = await this.console.browser.newContext({
        baseURL: this.console.baseURL,
        locale: 'ja-JP',
    });
    const page = await context.newPage();
    this.console.players.set(SPECTATOR, { context, page });
    await page.goto('/observe');
    await page.getByLabel('観察用の招待コード').fill(this.spectateCode);
    await page.getByLabel('表示名（任意）').fill('観戦者');
    await page.getByRole('button', { name: '参加する' }).click({ timeout: WAIT_MS });
    await page.getByTestId('spectate').waitFor({ timeout: WAIT_MS });
    await page.getByText(/^第 1 週/).waitFor({ timeout: WAIT_MS });
});

When(
    '参加者が、プレイの画面で第 {int} 週の発注として {int} を保存する',
    async function (week, quantity) {
        const { page } = this.console.players.get(PLAYER);
        await page
            .getByText(new RegExp(`第 ${week} 週`))
            .first()
            .waitFor({ timeout: WAIT_MS });
        await page.getByLabel('発注数').fill(String(quantity));
        await page.getByRole('button', { name: '発注を保存' }).click({ timeout: WAIT_MS });
    },
);

Then('2 秒以内に、観戦の画面が第 2 週になり、4 つの立場の表が示される', async function () {
    const { page } = this.console.players.get(SPECTATOR);
    await page.getByText(/^第 2 週/).waitFor({ timeout: REFLECT_MS });
    const cards = page.getByRole('group', { name: '4 つの立場の値' }).getByRole('region');
    assert.equal(await cards.count(), 4);
});
