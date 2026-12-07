import { Link } from 'react-router';
import {
    BOOK_ESTIMATED_WEEKS,
    BOOK_RETAILER_ORDERS,
    SUMMARY_STEPS,
    WEEK_GUIDES,
} from './tutorialSteps';

/**
 * S13 の「案内」（AC7.6.3。B22）。チュートリアルのゲームの、案内のある週だけに示す。
 * 手がかりと同じく見出しつきの領域にし、`aria-live` にしない（毎週の通知で騒がしくしないため）。
 */
export function TutorialGuide({ week }: { week: number }) {
    const guide = WEEK_GUIDES[week];
    if (guide === undefined) return null;
    return (
        <section aria-labelledby="tutorial-guide-heading" className="notice">
            <h2 id="tutorial-guide-heading">案内</h2>
            <h3>{guide.title}</h3>
            {guide.paragraphs.map((paragraph) => (
                <p key={paragraph}>{paragraph}</p>
            ))}
        </section>
    );
}

/** S15 の先頭の「チュートリアルのまとめ」（AC7.6.4・7.6.5。B22）。下の体験の振り返りの表示を指し、値は重複して計算しない。 */
export function TutorialSummary() {
    return (
        <section aria-labelledby="tutorial-summary-heading">
            <h2 id="tutorial-summary-heading">チュートリアルのまとめ</h2>
            {SUMMARY_STEPS.map((step) => (
                <div key={step.title}>
                    <h3>{step.title}</h3>
                    {step.paragraphs.map((paragraph) => (
                        <p key={paragraph}>{paragraph}</p>
                    ))}
                </div>
            ))}
            <nav aria-label="次の体験">
                <ul className="actions">
                    <li>
                        <Link to="/experience">立場を選んで体験する</Link>
                    </li>
                    <li>
                        <Link to="/experience#together-heading">みんなで体験する</Link>
                    </li>
                </ul>
            </nav>
        </section>
    );
}

/**
 * S13 の「おまかせ入力」（AC7.6.6）。チュートリアルのゲームで、書籍の小売業者の発注を発注数に入れる。
 * 入れるだけで保存はしない（保存は「発注を保存」）。書籍の値が無い第 9 週からはボタンを出さない。
 */
export function BookOrderFill({
    week,
    disabled,
    onFill,
}: {
    week: number;
    disabled: boolean;
    onFill: (quantity: number) => void;
}) {
    const quantity = BOOK_RETAILER_ORDERS[week];
    if (quantity === undefined) {
        return <p>書籍の値は第 8 週までです。ここからはご自身で決めてください。</p>;
    }
    return (
        <div className="field">
            <button type="button" disabled={disabled} onClick={() => onFill(quantity)}>
                おまかせ入力（書籍の値）
            </button>
            {BOOK_ESTIMATED_WEEKS.includes(week) ? (
                <p>{`第 ${week} 週は書籍に数字が無いため、前後の週からの推定（${quantity}）です。`}</p>
            ) : null}
        </div>
    );
}
