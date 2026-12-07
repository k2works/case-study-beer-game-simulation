import { describe, expect, it } from 'vitest';
import { STORY_CUE_TEXTS } from './storyCues';

describe('物語の手がかりの文（BR-21。B21）', () => {
    it('識別子ごとに 1 文あり、需要の値を明かさないよう数字を含まない', () => {
        expect(Object.keys(STORY_CUE_TEXTS).sort()).toEqual([
            'RETAILER_WEEK_4',
            'WHOLESALER_WEEK_6',
        ]);
        for (const text of Object.values(STORY_CUE_TEXTS)) {
            expect(text.length).toBeGreaterThan(0);
            expect(text).not.toMatch(/[0-9０-９]/);
        }
    });
});
