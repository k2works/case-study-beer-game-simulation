import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { useApi } from '../../api/ApiContext';
import type { AutoPlayerPolicy, Perspective } from '../../api/types';
import { ErrorNotice } from '../../components/ErrorNotice';
import { PageHeading } from '../../components/PageHeading';
import { AUTO_POLICY_LABELS, EXPERIENCE_ROLE_LABELS, WEEK_SEPARATOR } from '../../labels';

/** 選べる立場と、その立場の 1 行の説明（書籍の本文は引用せず、自分たちの言葉でまとめる）。 */
const PERSPECTIVES: readonly { value: Perspective; description: string }[] = [
    { value: 'RETAILER', description: '店長。来店客にビールを売り、卸売業者に発注する' },
    {
        value: 'WHOLESALER',
        description: '地域の卸のマネジャー。小売業者から受注し、一次卸に発注する',
    },
    { value: 'FACTORY', description: '流通・営業の部長。一次卸から受注し、生産を決める' },
];

const POLICIES: readonly AutoPlayerPolicy[] = ['RESTORE_INVENTORY', 'PASS_THROUGH'];

/** S12 体験の入口（US7.1。一人で体験）。立場と、ほかの立場の進め方を選び、作成・割り当て・開始を 1 回で行う。 */
export function ExperiencePage() {
    const api = useApi();
    const navigate = useNavigate();
    const [perspective, setPerspective] = useState<Perspective>('RETAILER');
    const [policy, setPolicy] = useState<AutoPlayerPolicy>('RESTORE_INVENTORY');
    const [busy, setBusy] = useState(false);
    const [failure, setFailure] = useState<unknown>(null);

    async function submit(event: FormEvent) {
        event.preventDefault();
        setBusy(true);
        setFailure(null);
        try {
            const created = await api.createExperience({ perspective, autoPolicy: policy });
            await navigate(`/games/${created.gameId}/play`);
        } catch (error) {
            setFailure(error);
            setBusy(false);
        }
    }

    return (
        <>
            <PageHeading title="物語の立場で体験する" />
            <p>シナリオ: ラバーズ・ビール（『学習する組織』第 3 章）</p>
            <p>
                小さな醸造所のビールを、店から工場までの流れの中で扱います。発注してから届くまでに数週かかり、
                相手とは話せず、注文の数字だけが伝わります。
            </p>
            {failure ? <ErrorNotice error={failure} /> : null}
            <form onSubmit={submit} noValidate>
                <fieldset role="radiogroup" aria-labelledby="perspective-legend">
                    <legend id="perspective-legend">立場を選ぶ</legend>
                    {PERSPECTIVES.map((item) => (
                        <div className="field" key={item.value}>
                            <input
                                type="radio"
                                id={`perspective-${item.value}`}
                                name="perspective"
                                value={item.value}
                                checked={perspective === item.value}
                                onChange={() => setPerspective(item.value)}
                            />
                            <label htmlFor={`perspective-${item.value}`}>
                                <strong>{EXPERIENCE_ROLE_LABELS[item.value]}</strong>
                                {WEEK_SEPARATOR}
                                {item.description}
                            </label>
                        </div>
                    ))}
                </fieldset>
                <div className="field">
                    <label htmlFor="autoPolicy">ほかの立場の進め方</label>
                    <select
                        id="autoPolicy"
                        value={policy}
                        aria-describedby="autoPolicy-hint"
                        onChange={(event) => setPolicy(event.target.value as AutoPlayerPolicy)}
                    >
                        {POLICIES.map((value) => (
                            <option key={value} value={value}>
                                {AUTO_POLICY_LABELS[value]}
                            </option>
                        ))}
                    </select>
                    <span id="autoPolicy-hint" className="muted">
                        一次卸は、いつも自動で受注と同じ数を発注します。
                    </span>
                </div>
                <button type="submit" disabled={busy}>
                    一人ではじめる
                </button>
            </form>
        </>
    );
}
