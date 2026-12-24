import { useState, type FormEvent } from 'react';
import { useApi } from '../../api/ApiContext';
import type { Perspective, Role } from '../../api/types';
import { ErrorNotice } from '../../components/ErrorNotice';
import { EXPERIENCE_ROLE_LABELS } from '../../labels';

/** 参加者が選べる立場（D12。一次卸はいつも自動の中継なので選べない）。 */
const CHOICES: readonly Perspective[] = ['RETAILER', 'WHOLESALER', 'FACTORY'];

/**
 * みんなで体験の準備中に、参加者が自分の立場を選ぶ（S13 の準備中。AC7.2.1）。選び直せる（同じ立場を選んだ人とは共同担当になる）。
 * 選んだ後の表示は、親の画面が取り直した状態（[current]）で示す。
 */
export function RoleChoice({
    gameId,
    current,
    onChosen,
}: {
    gameId: string;
    current: Role | undefined;
    onChosen: () => Promise<void>;
}) {
    const api = useApi();
    const [choice, setChoice] = useState<Perspective>(
        current === 'WHOLESALER' || current === 'FACTORY' ? current : 'RETAILER',
    );
    const [busy, setBusy] = useState(false);
    const [failure, setFailure] = useState<unknown>(null);

    async function submit(event: FormEvent) {
        event.preventDefault();
        setBusy(true);
        setFailure(null);
        try {
            await api.chooseRole(gameId, choice);
            await onChosen();
        } catch (error) {
            setFailure(error);
        } finally {
            setBusy(false);
        }
    }

    return (
        <section aria-labelledby="role-choice-heading">
            <h2 id="role-choice-heading">立場</h2>
            {current !== undefined ? (
                <p role="status">{`選んだ立場: ${EXPERIENCE_ROLE_LABELS[current]}（作成者の開始を待っています）`}</p>
            ) : null}
            {failure ? <ErrorNotice error={failure} /> : null}
            <form onSubmit={submit} noValidate>
                <fieldset role="radiogroup" aria-labelledby="role-choice-legend">
                    <legend id="role-choice-legend">立場を選ぶ</legend>
                    {CHOICES.map((value) => (
                        <div className="field" key={value}>
                            <input
                                type="radio"
                                id={`role-choice-${value}`}
                                name="role-choice"
                                value={value}
                                checked={choice === value}
                                onChange={() => setChoice(value)}
                            />
                            <label htmlFor={`role-choice-${value}`}>
                                {EXPERIENCE_ROLE_LABELS[value]}
                            </label>
                        </div>
                    ))}
                </fieldset>
                <p className="muted">一次卸は、いつも自動で受注と同じ数を発注します。</p>
                <button type="submit" disabled={busy}>
                    この立場で参加する
                </button>
            </form>
        </section>
    );
}
