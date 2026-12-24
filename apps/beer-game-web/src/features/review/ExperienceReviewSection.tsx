import { useState } from 'react';
import type { Review, Role } from '../../api/types';
import { EXPERIENCE_ROLE_LABELS } from '../../labels';

type ExperienceReview = NonNullable<Review['experience']>;
type WeekDemand = ExperienceReview['demand'][number];

const NO_VALUE = '—';

/** 書籍の参考値を並べる立場（物語に一次卸はいない）。 */
const BOOK_ROLES: readonly Role[] = ['RETAILER', 'WHOLESALER', 'FACTORY'];

/**
 * 教訓 1〜3（構造が挙動に影響を与える、構造はとらえにくい、レバレッジは新しい考え方から）を考えるための問い（AC7.5.5）。
 * 書籍の本文は引用せず、問いの形にした（UI 設計の S15）。
 */
export const REFLECTION_QUESTIONS: readonly string[] = [
    '立場を入れ替えても、同じことが起きたでしょうか。',
    'あなたの判断を形づくっていた「当たり前」は何でしたか。',
    'どの情報があれば、全員の判断が変わったでしょうか。',
];

/** 需要の系列を、値の変わり目ごとの区間にする。 */
function segmentsOf(demand: readonly WeekDemand[]): WeekDemand[] {
    return demand.filter(
        (point, index) => index === 0 || demand[index - 1]?.quantity !== point.quantity,
    );
}

/** 需要の系列を、1 文の要約にする（例: 第 1 週は 4、第 2 週に 8 に増え、その後は最後まで 8 のままでした。）。 */
export function demandSummary(demand: readonly WeekDemand[]): string {
    const segments = segmentsOf(demand);
    const first = segments[0];
    if (first === undefined) return 'データなし';
    if (segments.length === 1)
        return `全 ${demand.length} 週を通して ${first.quantity} のままでした。`;
    const changes = segments.slice(1).map((point, index) => {
        const previous = segments[index]?.quantity ?? 0;
        return `第 ${point.week} 週に ${point.quantity} に${point.quantity > previous ? '増え' : '減り'}`;
    });
    const last = segments.at(-1)?.quantity ?? first.quantity;
    return `第 1 週は ${first.quantity}、${changes.join('、')}、その後は最後まで ${last} のままでした。`;
}

/** 倍率の表示（小数第 1 位まで）。需要の最大値が 0 で倍率が無いときは「—」。 */
const ratioText = (ratio: number | null): string =>
    ratio === null ? NO_VALUE : `${ratio.toFixed(1)} 倍`;

/** 自分たちの結果の、その週の在庫（受注残はマイナス）。書籍の参考値と同じ向きにそろえる。 */
function ownInventory(review: Review, role: Role, week: number): string {
    const row = review.results.find((result) => result.role === role && result.week === week);
    return row === undefined ? NO_VALUE : String(row.inventory - row.backlog);
}

/** 判断メモを並べる立場の順（小売店から工場へ）。 */
const NOTE_ROLES: readonly Role[] = ['RETAILER', 'WHOLESALER', 'DISTRIBUTOR', 'FACTORY'];

/** S15 の判断メモ（AC7.5.4。B21）。立場を選ぶと、その立場のメモが週の順に並ぶ。記入者は示さない。 */
function DecisionNotes({ notes }: { notes: ExperienceReview['notes'] }) {
    const roles = NOTE_ROLES.filter((role) => notes.some((entry) => entry.role === role));
    const [chosen, setChosen] = useState<Role | null>(null);
    const role = chosen ?? roles[0];
    return (
        <>
            <h3>判断メモ</h3>
            {role === undefined ? (
                <p>判断メモはありません。</p>
            ) : (
                <>
                    <div className="field">
                        <label htmlFor="note-role">判断メモの立場</label>
                        <select
                            id="note-role"
                            value={role}
                            onChange={(event) => setChosen(event.target.value as Role)}
                        >
                            {roles.map((value) => (
                                <option key={value} value={value}>
                                    {EXPERIENCE_ROLE_LABELS[value]}
                                </option>
                            ))}
                        </select>
                    </div>
                    <ul aria-label="判断メモ">
                        {notes
                            .filter((entry) => entry.role === role)
                            .sort((a, b) => a.week - b.week)
                            .map((entry) => (
                                <li key={entry.week}>{`第 ${entry.week} 週: ${entry.note}`}</li>
                            ))}
                    </ul>
                </>
            )}
        </>
    );
}

/**
 * S15 体験の振り返り（US7.5。B20）。振り返りの画面（S08）の冒頭に置く。需要の開示 → 増幅の倍率 → 書籍の参考値 → 問いの順。
 * 注文の推移のグラフは、この下にある既存の振り返り（需要 + 4 役割）をそのまま使う。判断メモ（B21）は問いの前に置く。
 */
export function ExperienceReviewSection({
    review,
    experience,
}: {
    review: Review;
    experience: ExperienceReview;
}) {
    const references = BOOK_ROLES.flatMap((role) =>
        experience.bookReferences.filter((reference) => reference.role === role),
    );
    return (
        <section aria-labelledby="experience-review-heading" className="experience-review">
            <h2 id="experience-review-heading">体験の振り返り</h2>
            <p>
                <strong>実際の消費者需要: </strong>
                {demandSummary(experience.demand)}
            </p>

            <h3>増幅の倍率（注文の最大値 ÷ 需要の最大値）</h3>
            <div className="table-scroll">
                <table className="results-table" aria-label="増幅の倍率">
                    <thead>
                        <tr>
                            <th scope="col">立場</th>
                            <th scope="col">注文の最大値</th>
                            <th scope="col">倍率</th>
                        </tr>
                    </thead>
                    <tbody>
                        {experience.amplification.map((row) => (
                            <tr key={row.role}>
                                <th scope="row">{EXPERIENCE_ROLE_LABELS[row.role]}</th>
                                <td>{row.maxOrder}</td>
                                <td>{ratioText(row.ratio)}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>

            <h3>書籍の参考値と、あなたたちの在庫</h3>
            <div className="table-scroll">
                <table className="results-table" aria-label="書籍の参考値の表">
                    <thead>
                        <tr>
                            <th scope="col">立場</th>
                            <th scope="col">週</th>
                            <th scope="col">書籍</th>
                            <th scope="col">あなたたち</th>
                        </tr>
                    </thead>
                    <tbody>
                        {references.map((reference) => (
                            <tr key={`${reference.role}-${reference.week}`}>
                                <th scope="row">{EXPERIENCE_ROLE_LABELS[reference.role]}</th>
                                <td>{reference.week}</td>
                                <td>{reference.inventory}</td>
                                <td>{ownInventory(review, reference.role, reference.week)}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
            <p className="muted">
                値は在庫で、マイナスは受注残です。書籍の値は単位が書籍のまま（小売はケース、卸と工場はグロスやトラック台数）なので、一致は求めません。形が似ているかを話し合う材料にしてください。
            </p>

            <DecisionNotes notes={experience.notes} />

            <h3>考えてみよう</h3>
            <ol aria-label="考えるための問い">
                {REFLECTION_QUESTIONS.map((question) => (
                    <li key={question}>{question}</li>
                ))}
            </ol>
        </section>
    );
}
