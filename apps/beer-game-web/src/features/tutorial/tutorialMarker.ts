/**
 * チュートリアルのゲームの目印（US7.6。B22 計画の判断項目 4）。サーバーには送らず、ブラウザのセッションの保存にゲームの ID ごとに持つ。
 * 再読み込みしても案内は続く。別のブラウザで開くと、案内のない通常の体験として表示される（計算・記録は同じ）。
 */
const keyOf = (gameId: string) => `beergame.tutorial.${gameId}`;

export function markTutorialGame(gameId: string): void {
    sessionStorage.setItem(keyOf(gameId), '1');
}

export function isTutorialGame(gameId: string): boolean {
    return sessionStorage.getItem(keyOf(gameId)) === '1';
}
