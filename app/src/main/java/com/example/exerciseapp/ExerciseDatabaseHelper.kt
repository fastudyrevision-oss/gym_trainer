package com.example.exerciseapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

class ExerciseDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "exercises.db"
        const val DATABASE_VERSION = 1

        const val TABLE_EXERCISES = "exercises"
        const val COL_ID = "id"
        const val COL_PROVIDER = "provider"
        const val COL_NAME = "name"
        const val COL_CATEGORY = "category"
        const val COL_EQUIPMENT = "equipment"
        const val COL_MUSCLES = "muscles"
        const val COL_MUSCLES_SECONDARY = "muscles_secondary"
        const val COL_DESCRIPTION = "description"
        const val COL_MAIN_IMAGE_URL = "main_image_url"
        const val COL_ALL_IMAGES = "all_images"
        const val COL_EXTRA_INFO = "extra_info"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = """
            CREATE TABLE $TABLE_EXERCISES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_PROVIDER TEXT,
                $COL_NAME TEXT,
                $COL_CATEGORY TEXT,
                $COL_EQUIPMENT TEXT,
                $COL_MUSCLES TEXT,
                $COL_MUSCLES_SECONDARY TEXT,
                $COL_DESCRIPTION TEXT,
                $COL_MAIN_IMAGE_URL TEXT,
                $COL_ALL_IMAGES TEXT,
                $COL_EXTRA_INFO TEXT
            )
        """.trimIndent()
        db.execSQL(createTableQuery)
        seedInitialExercises(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_EXERCISES")
        onCreate(db)
    }

    fun insertExercises(exercises: List<Exercise>, provider: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Clear previous cache for this provider
            db.delete(TABLE_EXERCISES, "$COL_PROVIDER = ?", arrayOf(provider))

            for (ex in exercises) {
                val cv = ContentValues().apply {
                    put(COL_PROVIDER, provider)
                    put(COL_NAME, ex.name)
                    put(COL_CATEGORY, ex.category)
                    put(COL_EQUIPMENT, ex.equipment.joinToString(", "))
                    put(COL_MUSCLES, ex.muscles.joinToString(", "))
                    put(COL_MUSCLES_SECONDARY, ex.musclesSecondary.joinToString(", "))
                    put(COL_DESCRIPTION, ex.description)
                    put(COL_MAIN_IMAGE_URL, ex.mainImageUrl)
                    put(COL_ALL_IMAGES, JSONArray(ex.allImages).toString())
                    put(COL_EXTRA_INFO, ex.extraInfo)
                }
                db.insert(TABLE_EXERCISES, null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getExercises(provider: String, limit: Int = 20): List<Exercise> {
        val list = mutableListOf<Exercise>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_EXERCISES,
            null,
            "$COL_PROVIDER = ?",
            arrayOf(provider),
            null,
            null,
            "$COL_ID ASC",
            limit.toString()
        )

        cursor.use {
            val idIdx = it.getColumnIndexOrThrow(COL_ID)
            val nameIdx = it.getColumnIndexOrThrow(COL_NAME)
            val catIdx = it.getColumnIndexOrThrow(COL_CATEGORY)
            val eqIdx = it.getColumnIndexOrThrow(COL_EQUIPMENT)
            val mIdx = it.getColumnIndexOrThrow(COL_MUSCLES)
            val msIdx = it.getColumnIndexOrThrow(COL_MUSCLES_SECONDARY)
            val descIdx = it.getColumnIndexOrThrow(COL_DESCRIPTION)
            val imgIdx = it.getColumnIndexOrThrow(COL_MAIN_IMAGE_URL)
            val allImgIdx = it.getColumnIndexOrThrow(COL_ALL_IMAGES)
            val extraIdx = it.getColumnIndexOrThrow(COL_EXTRA_INFO)

            while (it.moveToNext()) {
                val allImgs = mutableListOf<String>()
                val jsonStr = it.getString(allImgIdx)
                if (!jsonStr.isNullOrBlank()) {
                    try {
                        val arr = JSONArray(jsonStr)
                        for (i in 0 until arr.length()) {
                            allImgs.add(arr.getString(i))
                        }
                    } catch (_: Exception) {}
                }

                val mainImg = it.getString(imgIdx)
                if (allImgs.isEmpty() && !mainImg.isNullOrBlank()) {
                    allImgs.add(mainImg)
                }

                list.add(
                    Exercise(
                        id = it.getInt(idIdx),
                        name = it.getString(nameIdx) ?: "Exercise",
                        category = it.getString(catIdx) ?: "Strength",
                        description = it.getString(descIdx) ?: "",
                        mainImageUrl = mainImg,
                        allImages = allImgs,
                        muscleImageUrl = null,
                        muscles = it.getString(mIdx)?.split(",")?.map { s -> s.trim() }?.filter { s -> s.isNotEmpty() } ?: emptyList(),
                        musclesSecondary = it.getString(msIdx)?.split(",")?.map { s -> s.trim() }?.filter { s -> s.isNotEmpty() } ?: emptyList(),
                        equipment = it.getString(eqIdx)?.split(",")?.map { s -> s.trim() }?.filter { s -> s.isNotEmpty() } ?: emptyList(),
                        videoUrl = null,
                        extraInfo = it.getString(extraIdx) ?: "Offline SQLite Record"
                    )
                )
            }
        }
        return list
    }

    private fun seedInitialExercises(db: SQLiteDatabase) {
        val baseImg = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises"
        val seeds = listOf(
            Triple(
                "Barbell Bench Press",
                "Chest",
                "Lie back on a flat bench. Using a medium-width grip, lift the bar and hold it straight over you. Inhale and lower slowly until the bar touches your middle chest. Push the bar back up explosively."
            ) to Quad(
                "Barbell",
                "Pectorals",
                "Triceps, Anterior Deltoids",
                listOf("$baseImg/Barbell_Bench_Press_-_Medium_Grip/0.jpg", "$baseImg/Barbell_Bench_Press_-_Medium_Grip/1.jpg")
            ),
            Triple(
                "Incline Dumbbell Press",
                "Chest",
                "Lie back on an incline bench with a dumbbell in each hand. Raise the dumbbells to shoulder height with palms facing away. Press the dumbbells up until arms are extended, then slowly lower."
            ) to Quad(
                "Dumbbell",
                "Upper Pectorals",
                "Triceps, Front Deltoids",
                listOf("$baseImg/Incline_Dumbbell_Press/0.jpg", "$baseImg/Incline_Dumbbell_Press/1.jpg")
            ),
            Triple(
                "Barbell Full Squat",
                "Legs",
                "Rest barbell on your upper back. Stand with feet shoulder-width apart. Hinge at hips and bend knees until thighs are parallel to the floor. Drive through heels to return to standing."
            ) to Quad(
                "Barbell",
                "Quadriceps, Glutes",
                "Hamstrings, Lower Back, Core",
                listOf("$baseImg/Barbell_Full_Squat/0.jpg", "$baseImg/Barbell_Full_Squat/1.jpg")
            ),
            Triple(
                "Romanian Deadlift",
                "Legs",
                "Hold a barbell at hip level with an overhand grip. Keeping your back flat and knees slightly bent, push hips back and lower the bar along your shins until you feel a stretch in hamstrings."
            ) to Quad(
                "Barbell",
                "Hamstrings, Glutes",
                "Lower Back, Forearms",
                listOf("$baseImg/Romanian_Deadlift/0.jpg", "$baseImg/Romanian_Deadlift/1.jpg")
            ),
            Triple(
                "Pull-ups",
                "Back",
                "Grab the pull-up bar with palms facing forward. Pull your torso up until your chest touches the bar and chin clears it. Lower slowly back to full hang."
            ) to Quad(
                "Bodyweight, Pull-up Bar",
                "Lats (Latissimus Dorsi)",
                "Biceps, Rhomboids, Core",
                listOf("$baseImg/Pullups/0.jpg", "$baseImg/Pullups/1.jpg")
            ),
            Triple(
                "Barbell Bent Over Row",
                "Back",
                "Holding a barbell with an overhand grip, bend at the waist so torso is nearly parallel to floor. Pull the bar to your lower ribcage, squeezing shoulder blades together."
            ) to Quad(
                "Barbell",
                "Middle Back, Lats",
                "Biceps, Rear Deltoids",
                listOf("$baseImg/Bent_Over_Barbell_Row/0.jpg", "$baseImg/Bent_Over_Barbell_Row/1.jpg")
            ),
            Triple(
                "Overhead Barbell Shoulder Press",
                "Shoulders",
                "Stand with feet shoulder-width, gripping barbell at collarbone level. Press bar vertically overhead until arms lock out. Lower under control back to shoulders."
            ) to Quad(
                "Barbell",
                "Anterior Deltoids, Lateral Deltoids",
                "Triceps, Upper Trapezius",
                listOf("$baseImg/Standing_Military_Press/0.jpg", "$baseImg/Standing_Military_Press/1.jpg")
            ),
            Triple(
                "Dumbbell Lateral Raise",
                "Shoulders",
                "Stand holding dumbbells at sides. Keeping torso stationary with a slight elbow bend, raise weights out to sides until arms are parallel to floor. Lower with control."
            ) to Quad(
                "Dumbbell",
                "Lateral Deltoids",
                "Upper Traps",
                listOf("$baseImg/Side_Lateral_Raise/0.jpg", "$baseImg/Side_Lateral_Raise/1.jpg")
            ),
            Triple(
                "Barbell Bicep Curl",
                "Arms",
                "Stand holding a barbell at shoulder width with palms facing forward. Keeping upper arms tucked to sides, curl bar upward while contracting biceps until fully flexed."
            ) to Quad(
                "Barbell",
                "Biceps Brachii",
                "Forearms, Brachialis",
                listOf("$baseImg/Barbell_Curl/0.jpg", "$baseImg/Barbell_Curl/1.jpg")
            ),
            Triple(
                "Dumbbell Hammer Curl",
                "Arms",
                "Stand holding dumbbells with palms facing each other (neutral grip). Curl weights up while maintaining neutral palms to target brachialis and forearm thickness."
            ) to Quad(
                "Dumbbell",
                "Brachialis, Biceps",
                "Brachioradialis (Forearms)",
                listOf("$baseImg/Hammer_Curls/0.jpg", "$baseImg/Hammer_Curls/1.jpg")
            ),
            Triple(
                "Tricep Dips",
                "Arms",
                "Grip parallel bars and push yourself up until arms are locked. Lower body by bending elbows until upper arms and forearms form a 90-degree angle. Push back up forcefully."
            ) to Quad(
                "Parallel Dip Bars",
                "Triceps Brachii",
                "Lower Pectorals, Front Delts",
                listOf("$baseImg/Dips_-_Chest_Version/0.jpg", "$baseImg/Dips_-_Chest_Version/1.jpg")
            ),
            Triple(
                "Lying Triceps Extension (Skull Crusher)",
                "Arms",
                "Lie on flat bench holding EZ bar or barbell overhead. Bend elbows to lower weight just above forehead. Extend elbows to press bar back to starting position."
            ) to Quad(
                "Barbell / EZ-Bar",
                "Triceps (Long Head)",
                "Forearms",
                listOf("$baseImg/Lying_Triceps_Press/0.jpg", "$baseImg/Lying_Triceps_Press/1.jpg")
            ),
            Triple(
                "Push-Ups",
                "Chest",
                "Lie prone with hands slightly wider than shoulder width. Keeping body in straight plank, lower chest until nearly touching floor, then press through palms to full extension."
            ) to Quad(
                "Bodyweight",
                "Pectorals",
                "Triceps, Front Delts, Abdominals",
                listOf("$baseImg/Pushups/0.jpg", "$baseImg/Pushups/1.jpg")
            ),
            Triple(
                "Leg Press",
                "Legs",
                "Sit in leg press machine with feet shoulder-width on sled. Lower platform by bending knees until knees are at 90 degrees. Press weight back up without locking knees."
            ) to Quad(
                "Leg Press Machine",
                "Quadriceps, Glutes",
                "Hamstrings, Calves",
                listOf("$baseImg/Leg_Press/0.jpg", "$baseImg/Leg_Press/1.jpg")
            ),
            Triple(
                "Dumbbell Walking Lunges",
                "Legs",
                "Stand holding dumbbells at sides. Step forward with one leg and lower hips until both knees are bent at 90 degrees. Push off front heel to step into next rep."
            ) to Quad(
                "Dumbbell",
                "Quadriceps, Glutes",
                "Hamstrings, Calves, Core",
                listOf("$baseImg/Dumbbell_Lunges/0.jpg", "$baseImg/Dumbbell_Lunges/1.jpg")
            ),
            Triple(
                "Standing Calf Raises",
                "Legs",
                "Stand on calf block with balls of feet. Lower heels as far as comfortable for deep calf stretch, then raise up on toes as high as possible, pausing at peak contraction."
            ) to Quad(
                "Calf Machine / Barbell",
                "Gastrocnemius, Soleus",
                "Ankles",
                listOf("$baseImg/Standing_Calf_Raises/0.jpg", "$baseImg/Standing_Calf_Raises/1.jpg")
            ),
            Triple(
                "Cable Lat Pulldown",
                "Back",
                "Sit at pulldown station with wide overhand grip on bar. Pull bar down toward upper chest while driving elbows down and back. Control bar on the return."
            ) to Quad(
                "Cable Machine",
                "Latissimus Dorsi",
                "Biceps, Middle Back",
                listOf("$baseImg/Wide-Grip_Lat_Pulldown/0.jpg", "$baseImg/Wide-Grip_Lat_Pulldown/1.jpg")
            ),
            Triple(
                "Hanging Leg Raise",
                "Abs",
                "Hang from a pull-up bar with arms straight. Keeping legs straight or slightly bent, raise legs up until parallel to floor or higher. Lower slowly without swinging."
            ) to Quad(
                "Pull-up Bar",
                "Lower Abdominals",
                "Hip Flexors, Grip",
                listOf("$baseImg/Hanging_Leg_Raise/0.jpg", "$baseImg/Hanging_Leg_Raise/1.jpg")
            ),
            Triple(
                "Russian Twist",
                "Abs",
                "Sit on floor with knees bent and feet elevated. Lean back slightly, hold hands or weight plate in front of chest, and rotate torso from side to side."
            ) to Quad(
                "Bodyweight / Medicine Ball",
                "Obliques, Rectus Abdominis",
                "Hip Flexors",
                listOf("$baseImg/Russian_Twist/0.jpg", "$baseImg/Russian_Twist/1.jpg")
            ),
            Triple(
                "Cable Face Pull",
                "Shoulders",
                "Set rope attachment at eye height on cable pulley. Grip ends with neutral grip, step back, and pull rope directly toward eyes while flaring elbows outward and externally rotating shoulders."
            ) to Quad(
                "Cable Machine, Rope",
                "Rear Deltoids, Infraspinatus",
                "Rhomboids, Trapezius",
                listOf("$baseImg/Face_Pull/0.jpg", "$baseImg/Face_Pull/1.jpg")
            )
        )

        for ((index, item) in seeds.withIndex()) {
            val (name, cat, desc) = item.first
            val (eq, muscles, secMuscles, imgs) = item.second
            val cv = ContentValues().apply {
                put(COL_PROVIDER, "sqlite_bundled")
                put(COL_NAME, name)
                put(COL_CATEGORY, cat)
                put(COL_EQUIPMENT, eq)
                put(COL_MUSCLES, muscles)
                put(COL_MUSCLES_SECONDARY, secMuscles)
                put(COL_DESCRIPTION, desc)
                put(COL_MAIN_IMAGE_URL, imgs.firstOrNull())
                put(COL_ALL_IMAGES, JSONArray(imgs).toString())
                put(COL_EXTRA_INFO, "Pre-bundled Offline SQLite Record #${index + 1} (Zero Latency)")
            }
            db.insert(TABLE_EXERCISES, null, cv)
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
