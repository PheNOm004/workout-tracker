package com.lsing.timego.ui.progress

import androidx.compose.animation.core.animateDpAsState
import com.lsing.timego.ui.common.LocalRestClearance
import com.lsing.timego.ui.common.PillSelector
import com.lsing.timego.ui.common.ScreenOverlay
import com.lsing.timego.ui.common.ChartSummary
import com.lsing.timego.ui.common.frosted
import com.lsing.timego.ui.common.LocalDockHeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.Delete
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.domain.ProgressTimeframe
import com.lsing.timego.domain.PrType
import com.lsing.timego.domain.BmiCategory
import com.lsing.timego.domain.bmiCategory
import com.lsing.timego.domain.formatCalisthenicsWeight
import com.lsing.timego.ui.common.HeatmapGrid
import com.lsing.timego.ui.common.HorizontalWheelPicker
import com.lsing.timego.ui.common.MuscleBodyDiagram
import com.lsing.timego.ui.common.PeriodBreakdownDialog
import com.lsing.timego.ui.common.SectionHeader
import com.lsing.timego.ui.common.SparklineChart
import com.lsing.timego.ui.common.StatTile
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.common.WorkoutHistoryDialog
import com.lsing.timego.ui.common.ConsistencyHeatmapSkeleton
import com.lsing.timego.ui.common.MuscleDistributionSkeleton
import com.lsing.timego.ui.common.ExercisePerformanceSkeleton
import com.lsing.timego.ui.common.toPositiveFiniteDoubleOrNull
import com.lsing.timego.ui.common.formatEnumLabel
import com.lsing.timego.ui.common.timeframeLabel
import com.lsing.timego.ui.theme.LedgerFigureValue
import com.lsing.timego.ui.theme.PlateYellow
import com.lsing.timego.ui.theme.PlateGreen
import com.lsing.timego.ui.theme.TimeGoMotion
import com.lsing.timego.ui.theme.Spacing
import androidx.compose.material3.HorizontalDivider
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProgressScreen(viewModel: ProgressViewModel = viewModel()) {
    val isHydrated by viewModel.isHydrated.collectAsStateWithLifecycle()
    val selectedSegment by viewModel.selectedSegment.collectAsStateWithLifecycle()
    val volumeRatios by viewModel.volumeRatios.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val selectedExerciseId by viewModel.selectedExerciseId.collectAsStateWithLifecycle()
    val curveMode by viewModel.curveMode.collectAsStateWithLifecycle()
    val selectedMuscleGroup by viewModel.selectedMuscleGroup.collectAsStateWithLifecycle()
    val strengthCurve by viewModel.strengthCurve.collectAsStateWithLifecycle()
    val strengthCurveUnit by viewModel.strengthCurveUnit.collectAsStateWithLifecycle()
    val assistedHoldBests by viewModel.assistedHoldBests.collectAsStateWithLifecycle()
    val bodyMetrics by viewModel.bodyMetrics.collectAsStateWithLifecycle()
    val weightCurve by viewModel.weightCurve.collectAsStateWithLifecycle()
    val currentBmi by viewModel.currentBmi.collectAsStateWithLifecycle()
    val muscleDistribution by viewModel.muscleDistribution.collectAsStateWithLifecycle()
    val muscleSetSummaries by viewModel.muscleSetSummaries.collectAsStateWithLifecycle()
    val effectiveRepsHeat by viewModel.muscleDistributionEffectiveReps.collectAsStateWithLifecycle()
    val estimatedEffortShare by viewModel.estimatedEffortShare.collectAsStateWithLifecycle()
    var showEffectiveReps by rememberSaveable { mutableStateOf(false) }
    val trainingStats by viewModel.trainingStats.collectAsStateWithLifecycle()
    val timeframe by viewModel.timeframe.collectAsStateWithLifecycle()

    var weightText by remember { mutableStateOf("") }
    var waistText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    // Plausible-range gate on entry only (a stray extra digit once stored a 1,111,111,111 cm height);
    // stored data and restores keep the looser persistence validation.
    val latestWeight = com.lsing.timego.domain.latestWeightKg(bodyMetrics)
    val latestHeight = com.lsing.timego.domain.latestHeightCm(bodyMetrics)
    val latestWaist = bodyMetrics.sortedBy { it.date }.mapNotNull { it.waistCm }.lastOrNull { it in com.lsing.timego.domain.PLAUSIBLE_WAIST_CM }
    val enteredWeight = weightText.toPositiveFiniteDoubleOrNull()?.takeIf { it in com.lsing.timego.domain.PLAUSIBLE_WEIGHT_KG }
    val enteredWaist = waistText.toPositiveFiniteDoubleOrNull()?.takeIf { it in com.lsing.timego.domain.PLAUSIBLE_WAIST_CM }
    val enteredHeight = heightText.toPositiveFiniteDoubleOrNull()?.takeIf { it in com.lsing.timego.domain.PLAUSIBLE_HEIGHT_CM }
    val bodyMetricInputValid =
        (weightText.isBlank() || enteredWeight != null) &&
            (waistText.isBlank() || enteredWaist != null) &&
            (heightText.isBlank() || enteredHeight != null) &&
            (enteredWeight != null || enteredWaist != null || enteredHeight != null)
    var showPeriodBreakdown by remember { mutableStateOf(false) }
    var pendingDeleteMetric by remember { mutableStateOf<com.lsing.timego.data.BodyMetric?>(null) }
    var pillBoundsInWindow by remember { mutableStateOf<IntRect?>(null) }

    val selectedHistoryDate by viewModel.selectedHistoryDate.collectAsStateWithLifecycle()
    val historyForSelectedDate by viewModel.historyForSelectedDate.collectAsStateWithLifecycle()
    val historyGroupedForSelectedDate by viewModel.historyGroupedForSelectedDate.collectAsStateWithLifecycle()
    val historyIntensities by viewModel.historyIntensities.collectAsStateWithLifecycle()
    val historyLabel by viewModel.historyLabel.collectAsStateWithLifecycle()
    val historyDurationMinutes by viewModel.historyDurationMinutes.collectAsStateWithLifecycle()
    val periodBreakdown by viewModel.periodBreakdown.collectAsStateWithLifecycle()

    val trainingListState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(aheadFraction = 1.5f, behindFraction = 1f),
    )
    val bodyListState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(aheadFraction = 1.5f, behindFraction = 1f),
    )

    if (!isHydrated) {
        LazyColumn(
            modifier = Modifier.padding(horizontal = Spacing.Large),
            contentPadding = PaddingValues(bottom = Spacing.Large + LocalDockHeight.current),
        ) {
            item {
                Text(
                    "Progress",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = Spacing.Large, bottom = Spacing.ExtraSmall),
                )
                Text(
                    "Loading your training data…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ConsistencyHeatmapSkeleton(modifier = Modifier.padding(top = Spacing.Small))
                ExercisePerformanceSkeleton()
                MuscleDistributionSkeleton()
            }
        }
        return
    }

    if (selectedHistoryDate != null) {
        WorkoutHistoryDialog(
            title = "Workout on ${selectedHistoryDate!!}",
            entries = historyForSelectedDate,
            groupedEntries = historyGroupedForSelectedDate,
            muscleIntensities = if (SHOW_DAY_BODYMAP) historyIntensities else emptyMap(),
            onDismiss = { viewModel.selectHistoryDate(null) },
            label = historyLabel,
            durationMinutes = historyDurationMinutes,
            date = selectedHistoryDate,
        )
    }
    if (showPeriodBreakdown) {
        PeriodBreakdownDialog(
            periodLabel = timeframeLabel(timeframe),
            days = periodBreakdown,
            onDismiss = { showPeriodBreakdown = false },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = selectedSegment,
            transitionSpec = {
                val movingForward = targetState.ordinal > initialState.ordinal
                val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { width ->
                    if (movingForward) width / 5 else -width / 5
                } + fadeIn(TimeGoMotion.fadeEnter)
                val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { width ->
                    if (movingForward) -width / 5 else width / 5
                } + fadeOut(TimeGoMotion.fadeExit)
                enter togetherWith exit
            },
            label = "progressSegmentTransition",
        ) { segment ->
            LazyColumn(
                state = if (segment == ProgressSegment.TRAINING) trainingListState else bodyListState,
                modifier = Modifier.padding(horizontal = Spacing.Large).imePadding(),
                // Clears the dock and the segment selector floating above it.
                contentPadding = PaddingValues(bottom = Spacing.Large + LocalDockHeight.current + LocalRestClearance.current + SegmentSelectorClearance),
            ) {
                item {
                    Text(
                        "Progress",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = Spacing.Large, bottom = Spacing.ExtraSmall),
                    )
                }

        if (segment == ProgressSegment.TRAINING) {
            // ==================== TRAINING SEGMENT ====================
            item {
                SectionHeader("Consistency", topPadding = Spacing.ExtraSmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                ) {
                    HeatmapGrid(
                        ratios = volumeRatios,
                        lightColor = PlateGreen,
                        darkColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        onDateClick = { date -> viewModel.selectHistoryDate(date) },
                    )
                }
            }
            item {
                SectionHeader("Muscle Distribution (${timeframeLabel(timeframe)})", topPadding = Spacing.Small)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
                ) {
                    ProgressTimeframe.entries.forEach { option ->
                        FilterChip(
                            selected = timeframe == option,
                            onClick = { viewModel.selectTimeframe(option) },
                            label = { Text(formatEnumLabel(option.name)) },
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
                    FilterChip(selected = !showEffectiveReps, onClick = { showEffectiveReps = false }, label = { Text("Sets") })
                    FilterChip(selected = showEffectiveReps, onClick = { showEffectiveReps = true }, label = { Text("Effective reps (estimate)") })
                }
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                ) {
                    Column(modifier = Modifier.padding(Spacing.Small)) {
                        MuscleBodyDiagram(
                            intensities = if (showEffectiveReps) effectiveRepsHeat else muscleDistribution,
                            setSummaries = muscleSetSummaries,
                            periodLabel = timeframeLabel(timeframe),
                            keepOutRects = listOfNotNull(pillBoundsInWindow),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                        )
                    }
                }
                if (showEffectiveReps) {
                    Text(
                        text = "Effective reps count only reps within five of failure. An estimate, not a measurement." +
                            if (estimatedEffortShare > 0.30) " Includes estimated effort for sets without RPE." else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.Small),
                    )
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    val tapToBreakdown = Modifier
                        .tactilePress(pressedScale = 0.97f)
                        .clickable { showPeriodBreakdown = true }
                    val workoutsVal = if (!isHydrated && trainingStats.workouts == 0) "--" else trainingStats.workouts.toString()
                    val durationVal = if (!isHydrated && trainingStats.totalDurationMinutes == 0.0) "--" else "${trainingStats.totalDurationMinutes.toInt()} min"
                    val volumeVal = if (!isHydrated && trainingStats.totalVolumeKg == 0.0) "--" else "${trainingStats.totalVolumeKg.toInt()} kg"
                    val setsVal = if (!isHydrated && trainingStats.totalSets == 0) "--" else trainingStats.totalSets.toString()
                    // Even 2x2 grid (same as the loading skeleton) so tiles never wrap raggedly or jump on load.
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatTile("Workouts", workoutsVal, modifier = tapToBreakdown.weight(1f), inline = true, showChevron = true)
                        StatTile("Duration", durationVal, modifier = tapToBreakdown.weight(1f), inline = true, showChevron = true)
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatTile("Volume", volumeVal, modifier = tapToBreakdown.weight(1f), inline = true, showChevron = true)
                        StatTile("Sets", setsVal, modifier = tapToBreakdown.weight(1f), inline = true, showChevron = true)
                    }
                }
            }

            // UNIFIED EXERCISE PERFORMANCE (PRs + Strength Progression Curve)
            if (records.isNotEmpty()) {
                item {
                    SectionHeader("Personal Records", topPadding = Spacing.Small)
                    val namesById = remember(exercises) { exercises.associateBy { it.id } }
                    val overview = remember(records, timeframe) {
                        com.lsing.timego.domain.recordsOverview(records, timeframe.sinceDate(java.time.LocalDate.now()))
                    }
                    RecordsCard(overview, namesById)
                }
            }

            item {
                SectionHeader("Exercise Performance", topPadding = Spacing.Small)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    FilterChip(
                        selected = curveMode == CurveMode.EXERCISE,
                        onClick = { selectedExerciseId?.let { viewModel.selectExercise(it) } },
                        label = { Text("By Exercise") },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    FilterChip(
                        selected = curveMode == CurveMode.MUSCLE_GROUP,
                        onClick = { viewModel.selectMuscleGroup(selectedMuscleGroup ?: MuscleGroup.entries.first().name) },
                        label = { Text("By Muscle Group") },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }

            item {
                AnimatedContent(
                    targetState = curveMode,
                    transitionSpec = { fadeIn(TimeGoMotion.fadeEnter) togetherWith fadeOut(TimeGoMotion.fadeExit) },
                    label = "curveModeTransition",
                ) { mode ->
                    when (mode) {
                        CurveMode.EXERCISE -> {
                            Column {
                                if (exercises.isEmpty()) {
                                    Text(
                                        "Log a workout to see your exercise records and strength curve here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = Spacing.Medium),
                                    )
                                }
                                if (exercises.isNotEmpty()) {
                                    val selectedIndex = exercises.indexOfFirst { it.id == selectedExerciseId }.coerceAtLeast(0)
                                    var exerciseSlideDir by remember { mutableIntStateOf(1) }
                                    val slidePx = with(LocalDensity.current) { 16.dp.roundToPx() }
                                    HorizontalWheelPicker(
                                        items = exercises.map { it.name },
                                        selectedIndex = selectedIndex,
                                        onSelectedIndexChange = { index ->
                                            exerciseSlideDir = if (index >= selectedIndex) 1 else -1
                                            viewModel.selectExercise(exercises[index].id)
                                        },
                                        modifier = Modifier.padding(vertical = 4.dp),
                                    )
                                    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
                                    val recordsByExercise = remember(records) { records.groupBy { it.exerciseId } }

                                    AnimatedContent(
                                        targetState = exercises[selectedIndex].id,
                                        transitionSpec = {
                                            val initialIdx = exercises.indexOfFirst { it.id == initialState }
                                            val targetIdx = exercises.indexOfFirst { it.id == targetState }
                                            val dir = if (targetIdx >= initialIdx) 1 else -1
                                            val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { dir * slidePx } +
                                                fadeIn(TimeGoMotion.fadeEnter)
                                            val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { -dir * slidePx } +
                                                fadeOut(TimeGoMotion.fadeExit)
                                            enter togetherWith exit
                                        },
                                        label = "exercisePerformanceTransition",
                                    ) { exerciseId ->
                                        val selectedExercise = exercisesById[exerciseId] ?: return@AnimatedContent
                                        val exerciseRecords = recordsByExercise[exerciseId].orEmpty()
                                        SurfaceCard(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                                            hero = true,
                                        ) {
                                            Column(modifier = Modifier.padding(Spacing.Medium)) {
                                                Text(
                                                    "${selectedExercise.name} Records",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                                                )
                                                if (exerciseRecords.isEmpty()) {
                                                    Text(
                                                        "No personal records yet for this exercise.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else if (selectedExercise.loggingType == LoggingType.HOLD.name) {
                                                    val record = exerciseRecords.firstOrNull { it.type == PrType.LONGEST_HOLD }
                                                    Row(modifier = Modifier.fillMaxWidth()) {
                                                        StatTile(
                                                            label = "Longest Hold",
                                                            value = record?.let { "${it.value.toInt()}s" } ?: "--",
                                                            caption = record?.achievedOn?.format(PR_DATE_FORMATTER),
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                } else {
                                                    val record = exerciseRecords.firstOrNull { it.type == PrType.BEST_SET }
                                                    val caption = record?.achievedOn?.format(PR_DATE_FORMATTER)
                                                    val isBodyweight = selectedExercise.category == ExerciseCategory.CALISTHENICS.name
                                                    Row(modifier = Modifier.fillMaxWidth()) {
                                                        StatTile(
                                                            label = "Weight",
                                                            value = record?.let {
                                                                if (isBodyweight && it.addedWeightKg != null) {
                                                                    formatCalisthenicsWeight(it.addedWeightKg)
                                                                } else {
                                                                    "%.1fkg".format(it.value)
                                                                }
                                                            } ?: "--",
                                                            caption = caption,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        StatTile(
                                                            label = "Reps",
                                                            value = record?.secondaryValue?.let { "${it.toInt()}" } ?: "--",
                                                            caption = caption,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        StatTile(
                                                            label = "Total Weight",
                                                            value = record?.let { "%.1fkg".format(it.value * (it.secondaryValue ?: 0.0)) } ?: "--",
                                                            caption = caption,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = Spacing.Medium),
                                                    color = MaterialTheme.colorScheme.outlineVariant,
                                                )

                                                Text(
                                                    when (strengthCurveUnit) {
                                                        "reps" -> "Best reps per session"
                                                        "s" -> "Best hold per session"
                                                        "kg added" -> "Estimated 1RM of added weight"
                                                        else -> "Estimated 1RM per session"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                                                )
                                                AnimatedStrengthCurve(
                                                    strengthCurve = strengthCurve,
                                                    emptyMessage = "No logged sets yet to draw progression curve.",
                                                    label = "exerciseStrengthCurveContent",
                                                    unit = strengthCurveUnit,
                                                    slideDirection = exerciseSlideDir,
                                                )
                                                if (strengthCurveUnit == "s" && assistedHoldBests.isNotEmpty()) {
                                                    Text(
                                                        "Assisted holds (not on the curve or in records): " +
                                                            assistedHoldBests.joinToString(", ") { "${it.seconds} s with ${it.label.lowercase()}" },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(top = Spacing.ExtraSmall),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    SurfaceCard(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                                        hero = true,
                                    ) {
                                        Column(modifier = Modifier.padding(Spacing.Medium)) {
                                            Text(
                                                "Exercise Strength Progression",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                                            )
                                            AnimatedStrengthCurve(
                                                strengthCurve = emptyList(),
                                                emptyMessage = "No logged sets yet to draw progression curve.",
                                                label = "emptyExerciseStrengthCurve",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        CurveMode.MUSCLE_GROUP -> {
                            Column {
                                val groupNames = MuscleGroup.entries.map { it.name }
                                val selectedIndex = groupNames.indexOf(selectedMuscleGroup).coerceAtLeast(0)
                                var groupSlideDir by remember { mutableIntStateOf(1) }
                                val groupSlidePx = with(LocalDensity.current) { 16.dp.roundToPx() }
                                HorizontalWheelPicker(
                                    items = groupNames.map { formatEnumLabel(it) },
                                    selectedIndex = selectedIndex,
                                    onSelectedIndexChange = { index ->
                                        groupSlideDir = if (index >= selectedIndex) 1 else -1
                                        viewModel.selectMuscleGroup(groupNames[index])
                                    },
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                AnimatedContent(
                                    targetState = selectedMuscleGroup,
                                    transitionSpec = {
                                        val dir = if (groupNames.indexOf(targetState) >= groupNames.indexOf(initialState)) 1 else -1
                                        val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { dir * groupSlidePx } +
                                            fadeIn(TimeGoMotion.fadeEnter)
                                        val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { -dir * groupSlidePx } +
                                            fadeOut(TimeGoMotion.fadeExit)
                                        enter togetherWith exit
                                    },
                                    label = "muscleGroupPerformanceTransition",
                                ) { muscleGroup ->
                                    SurfaceCard(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                                        hero = true,
                                    ) {
                                        Column(modifier = Modifier.padding(Spacing.Medium)) {
                                            Text(
                                                "${muscleGroup?.let { formatEnumLabel(it) } ?: "Muscle Group"} Strength Progression",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                                            )
                                            AnimatedStrengthCurve(
                                                strengthCurve = strengthCurve,
                                                emptyMessage = "No logged sets yet for this muscle group.",
                                                label = "muscleGroupStrengthCurveContent",
                                                slideDirection = groupSlideDir,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(76.dp))
            }
        } else {
            // ==================== BODY SEGMENT ====================
            item {
                SectionHeader("BMI & Composition", topPadding = Spacing.ExtraSmall)
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                    hero = true,
                ) {
                    Column(modifier = Modifier.padding(Spacing.Medium)) {
                        if (currentBmi != null) {
                            val category = bmiCategory(currentBmi!!)
                            val bmiColor = when (category) {
                                BmiCategory.NORMAL -> PlateGreen
                                BmiCategory.OVERWEIGHT -> PlateYellow
                                BmiCategory.UNDERWEIGHT, BmiCategory.OBESE -> MaterialTheme.colorScheme.error
                            }
                            Text(
                                "Current BMI",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "%.1f".format(currentBmi),
                                style = LedgerFigureValue.copy(fontSize = 32.sp),
                                color = bmiColor,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Text(
                                "Category: ${formatEnumLabel(category.name)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = bmiColor,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        } else {
                            Text(
                                "Log a weight and height below to calculate your BMI and track body composition trends.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (weightCurve.isNotEmpty()) {
                item {
                    SectionHeader("Weight Trend", topPadding = Spacing.Small)
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                    ) {
                        Column(modifier = Modifier.padding(Spacing.Medium)) {
                            ChartSummary(weightCurve, unit = "kg", higherIsBetter = null, modifier = Modifier.padding(bottom = Spacing.Small))
                            SparklineChart(
                                weightCurve,
                                modifier = Modifier.fillMaxWidth().height(170.dp),
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader("Log Body Metrics", topPadding = Spacing.Small)
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
                ) {
                    Column(modifier = Modifier.padding(Spacing.Medium)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = weightText,
                                onValueChange = { weightText = it },
                                label = { Text("Weight (kg)") },
                                placeholder = { latestWeight?.let { Text("last %.1f".format(it)) } },
                                supportingText = { if (weightText.isNotBlank() && enteredWeight == null) Text("20 to 300 kg") },
                                isError = weightText.isNotBlank() && enteredWeight == null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            OutlinedTextField(
                                value = waistText,
                                onValueChange = { waistText = it },
                                label = { Text("Waist (cm)") },
                                placeholder = { latestWaist?.let { Text("last %.1f".format(it)) } },
                                supportingText = { if (waistText.isNotBlank() && enteredWaist == null) Text("30 to 250 cm") },
                                isError = waistText.isNotBlank() && enteredWaist == null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = heightText,
                                onValueChange = { heightText = it },
                                label = { Text("Height (cm)") },
                                placeholder = { latestHeight?.let { Text("last %.0f".format(it)) } },
                                supportingText = { if (heightText.isNotBlank() && enteredHeight == null) Text("100 to 250 cm") },
                                isError = heightText.isNotBlank() && enteredHeight == null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Button(
                                enabled = bodyMetricInputValid,
                                onClick = {
                                    viewModel.logBodyMetric(enteredWeight, enteredWaist, enteredHeight)
                                    weightText = ""
                                    waistText = ""
                                    heightText = ""
                                },
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            if (bodyMetrics.isNotEmpty()) {
                item {
                    SectionHeader("Metric History", topPadding = Spacing.Small)
                    Text(
                        "Long-press an entry to delete it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(bodyMetrics, key = { it.id }) { metric ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClickLabel = "Delete entry",
                                onLongClick = { pendingDeleteMetric = metric },
                            )
                            .padding(vertical = 8.dp, horizontal = Spacing.Small),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            metric.date.format(METRIC_DATE_FORMATTER),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val summary = listOfNotNull(
                            metric.weightKg?.let { "%.1f kg".format(it) },
                            metric.waistCm?.let { "Waist: %.1f cm".format(it) },
                            // Height is carried on every entry; list it only for height-only entries.
                            metric.heightCm?.takeIf { metric.weightKg == null && metric.waistCm == null }?.let { "Height: %.1f cm".format(it) },
                        ).joinToString("  •  ")
                        val implausible = metric.heightCm?.let { it !in com.lsing.timego.domain.PLAUSIBLE_HEIGHT_CM } == true ||
                            metric.weightKg?.let { it !in com.lsing.timego.domain.PLAUSIBLE_WEIGHT_KG } == true ||
                            metric.waistCm?.let { it !in com.lsing.timego.domain.PLAUSIBLE_WAIST_CM } == true
                        Text(
                            if (implausible) "$summary  (ignored: out of range)" else summary,
                            style = LedgerFigureValue.copy(fontSize = 13.sp),
                            color = if (implausible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(76.dp))
            }
        }
            }
        }

    pendingDeleteMetric?.let { metric ->
        com.lsing.timego.ui.common.TimeGoDialog(
            onDismissRequest = { pendingDeleteMetric = null },
            eyebrow = "BODY",
            title = "Delete this entry?",
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.deleteBodyMetric(metric.id)
                    dismiss()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                androidx.compose.material3.TextButton(onClick = dismiss) { Text("Cancel") }
            },
        ) {
            Text(
                "Removes the ${metric.date.format(METRIC_DATE_FORMATTER)} entry from your metric history.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // Floating thumb-friendly Segment Selector at bottom of Progress screen
    // Drawn by the app shell (as a sibling of the blur source) so its glass works; it sits above the floating
    // dock, never behind it, and steps aside while the rest bar is expanded over this tab.
    ScreenOverlay {
        // Rides above the dock and, when the rest bar is up, above that too; the spring makes it glide as the
        // bar expands or collapses.
        val liftState = animateDpAsState(LocalRestClearance.current, TimeGoMotion.liftSpec, label = "selectorLift")
        PillSelector(
            options = ProgressSegment.entries.map { it.label },
            selectedIndex = selectedSegment.ordinal,
            onSelect = { viewModel.selectSegment(ProgressSegment.entries[it]) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LocalDockHeight.current + 8.dp)
                .offset { IntOffset(0, -liftState.value.roundToPx()) }
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInWindow().roundToIntRect()
                    if (bounds != pillBoundsInWindow) pillBoundsInWindow = bounds
                }
                .frosted(ProgressSelectorShape),
        )
    }
}
}

private val ProgressSelectorShape = com.lsing.timego.ui.theme.G2RoundedCornerShape(28.dp)
private val SegmentSelectorClearance = 64.dp

/** Shelve switch for the bodymap in the attendance chart's day sheet (idea logged 2026-11-03). false hides it
 *  everywhere; the intensity is still computed, which is one pass over that day's sets. */
private const val SHOW_DAY_BODYMAP = true

@Composable
private fun AnimatedStrengthCurve(
    strengthCurve: List<Pair<LocalDate, Double>>,
    emptyMessage: String,
    label: String,
    unit: String = "kg",
    slideDirection: Int = 0,
) {
    val slidePx = with(LocalDensity.current) { 16.dp.roundToPx() }
    AnimatedContent(
        targetState = strengthCurve,
        contentKey = { curve -> curve.map { point -> point.first to point.second } },
        transitionSpec = {
            if (slideDirection == 0) {
                fadeIn(TimeGoMotion.fadeEnter) togetherWith fadeOut(TimeGoMotion.fadeExit)
            } else {
                val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { slideDirection * slidePx } +
                    fadeIn(TimeGoMotion.fadeEnter)
                val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { -slideDirection * slidePx } +
                    fadeOut(TimeGoMotion.fadeExit)
                enter togetherWith exit
            }
        },
        label = label,
    ) { visibleCurve ->
        if (visibleCurve.isEmpty()) {
            Text(
                emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column {
                ChartSummary(visibleCurve, unit = unit, integerValues = unit == "reps" || unit == "s", modifier = Modifier.padding(bottom = Spacing.Small))
                SparklineChart(
                    visibleCurve,
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    integerValues = unit == "reps" || unit == "s",
                )
            }
        }
    }
}

private val METRIC_DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMM yyyy")
private val PR_DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMM")
