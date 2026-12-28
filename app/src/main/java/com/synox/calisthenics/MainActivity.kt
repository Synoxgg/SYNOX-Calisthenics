package com.synox.calisthenics

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BgDark = Color(0xFF070B12)
private val CardDark = Color(0xFF111827)
private val CardElevated = Color(0xFF1A2336)
private val AccentGreen = Color(0xFF00E676)
private val AccentCyan = Color(0xFF00E5FF)
private val AccentAmber = Color(0xFFFFAB00)
private val AccentRed = Color(0xFFFF5252)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextMuted = Color(0xFF94A3B8)

private val SynoxDarkScheme = darkColorScheme(
    primary = AccentGreen,
    secondary = AccentCyan,
    tertiary = AccentAmber,
    background = BgDark,
    surface = CardDark,
    onPrimary = Color(0xFF04130B),
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var storage: StorageManager
    private lateinit var audioCoach: AudioCoach
    private var sensorManager: SensorManager? = null
    private var stepSensor: Sensor? = null
    private val liveSensorSteps = mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = StorageManager(this)
        audioCoach = AudioCoach(this)
        WorkoutNotificationHelper.createChannel(this)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

        val settings = storage.loadSettings()
        if (settings.reminderEnabled) {
            WorkoutNotificationHelper.scheduleDailyReminder(
                this, settings.workoutHour, settings.workoutMinute, true
            )
        }

        setContent {
            MaterialTheme(colorScheme = SynoxDarkScheme) {
                SynoxCalisthenicsApp(
                    storage = storage,
                    audioCoach = audioCoach,
                    sensorSteps = liveSensorSteps.longValue
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        stepSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        audioCoach.shutdown()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) {
            val total = event.values[0].toLong()
            liveSensorSteps.longValue = storage.recordHardwareStepSensor(total)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

@Composable
fun SynoxCalisthenicsApp(
    storage: StorageManager,
    audioCoach: AudioCoach,
    sensorSteps: Long
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var weekPlan by remember { mutableStateOf(storage.loadWeekPlan()) }
    var logs by remember { mutableStateOf(storage.loadLogs()) }
    var settings by remember { mutableStateOf(storage.loadSettings()) }
    var selectedTab by remember { mutableIntStateOf(0) }

    val realTodayDayOfWeek = remember { LocalDate.now().dayOfWeek.value }
    var selectedDayOfWeek by remember { mutableIntStateOf(realTodayDayOfWeek) }

    var activeWorkoutDay by remember { mutableStateOf<DayPlan?>(null) }
    var completionSummary by remember { mutableStateOf<WorkoutLog?>(null) }

    var fitnessSync by remember {
        val cache = storage.loadStepCache()
        val todayRec = cache[LocalDate.now().toString()]
        mutableStateOf(
            FitnessSyncResult(
                statusMessage = "Tap Sync to connect Google Fit / Health Connect",
                isConnected = false,
                todaySteps = todayRec?.steps ?: 0L,
                todayDistanceKm = todayRec?.distanceKm ?: 0.0,
                weeklyRecords = cache
            )
        )
    }

    // Request runtime permissions (Notifications + Activity Recognition)
    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    // Health Connect permissions launcher
    val hcPermLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        scope.launch {
            fitnessSync = HealthConnectSyncManager.syncLast7Days(context, storage)
        }
    }

    LaunchedEffect(Unit) {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            perms.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        if (perms.isNotEmpty()) {
            runtimePermLauncher.launch(perms.toTypedArray())
        }
        fitnessSync = HealthConnectSyncManager.syncLast7Days(context, storage)
    }

    // Merge live phone step sensor into displayed steps
    val effectiveTodaySteps = maxOf(fitnessSync.todaySteps, sensorSteps)
    val effectiveTodayKm = if (fitnessSync.todaySteps >= sensorSteps && fitnessSync.todayDistanceKm > 0.0) {
        fitnessSync.todayDistanceKm
    } else {
        effectiveTodaySteps * 0.00074
    }

    fun triggerHealthSync() {
        scope.launch {
            if (HealthConnectSyncManager.isAvailable(context)) {
                if (HealthConnectSyncManager.hasPermissions(context)) {
                    fitnessSync = HealthConnectSyncManager.syncLast7Days(context, storage)
                } else {
                    hcPermLauncher.launch(HealthConnectSyncManager.REQUIRED_PERMISSIONS)
                }
            } else {
                fitnessSync = HealthConnectSyncManager.syncLast7Days(context, storage)
            }
        }
    }

    // Full-screen Guided One-by-One Workout Player
    val currentActiveDay = activeWorkoutDay
    if (currentActiveDay != null) {
        GuidedWorkoutScreen(
            dayPlan = currentActiveDay,
            settings = settings,
            audioCoach = audioCoach,
            onExit = { activeWorkoutDay = null },
            onCompleteWorkout = { log ->
                logs = storage.saveLog(log)
                activeWorkoutDay = null
                completionSummary = log
            }
        )
        return
    }

    // Full-screen Completion Celebration & Calorie Analytics Screen
    val summaryLog = completionSummary
    if (summaryLog != null) {
        WorkoutCompletionScreen(
            log = summaryLog,
            todaySteps = effectiveTodaySteps,
            todayDistanceKm = effectiveTodayKm,
            bodyWeightKg = settings.bodyWeightKg,
            streak = CalorieAndStreakEngine.calculateStreak(logs),
            onDone = {
                completionSummary = null
                selectedTab = 2 // Jump to Analytics tab
            }
        )
        return
    }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(
                containerColor = CardDark,
                tonalElevation = 8.dp
            ) {
                val navItems = listOf(
                    Triple("Today", Icons.Rounded.Home, 0),
                    Triple("Edit Plan", Icons.Rounded.Edit, 1),
                    Triple("Analytics", Icons.Rounded.BarChart, 2),
                    Triple("Reminders", Icons.Rounded.Settings, 3)
                )
                navItems.forEach { (label, icon, index) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentGreen,
                            selectedTextColor = AccentGreen,
                            indicatorColor = AccentGreen.copy(alpha = 0.14f),
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeDashboardTab(
                    weekPlan = weekPlan,
                    selectedDayOfWeek = selectedDayOfWeek,
                    realTodayDayOfWeek = realTodayDayOfWeek,
                    onSelectDay = { selectedDayOfWeek = it },
                    settings = settings,
                    logs = logs,
                    todaySteps = effectiveTodaySteps,
                    todayDistanceKm = effectiveTodayKm,
                    fitnessStatus = fitnessSync.statusMessage,
                    isHealthConnected = fitnessSync.isConnected,
                    onSyncHealth = { triggerHealthSync() },
                    onStartWorkout = { day ->
                        if (day.exercises.isNotEmpty()) activeWorkoutDay = day
                    }
                )

                1 -> EditPlanTab(
                    weekPlan = weekPlan,
                    initialDay = selectedDayOfWeek,
                    onUpdateWeekPlan = { updated ->
                        weekPlan = updated
                        storage.saveWeekPlan(updated)
                    },
                    onResetDefaults = {
                        val defaults = DefaultWorkoutPlans.getDefaultWeek()
                        weekPlan = defaults
                        storage.saveWeekPlan(defaults)
                    }
                )

                2 -> AnalyticsTab(
                    logs = logs,
                    stepRecords = fitnessSync.weeklyRecords,
                    todaySteps = effectiveTodaySteps,
                    todayDistanceKm = effectiveTodayKm,
                    settings = settings,
                    onSyncHealth = { triggerHealthSync() }
                )

                3 -> SettingsAndRemindersTab(
                    settings = settings,
                    fitnessStatus = fitnessSync.statusMessage,
                    isHealthConnected = fitnessSync.isConnected,
                    onUpdateSettings = { newSettings ->
                        settings = newSettings
                        storage.saveSettings(newSettings)
                        WorkoutNotificationHelper.scheduleDailyReminder(
                            context,
                            newSettings.workoutHour,
                            newSettings.workoutMinute,
                            newSettings.reminderEnabled
                        )
                    },
                    onSyncHealth = { triggerHealthSync() },
                    onTestNotification = {
                        WorkoutNotificationHelper.sendWorkoutNotification(
                            context,
                            "SYNOX Calisthenics • Alert Ready",
                            "Your daily workout alarm is active for ${formatClock(settings.workoutHour, settings.workoutMinute)}!"
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun HomeDashboardTab(
    weekPlan: List<DayPlan>,
    selectedDayOfWeek: Int,
    realTodayDayOfWeek: Int,
    onSelectDay: (Int) -> Unit,
    settings: UserSettings,
    logs: List<WorkoutLog>,
    todaySteps: Long,
    todayDistanceKm: Double,
    fitnessStatus: String,
    isHealthConnected: Boolean,
    onSyncHealth: () -> Unit,
    onStartWorkout: (DayPlan) -> Unit
) {
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            delay(1000L)
        }
    }

    val todayDate = LocalDate.now()
    val dateLabel = todayDate.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.US))
    val timeLabel = currentTime.format(DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.US))

    val targetTime = LocalTime.of(settings.workoutHour, settings.workoutMinute)
    val minsUntilWorkout = Duration.between(currentTime, targetTime).toMinutes()
    val countdownText = when {
        minsUntilWorkout in -45..0 -> "Workout window is LIVE now!"
        minsUntilWorkout > 0 -> "Workout in ${minsUntilWorkout / 60}h ${minsUntilWorkout % 60}m (${formatClock(settings.workoutHour, settings.workoutMinute)})"
        else -> "Scheduled daily at ${formatClock(settings.workoutHour, settings.workoutMinute)}"
    }

    val activePlan = weekPlan.find { it.dayOfWeek == selectedDayOfWeek } ?: weekPlan.first()
    val streak = CalorieAndStreakEngine.calculateStreak(logs)
    val todayCompleted = logs.any { it.date == todayDate.toString() }
    val walkCalories = CalorieAndStreakEngine.estimateWalkingCalories(todaySteps, settings.bodyWeightKg)
    val stepProgress = (todaySteps.toFloat() / settings.dailyStepGoal.coerceAtLeast(1L)).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        // Header Brand + Live Date/Time
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SYNOX CALISTHENICS",
                        color = AccentGreen,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "$dateLabel  •  $timeLabel",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AccentAmber.copy(alpha = 0.15f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Whatshot, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$streak d", color = AccentAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Countdown Pill
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CardDark)
                    .border(1.dp, AccentGreen.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(countdownText, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }

        // 7-Day Real Calendar Strip
        item {
            val dayLabels = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(weekPlan) { idx, plan ->
                    val isSelected = plan.dayOfWeek == selectedDayOfWeek
                    val isRealToday = plan.dayOfWeek == realTodayDayOfWeek
                    Column(
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) AccentGreen else CardDark)
                            .border(
                                width = if (isRealToday && !isSelected) 1.5.dp else 0.dp,
                                color = if (isRealToday) AccentCyan else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectDay(plan.dayOfWeek) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dayLabels[idx],
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color(0xFF04130B) else TextMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (plan.isRestDay) "REST" else "${plan.exercises.size} EX",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelected) Color(0xFF04130B) else if (plan.isRestDay) AccentAmber else TextPrimary
                        )
                        if (isRealToday) {
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color(0xFF04130B) else AccentCyan)
                            )
                        }
                    }
                }
            }
        }

        // Google Fit / Health Connect Walking & Steps Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF0F2027), Color(0xFF141E30)))
                    )
                    .border(1.dp, AccentCyan.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = AccentCyan)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Google Fit / Activity Sync", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(fitnessStatus, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    FilledTonalButton(
                        onClick = onSyncHealth,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AccentCyan.copy(alpha = 0.18f),
                            contentColor = AccentCyan
                        )
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHealthConnected) "Sync" else "Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatMini("Steps", "$todaySteps", AccentCyan)
                    StatMini("Distance", String.format(Locale.US, "%.2f km", todayDistanceKm), AccentGreen)
                    StatMini("Walk Burn", "$walkCalories kcal", AccentAmber)
                }

                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = AccentCyan,
                    trackColor = Color(0xFF1E293B)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${(stepProgress * 100).toInt()}% of ${settings.dailyStepGoal} daily step goal",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        // Selected Day Hero Card + Launch Guided Mode
        item {
            val totalSets = activePlan.exercises.sumOf { it.sets }
            val estKcal = CalorieAndStreakEngine.estimateWorkoutCalories(
                activePlan.exercises, totalSets, totalSets * 75, settings.bodyWeightKg
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(CardDark)
                    .border(1.dp, AccentGreen.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedDayOfWeek == realTodayDayOfWeek) "TODAY'S MISSION" else "SCHEDULED SESSION",
                            color = AccentGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = activePlan.title,
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(activePlan.subtitle, color = TextMuted, fontSize = 12.sp)
                    }
                    if (todayCompleted && selectedDayOfWeek == realTodayDayOfWeek) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Done",
                            tint = AccentGreen,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BadgePill("${activePlan.exercises.size} Exercises", Icons.Rounded.FitnessCenter)
                    BadgePill("$totalSets Sets", Icons.Rounded.Bolt)
                    BadgePill("~$estKcal kcal", Icons.Rounded.LocalFireDepartment)
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onStartWorkout(activePlan) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF04130B))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "START ONE-BY-ONE WORKOUT",
                        color = Color(0xFF04130B),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Exercise Lineup Preview with Live Mini Animations
        item {
            Text(
                text = "Workout Lineup (${activePlan.exercises.size})",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        itemsIndexed(activePlan.exercises) { index, ex ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExerciseKinematicAnimation(
                    animType = ex.animType,
                    isPlaying = true,
                    speed = 0.85f,
                    modifier = Modifier.size(72.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${index + 1}. ${ex.name}",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(ex.muscles, color = AccentCyan, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    val targetTxt = if (ex.mode == ExerciseMode.TIMER) "${ex.targetValue}s hold" else "${ex.targetValue} reps"
                    Text(
                        text = "${ex.sets} sets × $targetTxt  •  ${ex.restSeconds}s rest",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun GuidedWorkoutScreen(
    dayPlan: DayPlan,
    settings: UserSettings,
    audioCoach: AudioCoach,
    onExit: () -> Unit,
    onCompleteWorkout: (WorkoutLog) -> Unit
) {
    val exercises = dayPlan.exercises
    var currentExIdx by remember { mutableIntStateOf(0) }
    var currentSet by remember { mutableIntStateOf(1) }

    var isResting by remember { mutableStateOf(false) }
    var restRemaining by remember { mutableIntStateOf(0) }

    var isAnimPlaying by remember { mutableStateOf(true) }
    var animSpeed by remember { mutableFloatStateOf(1f) }
    var voiceEnabled by remember { mutableStateOf(settings.voiceCoachEnabled) }

    // Timer exercise state
    val currentEx = exercises[currentExIdx]
    var timerRemaining by remember(currentExIdx, currentSet) {
        mutableIntStateOf(currentEx.targetValue)
    }
    var timerRunning by remember(currentExIdx, currentSet) {
        mutableStateOf(false)
    }

    // Session metrics
    var elapsedWorkoutSeconds by remember { mutableIntStateOf(0) }
    var totalSetsDone by remember { mutableIntStateOf(0) }
    var totalRepsDone by remember { mutableIntStateOf(0) }
    var totalHoldSecsDone by remember { mutableIntStateOf(0) }
    val trainedMuscles = remember { mutableStateListOf<String>() }

    // Master workout stopwatch
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedWorkoutSeconds++
        }
    }

    // Speak exercise cue when exercise changes
    LaunchedEffect(currentExIdx) {
        val ex = exercises[currentExIdx]
        val desc = if (ex.mode == ExerciseMode.TIMER) "${ex.targetValue} seconds" else "${ex.targetValue} reps"
        audioCoach.speak("Exercise ${currentExIdx + 1}: ${ex.name}. ${ex.sets} sets of $desc.", voiceEnabled)
    }

    fun finishAllAndSave() {
        val kcal = CalorieAndStreakEngine.estimateWorkoutCalories(
            exercises = exercises,
            completedSetsCount = totalSetsDone.coerceAtLeast(1),
            durationSeconds = elapsedWorkoutSeconds,
            bodyWeightKg = settings.bodyWeightKg
        )
        audioCoach.speak("Workout complete! Amazing job. You burned approximately $kcal calories.", voiceEnabled)
        audioCoach.vibrate(250L)
        onCompleteWorkout(
            WorkoutLog(
                date = LocalDate.now().toString(),
                dayTitle = dayPlan.title,
                durationSeconds = elapsedWorkoutSeconds,
                caloriesBurned = kcal,
                totalSets = totalSetsDone,
                totalReps = totalRepsDone,
                totalHoldSeconds = totalHoldSecsDone,
                exercisesCompleted = exercises.size,
                musclesTrained = trainedMuscles.distinct()
            )
        )
    }

    fun advanceAfterSet() {
        totalSetsDone++
        if (currentEx.mode == ExerciseMode.TIMER) {
            totalHoldSecsDone += currentEx.targetValue
        } else {
            totalRepsDone += currentEx.targetValue
        }
        if (!trainedMuscles.contains(currentEx.muscleGroup)) {
            trainedMuscles.add(currentEx.muscleGroup)
        }
        audioCoach.beep(high = true, enabled = settings.soundEffectsEnabled)
        audioCoach.vibrate(90L)

        val isLastSetOfEx = currentSet >= currentEx.sets
        val isLastExercise = currentExIdx >= exercises.lastIndex

        if (isLastSetOfEx && isLastExercise) {
            finishAllAndSave()
        } else {
            isResting = true
            restRemaining = currentEx.restSeconds
            if (isLastSetOfEx) {
                currentExIdx++
                currentSet = 1
                audioCoach.speak("Rest ${currentEx.restSeconds} seconds. Up next: ${exercises[currentExIdx].name}", voiceEnabled)
            } else {
                currentSet++
                audioCoach.speak("Set complete. Rest ${currentEx.restSeconds} seconds.", voiceEnabled)
            }
        }
    }

    // Countdown loop for TIMER exercises
    LaunchedEffect(timerRunning, currentExIdx, currentSet, isResting) {
        if (!timerRunning || isResting || currentEx.mode != ExerciseMode.TIMER) return@LaunchedEffect
        while (timerRunning && timerRemaining > 0) {
            delay(1000L)
            timerRemaining--
            if (timerRemaining in 1..3) {
                audioCoach.beep(high = false, enabled = settings.soundEffectsEnabled)
            }
            if (timerRemaining == 0) {
                timerRunning = false
                advanceAfterSet()
            }
        }
    }

    // Countdown loop for Rest Timer
    LaunchedEffect(isResting) {
        if (!isResting) return@LaunchedEffect
        while (isResting && restRemaining > 0) {
            delay(1000L)
            restRemaining--
            if (restRemaining in 1..3) {
                audioCoach.beep(high = false, enabled = settings.soundEffectsEnabled)
            }
            if (restRemaining == 0) {
                isResting = false
                audioCoach.beep(high = true, enabled = settings.soundEffectsEnabled)
                audioCoach.vibrate(110L)
                audioCoach.speak("Rest over. Begin ${exercises[currentExIdx].name}, set $currentSet.", voiceEnabled)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onExit) {
                Icon(Icons.Rounded.Close, contentDescription = "Exit", tint = TextPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "EXERCISE ${currentExIdx + 1} OF ${exercises.size}",
                    color = AccentGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = formatDuration(elapsedWorkoutSeconds),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = { voiceEnabled = !voiceEnabled }) {
                Icon(
                    if (voiceEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = "Voice",
                    tint = if (voiceEnabled) AccentCyan else TextMuted
                )
            }
        }

        // Overall Workout Progress Bar
        LinearProgressIndicator(
            progress = { (currentExIdx.toFloat() + (currentSet - 1f) / currentEx.sets.coerceAtLeast(1)) / exercises.size.coerceAtLeast(1) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = AccentGreen,
            trackColor = CardElevated
        )

        if (isResting) {
            // Smart Rest Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("REST & RECOVER", color = AccentCyan, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(16.dp))
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                    CircularProgressIndicator(
                        progress = { restRemaining.toFloat() / currentEx.restSeconds.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 12.dp,
                        color = AccentCyan,
                        trackColor = CardElevated
                    )
                    Text(
                        text = "${restRemaining}s",
                        color = TextPrimary,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "UP NEXT: ${exercises[currentExIdx].name} (Set $currentSet/${exercises[currentExIdx].sets})",
                    color = TextMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { restRemaining += 15 }) {
                        Text("+15s", color = AccentCyan, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { isResting = false },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                    ) {
                        Text("SKIP REST", color = Color(0xFF04130B), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else {
            // Active Exercise Player
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                // Animation Canvas + Speed/Pause Controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp)
                ) {
                    ExerciseKinematicAnimation(
                        animType = currentEx.animType,
                        isPlaying = isAnimPlaying,
                        speed = animSpeed,
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallControlChip(if (animSpeed == 1f) "1.0x" else "0.5x") {
                            animSpeed = if (animSpeed == 1f) 0.5f else 1f
                        }
                        SmallControlChip(if (isAnimPlaying) "Pause" else "Play") {
                            isAnimPlaying = !isAnimPlaying
                        }
                    }
                }

                // Exercise Name, Muscles & Cue
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = currentEx.name,
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = currentEx.muscles,
                        color = AccentCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = currentEx.cue,
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                // Set Progress Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (s in 1..currentEx.sets) {
                        val done = s < currentSet
                        val active = s == currentSet
                        Box(
                            modifier = Modifier
                                .size(if (active) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        done -> AccentGreen
                                        active -> AccentCyan.copy(alpha = 0.22f)
                                        else -> CardElevated
                                    }
                                )
                                .border(
                                    width = if (active) 2.dp else 0.dp,
                                    color = if (active) AccentCyan else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$s",
                                color = if (done) Color(0xFF04130B) else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Timer vs Rep Action Block
                if (currentEx.mode == ExerciseMode.TIMER) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${timerRemaining}s",
                            color = AccentGreen,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { timerRemaining += 10 }) {
                                Text("+10s", color = AccentCyan)
                            }
                            Button(
                                onClick = { timerRunning = !timerRunning },
                                modifier = Modifier.height(50.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (timerRunning) AccentAmber else AccentGreen
                                )
                            ) {
                                Icon(
                                    if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF04130B)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (timerRunning) "PAUSE TIMER" else "START TIMER",
                                    color = Color(0xFF04130B),
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            OutlinedButton(onClick = {
                                timerRunning = false
                                advanceAfterSet()
                            }) {
                                Text("DONE", color = AccentGreen)
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "SET $currentSet OF ${currentEx.sets}  •  TARGET ${currentEx.targetValue} REPS",
                            color = AccentAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { advanceAfterSet() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF04130B))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "COMPLETE SET $currentSet",
                                color = Color(0xFF04130B),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // Bottom Prev / Skip Exercise Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                enabled = currentExIdx > 0,
                onClick = {
                    isResting = false
                    timerRunning = false
                    currentExIdx--
                    currentSet = 1
                }
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = null)
                Text("Prev Exercise")
            }
            TextButton(
                onClick = {
                    isResting = false
                    timerRunning = false
                    if (currentExIdx < exercises.lastIndex) {
                        currentExIdx++
                        currentSet = 1
                    } else {
                        finishAllAndSave()
                    }
                }
            ) {
                Text(if (currentExIdx < exercises.lastIndex) "Skip Exercise" else "Finish Workout")
                Icon(Icons.Rounded.SkipNext, contentDescription = null)
            }
        }
    }
}

@Composable
fun WorkoutCompletionScreen(
    log: WorkoutLog,
    todaySteps: Long,
    todayDistanceKm: Double,
    bodyWeightKg: Float,
    streak: Int,
    onDone: () -> Unit
) {
    val walkBurn = CalorieAndStreakEngine.estimateWalkingCalories(todaySteps, bodyWeightKg)
    val totalDailyBurn = log.caloriesBurned + walkBurn

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(AccentGreen.copy(alpha = 0.16f))
                    .border(2.dp, AccentGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("SESSION CRUSHED!", color = AccentGreen, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, letterSpacing = 1.5.sp)
            Text(log.dayTitle, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
            Text("Logged automatically to Daily & Weekly Analytics", color = TextMuted, fontSize = 12.sp)
        }

        // Big Calorie Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1F140A), Color(0xFF171C28))))
                    .border(1.dp, AccentAmber.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(32.dp))
                Text("${log.caloriesBurned} kcal", color = AccentAmber, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
                Text("WORKOUT CALORIES BURNED", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color(0xFF283244))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Total Active Burn Today (Workout + $todaySteps Steps): $totalDailyBurn kcal",
                    color = AccentCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Metric Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryBox("Duration", formatDuration(log.durationSeconds), AccentCyan, Modifier.weight(1f))
                SummaryBox("Sets Done", "${log.totalSets}", AccentGreen, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryBox("Total Reps", "${log.totalReps}", AccentAmber, Modifier.weight(1f))
                SummaryBox("Streak", "$streak Days", AccentGreen, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryBox("Hold Time", "${log.totalHoldSeconds}s", AccentCyan, Modifier.weight(1f))
                SummaryBox("Walked Today", String.format(Locale.US, "%.2f km", todayDistanceKm), AccentAmber, Modifier.weight(1f))
            }
        }

        // Muscles Hit
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardDark)
                    .padding(16.dp)
            ) {
                Text("Muscles Stimulated", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (log.musclesTrained.isEmpty()) "Full Body" else log.musclesTrained.joinToString("  •  "),
                    color = AccentGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
            ) {
                Text("VIEW ANALYTICS DASHBOARD", color = Color(0xFF04130B), fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun EditPlanTab(
    weekPlan: List<DayPlan>,
    initialDay: Int,
    onUpdateWeekPlan: (List<DayPlan>) -> Unit,
    onResetDefaults: () -> Unit
) {
    var editingDay by remember { mutableIntStateOf(initialDay) }
    var showAddDialog by remember { mutableStateOf(false) }

    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val currentDay = weekPlan.find { it.dayOfWeek == editingDay } ?: weekPlan.first()

    fun updateCurrentDay(transform: (DayPlan) -> DayPlan) {
        val updated = weekPlan.map { if (it.dayOfWeek == editingDay) transform(it) else it }
        onUpdateWeekPlan(updated)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Edit Workout Plan", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Customize sets, reps, timers & exercises", color = TextMuted, fontSize = 12.sp)
                }
                TextButton(onClick = onResetDefaults) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = AccentAmber)
                }
            }
        }

        // Day Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(dayNames) { idx, name ->
                    val dNum = idx + 1
                    FilterChip(
                        selected = editingDay == dNum,
                        onClick = { editingDay = dNum },
                        label = { Text(name, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentGreen,
                            selectedLabelColor = Color(0xFF04130B)
                        )
                    )
                }
            }
        }

        // Day Header + Add Button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(currentDay.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("${currentDay.exercises.size} exercises • ${currentDay.exercises.sumOf { it.sets }} total sets", color = TextMuted, fontSize = 12.sp)
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFF04130B), modifier = Modifier.size(18.dp))
                    Text("Add", color = Color(0xFF04130B), fontWeight = FontWeight.Bold)
                }
            }
        }

        // Editable Exercise Cards
        itemsIndexed(currentDay.exercises, key = { _, ex -> ex.id }) { idx, ex ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardDark)
                    .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("${ex.muscles} • ${ex.muscleGroup}", color = AccentCyan, fontSize = 11.sp)
                    }
                    Row {
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                updateCurrentDay { d ->
                                    val m = d.exercises.toMutableList()
                                    val tmp = m[idx - 1]
                                    m[idx - 1] = m[idx]
                                    m[idx] = tmp
                                    d.copy(exercises = m)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up", tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            enabled = idx < currentDay.exercises.lastIndex,
                            onClick = {
                                updateCurrentDay { d ->
                                    val m = d.exercises.toMutableList()
                                    val tmp = m[idx + 1]
                                    m[idx + 1] = m[idx]
                                    m[idx] = tmp
                                    d.copy(exercises = m)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down", tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                updateCurrentDay { d ->
                                    d.copy(exercises = d.exercises.filterNot { it.id == ex.id })
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = AccentRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Mode Switch + Steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperControl(
                        label = "Sets",
                        value = "${ex.sets}",
                        onDec = {
                            if (ex.sets > 1) {
                                updateCurrentDay { d ->
                                    d.copy(exercises = d.exercises.map {
                                        if (it.id == ex.id) it.copy(sets = it.sets - 1) else it
                                    })
                                }
                            }
                        },
                        onInc = {
                            if (ex.sets < 12) {
                                updateCurrentDay { d ->
                                    d.copy(exercises = d.exercises.map {
                                        if (it.id == ex.id) it.copy(sets = it.sets + 1) else it
                                    })
                                }
                            }
                        }
                    )

                    StepperControl(
                        label = if (ex.mode == ExerciseMode.TIMER) "Sec" else "Reps",
                        value = "${ex.targetValue}",
                        onDec = {
                            val step = if (ex.mode == ExerciseMode.TIMER) 5 else 1
                            if (ex.targetValue > step) {
                                updateCurrentDay { d ->
                                    d.copy(exercises = d.exercises.map {
                                        if (it.id == ex.id) it.copy(targetValue = it.targetValue - step) else it
                                    })
                                }
                            }
                        },
                        onInc = {
                            val step = if (ex.mode == ExerciseMode.TIMER) 5 else 1
                            updateCurrentDay { d ->
                                d.copy(exercises = d.exercises.map {
                                    if (it.id == ex.id) it.copy(targetValue = it.targetValue + step) else it
                                })
                            }
                        }
                    )

                    StepperControl(
                        label = "Rest",
                        value = "${ex.restSeconds}s",
                        onDec = {
                            if (ex.restSeconds >= 15) {
                                updateCurrentDay { d ->
                                    d.copy(exercises = d.exercises.map {
                                        if (it.id == ex.id) it.copy(restSeconds = it.restSeconds - 15) else it
                                    })
                                }
                            }
                        },
                        onInc = {
                            if (ex.restSeconds < 180) {
                                updateCurrentDay { d ->
                                    d.copy(exercises = d.exercises.map {
                                        if (it.id == ex.id) it.copy(restSeconds = it.restSeconds + 15) else it
                                    })
                                }
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FilterChip(
                        selected = ex.mode == ExerciseMode.REPS,
                        onClick = {
                            updateCurrentDay { d ->
                                d.copy(exercises = d.exercises.map {
                                    if (it.id == ex.id) it.copy(mode = ExerciseMode.REPS) else it
                                })
                            }
                        },
                        label = { Text("Reps Mode", fontSize = 11.sp) }
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = ex.mode == ExerciseMode.TIMER,
                        onClick = {
                            updateCurrentDay { d ->
                                d.copy(exercises = d.exercises.map {
                                    if (it.id == ex.id) it.copy(mode = ExerciseMode.TIMER) else it
                                })
                            }
                        },
                        label = { Text("Timer Mode", fontSize = 11.sp) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddExerciseDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { newEx ->
                updateCurrentDay { d -> d.copy(isRestDay = false, exercises = d.exercises + newEx) }
                showAddDialog = false
            }
        )
    }
}

@Composable
fun AddExerciseDialog(
    onDismiss: () -> Unit,
    onAdd: (Exercise) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var muscles by remember { mutableStateOf("Full Body") }
    var setsText by remember { mutableStateOf("3") }
    var targetText by remember { mutableStateOf("12") }
    var isTimer by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardDark,
        title = { Text("Add Custom Exercise", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = muscles,
                    onValueChange = { muscles = it },
                    label = { Text("Target Muscles") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Sets") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (isTimer) "Seconds" else "Reps") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isTimer, onCheckedChange = { isTimer = it })
                    Text("Use Countdown Timer instead of Reps", color = TextPrimary, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim().ifEmpty { "Custom Exercise" }
                    onAdd(
                        Exercise(
                            name = cleanName,
                            muscles = muscles.trim().ifEmpty { "Full Body" },
                            muscleGroup = "Core",
                            sets = setsText.toIntOrNull()?.coerceIn(1, 12) ?: 3,
                            targetValue = targetText.toIntOrNull()?.coerceIn(5, 300) ?: 12,
                            mode = if (isTimer) ExerciseMode.TIMER else ExerciseMode.REPS,
                            restSeconds = 60,
                            cue = "Focus on full range of motion and strict control.",
                            animType = if (isTimer) "plank" else "pushup"
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
            ) {
                Text("Add", color = Color(0xFF04130B), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

@Composable
fun AnalyticsTab(
    logs: List<WorkoutLog>,
    stepRecords: Map<String, DailyStepRecord>,
    todaySteps: Long,
    todayDistanceKm: Double,
    settings: UserSettings,
    onSyncHealth: () -> Unit
) {
    val today = LocalDate.now()
    val last7Dates = (6 downTo 0).map { today.minusDays(it.toLong()) }

    val dailyCalories = last7Dates.map { d ->
        val dStr = d.toString()
        val wKcal = logs.filter { it.date == dStr }.sumOf { it.caloriesBurned }
        val steps = if (d == today) todaySteps else (stepRecords[dStr]?.steps ?: 0L)
        val walkKcal = CalorieAndStreakEngine.estimateWalkingCalories(steps, settings.bodyWeightKg)
        d.format(DateTimeFormatter.ofPattern("E", Locale.US)).take(3) to (wKcal + walkKcal).toFloat()
    }

    val dailyStepsChart = last7Dates.map { d ->
        val dStr = d.toString()
        val steps = if (d == today) todaySteps else (stepRecords[dStr]?.steps ?: 0L)
        d.format(DateTimeFormatter.ofPattern("E", Locale.US)).take(3) to steps.toFloat()
    }

    val dailySetsChart = last7Dates.map { d ->
        val dStr = d.toString()
        val sets = logs.filter { it.date == dStr }.sumOf { it.totalSets }
        d.format(DateTimeFormatter.ofPattern("E", Locale.US)).take(3) to sets.toFloat()
    }

    val weeklyTotalKcal = dailyCalories.sumOf { it.second.toInt() }
    val weeklyTotalSteps = dailyStepsChart.sumOf { it.second.toLong() }
    val weeklyTotalKm = last7Dates.sumOf { d ->
        if (d == today) todayDistanceKm else (stepRecords[d.toString()]?.distanceKm ?: 0.0)
    }
    val weeklyWorkouts = logs.count { log -> last7Dates.any { it.toString() == log.date } }

    val todayWorkoutKcal = logs.filter { it.date == today.toString() }.sumOf { it.caloriesBurned }
    val todayWalkKcal = CalorieAndStreakEngine.estimateWalkingCalories(todaySteps, settings.bodyWeightKg)
    val streak = CalorieAndStreakEngine.calculateStreak(logs)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Daily & Weekly Analytics", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Auto-tracked workouts, burn & Google Fit steps", color = TextMuted, fontSize = 12.sp)
                }
                IconButton(onClick = onSyncHealth) {
                    Icon(Icons.Rounded.Sync, contentDescription = "Sync", tint = AccentCyan)
                }
            }
        }

        // Daily Snapshot Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardDark)
                    .border(1.dp, AccentGreen.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Text("TODAY'S PERFORMANCE", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatMini("Total Burn", "${todayWorkoutKcal + todayWalkKcal} kcal", AccentAmber)
                    StatMini("Workout", "$todayWorkoutKcal kcal", AccentGreen)
                    StatMini("Walked", String.format(Locale.US, "%.2f km", todayDistanceKm), AccentCyan)
                }
            }
        }

        // Weekly Totals Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryBox("7d Calories", "$weeklyTotalKcal kcal", AccentAmber, Modifier.weight(1f))
                SummaryBox("7d Distance", String.format(Locale.US, "%.1f km", weeklyTotalKm), AccentCyan, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryBox("7d Workouts", "$weeklyWorkouts sessions", AccentGreen, Modifier.weight(1f))
                SummaryBox("Streak / Steps", "$streak d • ${weeklyTotalSteps / 1000}k", AccentAmber, Modifier.weight(1f))
            }
        }

        // Weekly Calories Bar Chart
        item {
            WeeklyBarChartCard(
                title = "7-Day Active Calories (Workout + Walking)",
                unit = "kcal",
                data = dailyCalories,
                barColor = AccentAmber
            )
        }

        // Weekly Steps Bar Chart
        item {
            WeeklyBarChartCard(
                title = "7-Day Walking Steps (Google Fit / Sensor)",
                unit = "steps",
                data = dailyStepsChart,
                barColor = AccentCyan
            )
        }

        // Weekly Sets Volume Chart
        item {
            WeeklyBarChartCard(
                title = "7-Day Calisthenics Sets Completed",
                unit = "sets",
                data = dailySetsChart,
                barColor = AccentGreen
            )
        }

        // Recent Workout History
        item {
            Text("Recent Workout History", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    "Complete your first workout to populate history logs!",
                    color = TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardDark)
                        .padding(16.dp)
                )
            }
        } else {
            items(logs.take(10)) { log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardDark)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(log.dayTitle, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("${log.date} • ${log.totalSets} sets • ${formatDuration(log.durationSeconds)}", color = TextMuted, fontSize = 12.sp)
                    }
                    Text("${log.caloriesBurned} kcal", color = AccentAmber, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun WeeklyBarChartCard(
    title: String,
    unit: String,
    data: List<Pair<String, Float>>,
    barColor: Color
) {
    val maxVal = (data.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardDark)
            .padding(16.dp)
    ) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(14.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val barWidth = size.width / (data.size * 2f)
            val spacing = size.width / data.size
            data.forEachIndexed { idx, (_, value) ->
                val ratio = (value / maxVal).coerceIn(0.05f, 1f)
                val barH = size.height * ratio
                val x = idx * spacing + (spacing - barWidth) / 2f
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = if (value > 0f) barColor else Color(0xFF334155),
                    topLeft = Offset(x, size.height - barH),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            data.forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (value >= 1000f) String.format(Locale.US, "%.1fk", value / 1000f) else "${value.toInt()}",
                        color = barColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(label, color = TextMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsAndRemindersTab(
    settings: UserSettings,
    fitnessStatus: String,
    isHealthConnected: Boolean,
    onUpdateSettings: (UserSettings) -> Unit,
    onSyncHealth: () -> Unit,
    onTestNotification: () -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item {
            Text("Reminders & Sync", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Alarm notifications, Google Fit & calorie profile", color = TextMuted, fontSize = 12.sp)
        }

        // Daily Workout Alarm Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardDark)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = AccentGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("Daily Workout Alarm", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Switch(
                        checked = settings.reminderEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(reminderEnabled = it)) }
                    )
                }

                Text(
                    text = formatClock(settings.workoutHour, settings.workoutMinute),
                    color = AccentGreen,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StepperControl(
                        label = "Hour",
                        value = "${settings.workoutHour}",
                        onDec = {
                            val h = (settings.workoutHour + 23) % 24
                            onUpdateSettings(settings.copy(workoutHour = h))
                        },
                        onInc = {
                            val h = (settings.workoutHour + 1) % 24
                            onUpdateSettings(settings.copy(workoutHour = h))
                        }
                    )
                    StepperControl(
                        label = "Minute",
                        value = String.format(Locale.US, "%02d", settings.workoutMinute),
                        onDec = {
                            val m = (settings.workoutMinute + 55) % 60
                            onUpdateSettings(settings.copy(workoutMinute = m))
                        },
                        onInc = {
                            val m = (settings.workoutMinute + 5) % 60
                            onUpdateSettings(settings.copy(workoutMinute = m))
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onTestNotification,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                    ) {
                        Text("Test Notification", color = Color(0xFF04130B), fontWeight = FontWeight.Bold)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                } catch (_: Exception) {}
                            }
                        ) {
                            Text("Exact Alarm", color = AccentCyan, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Google Fit / Health Connect Integration Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardDark)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Google Fit / Health Connect", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(fitnessStatus, color = if (isHealthConnected) AccentGreen else AccentAmber, fontSize = 12.sp)
                Text(
                    "To sync Google Fit steps & walking distance automatically: Open Google Fit → Profile → Settings → turn ON 'Sync Fit with Health Connect', then tap Connect below.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Button(
                    onClick = onSyncHealth,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = Color(0xFF04130B))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isHealthConnected) "SYNC NOW" else "CONNECT HEALTH CONNECT / GOOGLE FIT",
                        color = Color(0xFF04130B),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Personal Calorie Profile & Audio Settings
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardDark)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Calorie & Coaching Profile", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StepperControl(
                        label = "Body Weight",
                        value = "${settings.bodyWeightKg.toInt()} kg",
                        onDec = {
                            if (settings.bodyWeightKg > 35f) {
                                onUpdateSettings(settings.copy(bodyWeightKg = settings.bodyWeightKg - 1f))
                            }
                        },
                        onInc = {
                            if (settings.bodyWeightKg < 180f) {
                                onUpdateSettings(settings.copy(bodyWeightKg = settings.bodyWeightKg + 1f))
                            }
                        }
                    )
                    StepperControl(
                        label = "Step Goal",
                        value = "${settings.dailyStepGoal}",
                        onDec = {
                            if (settings.dailyStepGoal > 2000L) {
                                onUpdateSettings(settings.copy(dailyStepGoal = settings.dailyStepGoal - 1000L))
                            }
                        },
                        onInc = {
                            if (settings.dailyStepGoal < 30000L) {
                                onUpdateSettings(settings.copy(dailyStepGoal = settings.dailyStepGoal + 1000L))
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Voice Coach (Spoken Cues)", color = TextPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.voiceCoachEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(voiceCoachEnabled = it)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Countdown Beeps", color = TextPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.soundEffectsEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(soundEffectsEnabled = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column {
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun BadgePill(text: String, icon: ImageVector) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CardElevated)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SmallControlChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC0F172A))
            .border(1.dp, AccentCyan.copy(alpha = 0.4f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SummaryBox(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CardDark)
            .padding(14.dp)
    ) {
        Text(title, color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = color, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun StepperControl(
    label: String,
    value: String,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(CardElevated)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(onClick = onDec, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = AccentAmber, modifier = Modifier.size(16.dp))
            }
            Text(
                text = value,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            IconButton(onClick = onInc, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = AccentGreen, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}

private fun formatClock(hour24: Int, minute: Int): String {
    val amPm = if (hour24 >= 12) "PM" else "AM"
    val h12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
}
