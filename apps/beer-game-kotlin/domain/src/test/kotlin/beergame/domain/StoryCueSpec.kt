package beergame.domain

import arrow.core.left
import arrow.core.right
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private val scenario: GameSettings = ExperienceScenario.settings(ScenarioId.LOVERS_BEER)

private fun cueOf(
    role: Role,
    week: Int,
): StoryCueId? = ExperienceScenario.storyCue(ScenarioId.LOVERS_BEER, role, w(week))?.id

private fun experienceCommand(storyCues: Boolean = true): CreateExperience =
    CreateExperience(
        actor = anonymousActor,
        at = t0,
        gameId = gid,
        joinCode = joinCode,
        participantId = pid(1),
        perspective = Role.RETAILER,
        autoPolicy = AutoPlayerPolicy.PassThrough,
        retentionDays = retention,
        facilitatorCredentialExpiresAt = facilitatorExpiry,
        participantCredentialExpiresAt = credentialExpiry,
        storyCues = storyCues,
    )

private fun createdSettings(command: CreateExperience): GameSettings {
    val created =
        createExperience(GameState.NotCreated, SessionState.NotStarted, command)
            .valid("体験の作成")
            .game
            .first()
    return (created as GameEvent.GameCreated).settings
}

class StoryCueSpec :
    FunSpec({
        context("[US7.3/AC7.3.1] 物語の手がかりは、その立場のその週にだけある") {
            test("小売業者（小売店）の第 4 週は、来店客の話") {
                cueOf(Role.RETAILER, 4) shouldBe StoryCueId.RETAILER_WEEK_4
            }
            test("卸売業者（二次卸）の第 6 週は、業界紙の話") {
                cueOf(Role.WHOLESALER, 6) shouldBe StoryCueId.WHOLESALER_WEEK_6
            }
            test("それ以外の立場と週には無い（一次卸とビール工場には、どの週にも無い）") {
                checkAll(Arb.enum<Role>(), Arb.int(1..24)) { role, week ->
                    val expected =
                        when (role to week) {
                            Role.RETAILER to 4 -> StoryCueId.RETAILER_WEEK_4
                            Role.WHOLESALER to 6 -> StoryCueId.WHOLESALER_WEEK_6
                            else -> null
                        }
                    cueOf(role, week) shouldBe expected
                }
            }
            test("手がかりの一覧は、識別子と立場と週だけを持つ（数量を運ばない）") {
                ExperienceScenario.storyCues(ScenarioId.LOVERS_BEER) shouldBe
                    listOf(
                        StoryCue(StoryCueId.RETAILER_WEEK_4, Role.RETAILER, w(4)),
                        StoryCue(StoryCueId.WHOLESALER_WEEK_6, Role.WHOLESALER, w(6)),
                    )
            }
        }

        context("[US7.3/AC7.3.3] 手がかりの有無は、作成時の設定で決まる") {
            test("既定は表示する（設定に false を書かない）") {
                createdSettings(experienceCommand()).showsStoryCues() shouldBe true
                scenario.showsStoryCues() shouldBe true
            }
            test("切って作ると、設定に残り、表示しない") {
                val settings = createdSettings(experienceCommand(storyCues = false))
                settings.storyCues shouldBe false
                settings.showsStoryCues() shouldBe false
            }
            test("体験でないゲームには、手がかりは無い") {
                GameSettings.kit(2, listOf(4, 4)).valid("キット").showsStoryCues() shouldBe false
            }
        }

        context("[US7.3/AC7.3.4] 判断メモは、前後の空白を除いて 140 文字以内の任意の文") {
            test("前後の空白を除いて受け付ける") {
                DecisionNote.of("  様子を見る \n") shouldBe DecisionNote.of("様子を見る")
                DecisionNote.of("様子を見る").map { it?.value } shouldBe "様子を見る".right()
            }
            test("空や空白だけは、メモ無し（null）") {
                DecisionNote.of(null) shouldBe null.right()
                DecisionNote.of("") shouldBe null.right()
                DecisionNote.of("   ") shouldBe null.right()
            }
            test("140 文字までは受け付け、141 文字は長さを添えて拒否する（コードポイントで数える）") {
                DecisionNote.of("考".repeat(140)).map { it?.value?.length } shouldBe 140.right()
                DecisionNote.of("考".repeat(141)) shouldBe ValidationError.DecisionNoteTooLong(141).left()
                DecisionNote.of("🍺".repeat(140)).isRight() shouldBe true
                DecisionNote.of("🍺".repeat(141)) shouldBe ValidationError.DecisionNoteTooLong(141).left()
            }
            test("性質: 受け付けたメモは空でなく、140 文字以内で、前後に空白が無い") {
                checkAll(Arb.string(0..200)) { raw ->
                    DecisionNote.of(raw).onRight { note ->
                        if (note != null) {
                            val text = note.value
                            (text.isNotEmpty() && text == text.trim()) shouldBe true
                            (text.codePointCount(0, text.length) <= DecisionNote.MAX_LENGTH) shouldBe true
                        }
                    }
                }
            }
            test("体験シナリオのゲームにだけ付けられる（体験でないゲームは、項目の誤りとして拒否する）") {
                val note = DecisionNote.of("様子を見る").valid("メモ")
                decisionNoteFor(scenario, note) shouldBe note.right()
                val kit = GameSettings.kit(2, listOf(4, 4)).valid("キット")
                decisionNoteFor(kit, note) shouldBe ValidationError.DecisionNoteNotAllowed.left()
                decisionNoteFor(kit, null) shouldBe null.right()
            }
        }
    })
