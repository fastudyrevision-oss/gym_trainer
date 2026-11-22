package com.example.exerciseapp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Exercise(
    val id: Int,
    val name: String,
    val category: String,
    val description: String,
    val mainImageUrl: String?,
    val allImages: List<String>,
    val muscleImageUrl: String? = null,
    val muscles: List<String> = emptyList(),
    val musclesSecondary: List<String> = emptyList(),
    val equipment: List<String> = emptyList(),
    val videoUrl: String? = null,
    val extraInfo: String = ""
)

enum class ExerciseProvider(
    val title: String,
    val icon: ImageVector,
    val badge: String,
    val description: String,
    val pros: String
) {
    SQLITE_OFFLINE(
        title = "Pre-built 200 (Offline)",
        icon = Icons.Default.Storage,
        badge = "200 Pre-built Exercises (0ms)",
        description = "Pre-compiled offline database with 200 exercises spanning all muscle groups, start/finish animations and zero network latency.",
        pros = "100% Offline • Instant Search • Auto-Loop Movement"
    ),
    FREE_DB(
        title = "Free Exercise DB",
        icon = Icons.Default.PhotoLibrary,
        badge = "876 Exercises (Auto-Loop)",
        description = "Open-source GitHub database with 100% dual start & finish photos that loop automatically.",
        pros = "100% Dual Photos • Looping Animation • Fast CDN"
    ),
    EXERCISE_DB(
        title = "ExerciseDB",
        icon = Icons.Default.LocalFireDepartment,
        badge = "708 Exercises (Start & Peak)",
        description = "Open ExerciseDB dataset with 100% start & peak demonstration images, difficulty ratings and coaching tips.",
        pros = "Start/Peak Poses • Auto-Loop • Difficulty & MET"
    ),
    WGER(
        title = "wger API",
        icon = Icons.Default.FitnessCenter,
        badge = "REST API (Community)",
        description = "Official wger.de Django REST API with translations, muscle SVG diagrams and user photos.",
        pros = "Multi-language • Anatomical diagrams"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1E88E5),
                    secondary = Color(0xFF26A69A),
                    surfaceVariant = Color(0xFFF1F5F9),
                    primaryContainer = Color(0xFFD6E4FF),
                    onPrimaryContainer = Color(0xFF001B3E)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ExerciseComparisonScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseComparisonScreen() {
    var selectedTab by remember { mutableStateOf(ExerciseProvider.SQLITE_OFFLINE) }
    var exercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscleFilter by remember { mutableStateOf("All") }
    var selectedExercise by remember { mutableStateOf<Exercise?>(null) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val dbHelper = remember { ExerciseDatabaseHelper(context) }

    // Muscle group quick filter chips
    val muscleFilters = listOf("All", "Chest", "Back", "Legs", "Shoulders", "Arms", "Abdominals")

    fun loadData(provider: ExerciseProvider, query: String = searchQuery, muscle: String = selectedMuscleFilter) {
        loading = true
        error = null
        coroutineScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    when (provider) {
                        ExerciseProvider.SQLITE_OFFLINE -> {
                            dbHelper.ensurePrebuiltLoaded()
                            dbHelper.searchPrebuiltExercises(query = query, muscleFilter = muscle)
                        }
                        ExerciseProvider.FREE_DB -> {
                            val remote = fetchFreeDbExercises(limit = 20)
                            dbHelper.insertExercises(remote, "free_db")
                            remote
                        }
                        ExerciseProvider.EXERCISE_DB -> {
                            val remote = fetchExerciseDbExercises(limit = 20)
                            dbHelper.insertExercises(remote, "exercisedb")
                            remote
                        }
                        ExerciseProvider.WGER -> {
                            val remote = fetchWgerExercises(limit = 20)
                            dbHelper.insertExercises(remote, "wger")
                            remote
                        }
                    }
                }
                exercises = data
            } catch (e: Exception) {
                val cached = withContext(Dispatchers.IO) {
                    val pKey = when (provider) {
                        ExerciseProvider.SQLITE_OFFLINE -> ExerciseDatabaseHelper.PROVIDER_PREBUILT_200
                        ExerciseProvider.FREE_DB -> "free_db"
                        ExerciseProvider.EXERCISE_DB -> "exercisedb"
                        ExerciseProvider.WGER -> "wger"
                    }
                    dbHelper.getExercises(pKey, limit = 200)
                }
                if (cached.isNotEmpty()) {
                    exercises = cached
                    error = null
                } else {
                    error = e.message ?: "Could not load exercises from ${provider.title}"
                }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(selectedTab) {
        loadData(selectedTab, searchQuery, selectedMuscleFilter)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Gym Trainer • 200 Pre-built Exercises",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (selectedTab == ExerciseProvider.SQLITE_OFFLINE) "100% Offline SQLite with Movement Animations" else "Provider Comparison Mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { loadData(selectedTab, searchQuery, selectedMuscleFilter) }, enabled = !loading) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reload data"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Scrollable Tab Row for Providers
            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                edgePadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                ExerciseProvider.values().forEach { provider ->
                    Tab(
                        selected = selectedTab == provider,
                        onClick = { selectedTab = provider },
                        text = {
                            Text(
                                text = provider.title,
                                fontWeight = if (selectedTab == provider) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = provider.icon,
                                contentDescription = provider.title,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }

            // Provider Info Banner
            ProviderSummaryCard(provider = selectedTab, count = exercises.size)

            // Fast Instant Search Bar (Only shown on Pre-built 200 or SQLite)
            if (selectedTab == ExerciseProvider.SQLITE_OFFLINE) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { newQuery ->
                            searchQuery = newQuery
                            loadData(selectedTab, newQuery, selectedMuscleFilter)
                        },
                        placeholder = { Text("Search 200 exercises by name, muscle, equipment...") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    loadData(selectedTab, "", selectedMuscleFilter)
                                }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(6.dp))

                    // Muscle Group Quick Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        muscleFilters.forEach { muscle ->
                            FilterChip(
                                selected = selectedMuscleFilter == muscle,
                                onClick = {
                                    selectedMuscleFilter = muscle
                                    loadData(selectedTab, searchQuery, muscle)
                                },
                                label = { Text(muscle) }
                            )
                        }
                    }
                }
            }

            when {
                loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Loading exercises from ${selectedTab.title}...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                error != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Error Loading ${selectedTab.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = error ?: "Unknown error occurred",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = { loadData(selectedTab, searchQuery, selectedMuscleFilter) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(exercises, key = { "${selectedTab.name}_${it.id}_${it.name}" }) { exercise ->
                            ExerciseCard(
                                exercise = exercise,
                                provider = selectedTab,
                                onClick = { selectedExercise = exercise }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedExercise?.let { exercise ->
        ExerciseDetailDialog(
            exercise = exercise,
            provider = selectedTab,
            onDismiss = { selectedExercise = null }
        )
    }
}

@Composable
fun ProviderSummaryCard(provider: ExerciseProvider, count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = provider.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = provider.badge,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$count Exercises",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = provider.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Key strengths: ${provider.pros}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun ExerciseCard(
    exercise: Exercise,
    provider: ExerciseProvider,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(SvgDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // Exercise Image with Automatic Looping Animation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFFE8EEF5)),
                contentAlignment = Alignment.Center
            ) {
                val hasImages = exercise.allImages.isNotEmpty() || exercise.mainImageUrl != null || exercise.muscleImageUrl != null

                if (hasImages) {
                    AutoLoopingExerciseImage(
                        images = exercise.allImages,
                        fallbackUrl = exercise.mainImageUrl ?: exercise.muscleImageUrl,
                        contentDescription = exercise.name,
                        imageLoader = imageLoader,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PlaceholderBanner(exercise = exercise)
                }
            }

            // Exercise Info Body
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    SuggestionChip(
                        onClick = {},
                        label = { Text(exercise.category) }
                    )
                }

                if (exercise.extraInfo.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = exercise.extraInfo,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (exercise.equipment.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = exercise.equipment.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (exercise.muscles.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Muscles: " + exercise.muscles.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (exercise.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = exercise.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tap to view full movement & instructions →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun AutoLoopingExerciseImage(
    images: List<String>,
    fallbackUrl: String?,
    contentDescription: String?,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier
) {
    if (images.size > 1) {
        var currentFrame by remember { mutableIntStateOf(0) }

        // Looping animation effect (alternates every 850ms)
        LaunchedEffect(images) {
            while (true) {
                delay(850L)
                currentFrame = (currentFrame + 1) % images.size
            }
        }

        Box(modifier = modifier) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(images[currentFrame])
                    .crossfade(150)
                    .build(),
                imageLoader = imageLoader,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Current Pose Indicator (Start / Peak)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (currentFrame == 0) Color(0xFF4CAF50) else Color(0xFF2196F3),
                                shape = RoundedCornerShape(4.dp)
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (currentFrame == 0) "POSE 1 (START)" else "POSE 2 (PEAK)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Looping indicator & frame count
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Loop,
                        contentDescription = "Looping animation",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Auto-Loop (${images.size} poses)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    } else {
        val singleImg = images.firstOrNull() ?: fallbackUrl
        if (singleImg != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(singleImg)
                    .crossfade(true)
                    .build(),
                imageLoader = imageLoader,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun PlaceholderBanner(exercise: Exercise) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.FitnessCenter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${exercise.category} Exercise",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun ExerciseDetailDialog(
    exercise: Exercise,
    provider: ExerciseProvider,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(SvgDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Provider Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Source: ${provider.title}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = provider.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Large Animated Auto-Looping Preview in Dialog Header
                if (exercise.allImages.isNotEmpty()) {
                    Text(
                        text = "Animated Movement:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AutoLoopingExerciseImage(
                            images = exercise.allImages,
                            fallbackUrl = exercise.mainImageUrl,
                            contentDescription = exercise.name,
                            imageLoader = imageLoader,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Individual Poses (${exercise.allImages.size}):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(exercise.allImages) { imgUrl ->
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(imgUrl)
                                    .crossfade(true)
                                    .build(),
                                imageLoader = imageLoader,
                                contentDescription = exercise.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 160.dp, height = 120.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                } else if (exercise.muscleImageUrl != null) {
                    Text(
                        text = "Target Muscle Diagram:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(exercise.muscleImageUrl)
                            .crossfade(true)
                            .build(),
                        imageLoader = imageLoader,
                        contentDescription = "Muscle diagram",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(14.dp))
                }

                // Category & Equipment
                Text(
                    text = "Category: ${exercise.category}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                if (exercise.equipment.isNotEmpty()) {
                    Text(
                        text = "Equipment: " + exercise.equipment.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (exercise.muscles.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Primary Muscles:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = exercise.muscles.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (exercise.musclesSecondary.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Secondary Muscles:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = exercise.musclesSecondary.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (exercise.extraInfo.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Exercise Details:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = exercise.extraInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Instructions & Execution:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = exercise.description.ifBlank { "No detailed instructions provided." },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    )
}

// ==================== REMOTE PROVIDER FETCHERS ====================

fun fetchWgerExercises(limit: Int = 20): List<Exercise> {
    val url = URL("https://wger.de/api/v2/exerciseinfo/?limit=55&language__code=en")
    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", "ExerciseApp/1.0")
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000

        if (connection.responseCode !in 200..299) {
            error("API returned HTTP ${connection.responseCode}")
        }

        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val results = JSONObject(body).getJSONArray("results")
        return parseWgerJson(results, limit = limit)
    } finally {
        connection.disconnect()
    }
}

fun parseWgerJson(results: JSONArray, limit: Int = 20): List<Exercise> {
    val list = mutableListOf<Exercise>()

    for (index in 0 until results.length()) {
        val exercise = results.optJSONObject(index) ?: continue
        val id = exercise.optInt("id")
        val category = exercise.optJSONObject("category")?.optString("name")
            ?.takeIf { it.isNotBlank() && it != "null" } ?: "General"

        val translations = exercise.optJSONArray("translations")
        var selectedTr: JSONObject? = null
        if (translations != null) {
            for (i in 0 until translations.length()) {
                val tr = translations.optJSONObject(i)
                if (tr != null && tr.optInt("language") == 2) {
                    selectedTr = tr
                    break
                }
            }
            if (selectedTr == null && translations.length() > 0) {
                selectedTr = translations.optJSONObject(0)
            }
        }

        val rawName = selectedTr?.optString("name")
        val name = if (!rawName.isNullOrBlank() && rawName != "null") rawName else "Exercise $id"
        val rawDesc = selectedTr?.optString("description") ?: ""
        val description = cleanHtml(rawDesc)

        val imagesArray = exercise.optJSONArray("images")
        val allImages = mutableListOf<String>()
        var mainImageUrl: String? = null
        if (imagesArray != null) {
            for (i in 0 until imagesArray.length()) {
                val imgObj = imagesArray.optJSONObject(i) ?: continue
                val fullUrl = imgObj.optString("image").takeIf { it.isNotBlank() && it != "null" }
                val thumbUrl = imgObj.optJSONObject("thumbnails")?.optString("medium")
                    ?.takeIf { it.isNotBlank() && it != "null" }
                    ?: imgObj.optJSONObject("thumbnails")?.optString("small")
                        ?.takeIf { it.isNotBlank() && it != "null" }

                val chosenUrl = thumbUrl ?: fullUrl
                if (chosenUrl != null) {
                    allImages.add(fullUrl ?: chosenUrl)
                    if (imgObj.optBoolean("is_main", false) && mainImageUrl == null) {
                        mainImageUrl = chosenUrl
                    }
                }
            }
            if (mainImageUrl == null && allImages.isNotEmpty()) {
                mainImageUrl = allImages.first()
            }
        }

        val musclesArray = exercise.optJSONArray("muscles")
        val muscles = mutableListOf<String>()
        var muscleImageUrl: String? = null
        if (musclesArray != null) {
            for (i in 0 until musclesArray.length()) {
                val m = musclesArray.optJSONObject(i) ?: continue
                val mName = m.optString("name_en").takeIf { it.isNotBlank() && it != "null" }
                    ?: m.optString("name").takeIf { it.isNotBlank() && it != "null" }
                if (mName != null) muscles.add(mName)

                if (muscleImageUrl == null) {
                    val mImg = m.optString("image_url_main").takeIf { it.isNotBlank() && it != "null" }
                    if (mImg != null) muscleImageUrl = mImg
                }
            }
        }

        val secMusclesArray = exercise.optJSONArray("muscles_secondary")
        val musclesSecondary = mutableListOf<String>()
        if (secMusclesArray != null) {
            for (i in 0 until secMusclesArray.length()) {
                val m = secMusclesArray.optJSONObject(i) ?: continue
                val mName = m.optString("name_en").takeIf { it.isNotBlank() && it != "null" }
                    ?: m.optString("name").takeIf { it.isNotBlank() && it != "null" }
                if (mName != null) musclesSecondary.add(mName)
            }
        }

        val eqArray = exercise.optJSONArray("equipment")
        val equipment = mutableListOf<String>()
        if (eqArray != null) {
            for (i in 0 until eqArray.length()) {
                val eq = eqArray.optJSONObject(i) ?: continue
                val eqName = eq.optString("name").takeIf { it.isNotBlank() && it != "null" }
                if (eqName != null) equipment.add(eqName)
            }
        }

        list.add(
            Exercise(
                id = id,
                name = name,
                category = category,
                description = description,
                mainImageUrl = mainImageUrl,
                allImages = allImages,
                muscleImageUrl = muscleImageUrl,
                muscles = muscles,
                musclesSecondary = musclesSecondary,
                equipment = equipment,
                extraInfo = "wger Exercise #$id • ${allImages.size} photo(s)"
            )
        )

        if (list.size >= limit) break
    }

    return list
}

fun fetchFreeDbExercises(limit: Int = 20): List<Exercise> {
    val url = URL("https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json")
    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", "ExerciseApp/1.0")
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000

        if (connection.responseCode !in 200..299) {
            error("API returned HTTP ${connection.responseCode}")
        }

        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(body)
        return parseFreeDbJson(array, limit = limit)
    } finally {
        connection.disconnect()
    }
}

fun parseFreeDbJson(array: JSONArray, limit: Int = 20): List<Exercise> {
    val list = mutableListOf<Exercise>()
    val baseImg = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises"

    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val name = item.optString("name").takeIf { it.isNotBlank() } ?: "Exercise"
        val category = item.optString("category").replaceFirstChar { it.uppercase() }
        val level = item.optString("level").replaceFirstChar { it.uppercase() }
        val equipment = item.optString("equipment").replaceFirstChar { it.uppercase() }

        val pMuscles = mutableListOf<String>()
        val pmArr = item.optJSONArray("primaryMuscles")
        if (pmArr != null) {
            for (m in 0 until pmArr.length()) pMuscles.add(pmArr.getString(m).replaceFirstChar { it.uppercase() })
        }

        val sMuscles = mutableListOf<String>()
        val smArr = item.optJSONArray("secondaryMuscles")
        if (smArr != null) {
            for (m in 0 until smArr.length()) sMuscles.add(smArr.getString(m).replaceFirstChar { it.uppercase() })
        }

        val instructions = mutableListOf<String>()
        val instArr = item.optJSONArray("instructions")
        if (instArr != null) {
            for (s in 0 until instArr.length()) {
                instructions.add("${s + 1}. ${instArr.getString(s)}")
            }
        }

        val images = mutableListOf<String>()
        val imgArr = item.optJSONArray("images")
        if (imgArr != null) {
            for (img in 0 until imgArr.length()) {
                images.add("$baseImg/${imgArr.getString(img)}")
            }
        }

        list.add(
            Exercise(
                id = i + 1,
                name = name,
                category = category.ifBlank { "Strength" },
                description = instructions.joinToString("\n\n"),
                mainImageUrl = images.firstOrNull(),
                allImages = images,
                muscleImageUrl = null,
                muscles = pMuscles,
                musclesSecondary = sMuscles,
                equipment = if (equipment.isNotBlank()) listOf(equipment) else emptyList(),
                extraInfo = "Level: $level • Auto-Loop Dual Photos"
            )
        )

        if (list.size >= limit) break
    }

    return list
}

fun fetchExerciseDbExercises(limit: Int = 20): List<Exercise> {
    val url = URL("https://raw.githubusercontent.com/RepDB/exercise-dataset/main/exercises.json")
    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", "ExerciseApp/1.0")
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000

        if (connection.responseCode !in 200..299) {
            error("API returned HTTP ${connection.responseCode}")
        }

        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(body)
        val array = root.getJSONArray("exercises")
        return parseExerciseDbJson(array, limit = limit)
    } finally {
        connection.disconnect()
    }
}

fun parseExerciseDbJson(array: JSONArray, limit: Int = 20): List<Exercise> {
    val list = mutableListOf<Exercise>()
    val baseUrl = "https://raw.githubusercontent.com/RepDB/exercise-dataset/main/"

    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val name = item.optString("name_en").takeIf { it.isNotBlank() }
            ?: item.optString("id").replace("-", " ").split(" ")
                .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }

        val category = item.optString("category").replaceFirstChar { it.uppercase() }
        val difficulty = item.optString("difficulty").replaceFirstChar { it.uppercase() }
        val bodyPart = item.optString("body_part").replace("_", " ").split(" ")
            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
        val met = item.optDouble("met", 0.0)

        val primaryMuscles = mutableListOf<String>()
        val pmArr = item.optJSONArray("primary_muscles")
        if (pmArr != null) {
            for (m in 0 until pmArr.length()) {
                primaryMuscles.add(
                    pmArr.getString(m).replace("_", " ").split(" ")
                        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                )
            }
        }

        val secondaryMuscles = mutableListOf<String>()
        val smArr = item.optJSONArray("secondary_muscles")
        if (smArr != null) {
            for (m in 0 until smArr.length()) {
                secondaryMuscles.add(
                    smArr.getString(m).replace("_", " ").split(" ")
                        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                )
            }
        }

        val instructions = mutableListOf<String>()
        val instArr = item.optJSONArray("instructions_en")
        if (instArr != null) {
            for (s in 0 until instArr.length()) {
                instructions.add("${s + 1}. ${instArr.getString(s)}")
            }
        }

        val tips = mutableListOf<String>()
        val tipsArr = item.optJSONArray("tips_en")
        if (tipsArr != null) {
            for (t in 0 until tipsArr.length()) {
                tips.add("• ${tipsArr.getString(t)}")
            }
        }

        val images = mutableListOf<String>()
        val imgObj = item.optJSONObject("images")
        val flatObj = imgObj?.optJSONObject("flat")
        if (flatObj != null) {
            val startImg = flatObj.optString("start").takeIf { it.isNotBlank() && it != "null" }
            val peakImg = flatObj.optString("peak").takeIf { it.isNotBlank() && it != "null" }
            val mainImg = flatObj.optString("main").takeIf { it.isNotBlank() && it != "null" }

            if (startImg != null) images.add(baseUrl + startImg)
            if (peakImg != null) images.add(baseUrl + peakImg)
            if (images.isEmpty() && mainImg != null) images.add(baseUrl + mainImg)
        }

        val fullDesc = buildString {
            val desc = item.optString("description_en")
            if (desc.isNotBlank()) append(desc).append("\n\n")
            if (instructions.isNotEmpty()) {
                append("Instructions:\n").append(instructions.joinToString("\n\n")).append("\n\n")
            }
            if (tips.isNotEmpty()) {
                append("Pro Execution Tips:\n").append(tips.joinToString("\n"))
            }
        }.trim()

        val extraInfo = buildString {
            append("Diff: ").append(difficulty)
            append(" • Target: ").append(bodyPart)
            if (met > 0.0) append(" • MET: ").append(met)
            append(" • Auto-Loop Poses")
        }

        list.add(
            Exercise(
                id = i + 1,
                name = name,
                category = category.ifBlank { bodyPart.ifBlank { "Strength" } },
                description = fullDesc,
                mainImageUrl = images.firstOrNull(),
                allImages = images,
                muscleImageUrl = null,
                muscles = primaryMuscles,
                musclesSecondary = secondaryMuscles,
                equipment = if (item.optBoolean("is_bodyweight", false)) listOf("Bodyweight") else emptyList(),
                extraInfo = extraInfo
            )
        )

        if (list.size >= limit) break
    }

    return list
}

fun cleanHtml(html: String): String {
    if (html.isBlank()) return ""
    return html
        .replace(Regex("(?i)<li[^>]*>"), "• ")
        .replace(Regex("(?i)</li>"), "\n")
        .replace(Regex("(?i)<p[^>]*>"), "")
        .replace(Regex("(?i)</p>"), "\n\n")
        .replace(Regex("(?i)<ol[^>]*>"), "")
        .replace(Regex("(?i)</ol>"), "\n")
        .replace(Regex("(?i)<ul[^>]*>"), "")
        .replace(Regex("(?i)</ul>"), "\n")
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .trim()
}
