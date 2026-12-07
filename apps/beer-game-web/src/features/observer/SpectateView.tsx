import { useState } from 'react';
import { Link } from 'react-router';
import type { Observation, Role } from '../../api/types';
import { PageHeading } from '../../components/PageHeading';
import { EXPERIENCE_ROLE_LABELS, ROLE_ORDER, SESSION_STATUS_LABELS } from '../../labels';
import type { Series, SeriesKey } from '../review/reviewData';
import { TrendChart } from '../review/TrendChart';

type SpectateRole = NonNullable<Observation['roles']>[number];
type SpectateOrder = NonNullable<Observation['history']>[number];

const NO_VALUE = '—';

/** グラフと表の系列の呼び名（体験の立場の名前）。需要は観戦に出ないが、系列の型に合わせて名前を持つ。 */
const experienceSeriesLabel = (key: SeriesKey): string =>
    key === 'DEMAND' ? '需要' : EXPERIENCE_ROLE_LABELS[key];

/** 立場の見出し。自動の立場に「（自動）」を添える。 */
const roleHeading = (role: SpectateRole): string =>
    `${EXPERIENCE_ROLE_LABELS[role.role]}${role.auto ? '（自動）' : ''}`;

/** 推移を、週の一覧と、立場ごとの系列（小売業者から工場の順）にする。 */
function seriesOf(history: readonly SpectateOrder[]): { weeks: number[]; series: Series[] } {
    const weeks = [...new Set(history.map((point) => point.week))].sort((a, b) => a - b);
    const series = ROLE_ORDER.map((role) => ({
        key: role,
        values: weeks.map(
            (week) =>
                history.find((point) => point.week === week && point.role === role)?.order ?? null,
        ),
    }));
    return { weeks, series };
}

/**
 * S14 観戦（全立場を見せる。US7.4。B19）。4 つの立場の現在の在庫・受注残・直近の注文を並べ、入力の状況（人の立場の名前だけ）と、
 * 注文の推移（折れ線。表への切り替えつき）を示す。消費者の需要と受けた注文は、API が返さない（AC7.4.4）。
 * 幅が 1024px 未満では立場を縦に積む（CSS）。プロジェクター向けに、文字を 1 段大きくする切り替えを置く。
 */
export function SpectateView({
    observation,
    gameId,
}: {
    observation: Observation;
    gameId: string;
}) {
    const [large, setLarge] = useState(false);
    const [asTable, setAsTable] = useState(false);
    const roles = observation.roles ?? [];
    const history = observation.history ?? [];
    const lastWeek = history.at(-1)?.week;
    const sessionLabel =
        observation.sessionStatus === undefined
            ? null
            : SESSION_STATUS_LABELS[observation.sessionStatus];
    const { weeks, series } = seriesOf(history);
    const humanRoles = roles.filter((role) => !role.auto).map((role) => role.role);
    const submitted = new Set<Role>(observation.submittedRoles ?? []);

    return (
        <div data-testid="spectate" className={large ? 'spectate spectate-large' : 'spectate'}>
            <PageHeading title="観戦" />
            <p>
                {observation.week !== undefined
                    ? `第 ${observation.week} 週（全 ${observation.finalWeek} 週）${sessionLabel ? ` ${sessionLabel}` : ''}`
                    : '開始を待っています。'}
            </p>
            <button type="button" aria-pressed={large} onClick={() => setLarge((value) => !value)}>
                文字を大きくする
            </button>

            {observation.sessionStatus === 'ACTIVE' || observation.sessionStatus === 'PAUSED' ? (
                <ul aria-label="入力の状況" className="inline-list">
                    {humanRoles.map((role) => (
                        <li key={role}>
                            {EXPERIENCE_ROLE_LABELS[role]}:{' '}
                            {submitted.has(role) ? '入力済み' : '入力中'}
                        </li>
                    ))}
                </ul>
            ) : null}

            <div role="group" aria-label="4 つの立場の値" className="spectate-grid">
                {roles.map((role) => (
                    <section
                        key={role.role}
                        aria-label={roleHeading(role)}
                        className="spectate-card"
                    >
                        <h2>{roleHeading(role)}</h2>
                        <dl>
                            <dt>在庫</dt>
                            <dd>{role.inventory}</dd>
                            <dt>受注残</dt>
                            <dd>{role.backlog}</dd>
                            <dt>
                                {lastWeek === undefined
                                    ? '直近の注文'
                                    : `直近の注文（第 ${lastWeek} 週）`}
                            </dt>
                            <dd>{role.lastOrder ?? NO_VALUE}</dd>
                        </dl>
                    </section>
                ))}
            </div>

            <h2>注文の推移（確定した週）</h2>
            {weeks.length === 0 ? (
                <p>まだ確定した週はありません。</p>
            ) : (
                <>
                    <button type="button" onClick={() => setAsTable((value) => !value)}>
                        {asTable ? 'グラフで見る' : '表で見る'}
                    </button>
                    {asTable ? (
                        <div className="table-scroll">
                            <table className="results-table" aria-label="注文の推移の表">
                                <thead>
                                    <tr>
                                        <th scope="col">週</th>
                                        {series.map((s) => (
                                            <th scope="col" key={s.key}>
                                                {experienceSeriesLabel(s.key)}
                                            </th>
                                        ))}
                                    </tr>
                                </thead>
                                <tbody>
                                    {weeks.map((week, index) => (
                                        <tr key={week}>
                                            <td>{week}</td>
                                            {series.map((s) => (
                                                <td key={s.key}>{s.values[index] ?? NO_VALUE}</td>
                                            ))}
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                    ) : (
                        <TrendChart
                            weeks={weeks}
                            series={series}
                            metricLabel="注文"
                            labelOf={experienceSeriesLabel}
                        />
                    )}
                </>
            )}

            {observation.status === 'ENDED' ? (
                <p>
                    終了しました。<Link to={`/games/${gameId}/review`}>振り返りを見る</Link>
                </p>
            ) : null}
            <p className="muted">
                観戦は読み取り専用です。店に来るお客さんの数は、終了後の振り返りで示します。
            </p>
        </div>
    );
}
