package app.tinkerspark.freezertracker.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val TRANSCRIBE_URL = "https://api.openai.com/v1/audio/transcriptions"
private const val RESPONSES_URL = "https://api.openai.com/v1/responses"

// Model ids as OpenAI's documentation named them when this was written (December 2026). If one is retired, change it here.
private const val TRANSCRIBE_MODEL = "gpt-transcribe"
private const val TIDY_MODEL = "gpt-6-luna"

private const val VOCABULARY_HINT = "Food put in a freezer, with numbers, for example: 14 butter chicken, 3 lentil soup, 2 apple crumble."
private const val TIDY_RULES = "You tidy a spoken list of food put into a freezer. Reply with one line only: the dishes " +
    "separated by commas, each written as a number in digits followed by the dish name, for example " +
    "\"14 butter chicken, 3 lentil soup\". Fix words that were clearly misheard as food names. Keep the numbers as spoken. " +
    "If no number was said for a dish, write the name alone."

/** OpenAI said no, or answered something unreadable. [message] is fit to show the owner. */
class OpenAiException(message: String) : Exception(message)

/**
 * The only code that talks to OpenAI, used only when the owner switched it on with their own [key]. It sends the
 * recording to the transcription endpoint, then the heard words to a text model to tidy them. The key is sent as a
 * header and never written to a log.
 */
class OpenAiClient(private val key: String) {
    suspend fun transcribe(audio: File): String = withContext(Dispatchers.IO) {
        val boundary = "freezer" + System.nanoTime()
        val body = ByteArrayOutputStream().apply {
            fun text(s: String) = write(s.toByteArray())
            for ((name, value) in listOf("model" to TRANSCRIBE_MODEL, "prompt" to VOCABULARY_HINT)) {
                text("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n")
            }
            text("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"dictation.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n")
            write(audio.readBytes())
            text("\r\n--$boundary--\r\n")
        }.toByteArray()
        JSONObject(post(TRANSCRIBE_URL, "multipart/form-data; boundary=$boundary", body)).getString("text").trim()
    }

    /** Cleans up [heard] so the app's own parser can read it. */
    suspend fun tidy(heard: String): String = withContext(Dispatchers.IO) {
        val request = JSONObject().put("model", TIDY_MODEL).put("instructions", TIDY_RULES).put("input", heard).put("store", false)
        val output = JSONObject(post(RESPONSES_URL, "application/json", request.toString().toByteArray())).getJSONArray("output")
        for (i in 0 until output.length()) {
            val item = output.getJSONObject(i)
            if (item.optString("type") != "message") continue
            val parts = item.getJSONArray("content")
            for (j in 0 until parts.length()) {
                val part = parts.getJSONObject(j)
                if (part.optString("type") == "output_text") return@withContext part.getString("text").trim()
            }
        }
        throw OpenAiException("OpenAI sent no text back.")
    }

    private fun post(url: String, contentType: String, body: ByteArray): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 10_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("Content-Type", contentType)
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK) return connection.inputStream.bufferedReader().use { it.readText() }
            val reason = connection.errorStream?.bufferedReader()?.use { it.readText() }
                ?.let { runCatching { JSONObject(it).getJSONObject("error").getString("message") }.getOrNull() }
            throw OpenAiException(
                if (code == HttpURLConnection.HTTP_UNAUTHORIZED) "OpenAI did not accept the key."
                else "OpenAI answered $code" + (reason?.let { ": $it" } ?: ".")
            )
        } finally {
            connection.disconnect()
        }
    }
}
