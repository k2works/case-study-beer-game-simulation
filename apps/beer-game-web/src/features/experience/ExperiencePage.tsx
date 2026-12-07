import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { useApi } from '../../api/ApiContext';
import type { AutoPlayerPolicy, ExperienceDisclosure, Perspective } from '../../api/types';
import { ErrorNotice } from '../../components/ErrorNotice';
import { PageHeading } from '../../components/PageHeading';
import { AUTO_POLICY_LABELS, EXPERIENCE_ROLE_LABELS, WEEK_SEPARATOR } from '../../labels';
import type { RoomInvitation } from '../lobby/ExperienceLobby';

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

/** 観戦の公開範囲（B19。みんなで体験だけ）と、その説明。作成後は変えられない（AC7.4.5）。 */
const DISCLOSURES: readonly { value: ExperienceDisclosure; label: string; description: string }[] =
    [
        {
            value: 'TEAM_TOTAL',
            label: 'チーム合計のみ',
            description:
                '観戦者には、4 つの立場を合わせた数字だけを見せる（立場ごとの数字は見せない）',
        },
        {
            value: 'ALL_ROLES_LIVE',
            label: '全立場を見せる',
            description:
                '観戦者に、立場ごとの在庫・受注残・注文と、注文の推移を見せる（参加者には見えない）',
        },
    ];

/**
 * S12 体験の入口。一人で体験（US7.1）は、立場と、ほかの立場の進め方を選び、作成・割り当て・開始を 1 回で行う。
 * みんなで体験（US7.2）は、ほかの立場の進め方だけを選んで部屋を作る（立場は参加者が選ぶ）。
 */
export function ExperiencePage() {
    const api = useApi();
    const navigate = useNavigate();
    const [perspective, setPerspective] = useState<Perspective>('RETAILER');
    const [policy, setPolicy] = useState<AutoPlayerPolicy>('RESTORE_INVENTORY');
    const [disclosure, setDisclosure] = useState<ExperienceDisclosure>('TEAM_TOTAL');
    // 物語の手がかり（B21）。既定は表示する。切ったときだけ送る（作成後は変えられない）
    const [storyCues, setStoryCues] = useState(true);
    const cues = storyCues ? {} : { storyCues: false };
    const [busy, setBusy] = useState(false);
    const [failure, setFailure] = useState<unknown>(null);

    async function submit(event: FormEvent) {
        event.preventDefault();
        setBusy(true);
        setFailure(null);
        try {
            const created = await api.createExperience({
                perspective,
                autoPolicy: policy,
                ...cues,
            });
            await navigate(`/games/${created.gameId}/play`);
        } catch (error) {
            setFailure(error);
            setBusy(false);
        }
    }

    /** みんなで体験（B18）。部屋を作り、ロビーへ進む。観戦用の招待コードは、この応答だけが運ぶので、ロビーへ渡して示す。 */
    async function createRoom() {
        setBusy(true);
        setFailure(null);
        try {
            const created = await api.createExperience({
                mode: 'TOGETHER',
                autoPolicy: policy,
                disclosure,
                ...cues,
            });
            const room: RoomInvitation = { invitationCode: created.invitationCode ?? null };
            await navigate(`/games/${created.gameId}/lobby`, { state: room });
        } catch (error) {
            setFailure(error);
            setBusy(false);
        }
    }

    return (
        <>
            <PageHeading title="立場を選んで体験する" />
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
                <div className="field">
                    <input
                        type="checkbox"
                        id="storyCues"
                        checked={storyCues}
                        onChange={(event) => setStoryCues(event.target.checked)}
                    />
                    <label htmlFor="storyCues">その週の出来事（物語の手がかり）を表示する</label>
                </div>
                <button type="submit" disabled={busy}>
                    一人ではじめる
                </button>
            </form>
            <section aria-labelledby="together-heading">
                <h2 id="together-heading">みんなで体験する</h2>
                <p>
                    部屋を作ると、参加コードと観戦用の招待コードが出ます。参加者はそれぞれ自分の立場を選び、
                    人のいない立場は、上で選んだ進め方で自動に進みます。部屋を作った人は進行役になります。
                </p>
                <fieldset role="radiogroup" aria-labelledby="disclosure-legend">
                    <legend id="disclosure-legend">観戦の公開範囲</legend>
                    {DISCLOSURES.map((item) => (
                        <div className="field" key={item.value}>
                            <input
                                type="radio"
                                id={`disclosure-${item.value}`}
                                name="disclosure"
                                value={item.value}
                                checked={disclosure === item.value}
                                onChange={() => setDisclosure(item.value)}
                            />
                            <label htmlFor={`disclosure-${item.value}`}>
                                <strong>{item.label}</strong>
                                {WEEK_SEPARATOR}
                                {item.description}
                            </label>
                        </div>
                    ))}
                    <span className="muted">部屋を作った後は変えられません。</span>
                </fieldset>
                <button type="button" disabled={busy} onClick={() => void createRoom()}>
                    みんなで体験する部屋を作る
                </button>
            </section>
        </>
    );
}
