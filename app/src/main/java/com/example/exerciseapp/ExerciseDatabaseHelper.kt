package com.example.exerciseapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class ExerciseDatabaseHelper(private val context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "exercises.db"
        const val DATABASE_VERSION = 2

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

        const val PROVIDER_PREBUILT_200 = "sqlite_prebuilt_200"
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
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ex_provider ON $TABLE_EXERCISES ($COL_PROVIDER);")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ex_name ON $TABLE_EXERCISES ($COL_NAME);")
        seedFromAssets(db, context)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_EXERCISES")
        onCreate(db)
    }

    fun ensurePrebuiltLoaded() {
        val db = writableDatabase
        val cursor = db.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_EXERCISES WHERE $COL_PROVIDER = ?",
            arrayOf(PROVIDER_PREBUILT_200)
        )
        var count = 0
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0)
        }
        cursor.close()

        if (count < 200) {
            db.beginTransaction()
            try {
                db.delete(TABLE_EXERCISES, "$COL_PROVIDER = ?", arrayOf(PROVIDER_PREBUILT_200))
                seedFromAssets(db, context)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun searchPrebuiltExercises(query: String = "", muscleFilter: String = "All"): List<Exercise> {
        val db = readableDatabase
        val selection = StringBuilder("$COL_PROVIDER = ?")
        val args = mutableListOf(PROVIDER_PREBUILT_200)

        if (query.isNotBlank()) {
            selection.append(" AND ($COL_NAME LIKE ? OR $COL_MUSCLES LIKE ? OR $COL_EQUIPMENT LIKE ?)")
            val pattern = "%$query%"
            args.add(pattern)
            args.add(pattern)
            args.add(pattern)
        }

        if (muscleFilter != "All") {
            selection.append(" AND ($COL_MUSCLES LIKE ? OR $COL_CATEGORY LIKE ?)")
            val mPattern = "%$muscleFilter%"
            args.add(mPattern)
            args.add(mPattern)
        }

        val cursor = db.query(
            TABLE_EXERCISES,
            null,
            selection.toString(),
            args.toTypedArray(),
            null,
            null,
            "$COL_ID ASC",
            "200"
        )

        return parseCursor(cursor)
    }

    fun insertExercises(exercises: List<Exercise>, provider: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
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

    fun getExercises(provider: String, limit: Int = 200): List<Exercise> {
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
        return parseCursor(cursor)
    }

    private fun parseCursor(cursor: android.database.Cursor): List<Exercise> {
        val list = mutableListOf<Exercise>()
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
                        extraInfo = it.getString(extraIdx) ?: "Pre-built Offline Record"
                    )
                )
            }
        }
        return list
    }

    private fun seedFromAssets(db: SQLiteDatabase, context: Context) {
        try {
            val jsonStr = context.assets.open("prebuilt_200_exercises.json").bufferedReader().use { it.readText() }
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val cv = ContentValues().apply {
                    put(COL_PROVIDER, PROVIDER_PREBUILT_200)
                    put(COL_NAME, item.getString("name"))
                    put(COL_CATEGORY, item.getString("category"))
                    put(COL_EQUIPMENT, item.optJSONArray("equipment")?.let { arr ->
                        (0 until arr.length()).joinToString(", ") { arr.getString(it) }
                    } ?: "")
                    put(COL_MUSCLES, item.optJSONArray("primary_muscles")?.let { arr ->
                        (0 until arr.length()).joinToString(", ") { arr.getString(it) }
                    } ?: "")
                    put(COL_MUSCLES_SECONDARY, item.optJSONArray("secondary_muscles")?.let { arr ->
                        (0 until arr.length()).joinToString(", ") { arr.getString(it) }
                    } ?: "")
                    put(COL_DESCRIPTION, item.getString("instructions"))
                    put(COL_MAIN_IMAGE_URL, item.optString("main_image_url"))
                    put(COL_ALL_IMAGES, item.optJSONArray("images")?.toString() ?: "[]")
                    put(COL_EXTRA_INFO, item.optString("extra_info", "100% Offline • Auto-Loop Animation"))
                }
                db.insert(TABLE_EXERCISES, null, cv)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
