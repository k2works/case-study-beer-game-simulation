/**
 * 共有の契約の操作のうち、TS 版にまだ実装していないもの（operationId）。
 *
 * 契約へ合わせる作業（docs/development/beer-game-ts/api_alignment_plan.md）の進捗を、ここに持つ。
 * 操作を `/api/v1` に実装したら、この一覧から**消す**（消し忘れると、operations.test.ts が失敗して教える）。
 * 一覧が空になれば、契約の全操作を実装したことになる。
 */
export const PENDING_OPERATIONS: ReadonlySet<string> = new Set([
  // B17（Kotlin 版）の一人で体験。TS 版は未実装（CI の e2e は @US7.1 を除外している。消すときは .github/workflows/beer-game-ts.yml の除外も消す）
  'createExperience',
  // B18（Kotlin 版）のみんなで体験。TS 版は未実装（CI の e2e は @US7.2 も除外している）
  'chooseRole',
  'switchRoleToAuto',
]);
