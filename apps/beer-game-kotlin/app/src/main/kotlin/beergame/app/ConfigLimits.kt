package beergame.app

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import beergame.http.HttpSettings

/** 期限と上限の設定（数の範囲だけを検査する）。`ServerConfig.load` の長さと ServerConfig.kt の関数の数が上限に達したため、B20 で分けた。 */
internal class ConfigLimits(
    val sessionTtlHours: Int,
    val participantCredentialTtlDays: Int,
    val attemptMaxFailures: Int,
    val attemptWindowSeconds: Int,
    val rateLimitPerMinute: Int,
)

internal fun readLimits(variables: Map<String, String>): Either<List<ConfigError>, ConfigLimits> {
    val sessionTtl =
        readInt(
            variables,
            "SESSION_TTL_HOURS",
            ServerConfig.DEFAULT_SESSION_TTL_HOURS,
            1..ServerConfig.MAX_SESSION_TTL_HOURS,
        )
    val participantTtl =
        readInt(
            variables,
            "PARTICIPANT_CREDENTIAL_TTL_DAYS",
            ServerConfig.DEFAULT_PARTICIPANT_CREDENTIAL_TTL_DAYS,
            1..ServerConfig.MAX_PARTICIPANT_CREDENTIAL_TTL_DAYS,
        )
    val attemptMax =
        readInt(
            variables,
            "ATTEMPT_MAX_FAILURES",
            ServerConfig.DEFAULT_ATTEMPT_MAX_FAILURES,
            1..ServerConfig.MAX_ATTEMPT_MAX_FAILURES,
        )
    val attemptWindow =
        readInt(
            variables,
            "ATTEMPT_WINDOW_SECONDS",
            ServerConfig.DEFAULT_ATTEMPT_WINDOW_SECONDS,
            1..ServerConfig.MAX_ATTEMPT_WINDOW_SECONDS,
        )
    val rateLimit =
        readInt(variables, "RATE_LIMIT_PER_MINUTE", HttpSettings.DEFAULT_RATE_LIMIT_PER_MINUTE, 1..Int.MAX_VALUE)
    val errors =
        sessionTtl.leftOrEmpty() + participantTtl.leftOrEmpty() + attemptMax.leftOrEmpty() +
            attemptWindow.leftOrEmpty() + rateLimit.leftOrEmpty()
    return if (errors.isNotEmpty()) {
        errors.left()
    } else {
        ConfigLimits(
            sessionTtl.orFail(),
            participantTtl.orFail(),
            attemptMax.orFail(),
            attemptWindow.orFail(),
            rateLimit.orFail(),
        ).right()
    }
}
