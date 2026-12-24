import { useId, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { useApi } from '../../api/ApiContext';
import type { Lobby, Role } from '../../api/types';
import { Dialog } from '../../components/Dialog';
import { ErrorNotice } from '../../components/ErrorNotice';
import { PageHeading } from '../../components/PageHeading';
import { EXPERIENCE_ROLE_LABELS, ROLE_ORDER } from '../../labels';
import { InvitationsPanel } from './InvitationsPanel';
import { nameOf } from './LobbyTables';

/** 部屋の作成（S12）からロビーへ渡す、観戦用の招待コード。作成の応答だけが運ぶので、ここで一度だけ示す。 */
export interface RoomInvitation {
    invitationCode: string | null;
}

/** 体験では、一次卸はいつも自動の中継（D12）。人が選べる立場は、ほかの 3 つ。 */
const RELAY_ROLE: Role = 'DISTRIBUTOR';
const RELAY_TEXT = '一次卸はいつも自動（中継）です。';

const autoStartText = (vacant: readonly Role[]) =>
    vacant.length === 0
        ? `すべての立場に人がいます。${RELAY_TEXT}`
        : `${vacant.map((role) => EXPERIENCE_ROLE_LABELS[role]).join('、')}は自動で進めます。${RELAY_TEXT}`;

/**
 * S04 体験のロビー（みんなで体験。B18）。進行役（部屋の作成者）が、参加コードと観戦用の招待を配り、立場ごとの参加者を見て、
 * 人のいない立場を自動で進めることを確かめてから開始する。立場は参加者が自分で選ぶので、割り当ての操作は出さない。
 */
export function ExperienceLobby({
    gameId,
    lobby,
    onLobby,
}: {
    gameId: string;
    lobby: Lobby;
    onLobby: (lobby: Lobby) => void;
}) {
    const api = useApi();
    const navigate = useNavigate();
    const location = useLocation();
    const invitation = (location.state as RoomInvitation | null)?.invitationCode ?? null;
    const [confirming, setConfirming] = useState(false);
    const [busy, setBusy] = useState(false);
    const [failure, setFailure] = useState<unknown>(null);
    const titleId = useId();

    const active = lobby.participants.filter((p) => p.replaced !== true);
    const holders = (role: Role) => active.filter((p) => p.role === role);
    const playable = ROLE_ORDER.filter((role) => role !== RELAY_ROLE);
    const vacant = playable.filter((role) => holders(role).length === 0);
    const undecided = active.filter((p) => p.role === null);
    const canStart = vacant.length < playable.length;

    async function start() {
        setBusy(true);
        setFailure(null);
        setConfirming(false);
        try {
            await api.startGame(gameId);
            await navigate(`/games/${gameId}/console`);
        } catch (error) {
            setFailure(error);
            setBusy(false);
        }
    }

    return (
        <>
            <PageHeading title="みんなで体験するロビー" />
            {failure ? <ErrorNotice error={failure} /> : null}
            <p>
                参加コード: <strong>{lobby.joinCode}</strong>
            </p>
            <p className="muted">参加者は、参加の画面でこのコードを入れ、自分の立場を選びます。</p>
            {invitation !== null ? (
                <>
                    <p>
                        観戦用の招待コード: <strong>{invitation}</strong>
                    </p>
                    <p className="muted">
                        このコードは今だけ表示します。観戦する人に伝えてください。
                    </p>
                </>
            ) : null}

            <table>
                <caption>立場ごとの参加者</caption>
                <thead>
                    <tr>
                        <th scope="col">立場</th>
                        <th scope="col">参加者</th>
                    </tr>
                </thead>
                <tbody>
                    {ROLE_ORDER.map((role) => {
                        const names = holders(role).map(nameOf).join('、');
                        const text =
                            role === RELAY_ROLE
                                ? '自動（中継）'
                                : names === ''
                                  ? 'まだいません（開始すると自動）'
                                  : names;
                        return (
                            <tr key={role}>
                                <th scope="row">{EXPERIENCE_ROLE_LABELS[role]}</th>
                                <td>{text}</td>
                            </tr>
                        );
                    })}
                </tbody>
            </table>
            {undecided.length > 0 ? (
                <p>{`立場を選んでいない参加者: ${undecided.map(nameOf).join('、')}`}</p>
            ) : null}

            <InvitationsPanel gameId={gameId} lobby={lobby} onLobby={onLobby} />

            {canStart ? null : <p>参加者が立場を選ぶと、はじめられます。</p>}
            <button type="button" disabled={busy || !canStart} onClick={() => setConfirming(true)}>
                はじめる
            </button>

            {confirming ? (
                <Dialog labelledBy={titleId} onClose={() => setConfirming(false)}>
                    <h2 id={titleId} tabIndex={-1}>
                        体験をはじめる
                    </h2>
                    <p>{autoStartText(vacant)}</p>
                    <div className="actions">
                        <button type="button" onClick={() => setConfirming(false)}>
                            戻って確認
                        </button>
                        <button type="button" onClick={() => void start()}>
                            開始する
                        </button>
                    </div>
                </Dialog>
            ) : null}
        </>
    );
}
