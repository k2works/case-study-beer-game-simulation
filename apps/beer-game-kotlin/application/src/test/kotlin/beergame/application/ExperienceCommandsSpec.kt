package beergame.application

import beergame.domain.Actor
import beergame.domain.AutoPlayerPolicy
import beergame.domain.GameError
import beergame.domain.GameEvent
import beergame.domain.Role
import beergame.domain.SessionEvent
import beergame.domain.StreamType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import java.time.Duration

private val RETAILER_RESTORE =
    CreateExperienceInput(Role.RETAILER, AutoPlayerPolicy.RestoreInventory.DEFAULT, retentionDays = 90)

/** US7.1 の一人で体験の作成（game と session の 2 ストリーム）。業務ルールそのものは domain の試験が持つ。 */
class ExperienceCommandsSpec :
    FunSpec({
        test("[US7.1/AC7.1.1] Given 小売業者の立場 When 一人で体験を始める Then game と session に一度に追記し、開始済みになる") {
            val world = World()

            val outcome = world.ports.createExperience(RETAILER_RESTORE, meta("exp-1")).ok()

            world.store.payloads<GameEvent.GameStarted>(outcome.gameId, StreamType.GAME).size shouldBe 1
            world.store.payloads<SessionEvent.SessionStarted>(outcome.gameId, StreamType.SESSION).size shouldBe 1
            val auto = world.store.payloads<GameEvent.AutoPlayerAssigned>(outcome.gameId, StreamType.GAME)
            auto.map { it.role } shouldContainExactlyInAnyOrder listOf(Role.WHOLESALER, Role.DISTRIBUTOR, Role.FACTORY)
            checkNotNull(outcome.versions.game)
            checkNotNull(outcome.versions.session)
        }

        test("[US7.1/AC7.1.2] Given 体験の作成 When 資格を発行する Then 体験者のセッションと復帰資格、進行役の復帰資格を、別のダイジェストで保存する") {
            val world = World()

            val outcome = world.ports.createExperience(RETAILER_RESTORE, meta("exp-1")).ok()
            val player = checkNotNull(outcome.issued)
            val facilitator = checkNotNull(outcome.facilitatorRecovery)

            player.kind shouldBe CredentialKind.PARTICIPANT_RECOVERY
            checkNotNull(outcome.recovery).kind shouldBe CredentialKind.PARTICIPANT_RECOVERY
            facilitator.kind shouldBe CredentialKind.FACILITATOR
            facilitator.actor shouldBe Actor.Facilitator(outcome.gameId).toRef()
            val facilitatorRow =
                world.store.credentials.getValue(
                    CredentialDigest.of(CREDENTIAL_KEY_V1, facilitator.raw),
                )
            facilitatorRow.subjectId shouldBe outcome.gameId.value
            facilitatorRow.expiresAt shouldBe T0.plus(Duration.ofDays(90))
            world.store.credentials.size shouldBe 2
            world.store.browserSessions.size shouldBe 1
            world.store.displayNames.values
                .single() shouldBe EXPERIENCE_PLAYER_NAME
        }

        test("[US7.1/AC7.1.1] Given 体験の作成 When 同じキーで再送する Then ゲームは 1 つのままで、同じ応答（同じ資格）を返す") {
            val world = World()

            val first = world.ports.createExperience(RETAILER_RESTORE, meta("exp-1")).ok()
            val second = world.ports.createExperience(RETAILER_RESTORE, meta("exp-1")).ok()

            second shouldBe first
            world.store.streams.keys
                .filter { it.second == StreamType.GAME }
                .size shouldBe 1
        }

        test("[US7.1/AC7.1.3] Given 立場が一次卸 When 一人で体験を始める Then 何も追記せず、役割が選べない誤り") {
            val world = World()

            val failure =
                world.ports.createExperience(
                    RETAILER_RESTORE.copy(perspective = Role.DISTRIBUTOR),
                    meta("exp-1"),
                )

            failure.domainCode() shouldBe GameError.RoleNotPlayableInScenario(Role.DISTRIBUTOR).code
            world.store.streams.keys
                .shouldBeEmpty()
        }

        test("[ADR-004・US7.1] Given 進行役の復帰資格を運ぶ応答 When 保存用の本文へ符号化し、復元する Then 同じ応答に戻る") {
            val world = World()
            val outcome = world.ports.createExperience(RETAILER_RESTORE, meta("exp-1")).ok()

            OutcomeCodec.decode(OutcomeCodec.encode(outcome)).ok() shouldBe outcome
        }
    })
