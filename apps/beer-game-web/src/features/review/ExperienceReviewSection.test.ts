import { describe, expect, it } from 'vitest';
import { demandSummary } from './ExperienceReviewSection';

const series = (values: number[]) =>
    values.map((quantity, index) => ({ week: index + 1, quantity }));

describe('需要の要約（AC7.5.1）', () => {
    it('変わり目ごとに増減を述べ、最後の値のまま終わったことを示す', () => {
        expect(demandSummary(series([4, 8, 8, 8]))).toBe(
            '第 1 週は 4、第 2 週に 8 に増え、その後は最後まで 8 のままでした。',
        );
        expect(demandSummary(series([8, 4, 6]))).toBe(
            '第 1 週は 8、第 2 週に 4 に減り、第 3 週に 6 に増え、その後は最後まで 6 のままでした。',
        );
    });

    it('一度も変わらなければ、全週を通した値を示す。系列が空なら「データなし」', () => {
        expect(demandSummary(series([8, 8]))).toBe('全 2 週を通して 8 のままでした。');
        expect(demandSummary([])).toBe('データなし');
    });
});
