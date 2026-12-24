// みんなで体験の画面のシナリオ（apps/beer-game-features/experience/together-experience.feature の @ui）のステップ定義。
// 業務ロジックを持たず、画面（S12 体験の入口 → S04 体験のロビー → S13 体験のプレイ）を操作して、表示を確かめるだけにする。
// 作成者（進行役）は this.console.page、参加者は別のブラウザの文脈（Cookie を分ける）で操作する。
import { Given, When, Then } from '@cucumber/cucumber';

const WAIT_MS = 10_000;
const PLAYER = 'TOGETHER_PLAYER';

Given('作成者が、体験の入口の画面で、みんなで体験する部屋を作っている', async function () {
    const page = this.console.page;
    await page.goto('/');
    await page.getByRole('link', { name: '立場を選んで体験する' }).click({ timeout: WAIT_MS });
    await page
        .getByRole('button', { name: 'みんなで体験する部屋を作る' })
        .click({ timeout: WAIT_MS });
    await page
        .getByRole('heading', { name: 'みんなで体験するロビー' })
        .waitFor({ timeout: WAIT_MS });
    const line = await page.getByText(/^参加コード:/).textContent({ timeout: WAIT_MS });
    this.joinCode = (line ?? '').replace(/^参加コード:\s*/, '').trim();
});

When('参加者が、画面で参加コードを入れて参加し、立場「{}」を選ぶ', async function (label) {
    const context = await this.console.browser.newContext({
        baseURL: this.console.baseURL,
        locale: 'ja-JP',
    });
    const page = await context.newPage();
    this.console.players.set(PLAYER, { context, page });
    await page.goto('/join');
    await page.getByLabel('参加コード').fill(this.joinCode);
    await page.getByLabel('表示名').fill('参加者A');
    await page.getByRole('button', { name: '参加する' }).click({ timeout: WAIT_MS });
    await page.getByRole('radio', { name: label }).check({ timeout: WAIT_MS });
    await page.getByRole('button', { name: 'この立場で参加する' }).click({ timeout: WAIT_MS });
    await page.getByText(`選んだ立場: ${label}`).waitFor({ timeout: WAIT_MS });
});

When(
    '作成者が、ロビーの画面で「はじめる」を押し、自動で進める立場を確かめて開始する',
    async function () {
        const page = this.console.page;
        // ロビーは一定の間隔で取り直す。参加者の選択が反映されて「はじめる」が押せるのを待つ
        const start = page.getByRole('button', { name: 'はじめる' });
        await start.and(page.locator(':enabled')).waitFor({ timeout: WAIT_MS });
        await start.click();
        const dialog = page.getByRole('dialog');
        await dialog.getByText(/は自動で進めます。/).waitFor({ timeout: WAIT_MS });
        await dialog.getByRole('button', { name: '開始する' }).click();
        await page
            .getByRole('heading', { name: '進行役のコンソール' })
            .waitFor({ timeout: WAIT_MS });
    },
);

Then('参加者のプレイの画面に「{}」と表示される', async function (text) {
    const { page } = this.console.players.get(PLAYER);
    // 開始は、プレイの画面の一定の間隔の自動更新で反映される
    await page.getByText(text).first().waitFor({ timeout: WAIT_MS });
});
