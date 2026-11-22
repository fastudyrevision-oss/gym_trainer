package com.example.exerciseapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ExerciseList()
            }
        }
    }
}

@Composable
fun ExerciseList() {
    var exercises by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try {
            exercises = withContext(Dispatchers.IO) { fetchExerciseNames() }
        } catch (e: Exception) {
            error = e.message ?: "Could not load exercises"
        } finally {
            loading = false
        }
    }

    Column(Modifier.padding(16.dp)) {
        Text("wger exercises", style = MaterialTheme.typography.headlineSmall)

        when {
            loading -> CircularProgressIndicator(Modifier.padding(top = 16.dp))
            error != null -> Text("Error: $error", Modifier.padding(top = 16.dp))
            else -> LazyColumn {
                items(exercises) { name ->
                    Text(name, Modifier.padding(vertical = 8.dp))
                }
            }
        }
    }
}

private fun fetchExerciseNames(): List<String> {
    val url = URL(
        "https://wger.de/api/v2/exerciseinfo/?limit=10&language__code=en"
    )
    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000

        if (connection.responseCode !in 200..299) {
            error("API returned HTTP ${connection.responseCode}")
        }

        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val results = JSONObject(body).getJSONArray("results")

        return (0 until results.length()).mapNotNull { index ->
            val exercise = results.getJSONObject(index)
            val translations = exercise.optJSONArray("translations")
            val name = translations
                ?.let { if (it.length() > 0) it.optJSONObject(0)?.optString("name") else null }
                ?.takeIf { !it.isNullOrBlank() && it != "null" }

            name ?: "Exercise ${exercise.optString("id")}"
        }
    } finally {
        connection.disconnect()
    }
}
