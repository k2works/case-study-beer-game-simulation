// 一人で体験の画面のシナリオ（apps/beer-game-features/experience/solo-experience.feature の @ui）のステップ定義。
// 業務ロジックを持たず、画面（S12 体験の入口 → S13 体験のプレイ）を操作して、表示を確かめるだけにする。
import assert from 'node:assert/strict';
import { Given, When, Then } from '@cucumber/cucumber';

const WAIT_MS = 10_000;

Given('体験者が、体験の入口の画面を開いている', async function () {
    const page = this.console.page;
    await page.goto('/');
    await page.getByRole('link', { name: '立場を選んで体験する' }).click({ timeout: WAIT_MS });
    await page.getByRole('heading', { name: '立場を選んで体験する' }).waitFor({ timeout: WAIT_MS });
});

When('体験者が、立場「{}」を選んで「一人ではじめる」を押す', async function (label) {
    const page = this.console.page;
    await page.getByRole('radio', { name: new RegExp(`^${label}`) }).check();
    await page.getByRole('button', { name: '一人ではじめる' }).click({ timeout: WAIT_MS });
    await page.getByRole('heading', { name: 'プレイ' }).waitFor({ timeout: WAIT_MS });
});

Then(
    'プレイの画面に「{}」と、一次卸が自動であることを示すチェーンが表示される',
    async function (text) {
        const page = this.console.page;
        await page.getByText(text).first().waitFor({ timeout: WAIT_MS });
        const chain = await page.getByText(/^チェーン:/).textContent({ timeout: WAIT_MS });
        assert.match(chain ?? '', /一次卸（自動）/);
    },
);

When('体験者が、画面で発注として {int} を保存する', async function (quantity) {
    const page = this.console.page;
    await page.getByLabel('発注数').fill(String(quantity));
    await page.getByRole('button', { name: '発注を保存' }).click({ timeout: WAIT_MS });
});

Then('プレイの画面に第 {int} 週と表示される', async function (week) {
    const page = this.console.page;
    // 自動確定の後の取り直し（一定の間隔の自動更新）を待つ
    await page
        .getByText(new RegExp(`^第 ${week} 週`))
        .first()
        .waitFor({ timeout: WAIT_MS });
});
