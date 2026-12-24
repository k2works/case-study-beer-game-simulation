import { useId, useState } from 'react';
import { useApi } from '../../api/ApiContext';
import type { Role } from '../../api/types';
import { Dialog } from '../../components/Dialog';
import { ErrorNotice } from '../../components/ErrorNotice';
import { EXPERIENCE_ROLE_LABELS, ROLE_ORDER } from '../../labels';

/**
 * 進行役のコンソールの、戻らない参加者の立場を自動に切り替える操作（みんなで体験。AC7.2.6。B18）。
 * 人の立場（自動でない立場）ごとにボタンを出し、取り消せないことを確かめてから切り替える。最後の人の立場の拒否は API が返す。
 */
export function AutoSwitchPanel({
    sessionId,
    week,
    autoRoles,
    onSwitched,
}: {
    sessionId: string;
    week: number;
    autoRoles: Partial<Record<Role, unknown>>;
    onSwitched: () => Promise<void>;
}) {
    const api = useApi();
    const [target, setTarget] = useState<Role | null>(null);
    const [busy, setBusy] = useState(false);
    const [failure, setFailure] = useState<unknown>(null);
    const headingId = useId();
    const titleId = useId();
    const humans = ROLE_ORDER.filter((role) => !(role in autoRoles));

    async function switchToAuto(role: Role) {
        setTarget(null);
        setBusy(true);
        setFailure(null);
        try {
            await api.switchRoleToAuto(sessionId, role);
            await onSwitched();
        } catch (error) {
            setFailure(error);
        } finally {
            setBusy(false);
        }
    }

    return (
        <section aria-labelledby={headingId}>
            <h2 id={headingId}>戻らない参加者の立場</h2>
            <p className="muted">
                参加者が戻らないときは、その立場をこの週から自動で進められます。切り替えた週は、結果の出力に残ります。
            </p>
            {failure ? <ErrorNotice error={failure} /> : null}
            {humans.map((role) => (
                <button key={role} type="button" disabled={busy} onClick={() => setTarget(role)}>
                    {`${EXPERIENCE_ROLE_LABELS[role]}を自動に切り替える`}
                </button>
            ))}
            {target !== null ? (
                <Dialog labelledBy={titleId} onClose={() => setTarget(null)}>
                    <h2 id={titleId} tabIndex={-1}>
                        自動への切り替え
                    </h2>
                    <p>{`${EXPERIENCE_ROLE_LABELS[target]}を、第 ${week} 週から自動で進めます。元に戻せません。`}</p>
                    <div className="actions">
                        <button type="button" onClick={() => setTarget(null)}>
                            戻って確認
                        </button>
                        <button type="button" onClick={() => void switchToAuto(target)}>
                            切り替える
                        </button>
                    </div>
                </Dialog>
            ) : null}
        </section>
    );
}
