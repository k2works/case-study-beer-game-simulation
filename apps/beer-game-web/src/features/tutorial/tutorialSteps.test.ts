import { describe, expect, it } from 'vitest';
import { STORY_CUE_TEXTS } from '../play/storyCues';
import { INTRO_STEPS, SUMMARY_STEPS, WEEK_GUIDES } from './tutorialSteps';

const allTexts = [...INTRO_STEPS, ...Object.values(WEEK_GUIDES), ...SUMMARY_STEPS].flatMap(
    (step) => [step.title, ...step.paragraphs],
);

describe('チュートリアルの文（US7.6。B22）', () => {
    it('[AC7.6.3] 週ごとの案内は数字を含まない（発注の数を指示しない）', () => {
        Object.values(WEEK_GUIDES)
            .flatMap((guide) => [guide.title, ...guide.paragraphs])
            .forEach((text) => expect(text).not.toMatch(/[0-9０-９]/));
    });

    it('[AC7.6.3] 案内はシナリオの週（1〜24）の中だけにあり、第 2 週・第 8 週・最終週を含む', () => {
        const weeks = Object.keys(WEEK_GUIDES).map(Number);
        expect(weeks.every((week) => week >= 1 && week <= 24)).toBe(true);
        expect(weeks).toEqual(expect.arrayContaining([1, 2, 8, 24]));
    });

    it('手がかりの文を重複して持たない（第 4 週の出来事は storyCues.ts だけが持つ）', () => {
        Object.values(STORY_CUE_TEXTS).forEach((cue) => {
            allTexts.forEach((text) => expect(text).not.toContain(cue));
        });
    });

    it('[AC7.6.4] まとめは、実際の需要 → 上流で起きていたこと → 教訓の順', () => {
        expect(SUMMARY_STEPS.map((step) => step.title)).toEqual([
            '実際の需要',
            '上流で起きていたこと',
            '教訓をふり返る',
        ]);
    });
});
