package com.example.exerciseapp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseParserTest {
    @Test
    fun testParseExercisesFromJson() {
        val sampleJson = """
        {
            "results": [
                {
                    "id": 9,
                    "translations": [
                        {"name": "2 Handed Kettlebell Swing"}
                    ]
                },
                {
                    "id": 12,
                    "translations": []
                }
            ]
        }
        """.trimIndent()

        val results = JSONObject(sampleJson).getJSONArray("results")
        val parsed = (0 until results.length()).mapNotNull { index ->
            val exercise = results.getJSONObject(index)
            val translations = exercise.optJSONArray("translations")
            val name = translations
                ?.let { if (it.length() > 0) it.optJSONObject(0)?.optString("name") else null }
                ?.takeIf { !it.isNullOrBlank() && it != "null" }

            name ?: "Exercise ${exercise.optString("id")}"
        }

        assertEquals(listOf("2 Handed Kettlebell Swing", "Exercise 12"), parsed)
    }
}
