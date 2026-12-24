import type { StoryCueId } from '../../api/types';

/**
 * 物語の手がかりの文（US7.3。B21）。API は識別子だけを運び、文の正本はここ 1 か所にする。
 * 書籍の本文は引用せず、自分たちの言葉で書く。需要の値を明かさないよう、数字を含めない（BR-21。単体テストで固定）。
 */
export const STORY_CUE_TEXTS: Readonly<Record<StoryCueId, string>> = {
    RETAILER_WEEK_4:
        '若いお客さんが教えてくれた。人気のミュージック・ビデオに、このビールが出てくるらしい。',
    WHOLESALER_WEEK_6:
        '業界紙に、このビールの人気が地域の店に広がりつつある、という記事が載っていた。',
};
