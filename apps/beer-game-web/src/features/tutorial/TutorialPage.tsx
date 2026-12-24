import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useApi } from '../../api/ApiContext';
import { ErrorNotice } from '../../components/ErrorNotice';
import { PageHeading } from '../../components/PageHeading';
import { markTutorialGame } from './tutorialMarker';
import { INTRO_STEPS } from './tutorialSteps';

/**
 * S16 チュートリアルの導入（US7.6。B22）。第 3 章の流れに沿って 4 枚を順に示し、最後に小売業者として一人で体験を始める。
 * 立場は小売業者に固定し、ほかの立場は「在庫を戻す」、手がかりは有効（既定）にする（B22 計画の判断項目 3）。
 */
export function TutorialPage() {
    const api = useApi();
    const navigate = useNavigate();
    const [index, setIndex] = useState(0);
    const [busy, setBusy] = useState(false);
    const [failure, setFailure] = useState<unknown>(null);
    const last = index === INTRO_STEPS.length - 1;

    async function start() {
        setBusy(true);
        setFailure(null);
        try {
            const created = await api.createExperience({
                perspective: 'RETAILER',
                autoPolicy: 'RESTORE_INVENTORY',
            });
            markTutorialGame(created.gameId);
            await navigate(`/games/${created.gameId}/play`);
        } catch (error) {
            setFailure(error);
            setBusy(false);
        }
    }

    return (
        <>
            <PageHeading title="チュートリアル" />
            <p>
                『学習する組織』第 3
                章「システムの呪縛か、私たち自身の考え方の呪縛か？」をたどります。
            </p>
            {INTRO_STEPS.map((step, i) =>
                i === index ? (
                    <section key={step.title} aria-labelledby="tutorial-step-heading">
                        <p className="muted">{`導入 ${index + 1} / ${INTRO_STEPS.length}`}</p>
                        <h2 id="tutorial-step-heading">{step.title}</h2>
                        {step.paragraphs.map((paragraph) => (
                            <p key={paragraph}>{paragraph}</p>
                        ))}
                    </section>
                ) : null,
            )}
            {failure ? <ErrorNotice error={failure} /> : null}
            <div className="actions">
                {index > 0 ? (
                    <button type="button" disabled={busy} onClick={() => setIndex(index - 1)}>
                        戻る
                    </button>
                ) : null}
                {last ? (
                    <button type="button" disabled={busy} onClick={() => void start()}>
                        小売業者としてはじめる
                    </button>
                ) : (
                    <button type="button" onClick={() => setIndex(index + 1)}>
                        次へ
                    </button>
                )}
            </div>
        </>
    );
}
