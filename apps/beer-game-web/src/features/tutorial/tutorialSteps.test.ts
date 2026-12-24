import { describe, expect, it } from 'vitest';
import { STORY_CUE_TEXTS } from '../play/storyCues';
import {
    BOOK_ESTIMATED_WEEKS,
    BOOK_RETAILER_ORDERS,
    INTRO_STEPS,
    SUMMARY_STEPS,
    WEEK_GUIDES,
} from './tutorialSteps';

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

describe('おまかせ入力の書籍の値（AC7.6.6）', () => {
    it('小売業者の発注は第 1〜8 週だけを持ち、第 9 週からは持たない', () => {
        expect(BOOK_RETAILER_ORDERS).toEqual({
            1: 4,
            2: 8,
            3: 12,
            4: 16,
            5: 16,
            6: 16,
            7: 16,
            8: 24,
        });
    });

    it('書籍に数字が無く推定した週は第 6 週だけ', () => {
        expect(BOOK_ESTIMATED_WEEKS).toEqual([6]);
    });
});
