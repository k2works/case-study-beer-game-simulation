// 物語の手がかりと判断メモの画面のシナリオ（apps/beer-game-features/experience/story-cues-and-notes.feature の @ui）のステップ定義。
// 業務ロジックを持たず、画面（S13 体験のプレイ）の表示を確かめるだけにする。判断メモを付けた保存は experience-review-ui.steps.mjs にある。
import assert from 'node:assert/strict';
import { Then } from '@cucumber/cucumber';

const WAIT_MS = 10_000;

Then('「今週の出来事」に、来店客から聞いた話が示される', async function () {
    const region = this.console.page.getByRole('region', { name: '今週の出来事' });
    await region.waitFor({ timeout: WAIT_MS });
    // 文の正本は画面の定数（src/features/play/storyCues.ts）。来店客の話であることだけを確かめる
    assert.match((await region.textContent()) ?? '', /お客さん/);
});

Then('プレイの画面に第 {int} 週と表示され、「今週の出来事」は示されない', async function (week) {
    const page = this.console.page;
    await page
        .getByText(new RegExp(`^第 ${week} 週`))
        .first()
        .waitFor({ timeout: WAIT_MS });
    assert.equal(await page.getByRole('region', { name: '今週の出来事' }).count(), 0);
});
