package app.mido.google

import app.mido.data.RemoteTask
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

/** The small part of the Google Tasks REST API that Mido uses. Plain HTTP, no extra libraries. */
class GoogleTasksApi(private val accessToken: String) {
    class AuthExpired : IOException("Google sign-in expired")

    data class TaskList(val id: String, val title: String)

    fun lists(): List<TaskList> {
        val json = get("https://tasks.googleapis.com/tasks/v1/users/@me/lists?maxResults=100")
        val items = json.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).map { items.getJSONObject(it) }.map { TaskList(it.getString("id"), it.optString("title")) }
    }

    /** Every task in the list, including finished ones, so a task finished on the desktop shows up as finished. */
    fun tasks(listId: String): List<RemoteTask> {
        val out = mutableListOf<RemoteTask>()
        var page: String? = null
        do {
            val url = "https://tasks.googleapis.com/tasks/v1/lists/${enc(listId)}/tasks" +
                "?maxResults=100&showCompleted=true&showHidden=true&showDeleted=false" +
                (page?.let { "&pageToken=${enc(it)}" } ?: "")
            val json = get(url)
            val items = json.optJSONArray("items") ?: JSONArray()
            for (i in 0 until items.length()) out += parse(listId, items.getJSONObject(i))
            page = json.optString("nextPageToken").takeIf { it.isNotEmpty() }
        } while (page != null)
        return out
    }

    /** Marks a task finished (or open again). */
    fun setCompleted(listId: String, taskId: String, completed: Boolean) {
        val body = JSONObject().put("status", if (completed) "completed" else "needsAction")
        if (!completed) body.put("completed", JSONObject.NULL)
        send("PATCH", "https://tasks.googleapis.com/tasks/v1/lists/${enc(listId)}/tasks/${enc(taskId)}", body)
    }

    private fun parse(listId: String, o: JSONObject): RemoteTask = RemoteTask(
        id = o.getString("id"),
        listId = listId,
        title = o.optString("title").trim(),
        notes = o.optString("notes"),
        // Google sends "2026-11-25T00:00:00.000Z": only the date matters.
        dueDate = o.optString("due").takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() },
        completed = o.optString("status") == "completed",
        updated = o.optString("updated"),
    )

    private fun get(url: String): JSONObject = JSONObject(request("GET", url, null))

    private fun send(method: String, url: String, body: JSONObject) {
        request(method, url, body.toString())
    }

    private fun request(method: String, url: String, body: String?): String {
        // HttpURLConnection has no PATCH, so tunnel it through POST.
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            conn.setRequestProperty("Authorization", "Bearer $accessToken")
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            if (code == 401) throw AuthExpired()
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("Google Tasks error $code: ${text.take(200)}")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
