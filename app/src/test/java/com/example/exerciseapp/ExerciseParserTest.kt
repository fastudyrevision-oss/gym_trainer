package com.example.exerciseapp

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExerciseParserTest {
    @Test
    fun testParseWgerJson() {
        val sampleJson = """
        {
            "results": [
                {
                    "id": 12,
                    "category": {"id": 9, "name": "Legs"},
                    "translations": [
                        {"language": 2, "name": "Seated Hip Adduction", "description": "<ol><li>Sit in machine.</li><li>Squeeze legs.</li></ol>"}
                    ],
                    "images": [
                        {
                            "image": "https://wger.de/media/exercise-images/12/img1.webp",
                            "is_main": true,
                            "thumbnails": {
                                "medium": "https://wger.de/media/exercise-images/12/img1.webp.400x400_q85.png"
                            }
                        }
                    ],
                    "muscles": [
                        {"id": 8, "name": "Gluteus maximus", "name_en": "Glutes", "image_url_main": "https://wger.de/static/muscle-8.svg"}
                    ],
                    "muscles_secondary": [
                        {"id": 10, "name": "Quadriceps femoris", "name_en": "Quads"}
                    ],
                    "equipment": [
                        {"id": 10, "name": "Machine"}
                    ]
                }
            ]
        }
        """.trimIndent()

        val results = JSONObject(sampleJson).getJSONArray("results")
        val exercises = parseWgerJson(results, limit = 20)
        assertEquals(1, exercises.size)

        val ex = exercises[0]
        assertEquals(12, ex.id)
        assertEquals("Seated Hip Adduction", ex.name)
        assertEquals("Legs", ex.category)
        assertNotNull(ex.mainImageUrl)
        assertEquals(1, ex.allImages.size)
        assertEquals(listOf("Glutes"), ex.muscles)
        assertEquals(listOf("Quads"), ex.musclesSecondary)
        assertEquals(listOf("Machine"), ex.equipment)
    }

    @Test
    fun testParseFreeDbJson() {
        val sampleJson = """
        [
            {
                "name": "Barbell Bench Press",
                "force": "push",
                "level": "intermediate",
                "mechanic": "compound",
                "equipment": "barbell",
                "primaryMuscles": ["chest"],
                "secondaryMuscles": ["shoulders", "triceps"],
                "instructions": [
                    "Lie on bench.",
                    "Press bar up."
                ],
                "category": "strength",
                "images": [
                    "Barbell_Bench_Press/0.jpg",
                    "Barbell_Bench_Press/1.jpg"
                ],
                "id": "Barbell_Bench_Press"
            }
        ]
        """.trimIndent()

        val array = JSONArray(sampleJson)
        val exercises = parseFreeDbJson(array, limit = 20)
        assertEquals(1, exercises.size)

        val ex = exercises[0]
        assertEquals("Barbell Bench Press", ex.name)
        assertEquals("Strength", ex.category)
        assertEquals(listOf("Barbell"), ex.equipment)
        assertEquals(listOf("Chest"), ex.muscles)
        assertEquals(listOf("Shoulders", "Triceps"), ex.musclesSecondary)
        assertEquals(2, ex.allImages.size)
        assertEquals("https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Barbell_Bench_Press/0.jpg", ex.mainImageUrl)
        assertEquals("1. Lie on bench.\n\n2. Press bar up.", ex.description)
    }

    @Test
    fun testParseExerciseDbJson() {
        val sampleJson = """
        [
            {
                "id": "ab-wheel-rollout",
                "name_en": "Ab Wheel Rollout",
                "difficulty": "intermediate",
                "body_part": "core",
                "category": "strength",
                "primary_muscles": ["abdominals"],
                "secondary_muscles": ["shoulders", "lats"],
                "is_bodyweight": true,
                "instructions_en": [
                    "Kneel on floor holding ab wheel.",
                    "Roll forward slowly."
                ],
                "tips_en": [
                    "Keep back rounded, not arched."
                ],
                "met": 5.0,
                "images": {
                    "flat": {
                        "start": "images/flat/ab-wheel-rollout-start.webp",
                        "peak": "images/flat/ab-wheel-rollout-peak.webp"
                    }
                }
            }
        ]
        """.trimIndent()

        val array = JSONArray(sampleJson)
        val exercises = parseExerciseDbJson(array, limit = 20)
        assertEquals(1, exercises.size)

        val ex = exercises[0]
        assertEquals("Ab Wheel Rollout", ex.name)
        assertEquals("Strength", ex.category)
        assertEquals(listOf("Bodyweight"), ex.equipment)
        assertEquals(listOf("Abdominals"), ex.muscles)
        assertEquals(listOf("Shoulders", "Lats"), ex.musclesSecondary)
        assertEquals(2, ex.allImages.size)
        assertEquals("https://raw.githubusercontent.com/RepDB/exercise-dataset/main/images/flat/ab-wheel-rollout-start.webp", ex.mainImageUrl)
        assertEquals("https://raw.githubusercontent.com/RepDB/exercise-dataset/main/images/flat/ab-wheel-rollout-peak.webp", ex.allImages[1])
    }

    @Test
    fun testCleanHtml() {
        val html = "<p>First paragraph</p><ol><li>Step 1</li><li>Step 2</li></ol>"
        val cleaned = cleanHtml(html)
        assertEquals("First paragraph\n\n• Step 1\n• Step 2", cleaned)
    }
}
