package com.example.feature.home.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val SERVER_URL = "https://chatbot-server.example.com"
private const val API_KEY = ""

/** Cigarettes logged on one local day. [tracked] is false for future days and days before tracking started. */
data class DayCount(
    val date: LocalDate,
    val cigarettes: Int,
    val tracked: Boolean,
)

data class ProgressStats(
    val moneySaved: Double,
    val cigarettesAvoided: Int,
    val lifeRegainedMinutes: Int,
    val minutesSinceLastCigarette: Int?,
)

data class HomeSummary(
    val today: LocalDate,
    val week: List<DayCount>,   // Sunday to Saturday of the current week
    val streak: Int,
    val soberCoins: Int,
    val progress: ProgressStats,
)

class HomeApiException(
    val statusCode: Int,
    detail: String,
) : IOException("Home API error ($statusCode): $detail")

/**
 * Home screen data. The server reads Supabase (users, sensor_data) for us,
 * so the app only needs the user's sign-in token.
 */
object HomeApi {

    suspend fun getSummary(token: String): HomeSummary =
        parse(request("GET", "/home/summary", token))

    /** "I smoked": logs one cigarette now and returns the updated summary. */
    suspend fun logCigarette(token: String): HomeSummary =
        parse(request("POST", "/home/smoke-log", token, "{}"))

    private fun parse(text: String): HomeSummary {
        val json = JSONObject(text)
        val week = json.getJSONArray("week")
        val progress = json.getJSONObject("progress")
        return HomeSummary(
            today = LocalDate.parse(json.getString("today")),
            week = (0 until week.length()).map { i ->
                val day = week.getJSONObject(i)
                DayCount(
                    date = LocalDate.parse(day.getString("date")),
                    cigarettes = day.getInt("cigarettes"),
                    tracked = day.getBoolean("tracked"),
                )
            },
            streak = json.getInt("streak"),
            soberCoins = json.getInt("sober_coins"),
            progress = ProgressStats(
                moneySaved = progress.getDouble("money_saved"),
                cigarettesAvoided = progress.getInt("cigarettes_avoided"),
                lifeRegainedMinutes = progress.getInt("life_regained_minutes"),
                minutesSinceLastCigarette = if (progress.isNull("minutes_since_last_cigarette")) {
                    null
                } else {
                    progress.getInt("minutes_since_last_cigarette")
                },
            ),
        )
    }

    /** Phone's UTC offset in minutes, so the server splits days at local midnight. */
    private fun tzOffsetMinutes(): Int =
        ZoneId.systemDefault().rules.getOffset(Instant.now()).totalSeconds / 60

    private suspend fun request(method: String, path: String, token: String, body: String? = null): String =
        withContext(Dispatchers.IO) {
            val url = URL("$SERVER_URL$path?tz_offset=${tzOffsetMinutes()}")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 10_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("X-API-Key", API_KEY)
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    val error = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val detail = runCatching { JSONObject(error).optString("detail") }.getOrNull()
                    throw HomeApiException(code, detail?.ifEmpty { null } ?: error)
                }
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
}
