import { Link } from 'react-router';
import { SUMMARY_STEPS, WEEK_GUIDES } from './tutorialSteps';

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
