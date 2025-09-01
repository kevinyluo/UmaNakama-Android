package com.example.umanakama

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.apache.commons.text.similarity.LevenshteinDistance

object EventMatcher {
    private val gson = Gson()

    fun match(text: String, context: Context): String? {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return null

        val categoryLine = lines[0].lowercase()
        val eventLine = lines[1]

        val fileName = when {
            "trainee" in categoryLine -> "trainee_events.json"
            "support" in categoryLine -> "support_events.json"
            else -> return null
        }

        return try {
            val json = context.assets.open(fileName).bufferedReader().use { it.readText() }
            val mapType = object : TypeToken<Map<String, Map<String, String>>>() {}.type
            val events: Map<String, Map<String, String>> = gson.fromJson(json, mapType)

            val matchedKey = findClosestEventName(eventLine, events.keys, 0.7)
            val result = matchedKey?.let { eventName ->
                buildString {
                    appendLine(eventName)  // Add event name as title
                    events[eventName]?.forEach { (k, v) ->
                        appendLine("$k: $v")
                    }
                }
            }

            result
        } catch (e: Exception) {
            Log.e("UMA_DEBUG", "Failed to match event: ${e.message}")
            null
        }
    }

    fun findClosestEventName(
        input: String,
        keys: Set<String>,
        threshold: Double
    ): String? {
        val dist = LevenshteinDistance()
        return keys
            .map { it to similarityScore(it, input, dist) }
            .filter { it.second >= threshold }
            .maxByOrNull { it.second }
            ?.first
    }

    fun stripSpecialCharacters(input: String): String {
        return input.replace(Regex("[^A-Za-z0-9 ]"), "").lowercase().trim()
    }

    private fun similarityScore(a: String, b: String, dist: LevenshteinDistance): Double {
        val distance = dist.apply(a.lowercase(), b.lowercase())
        val maxLen = maxOf(a.length, b.length).coerceAtLeast(1)
        return 1.0 - (distance.toDouble() / maxLen)
    }
}
