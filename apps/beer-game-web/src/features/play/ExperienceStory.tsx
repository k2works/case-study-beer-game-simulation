import type { StoryCueId } from '../../api/types';
import { STORY_CUE_TEXTS } from './storyCues';

/** 判断メモの上限（コードポイントの数。domain の `DecisionNote`）。 */
export const NOTE_MAX_LENGTH = 140;

/** 文字数（コードポイントの数。サロゲートペアを 1 文字に数える）。前後の空白は数えない（サーバーと同じ）。 */
export const noteLength = (text: string): number => [...text.trim()].length;

/**
 * S13 の「今週の出来事」（AC7.3.1。B21）。見出しつきの領域にし、`aria-live` にしない（毎週の通知で騒がしくしないため）。
 */
export function StoryCueRegion({ id }: { id: StoryCueId }) {
    return (
        <section aria-labelledby="story-cue-heading" className="notice">
            <h2 id="story-cue-heading">今週の出来事</h2>
            <p>{STORY_CUE_TEXTS[id]}</p>
        </section>
    );
}

/** S13 の判断メモの欄（AC7.3.4。B21）。任意。終了まで他の人に見えないことと、残りの文字数を示す。 */
export function DecisionNoteField({
    value,
    error,
    disabled,
    onChange,
}: {
    value: string;
    error: string | null;
    disabled: boolean;
    onChange: (value: string) => void;
}) {
    const remaining = NOTE_MAX_LENGTH - noteLength(value);
    return (
        <div className="field">
            <label htmlFor="note">判断メモ（任意、140 文字）</label>
            <textarea
                id="note"
                rows={2}
                value={value}
                disabled={disabled}
                onChange={(event) => onChange(event.target.value)}
                aria-invalid={error ? true : undefined}
                aria-describedby={error ? 'note-hint note-error' : 'note-hint'}
            />
            <span id="note-hint" className="muted">
                終了まで他の人には見えません。終了後の振り返りで読めます。
                <span>{`残り ${Math.max(remaining, 0)} 文字`}</span>
            </span>
            {error ? (
                <p id="note-error" className="field-error">
                    {error}
                </p>
            ) : null}
        </div>
    );
}
