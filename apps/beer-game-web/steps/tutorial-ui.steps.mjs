// 第 3 章をたどるチュートリアルのシナリオ（apps/beer-game-features/experience/tutorial.feature の @ui）のステップ定義。
// 業務ロジックを持たず、画面（S01 はじめ → S16 チュートリアルの導入 → S13 プレイ → S15 振り返り）を操作して、表示を確かめるだけにする。
// 週の保存の前提（「画面で第 n 週から第 m 週まで…保存している」）と画面の保存は、experience-review-ui.steps.mjs の定義を使う。
import assert from 'node:assert/strict';
import { Given, When, Then } from '@cucumber/cucumber';

const WAIT_MS = 10_000;
const INTRO_STEPS = 4;

async function openTutorial(page) {
    await page.goto('/');
    await page.getByRole('link', { name: 'チュートリアル' }).click({ timeout: WAIT_MS });
    await page
        .getByRole('heading', { name: 'チュートリアル', level: 1 })
        .waitFor({ timeout: WAIT_MS });
}

async function startTutorial(page) {
    await openTutorial(page);
    for (let i = 1; i < INTRO_STEPS; i += 1) {
        await page.getByRole('button', { name: '次へ' }).click({ timeout: WAIT_MS });
    }
    await page.getByRole('button', { name: '小売業者としてはじめる' }).click({ timeout: WAIT_MS });
    await page.getByRole('heading', { name: 'プレイ' }).waitFor({ timeout: WAIT_MS });
}

/** 案内の領域（見出し「案内」の region）。 */
const guideRegion = (page) => page.getByRole('region', { name: '案内' });

Given('体験者が、はじめの画面を開いている', async function () {
    await this.console.page.goto('/');
});

When('体験者が「チュートリアル」を選ぶ', async function () {
    const page = this.console.page;
    await page.getByRole('link', { name: 'チュートリアル' }).click({ timeout: WAIT_MS });
});

Then('導入の「{}」に、見出し「{}」が示される', async function (position, title) {
    const page = this.console.page;
    await page.getByText(`導入 ${position}`).waitFor({ timeout: WAIT_MS });
    await page.getByRole('heading', { name: title, level: 2 }).waitFor({ timeout: WAIT_MS });
});

When('体験者が「次へ」を押す', async function () {
    await this.console.page.getByRole('button', { name: '次へ' }).click({ timeout: WAIT_MS });
});

When('体験者が「戻る」を押す', async function () {
    await this.console.page.getByRole('button', { name: '戻る' }).click({ timeout: WAIT_MS });
});

When('体験者が「次へ」を {int} 回押す', async function (times) {
    for (let i = 0; i < times; i += 1) {
        await this.console.page.getByRole('button', { name: '次へ' }).click({ timeout: WAIT_MS });
    }
});

Then('「{}」のボタンが示される', async function (name) {
    await this.console.page.getByRole('button', { name }).waitFor({ timeout: WAIT_MS });
});

Given('体験者が、チュートリアルの導入を最後まで進めている', async function () {
    const page = this.console.page;
    await openTutorial(page);
    for (let i = 1; i < INTRO_STEPS; i += 1) {
        await page.getByRole('button', { name: '次へ' }).click({ timeout: WAIT_MS });
    }
});

When('体験者が「小売業者としてはじめる」を押す', async function () {
    const page = this.console.page;
    await page.getByRole('button', { name: '小売業者としてはじめる' }).click({ timeout: WAIT_MS });
    await page.getByRole('heading', { name: 'プレイ' }).waitFor({ timeout: WAIT_MS });
});

Given('体験者が、チュートリアルを小売業者として始めている', async function () {
    await startTutorial(this.console.page);
});

Then(
    'プレイの画面に「{}」と、第 {int} 週の案内「{}」が示される',
    async function (role, week, title) {
        const page = this.console.page;
        await page.getByText(role).first().waitFor({ timeout: WAIT_MS });
        await page
            .getByText(new RegExp(`^第 ${week} 週`))
            .first()
            .waitFor({ timeout: WAIT_MS });
        await guideRegion(page).getByRole('heading', { name: title }).waitFor({ timeout: WAIT_MS });
    },
);

Then('プレイの画面に、第 {int} 週の案内「{}」が示される', async function (week, title) {
    const page = this.console.page;
    await page
        .getByText(new RegExp(`^第 ${week} 週`))
        .first()
        .waitFor({ timeout: WAIT_MS });
    await guideRegion(page).getByRole('heading', { name: title }).waitFor({ timeout: WAIT_MS });
});

Then('プレイの画面に、チュートリアルの案内は示されない', async function () {
    const page = this.console.page;
    await page.getByLabel('発注数').waitFor({ timeout: WAIT_MS });
    assert.equal(await guideRegion(page).count(), 0);
});

Then(
    '振り返りの画面の先頭に、チュートリアルのまとめとして「{}」「{}」「{}」が、この順に示される',
    async function (first, second, third) {
        const page = this.console.page;
        const summary = page.getByRole('region', { name: 'チュートリアルのまとめ' });
        await summary.waitFor({ timeout: WAIT_MS });
        const headings = await summary.getByRole('heading', { level: 3 }).allTextContents();
        assert.deepEqual(headings.slice(0, 3), [first, second, third]);
    },
);

Then('まとめの最後に、「{}」と「{}」への導線が示される', async function (first, second) {
    const summary = this.console.page.getByRole('region', { name: 'チュートリアルのまとめ' });
    await summary.getByRole('link', { name: first }).waitFor({ timeout: WAIT_MS });
    await summary.getByRole('link', { name: second }).waitFor({ timeout: WAIT_MS });
});

const BOOK_FILL = 'おまかせ入力（書籍の値）';

When(
    '体験者が、第 {int} 週から第 {int} 週まで、毎週おまかせ入力を押してから発注を保存する',
    async function (first, last) {
        const page = this.console.page;
        this.bookFills = [];
        for (let week = first; week <= last; week += 1) {
            await page
                .getByText(new RegExp(`^第 ${week} 週`))
                .first()
                .waitFor({ timeout: WAIT_MS });
            await page.getByRole('button', { name: BOOK_FILL }).click({ timeout: WAIT_MS });
            this.bookFills.push(await page.getByLabel('発注数').inputValue());
            await page.getByRole('button', { name: '発注を保存' }).click({ timeout: WAIT_MS });
        }
    },
);

Then('おまかせ入力で入った発注数は、週の順に「{}」である', function (expected) {
    assert.equal(this.bookFills.join(', '), expected);
});

Then(
    '第 {int} 週のプレイの画面に、おまかせ入力は示されず、書籍の値は第 {int} 週までと示される',
    async function (week, lastBookWeek) {
        const page = this.console.page;
        await page
            .getByText(new RegExp(`^第 ${week} 週`))
            .first()
            .waitFor({ timeout: WAIT_MS });
        await page
            .getByText(`書籍の値は第 ${lastBookWeek} 週までです。`, { exact: false })
            .waitFor({ timeout: WAIT_MS });
        assert.equal(await page.getByRole('button', { name: BOOK_FILL }).count(), 0);
    },
);
