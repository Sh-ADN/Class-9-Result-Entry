package com.abutorab.resultentry.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

internal fun isSaveEntryResponseSuccessful(response: String): Boolean {
    return try {
        val trimmed = response.trim()
        if (!trimmed.startsWith("{")) return false
        val respJson = JSONObject(trimmed)
        if (respJson.has("error")) return false
        val successValue = respJson.opt("success")
        successValue is Boolean && successValue
    } catch (_: Exception) {
        false
    }
}

open class NetworkManager {
    companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val DEFAULT_READ_TIMEOUT_MS = 60_000
        const val LONG_READ_TIMEOUT_MS = 180_000
    }

    private val scriptUrl = "https://script.google.com/macros/s/AKfycbwVR0HtbBCosJVx0HomgVScJVoRoZDP-B8nPsLWjd1jRM3LL20LYxTzfuc7hxJgTmtz5A/exec"

    private fun openConnection(
        url: String,
        method: String,
        readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS
    ): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = readTimeoutMs
        if (method == "POST") {
            connection.setRequestProperty("Content-Type", "text/plain")
            connection.doOutput = true
        }
        return connection
    }

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        val raw = opt(key)
        if (raw is Number) return raw.toInt()
        if (raw is String) return raw.trim().toDoubleOrNull()?.toInt() ?: raw.trim().toIntOrNull()
        return null
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val raw = opt(key)
        if (raw is Number) return raw.toDouble()
        if (raw is String) return raw.trim().toDoubleOrNull()
        return null
    }

    private fun JSONObject.optStringSafe(key: String): String {
        if (!has(key) || isNull(key)) return ""
        return optString(key, "")
    }

    open suspend fun getRoster(section: String): List<Roster> = withContext(Dispatchers.IO) {
        val connection = openConnection(
            url = "$scriptUrl?action=getRoster&section=$section",
            method = "GET",
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText().trim()
                }
                if (response.startsWith("{")) {
                    val jsonObj = JSONObject(response)
                    if (jsonObj.has("error")) {
                        throw Exception(jsonObj.getString("error"))
                    }
                }
                val jsonArray = JSONArray(response)
                val rosterList = mutableListOf<Roster>()
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.getJSONObject(i)
                    val roll = item.optIntOrNull("roll") ?: (i + 1)
                    val name = item.optStringSafe("name")
                    val studentGroup = item.optStringSafe("group").trim()
                    rosterList.add(
                        Roster(
                            roll = roll,
                            name = name,
                            section = section,
                            studentGroup = studentGroup
                        )
                    )
                }
                rosterList
            } else {
                throw Exception("Failed to fetch roster: ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    open suspend fun getEntries(section: String): List<Entry> = withContext(Dispatchers.IO) {
        val connection = openConnection(
            url = "$scriptUrl?action=getEntries&section=$section",
            method = "GET",
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText().trim()
                }
                if (response.startsWith("{")) {
                    val jsonObj = JSONObject(response)
                    if (jsonObj.has("error")) {
                        throw Exception(jsonObj.getString("error"))
                    }
                }
                val jsonArray = JSONArray(response)
                val entryList = mutableListOf<Entry>()
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.getJSONObject(i)
                    val roll = item.optIntOrNull("roll") ?: continue
                    val totalMarks = item.optIntOrNull("totalMarks") ?: item.optIntOrNull("marks")
                    val failedCount = item.optIntOrNull("failedCount") ?: item.optIntOrNull("failed")
                    val gpa = item.optDoubleOrNull("gpa")

                    if (totalMarks != null || failedCount != null || gpa != null) {
                        entryList.add(
                            Entry(
                                roll = roll,
                                section = section,
                                totalMarks = totalMarks ?: 0,
                                failedCount = failedCount ?: 0,
                                gpa = gpa,
                                syncState = SyncState.SYNCED,
                                localUpdatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
                entryList
            } else {
                throw Exception("Failed to fetch entries: ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    open suspend fun saveEntry(entry: Entry): Boolean = withContext(Dispatchers.IO) {
        val connection = openConnection(
            url = scriptUrl,
            method = "POST",
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        try {
            val json = JSONObject().apply {
                put("action", "saveEntry")
                put("section", entry.section)
                put("roll", entry.roll)
                put("totalMarks", entry.totalMarks)
                put("failedCount", entry.failedCount)
                if (entry.gpa != null) put("gpa", entry.gpa)
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(json.toString())
                writer.flush()
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }
                isSaveEntryResponseSuccessful(response)
            } else {
                false
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun getSummary(): SummaryResponse = withContext(Dispatchers.IO) {
        val connection = openConnection(
            url = "$scriptUrl?action=getSummary",
            method = "GET",
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText().trim()
                }
                val jsonObj = JSONObject(response)
                if (jsonObj.has("error")) {
                    throw Exception(jsonObj.getString("error"))
                }
                val studentsArr = jsonObj.getJSONArray("students")
                val students = mutableListOf<SummaryStudent>()
                for (i in 0 until studentsArr.length()) {
                    val item = studentsArr.getJSONObject(i)
                    val group = item.optStringSafe("group").trim().ifEmpty { GROUP_UNASSIGNED }
                    students.add(
                        SummaryStudent(
                            oldRoll = item.getInt("oldRoll"),
                            section = item.getString("section"),
                            name = item.getString("name"),
                            totalMarks = item.getInt("totalMarks"),
                            failedCount = item.getInt("failedCount"),
                            gpa = item.optDoubleOrNull("gpa"),
                            category = normalizeSummaryCategory(item.getString("category")),
                            newRoll = item.optIntOrNull("newRoll"),
                            group = group
                        )
                    )
                }
                val countsObj = jsonObj.getJSONObject("counts")
                val counts = parseSummaryCounts(countsObj)
                SummaryResponse(students, counts)
            } else {
                throw Exception("Failed to fetch summary: ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun normalizeSummaryCategory(raw: String): String = when (raw) {
        CATEGORY_1ST_CONSIDERATION, CATEGORY_2ND_CONSIDERATION -> CATEGORY_SPECIAL_CONSIDERATION
        else -> raw
    }

    private fun parseSummaryCounts(obj: JSONObject): SummaryCounts {
        val tier1 = obj.optInt("tier1Count", 0)
        val tier2 = obj.optInt("tier2Count", 0)
        val tier3 = obj.optInt("tier3Count", 0)
        val special = if (obj.has("specialCount") && !obj.isNull("specialCount")) {
            obj.optInt("specialCount", tier1 + tier2 + tier3)
        } else {
            tier1 + tier2 + tier3
        }
        return SummaryCounts(
            meritCount = obj.optInt("meritCount", 0),
            tier1Count = tier1,
            tier2Count = tier2,
            tier3Count = tier3,
            notPassedCount = obj.optInt("notPassedCount", 0),
            passCount = obj.optInt("passCount", 0),
            totalStudents = obj.optInt("totalStudents", 0),
            specialCount = special
        )
    }

    suspend fun compileResults(): SummaryCounts = withContext(Dispatchers.IO) {
        val connection = openConnection(
            url = scriptUrl,
            method = "POST",
            readTimeoutMs = LONG_READ_TIMEOUT_MS
        )
        try {
            val json = JSONObject().apply { put("action", "compileResults") }
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(json.toString())
                writer.flush()
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }
                val jsonObj = JSONObject(response)
                if (jsonObj.has("error")) {
                    throw Exception(jsonObj.getString("error"))
                }
                parseSummaryCounts(jsonObj)
            } else {
                throw Exception("Failed to compile results: ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun generateDoc(): GenerateDocResponse = withContext(Dispatchers.IO) {
        val connection = openConnection(
            url = scriptUrl,
            method = "POST",
            readTimeoutMs = LONG_READ_TIMEOUT_MS
        )
        try {
            val json = JSONObject().apply { put("action", "generateDoc") }
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(json.toString())
                writer.flush()
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }
                val jsonObj = JSONObject(response)
                if (jsonObj.has("error")) {
                    throw Exception(jsonObj.getString("error"))
                }
                GenerateDocResponse(
                    docUrl = jsonObj.getString("docUrl"),
                    fontSize = jsonObj.optDoubleOrNull("fontSize"),
                    warning = jsonObj.optStringSafe("warning")
                )
            } else {
                throw Exception("Failed to generate doc: ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }
}
