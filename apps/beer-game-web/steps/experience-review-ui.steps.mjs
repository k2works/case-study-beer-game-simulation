// 体験の振り返りの画面のシナリオ（apps/beer-game-features/experience/experience-review.feature の @ui）のステップ定義。
// 業務ロジックを持たず、画面（S12 体験の入口 → S13 体験のプレイ → S15 体験の振り返り）を操作して、表示を確かめるだけにする。
import assert from 'node:assert/strict';
import { Given, When, Then } from '@cucumber/cucumber';

const WAIT_MS = 10_000;

/** プレイの画面で、[week] 週の発注として [quantity] を（[note] があれば判断メモを付けて）保存する。週が表示されてから保存する。 */
async function saveWeek(page, week, quantity, note) {
    await page
        .getByText(new RegExp(`^第 ${week} 週`))
        .first()
        .waitFor({ timeout: WAIT_MS });
    await page.getByLabel('発注数').fill(String(quantity));
    if (note !== undefined) await page.getByLabel('判断メモ（任意、140 文字）').fill(note);
    await page.getByRole('button', { name: '発注を保存' }).click({ timeout: WAIT_MS });
}

Given(
    '体験者が、画面で立場「{}」を選び、ほかの立場の進め方「{}」で、一人で体験を始めている',
    async function (perspective, policy) {
        const page = this.console.page;
        await page.goto('/');
        await page.getByRole('link', { name: '物語の立場で体験する' }).click({ timeout: WAIT_MS });
        await page.getByRole('radio', { name: new RegExp(`^${perspective}`) }).check();
        const select = page.getByLabel('ほかの立場の進め方');
        const option = await select
            .getByRole('option', { name: new RegExp(`^${policy}`) })
            .getAttribute('value');
        await select.selectOption(option ?? '');
        await page.getByRole('button', { name: '一人ではじめる' }).click({ timeout: WAIT_MS });
        await page.getByRole('heading', { name: 'プレイ' }).waitFor({ timeout: WAIT_MS });
    },
);

Given(
    '体験者が、画面で第 {int} 週から第 {int} 週まで、毎週の発注として {int} を保存している',
    async function (first, last, quantity) {
        // 前提の準備は API で行う（画面の保存は、取り直しを含めて要求が多く、接続元ごとの要求の上限に近づくため）。
        // 画面と同じ資格で保存するため、ページの中から、画面のタブの識別子（X-Tab-Id）を付けて送る。画面の保存は次のステップで確かめる
        const page = this.console.page;
        const gameId = new URL(page.url()).pathname.split('/')[2];
        const failures = await page.evaluate(
            async ({ gameId, first, last, quantity }) => {
                const tabId = sessionStorage.getItem('beergame.tabId') ?? '';
                const failed = [];
                for (let week = first; week <= last; week += 1) {
                    const response = await fetch(`/api/v1/sessions/${gameId}/decisions`, {
                        method: 'PUT',
                        credentials: 'same-origin',
                        headers: {
                            'Content-Type': 'application/json',
                            'Idempotency-Key': crypto.randomUUID(),
                            'X-Tab-Id': tabId,
                        },
                        body: JSON.stringify({ week, quantity }),
                    });
                    if (!response.ok)
                        failed.push(`第 ${week} 週: ${response.status} ${await response.text()}`);
                }
                return failed;
            },
            { gameId, first, last, quantity },
        );
        assert.deepEqual(failures, []);
        await page.reload();
    },
);

When('体験者が、画面で第 {int} 週の発注として {int} を保存する', async function (week, quantity) {
    await saveWeek(this.console.page, week, quantity);
});

// 判断メモ（B21）。物語の手がかりのシナリオ（story-cues-and-notes.feature の @ui）でも使う
When(
    '体験者が、画面で第 {int} 週の発注として {int} を、判断メモ「{}」を付けて保存する',
    async function (week, quantity, note) {
        await saveWeek(this.console.page, week, quantity, note);
    },
);

Then(
    '振り返りの画面へ自動で進み、「実際の消費者需要」の要約と、4 つの立場の増幅の倍率が示される',
    async function () {
        const page = this.console.page;
        const section = page.getByRole('region', { name: '体験の振り返り' });
        await section.waitFor({ timeout: WAIT_MS });
        assert.match(page.url(), /\/review$/);
        const summary = await section
            .locator('p')
            .filter({ hasText: '実際の消費者需要' })
            .first()
            .textContent();
        assert.match(summary ?? '', /第 2 週に 8 に増え、その後は最後まで 8 のままでした。/);
        const rows = page.getByRole('table', { name: '増幅の倍率' }).getByRole('row');
        assert.equal(await rows.count(), 5);
    },
);

Then('書籍の参考値の表と、考えるための 3 つの問いが示される', async function () {
    const page = this.console.page;
    await page.getByRole('table', { name: '書籍の参考値の表' }).waitFor({ timeout: WAIT_MS });
    const questions = page.getByRole('list', { name: '考えるための問い' }).getByRole('listitem');
    assert.equal(await questions.count(), 3);
});

Then('判断メモに、{}の第 {int} 週「{}」が示される', async function (role, week, note) {
    const page = this.console.page;
    const select = page.getByLabel('判断メモの立場');
    await select.waitFor({ timeout: WAIT_MS });
    await select.selectOption({ label: role });
    const items = page.getByRole('list', { name: '判断メモ' }).getByRole('listitem');
    assert.deepEqual(await items.allTextContents(), [`第 ${week} 週: ${note}`]);
});
