package com.synox.calisthenics

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

enum class ExerciseMode { REPS, TIMER }

data class Exercise(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val muscles: String,
    val muscleGroup: String,
    val sets: Int,
    val targetValue: Int, // reps or seconds
    val mode: ExerciseMode,
    val restSeconds: Int,
    val cue: String,
    val animType: String,
    val metValue: Float = 6.5f
)

data class DayPlan(
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val title: String,
    val subtitle: String,
    val isRestDay: Boolean,
    val exercises: List<Exercise>
)

data class WorkoutLog(
    val id: String = UUID.randomUUID().toString(),
    val date: String, // YYYY-MM-DD
    val dayTitle: String,
    val durationSeconds: Int,
    val caloriesBurned: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalHoldSeconds: Int,
    val exercisesCompleted: Int,
    val musclesTrained: List<String>,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class DailyStepRecord(
    val date: String, // YYYY-MM-DD
    val steps: Long,
    val distanceKm: Double,
    val source: String
)

data class UserSettings(
    val workoutHour: Int = 18,
    val workoutMinute: Int = 0,
    val reminderEnabled: Boolean = true,
    val bodyWeightKg: Float = 75f,
    val dailyStepGoal: Long = 8000L,
    val voiceCoachEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true
)

object DefaultWorkoutPlans {
    fun getDefaultWeek(): List<DayPlan> = listOf(
        DayPlan(
            dayOfWeek = 1,
            title = "Push Power",
            subtitle = "Chest, Front & Side Delts, Triceps",
            isRestDay = false,
            exercises = listOf(
                Exercise(
                    name = "Standard Push-Ups",
                    muscles = "Mid Chest, Triceps",
                    muscleGroup = "Chest",
                    sets = 4, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Chest to floor, 2s controlled lowering, lock core.",
                    animType = "pushup", metValue = 7.5f
                ),
                Exercise(
                    name = "Pike Push-Ups",
                    muscles = "Front & Side Delts",
                    muscleGroup = "Shoulders",
                    sets = 3, targetValue = 10, mode = ExerciseMode.REPS, restSeconds = 75,
                    cue = "Hips high in an inverted V, move head forward of hands.",
                    animType = "pike_pushup", metValue = 7.8f
                ),
                Exercise(
                    name = "Wide-Grip Push-Ups",
                    muscles = "Outer & Lower Chest",
                    muscleGroup = "Chest",
                    sets = 3, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Hands wide, elbows angled 45°, feel deep chest stretch.",
                    animType = "pushup", metValue = 7.2f
                ),
                Exercise(
                    name = "Floor Tricep Extensions",
                    muscles = "Triceps Long Head",
                    muscleGroup = "Arms",
                    sets = 3, targetValue = 10, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Lower forearms to floor from plank, press back smoothly.",
                    animType = "tricep_ext", metValue = 6.5f
                ),
                Exercise(
                    name = "Diamond Push-Ups",
                    muscles = "Inner Chest, Triceps",
                    muscleGroup = "Arms",
                    sets = 3, targetValue = 10, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Thumbs & index fingers close, keep elbows tucked tight.",
                    animType = "diamond_pushup", metValue = 8.0f
                ),
                Exercise(
                    name = "Doorframe Lateral Press",
                    muscles = "Side Delts",
                    muscleGroup = "Shoulders",
                    sets = 3, targetValue = 30, mode = ExerciseMode.TIMER, restSeconds = 45,
                    cue = "Push wrists outward hard against doorframe at 75% effort.",
                    animType = "wall_press", metValue = 4.8f
                )
            )
        ),
        DayPlan(
            dayOfWeek = 2,
            title = "Pull & Arms",
            subtitle = "Lats, Upper Back, Rear Delts, Biceps, Forearms",
            isRestDay = false,
            exercises = listOf(
                Exercise(
                    name = "Floor Sliding Pull-Ups",
                    muscles = "Lats, Upper Back",
                    muscleGroup = "Back",
                    sets = 4, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 75,
                    cue = "Lie chest down on smooth floor/towel, drive elbows to ribs.",
                    animType = "floor_pullup", metValue = 7.2f
                ),
                Exercise(
                    name = "Back Widows",
                    muscles = "Rhomboids, Rear Delts",
                    muscleGroup = "Back",
                    sets = 4, targetValue = 14, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Drive elbows into floor to lift upper back, 2s squeeze.",
                    animType = "back_widow", metValue = 6.2f
                ),
                Exercise(
                    name = "Prone Y-T-W Raises",
                    muscles = "Mid/Lower Traps, Rear Delts",
                    muscleGroup = "Back",
                    sets = 3, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Thumbs pointed up, squeeze shoulder blades slowly.",
                    animType = "ytw_raise", metValue = 5.5f
                ),
                Exercise(
                    name = "Leg-Resisted Bicep Curls",
                    muscles = "Biceps",
                    muscleGroup = "Arms",
                    sets = 4, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 45,
                    cue = "Hook towel under thigh, resist smoothly with leg downward.",
                    animType = "leg_curl_bicep", metValue = 6.0f
                ),
                Exercise(
                    name = "Superman Pulls",
                    muscles = "Lower Back, Lats",
                    muscleGroup = "Back",
                    sets = 3, targetValue = 14, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Lift chest, pull elbows back tight, control return.",
                    animType = "superman", metValue = 5.8f
                ),
                Exercise(
                    name = "Fingertip Plank Hold",
                    muscles = "Forearms, Grip, Core",
                    muscleGroup = "Core",
                    sets = 3, targetValue = 35, mode = ExerciseMode.TIMER, restSeconds = 45,
                    cue = "Brace abs hard, drop to palms only if fingers buckle.",
                    animType = "plank", metValue = 5.5f
                )
            )
        ),
        DayPlan(
            dayOfWeek = 3,
            title = "Legs & Core",
            subtitle = "Quads, Hamstrings, Glutes, Calves, Abs",
            isRestDay = false,
            exercises = listOf(
                Exercise(
                    name = "Tempo Bodyweight Squats",
                    muscles = "Quads, Glutes",
                    muscleGroup = "Legs",
                    sets = 4, targetValue = 18, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "3s slow descent, 1s pause at bottom, explode upward.",
                    animType = "squat", metValue = 7.5f
                ),
                Exercise(
                    name = "Sliding Hamstring Curls",
                    muscles = "Hamstrings, Glutes",
                    muscleGroup = "Legs",
                    sets = 4, targetValue = 10, mode = ExerciseMode.REPS, restSeconds = 75,
                    cue = "Keep hips bridged high, slide heels out and curl back.",
                    animType = "hamstring_slide", metValue = 6.8f
                ),
                Exercise(
                    name = "Reverse Lunges",
                    muscles = "Quads, Glutes",
                    muscleGroup = "Legs",
                    sets = 3, targetValue = 24, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "12 per leg. Upright torso, drive through front heel.",
                    animType = "lunge", metValue = 7.5f
                ),
                Exercise(
                    name = "Single-Leg Glute Bridges",
                    muscles = "Glutes, Hamstrings",
                    muscleGroup = "Legs",
                    sets = 3, targetValue = 24, mode = ExerciseMode.REPS, restSeconds = 45,
                    cue = "12 per leg. Pause 2s at top with full glute squeeze.",
                    animType = "glute_bridge", metValue = 6.0f
                ),
                Exercise(
                    name = "Single-Leg Calf Raises",
                    muscles = "Calves (Gastrocnemius)",
                    muscleGroup = "Legs",
                    sets = 4, targetValue = 30, mode = ExerciseMode.REPS, restSeconds = 30,
                    cue = "15 per leg. Full stretch at bottom, pause at peak.",
                    animType = "calf_raise", metValue = 5.0f
                ),
                Exercise(
                    name = "Lying Leg Raises",
                    muscles = "Lower Abs, Hip Flexors",
                    muscleGroup = "Core",
                    sets = 3, targetValue = 14, mode = ExerciseMode.REPS, restSeconds = 45,
                    cue = "Press lower back flat into floor, lower legs slowly.",
                    animType = "leg_raise", metValue = 6.5f
                ),
                Exercise(
                    name = "Hollow Body Hold",
                    muscles = "Deep Core (TVA)",
                    muscleGroup = "Core",
                    sets = 3, targetValue = 35, mode = ExerciseMode.TIMER, restSeconds = 45,
                    cue = "Ribs tucked down, zero lower-back gap from floor.",
                    animType = "hollow_hold", metValue = 6.0f
                )
            )
        ),
        DayPlan(
            dayOfWeek = 4,
            title = "Active Recovery",
            subtitle = "Rest, Mobility & Light Walking",
            isRestDay = true,
            exercises = listOf(
                Exercise(
                    name = "Full-Body Mobility Flow",
                    muscles = "Joints, Spine, Hips",
                    muscleGroup = "Core",
                    sets = 2, targetValue = 60, mode = ExerciseMode.TIMER, restSeconds = 30,
                    cue = "Slow cat-cow, hip circles, and shoulder openers.",
                    animType = "superman", metValue = 3.2f
                ),
                Exercise(
                    name = "Dead Bug Core Activation",
                    muscles = "Deep Core, Posture",
                    muscleGroup = "Core",
                    sets = 2, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 30,
                    cue = "Slow opposite arm-leg extension with flat lower back.",
                    animType = "hollow_hold", metValue = 3.8f
                )
            )
        ),
        DayPlan(
            dayOfWeek = 5,
            title = "Full Upper Strength",
            subtitle = "Chest, Back, Shoulders, Arms Volume",
            isRestDay = false,
            exercises = listOf(
                Exercise(
                    name = "Pseudo-Planche Push-Ups",
                    muscles = "Upper Chest, Front Delts",
                    muscleGroup = "Chest",
                    sets = 4, targetValue = 10, mode = ExerciseMode.REPS, restSeconds = 75,
                    cue = "Hands near ribs, lean shoulders forward throughout.",
                    animType = "pushup", metValue = 8.2f
                ),
                Exercise(
                    name = "Floor Sliding Pull-Ups",
                    muscles = "Lats, Biceps",
                    muscleGroup = "Back",
                    sets = 4, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 75,
                    cue = "Slow 3s return to extended arm position.",
                    animType = "floor_pullup", metValue = 7.2f
                ),
                Exercise(
                    name = "Archer Push-Ups",
                    muscles = "Chest, Triceps",
                    muscleGroup = "Chest",
                    sets = 3, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "6 per side. Shift weight over working arm, opposite straight.",
                    animType = "diamond_pushup", metValue = 8.4f
                ),
                Exercise(
                    name = "Reverse Snow Angels",
                    muscles = "Rear Delts, Upper Back",
                    muscleGroup = "Back",
                    sets = 3, targetValue = 14, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Keep straight arms hovering off floor through full arc.",
                    animType = "ytw_raise", metValue = 5.6f
                ),
                Exercise(
                    name = "Doorframe Lateral Press",
                    muscles = "Side Delts",
                    muscleGroup = "Shoulders",
                    sets = 3, targetValue = 30, mode = ExerciseMode.TIMER, restSeconds = 45,
                    cue = "Max outward isometric tension at 30° from sides.",
                    animType = "wall_press", metValue = 4.8f
                ),
                Exercise(
                    name = "Arm Finisher: Diamond Push-Ups",
                    muscles = "Triceps, Inner Chest",
                    muscleGroup = "Arms",
                    sets = 3, targetValue = 12, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Controlled tempo, squeeze triceps at lockout.",
                    animType = "diamond_pushup", metValue = 8.0f
                )
            )
        ),
        DayPlan(
            dayOfWeek = 6,
            title = "Athletic Lower & Abs",
            subtitle = "Explosive Legs, Obliques & Conditioning",
            isRestDay = false,
            exercises = listOf(
                Exercise(
                    name = "Split Squats",
                    muscles = "Quads, Glutes",
                    muscleGroup = "Legs",
                    sets = 4, targetValue = 24, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "12 per leg. Stay low with constant quad tension.",
                    animType = "lunge", metValue = 7.6f
                ),
                Exercise(
                    name = "Glute Bridge Walkouts",
                    muscles = "Hamstrings, Lower Back",
                    muscleGroup = "Legs",
                    sets = 3, targetValue = 10, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "Walk heels out to near-straight while hips stay lifted.",
                    animType = "hamstring_slide", metValue = 6.8f
                ),
                Exercise(
                    name = "Lateral Lunges",
                    muscles = "Inner Thighs, Glutes",
                    muscleGroup = "Legs",
                    sets = 3, targetValue = 20, mode = ExerciseMode.REPS, restSeconds = 60,
                    cue = "10 per side. Sit hips back, keep trail leg straight.",
                    animType = "squat", metValue = 7.0f
                ),
                Exercise(
                    name = "Wall-Sit Calf Raises",
                    muscles = "Calves (Soleus), Quads",
                    muscleGroup = "Legs",
                    sets = 3, targetValue = 22, mode = ExerciseMode.REPS, restSeconds = 45,
                    cue = "Hold 90° wall sit while raising heels high.",
                    animType = "calf_raise", metValue = 6.2f
                ),
                Exercise(
                    name = "Mountain Climbers",
                    muscles = "Core, Cardio Conditioning",
                    muscleGroup = "Core",
                    sets = 3, targetValue = 40, mode = ExerciseMode.TIMER, restSeconds = 30,
                    cue = "Fast knees to chest, keep hips level without bouncing.",
                    animType = "mountain_climber", metValue = 8.8f
                ),
                Exercise(
                    name = "Side Plank Hip Dips",
                    muscles = "Obliques, Glute Medius",
                    muscleGroup = "Core",
                    sets = 3, targetValue = 24, mode = ExerciseMode.REPS, restSeconds = 30,
                    cue = "12 per side. Full vertical range, don't roll forward.",
                    animType = "side_plank", metValue = 6.4f
                ),
                Exercise(
                    name = "Bicycle Crunches",
                    muscles = "Abs, Obliques",
                    muscleGroup = "Core",
                    sets = 3, targetValue = 20, mode = ExerciseMode.REPS, restSeconds = 30,
                    cue = "Slow deliberate shoulder-to-knee rotation, no neck pull.",
                    animType = "bicycle_crunch", metValue = 6.8f
                )
            )
        ),
        DayPlan(
            dayOfWeek = 7,
            title = "Sunday Rest",
            subtitle = "Full Recovery & Step Goal Focus",
            isRestDay = true,
            exercises = listOf(
                Exercise(
                    name = "Deep Stretching Hold",
                    muscles = "Full Body Recovery",
                    muscleGroup = "Core",
                    sets = 2, targetValue = 60, mode = ExerciseMode.TIMER, restSeconds = 20,
                    cue = "Breathe deeply into hamstrings, chest, and hip flexors.",
                    animType = "plank", metValue = 2.8f
                )
            )
        )
    )
}

class StorageManager(context: Context) {
    private val prefs = context.getSharedPreferences("synox_calisthenics_prefs", Context.MODE_PRIVATE)

    fun loadWeekPlan(): List<DayPlan> {
        val raw = prefs.getString("week_plan_v1", null) ?: return DefaultWorkoutPlans.getDefaultWeek()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<DayPlan>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val exArr = obj.getJSONArray("exercises")
                val exercises = mutableListOf<Exercise>()
                for (j in 0 until exArr.length()) {
                    val e = exArr.getJSONObject(j)
                    exercises.add(
                        Exercise(
                            id = e.optString("id", UUID.randomUUID().toString()),
                            name = e.getString("name"),
                            muscles = e.optString("muscles", "Full Body"),
                            muscleGroup = e.optString("muscleGroup", "Core"),
                            sets = e.optInt("sets", 3),
                            targetValue = e.optInt("targetValue", 12),
                            mode = if (e.optString("mode") == "TIMER") ExerciseMode.TIMER else ExerciseMode.REPS,
                            restSeconds = e.optInt("restSeconds", 60),
                            cue = e.optString("cue", "Maintain clean form."),
                            animType = e.optString("animType", "pushup"),
                            metValue = e.optDouble("metValue", 6.5).toFloat()
                        )
                    )
                }
                list.add(
                    DayPlan(
                        dayOfWeek = obj.getInt("dayOfWeek"),
                        title = obj.getString("title"),
                        subtitle = obj.optString("subtitle", ""),
                        isRestDay = obj.optBoolean("isRestDay", false),
                        exercises = exercises
                    )
                )
            }
            if (list.size == 7) list else DefaultWorkoutPlans.getDefaultWeek()
        } catch (e: Exception) {
            DefaultWorkoutPlans.getDefaultWeek()
        }
    }

    fun saveWeekPlan(plans: List<DayPlan>) {
        val arr = JSONArray()
        plans.forEach { day ->
            val obj = JSONObject()
            obj.put("dayOfWeek", day.dayOfWeek)
            obj.put("title", day.title)
            obj.put("subtitle", day.subtitle)
            obj.put("isRestDay", day.isRestDay)
            val exArr = JSONArray()
            day.exercises.forEach { ex ->
                val e = JSONObject()
                e.put("id", ex.id)
                e.put("name", ex.name)
                e.put("muscles", ex.muscles)
                e.put("muscleGroup", ex.muscleGroup)
                e.put("sets", ex.sets)
                e.put("targetValue", ex.targetValue)
                e.put("mode", ex.mode.name)
                e.put("restSeconds", ex.restSeconds)
                e.put("cue", ex.cue)
                e.put("animType", ex.animType)
                e.put("metValue", ex.metValue.toDouble())
                exArr.put(e)
            }
            obj.put("exercises", exArr)
            arr.put(obj)
        }
        prefs.edit().putString("week_plan_v1", arr.toString()).apply()
    }

    fun loadLogs(): List<WorkoutLog> {
        val raw = prefs.getString("workout_logs_v1", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val logs = mutableListOf<WorkoutLog>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val mArr = obj.optJSONArray("musclesTrained")
                val muscles = mutableListOf<String>()
                if (mArr != null) {
                    for (k in 0 until mArr.length()) muscles.add(mArr.getString(k))
                }
                logs.add(
                    WorkoutLog(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        date = obj.getString("date"),
                        dayTitle = obj.optString("dayTitle", "Workout"),
                        durationSeconds = obj.optInt("durationSeconds", 0),
                        caloriesBurned = obj.optInt("caloriesBurned", 0),
                        totalSets = obj.optInt("totalSets", 0),
                        totalReps = obj.optInt("totalReps", 0),
                        totalHoldSeconds = obj.optInt("totalHoldSeconds", 0),
                        exercisesCompleted = obj.optInt("exercisesCompleted", 0),
                        musclesTrained = muscles,
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                    )
                )
            }
            logs.sortedByDescending { it.timestampMillis }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveLog(log: WorkoutLog): List<WorkoutLog> {
        val current = loadLogs().toMutableList()
        current.add(0, log)
        val trimmed = current.take(120)
        val arr = JSONArray()
        trimmed.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("date", item.date)
            obj.put("dayTitle", item.dayTitle)
            obj.put("durationSeconds", item.durationSeconds)
            obj.put("caloriesBurned", item.caloriesBurned)
            obj.put("totalSets", item.totalSets)
            obj.put("totalReps", item.totalReps)
            obj.put("totalHoldSeconds", item.totalHoldSeconds)
            obj.put("exercisesCompleted", item.exercisesCompleted)
            obj.put("timestampMillis", item.timestampMillis)
            val mArr = JSONArray()
            item.musclesTrained.forEach { mArr.put(it) }
            obj.put("musclesTrained", mArr)
            arr.put(obj)
        }
        prefs.edit().putString("workout_logs_v1", arr.toString()).apply()
        return trimmed
    }

    fun loadSettings(): UserSettings {
        return UserSettings(
            workoutHour = prefs.getInt("workout_hour", 18),
            workoutMinute = prefs.getInt("workout_minute", 0),
            reminderEnabled = prefs.getBoolean("reminder_enabled", true),
            bodyWeightKg = prefs.getFloat("body_weight_kg", 75f),
            dailyStepGoal = prefs.getLong("daily_step_goal", 8000L),
            voiceCoachEnabled = prefs.getBoolean("voice_coach", true),
            soundEffectsEnabled = prefs.getBoolean("sound_fx", true)
        )
    }

    fun saveSettings(s: UserSettings) {
        prefs.edit()
            .putInt("workout_hour", s.workoutHour)
            .putInt("workout_minute", s.workoutMinute)
            .putBoolean("reminder_enabled", s.reminderEnabled)
            .putFloat("body_weight_kg", s.bodyWeightKg)
            .putLong("daily_step_goal", s.dailyStepGoal)
            .putBoolean("voice_coach", s.voiceCoachEnabled)
            .putBoolean("sound_fx", s.soundEffectsEnabled)
            .apply()
    }

    fun recordHardwareStepSensor(totalSinceBoot: Long): Long {
        val today = LocalDate.now().toString()
        val savedDate = prefs.getString("step_sensor_date", "")
        var baseline = prefs.getLong("step_sensor_baseline", -1L)
        if (savedDate != today || baseline < 0L || totalSinceBoot < baseline) {
            baseline = totalSinceBoot
            prefs.edit()
                .putString("step_sensor_date", today)
                .putLong("step_sensor_baseline", baseline)
                .apply()
        }
        val todaySteps = (totalSinceBoot - baseline).coerceAtLeast(0L)
        saveDailyStepCache(today, todaySteps, todaySteps * 0.00074, "Phone Sensor")
        return todaySteps
    }

    fun saveDailyStepCache(date: String, steps: Long, distanceKm: Double, source: String) {
        val map = loadStepCache().toMutableMap()
        val existing = map[date]
        if (existing == null || steps >= existing.steps || source == "Health Connect") {
            map[date] = DailyStepRecord(date, steps, distanceKm, source)
        }
        val arr = JSONArray()
        map.values.sortedByDescending { it.date }.take(30).forEach { rec ->
            val obj = JSONObject()
            obj.put("date", rec.date)
            obj.put("steps", rec.steps)
            obj.put("distanceKm", rec.distanceKm)
            obj.put("source", rec.source)
            arr.put(obj)
        }
        prefs.edit().putString("daily_steps_cache_v1", arr.toString()).apply()
    }

    fun loadStepCache(): Map<String, DailyStepRecord> {
        val raw = prefs.getString("daily_steps_cache_v1", null) ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val result = mutableMapOf<String, DailyStepRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val date = obj.getString("date")
                result[date] = DailyStepRecord(
                    date = date,
                    steps = obj.optLong("steps", 0L),
                    distanceKm = obj.optDouble("distanceKm", 0.0),
                    source = obj.optString("source", "Local")
                )
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }
}

object CalorieAndStreakEngine {
    fun estimateWorkoutCalories(
        exercises: List<Exercise>,
        completedSetsCount: Int,
        durationSeconds: Int,
        bodyWeightKg: Float
    ): Int {
        val avgMet = if (exercises.isNotEmpty()) {
            exercises.map { it.metValue }.average().toFloat()
        } else 6.5f
        val effectiveMinutes = maxOf(durationSeconds / 60f, completedSetsCount * 1.15f)
        // Standard ACSM MET formula: kcal = MET * 3.5 * weight(kg) / 200 * minutes
        val baseKcal = (avgMet * 3.5f * bodyWeightKg / 200f) * effectiveMinutes
        return baseKcal.toInt().coerceAtLeast(15)
    }

    fun estimateWalkingCalories(steps: Long, bodyWeightKg: Float): Int {
        // ~0.04 kcal per step scaled by body weight (70kg reference)
        return (steps * 0.042 * (bodyWeightKg / 70.0)).toInt()
    }

    fun calculateStreak(logs: List<WorkoutLog>): Int {
        if (logs.isEmpty()) return 0
        val uniqueDates = logs.map { it.date }.toSet()
        var streak = 0
        var checkDate = LocalDate.now()
        if (!uniqueDates.contains(checkDate.toString())) {
            checkDate = checkDate.minusDays(1)
        }
        while (uniqueDates.contains(checkDate.toString())) {
            streak++
            checkDate = checkDate.minusDays(1)
        }
        return streak
    }
}
