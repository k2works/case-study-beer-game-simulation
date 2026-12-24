package beergame.http

import beergame.application.Amplification
import beergame.application.DecisionNoteEntry
import beergame.application.ExperienceReview
import beergame.application.WeekDemand
import beergame.domain.BookReference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 振り返りの応答のうち、体験の振り返り（`experience`）の本文。項目名は contracts/openapi.yaml の `ExperienceReview`。
 * QueryResponses.kt が関数の数の上限に達したため、B20 で分けた。
 */

/** 体験の振り返り（B20。体験シナリオのゲームだけ）。需要・増幅の倍率・書籍の参考値。 */
internal fun experienceReviewJson(experience: ExperienceReview): JsonObject =
    buildJsonObject {
        put("scenario", experience.scenario.name)
        put("demand", JsonArray(experience.demand.map(::weekDemandJson)))
        put("amplification", JsonArray(experience.amplification.map(::amplificationJson)))
        put("bookReferences", JsonArray(experience.bookReferences.map(::bookReferenceJson)))
        put("notes", JsonArray(experience.notes.map(::decisionNoteJson)))
    }

/** 判断メモ（AC7.5.4。B21）。記入者は出さない。 */
private fun decisionNoteJson(entry: DecisionNoteEntry): JsonObject =
    buildJsonObject {
        put("role", entry.role.name)
        put("week", entry.week)
        put("note", entry.note)
    }

private fun weekDemandJson(demand: WeekDemand): JsonObject =
    buildJsonObject {
        put("week", demand.week)
        put("quantity", demand.quantity)
    }

private fun amplificationJson(amplification: Amplification): JsonObject =
    buildJsonObject {
        put("role", amplification.role.name)
        put("maxOrder", amplification.maxOrder)
        put("ratio", amplification.ratio?.let(::JsonPrimitive) ?: JsonNull)
    }

private fun bookReferenceJson(reference: BookReference): JsonObject =
    buildJsonObject {
        put("role", reference.role.name)
        put("week", reference.week)
        put("inventory", reference.inventory)
    }
