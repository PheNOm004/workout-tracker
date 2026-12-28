package com.lsing.timego.ui.log

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import com.lsing.timego.ui.common.rememberDismissKeyboard
import com.lsing.timego.ui.common.rememberAdvanceKeyboardActions
import androidx.compose.ui.text.input.ImeAction
import com.lsing.timego.ui.common.LocalRestClearance
import com.lsing.timego.ui.common.regionLabelsFor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import com.lsing.timego.ui.common.RegionChipRow
import com.lsing.timego.ui.common.exerciseDisplayRegion
import com.lsing.timego.ui.common.LocalDockHeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import com.lsing.timego.ui.theme.TimeGoMotion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.lsing.timego.ui.theme.Hairline
import com.lsing.timego.ui.common.TimeGoDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.lsing.timego.ui.common.TimeGoBottomSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.TargetProvenance
import com.lsing.timego.data.targetProvenanceFor
import com.lsing.timego.domain.HoldSuggestion
import com.lsing.timego.domain.baseCatalogueKey
import com.lsing.timego.domain.MET_CARDIO
import com.lsing.timego.domain.MET_WARMUP
import com.lsing.timego.domain.ProgressTimeframe
import com.lsing.timego.domain.averagePaceMinPerKm
import com.lsing.timego.domain.diagramGroupsForBodyRegionCrop
import com.lsing.timego.domain.expandMuscleGroupRegions
import com.lsing.timego.domain.estimatedCalorieBurn
import com.lsing.timego.domain.formatCalisthenicsWeight
import com.lsing.timego.domain.formatDaysSince
import com.lsing.timego.domain.flexibleRoutines
import com.lsing.timego.domain.nextFlexibleRoutineByRecovery
import com.lsing.timego.domain.primaryMuscleGroups
import com.lsing.timego.domain.orderedMuscleDistributionForChart
import com.lsing.timego.domain.routinesForToday
import com.lsing.timego.domain.toggleExpandedExerciseIds
import com.lsing.timego.ui.common.AnimatedExpand
import com.lsing.timego.ui.common.CroppedMuscleDiagram
import com.lsing.timego.ui.common.ExerciseSections
import com.lsing.timego.ui.common.ExerciseListOrder
import com.lsing.timego.ui.common.RadarChart
import com.lsing.timego.ui.common.SectionHeader
import androidx.compose.ui.layout.onGloballyPositioned
import com.lsing.timego.ui.common.LocalSetCompletionController
import com.lsing.timego.ui.common.SetCompletionAnimationController
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.TimerControls
import com.lsing.timego.ui.common.areSystemAnimationsEnabled
import com.lsing.timego.ui.common.setCompletionOverlay
import com.lsing.timego.ui.common.toFiniteDoubleOrNull
import com.lsing.timego.ui.common.toPositiveFiniteDoubleOrNull
import com.lsing.timego.ui.common.toPositiveIntOrNull
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.common.WorkoutHistoryDialog
import com.lsing.timego.ui.common.ShimmerLine
import com.lsing.timego.ui.common.categoryVisual
import com.lsing.timego.ui.common.formatEnumLabel
import com.lsing.timego.ui.common.formatMuscleGroupList
import com.lsing.timego.ui.common.timeframeLabel
import com.lsing.timego.ui.theme.LedgerFigureValue
import com.lsing.timego.ui.theme.LocalTimeGoDark
import com.lsing.timego.ui.theme.PlateBlue
import com.lsing.timego.ui.theme.PlateGreen
import com.lsing.timego.ui.theme.PlateYellow
import com.lsing.timego.ui.theme.SetCompletionAccent
import com.lsing.timego.ui.theme.Spacing
import com.lsing.timego.ui.exercise.ExerciseDetailSheet
import com.lsing.timego.ui.exercise.buildExerciseDetail
import java.time.LocalDate

private enum class ActiveLogPage { SESSION, EXERCISE_PICKER }

/** Per-exercise entry conventions, provided once at the top of LogScreen so every logging row (session list
 *  and picker) reads and toggles them without threading parameters through each layer. */
@androidx.compose.runtime.Immutable
private data class SideModes(
    val combinedEntryIds: Set<Long>,
    val bothSidesIds: Set<Long>,
    val toggleCombinedEntry: (Long) -> Unit,
    val toggleBothSides: (Long) -> Unit,
    val weightSteps: Map<Long, Double> = emptyMap(),
    val setWeightStep: (Long, Double) -> Unit = { _, _ -> },
)

private val LocalSideModes = androidx.compose.runtime.compositionLocalOf {
    SideModes(emptySet(), emptySet(), {}, {})
}

/** Opens the exercise detail sheet by exercise name; provided once at the top of LogScreen so every row header
 *  (session list and picker) gets the info button without threading a callback through each row. */
private val LocalRpeEntryMode = androidx.compose.runtime.compositionLocalOf { com.lsing.timego.data.RpeEntryMode.AFTER_SET }
/** Exercise name to its picker subtitle (see [exerciseSubtitle]); empty outside the picker. */
/** Exercise name to its "3 x 10-15" plan, shown under the name on the active-session list. */
private val LocalPlanLabels = androidx.compose.runtime.compositionLocalOf<Map<String, String>> { emptyMap() }
private val LocalExerciseSubtitles = androidx.compose.runtime.compositionLocalOf<Map<String, String>> { emptyMap() }
private val LocalShowExerciseDetails = androidx.compose.runtime.compositionLocalOf<(String) -> Unit> { {} }

/** Items LoggingContent's list renders before the first exercise card: activeHeader, activeSummary,
 *  exercisesHeader. Keep in sync when adding items above. */
private const val FIRST_EXERCISE_ITEM_INDEX = 3

/** "How ready are you?" shown once at the top of a new session when the readiness setting is on. */
@Composable
private fun ReadinessPrompt(onRate: (Int) -> Unit, onSkip: () -> Unit) {
    SurfaceCard(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Small)) {
        Column(modifier = Modifier.padding(Spacing.Medium), verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
            Text("How ready do you feel today?", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Small), modifier = Modifier.fillMaxWidth()) {
                (1..5).forEach { value ->
                    OutlinedButton(
                        onClick = { onRate(value) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = "Readiness $value of 5" },
                    ) { Text("$value") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "1 drained, 5 great. On a 1 or 2 day TimeGo holds weights and adds 15 s of rest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSkip) { Text("Skip") }
            }
        }
    }
}

/** What switching to a program would change: weekly sets per muscle against the last 30 days of training. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ProgramDiffSheet(programName: String, diff: com.lsing.timego.domain.ProgramDiff, onDismiss: () -> Unit) {
    TimeGoBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = Spacing.Large).padding(bottom = Spacing.ExtraLarge + 24.dp),
        ) {
            Text("COMPARE WITH LAST 30 DAYS", style = com.lsing.timego.ui.theme.EyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(programName, style = MaterialTheme.typography.titleLarge)
            Text(
                "Weekly sets per muscle, projected from the program as written (3 sets per exercise, each routine once a week).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
            )
            if (diff.gainers.isEmpty() && diff.drops.isEmpty()) {
                Text("No notable change: the weekly volume per muscle would stay within half a set.", style = MaterialTheme.typography.bodyMedium)
            }
            // One scale for every bar, so lengths compare across muscles and not only within one.
            val scale = (diff.gainers + diff.drops).maxOfOrNull { maxOf(it.currentWeekly, it.projectedWeekly) } ?: 1.0
            listOf("Gains" to diff.gainers, "Drops" to diff.drops).forEach { (title, rows) ->
                if (rows.isNotEmpty()) {
                    SectionHeader(title, topPadding = Spacing.Small)
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(Spacing.Medium), verticalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
                            rows.forEach { ProgramDiffRow(it, scale) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgramDiffRow(row: com.lsing.timego.domain.MuscleDelta, scale: Double) {
    Column(modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formatEnumLabel(row.muscle), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                "${if (row.delta > 0) "+" else ""}${"%.1f".format(row.delta)} sets/wk",
                style = MaterialTheme.typography.labelLarge,
                color = if (row.delta > 0) PlateGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgramDiffBar("Now", row.currentWeekly, scale, MaterialTheme.colorScheme.outline)
        ProgramDiffBar("New", row.projectedWeekly, scale, com.lsing.timego.ui.common.muscleGroupColor(row.muscle))
    }
}

@Composable
private fun ProgramDiffBar(label: String, value: Double, scale: Double, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(32.dp))
        Box(modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(
                modifier = Modifier.fillMaxWidth((value / scale).toFloat().coerceIn(0f, 1f)).height(8.dp)
                    .clip(RoundedCornerShape(4.dp)).background(color),
            )
        }
        Text("%.1f".format(value), style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(36.dp))
    }
}

/** Per-exercise notes, left/right state and asymmetry flags, handed to every strength row without threading parameters. */
@androidx.compose.runtime.Immutable
private data class LogExtras(
    val routineNotes: Map<Long, String> = emptyMap(),
    val onDraftNoteChange: ((Long, String) -> Unit)? = null,
    val nextSides: Map<Long, String> = emptyMap(),
    val onToggleSide: ((Long) -> Unit)? = null,
    val asymmetries: Map<Long, com.lsing.timego.domain.AsymmetryInsight> = emptyMap(),
    val holdModifiers: Map<Long, com.lsing.timego.domain.LeverageModifier?> = emptyMap(),
    val onHoldModifierChange: ((Long, com.lsing.timego.domain.LeverageModifier?) -> Unit)? = null,
    val bestOneRepMaxByExercise: Map<Long, Double> = emptyMap(),
    val systemicFatigue: com.lsing.timego.domain.SystemicFatigueSignal? = null,
)
private val LocalLogExtras = androidx.compose.runtime.compositionLocalOf { LogExtras() }
private val LocalDraftSetNotesFlow = androidx.compose.runtime.compositionLocalOf<kotlinx.coroutines.flow.StateFlow<Map<Long, String>>?> { null }
private const val EXPAND_FOLLOW_NANOS = 1_000_000_000L
private const val EXPAND_FOLLOW_FRACTION = 0.25f
private const val AUTO_COLLAPSE_ARM_FRACTION = 0.50f
private const val AUTO_COLLAPSE_VISIBLE_FRACTION = 0.30f

/**
 * Target top offset (in LazyColumn viewport coordinates) for an expanded exercise card.
 * Centres the card vertically within the usable viewport between [viewportTopPx] and
 * `viewportEndPx - bottomOcclusionPx`. When the card is taller than the usable space
 * (or would encroach on [minTopGapPx]), anchors its top at `viewportTopPx + minTopGapPx`
 * so the card header is shown first.
 */
internal fun centeredCardTopOffsetPx(
    viewportTopPx: Int,
    viewportEndPx: Int,
    bottomOcclusionPx: Int,
    itemHeightPx: Int,
    minTopGapPx: Int,
): Int {
    val clampedOcclusion = bottomOcclusionPx.coerceAtLeast(0)
    val clampedMinTopGap = minTopGapPx.coerceAtLeast(0)
    val usableHeightPx = (viewportEndPx - clampedOcclusion - viewportTopPx).coerceAtLeast(0)
    if (itemHeightPx <= 0 || itemHeightPx >= usableHeightPx) {
        return viewportTopPx + clampedMinTopGap
    }
    return (viewportTopPx + (usableHeightPx - itemHeightPx) / 2)
        .coerceAtLeast(viewportTopPx + clampedMinTopGap)
}

/** ExerciseCard recentres itself in its scroll parent when expanded; the active-session list scrolls to
 *  each card itself (see LoggingContent), so it turns this off. */
private val LocalAutoScrollExpandedCard = androidx.compose.runtime.compositionLocalOf { true }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LogScreen(viewModel: LogViewModel = viewModel()) {
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val rpeEntryMode by viewModel.rpeEntryMode.collectAsStateWithLifecycle()
    val routineExercisesById by viewModel.routineExercisesById.collectAsStateWithLifecycle()
    val activeTimer by viewModel.activeTimer.collectAsStateWithLifecycle()
    val guidanceByKey by viewModel.guidanceByKey.collectAsStateWithLifecycle()
    val exerciseLibrary by viewModel.exerciseLibrary.collectAsStateWithLifecycle()
    val topVariantIndex by viewModel.variantIndex.collectAsStateWithLifecycle()
    val displayNames = remember(topVariantIndex, exerciseLibrary) {
        exerciseLibrary.associate { it.name to topVariantIndex.displayName(it) }
    }
    val variantQualifiers = remember(topVariantIndex, exerciseLibrary) {
        exerciseLibrary.mapNotNull { ex -> topVariantIndex.qualifierOf(ex)?.let { ex.name to it } }.toMap()
    }
    val exerciseSubtitles = androidx.compose.runtime.remember(exerciseLibrary, guidanceByKey) {
        exerciseLibrary.mapNotNull { exercise -> exerciseSubtitle(guidanceByKey[baseCatalogueKey(exercise)], exercise)?.let { exercise.name to it } }.toMap()
    }
    val combinedEntryIds by viewModel.combinedEntryExerciseIds.collectAsStateWithLifecycle()
    val bothSidesIds by viewModel.bothSidesExerciseIds.collectAsStateWithLifecycle()
    val weightSteps by viewModel.weightSteps.collectAsStateWithLifecycle()
    val sideModes = remember(combinedEntryIds, bothSidesIds, weightSteps, viewModel) {
        SideModes(combinedEntryIds, bothSidesIds, viewModel::toggleCombinedEntry, viewModel::toggleBothSides, weightSteps, viewModel::setWeightStep)
    }
    val routineNotes by viewModel.routineNotes.collectAsStateWithLifecycle()
    val nextSides by viewModel.nextSide.collectAsStateWithLifecycle()
    val asymmetries by viewModel.asymmetryByExerciseId.collectAsStateWithLifecycle()
    val holdModifiers by viewModel.holdModifiers.collectAsStateWithLifecycle()
    val bestOneRepMaxByExercise by viewModel.bestOneRepMaxByExercise.collectAsStateWithLifecycle()
    val systemicFatigue by viewModel.systemicFatigue.collectAsStateWithLifecycle()
    val logExtras = remember(routineNotes, nextSides, asymmetries, holdModifiers, bestOneRepMaxByExercise, systemicFatigue, viewModel) {
        LogExtras(routineNotes, viewModel::setDraftSetNote, nextSides, viewModel::toggleNextSide, asymmetries, holdModifiers, viewModel::setHoldModifier, bestOneRepMaxByExercise, systemicFatigue)
    }
    var peekingLanding by rememberSaveable { mutableStateOf(false) }
    var expandedExerciseIds by rememberSaveable { mutableStateOf(listOf<Long>()) }
    var librarySearchQuery by rememberSaveable { mutableStateOf("") }
    var exerciseListOrderName by rememberSaveable { mutableStateOf(ExerciseListOrder.CURRENT.name) }
    var draftSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeLogPageName by rememberSaveable { mutableStateOf(ActiveLogPage.SESSION.name) }
    var selectedExerciseIds by rememberSaveable { mutableStateOf(listOf<Long>()) }
    // This workout's swaps as "fromId:toId", in the order made. Session-only: the saved routine is never changed here.
    var sessionSwapPairs by rememberSaveable { mutableStateOf(listOf<String>()) }
    var detailExercise by remember { mutableStateOf<com.lsing.timego.data.Exercise?>(null) }
    // Set just before starting a routine session (see onStartOrContinue below) and consumed by the
    // LaunchedEffect once the new session actually exists -- setting selectedExerciseIds directly in
    // the click handler would be clobbered by this same effect's own reset when sessionState updates.
    var pendingRoutineExerciseIds by remember { mutableStateOf<List<Long>?>(null) }

    // Back unwinds the active-session layers one at a time (picker -> logging -> landing); at the landing
    // level it is disabled so the root handler in TimeGoNavHost owns exit.
    BackHandler(enabled = sessionState is SessionUiState.Active && !peekingLanding) {
        if (activeLogPageName == ActiveLogPage.EXERCISE_PICKER.name) {
            activeLogPageName = ActiveLogPage.SESSION.name
        } else {
            peekingLanding = true
        }
    }

    LaunchedEffect(sessionState) {
        val sessionId = (sessionState as? SessionUiState.Active)?.sessionId
        if (sessionId != draftSessionId) {
            draftSessionId = sessionId
            expandedExerciseIds = emptyList()
            librarySearchQuery = ""
            peekingLanding = false
            activeLogPageName = ActiveLogPage.SESSION.name
            selectedExerciseIds = pendingRoutineExerciseIds ?: emptyList()
            sessionSwapPairs = emptyList()
            viewModel.clearSessionSwaps()
            pendingRoutineExerciseIds = null
        }
    }

    val imeVisible by androidx.compose.runtime.rememberUpdatedState(WindowInsets.isImeVisible)
    LaunchedEffect(Unit) {
        viewModel.advanceToExercise.collect { request ->
            // Rest ran out on its own while the keyboard is open: the user is typing, so leave the screen alone.
            if (!request.userInitiated && imeVisible) return@collect
            val exerciseId = request.exerciseId
            if (exerciseId !in selectedExerciseIds) selectedExerciseIds = selectedExerciseIds + exerciseId
            expandedExerciseIds = listOf(exerciseId)
        }
    }

    val continuePrompt by viewModel.continuePrompt.collectAsStateWithLifecycle()
    if (continuePrompt != null) {
        TimeGoDialog(
            onDismissRequest = viewModel::dismissContinuePrompt,
            eyebrow = "SESSION",
            title = "Continue today's session?",
            confirmButton = { TextButton(onClick = viewModel::continueFinishedSession) { Text("Continue it") } },
            dismissButton = { TextButton(onClick = viewModel::startNewInstead) { Text("Start new") } },
        ) {
            Text("You finished this workout earlier today. Continue it to add a forgotten exercise, or start a separate session.", style = MaterialTheme.typography.bodyMedium)
        }
    }

    val latestExerciseLibrary by androidx.compose.runtime.rememberUpdatedState(exerciseLibrary)
    val showExerciseDetails = remember {
        { name: String -> detailExercise = latestExerciseLibrary.firstOrNull { it.name == name } }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalSideModes provides sideModes,
        LocalLogExtras provides logExtras,
        LocalDraftSetNotesFlow provides viewModel.draftSetNotes,
        LocalRpeEntryMode provides rpeEntryMode,
        LocalShowExerciseDetails provides showExerciseDetails,
        LocalDisplayNames provides displayNames,
        LocalVariantQualifiers provides variantQualifiers,
        LocalExerciseSubtitles provides exerciseSubtitles,
    ) {
    AnimatedContent(
        targetState = sessionState,
        transitionSpec = {
            val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { width -> width / 4 } + fadeIn(TimeGoMotion.fadeEnter)
            val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { width -> -width / 4 } + fadeOut(TimeGoMotion.fadeExit)
            enter togetherWith exit
        },
        label = "logSessionTransition",
    ) { state ->
        when (state) {
            is SessionUiState.Loading -> LogLoadingContent()
            is SessionUiState.NoActiveSession -> LogLandingHost(
                viewModel = viewModel,
                routineExercisesById = routineExercisesById,
                isSessionActive = false,
                onStartOrContinue = { routineId ->
                    pendingRoutineExerciseIds = routineId?.let { id -> routineExercisesById[id]?.map { it.id } }.orEmpty()
                    viewModel.startSession(routineId)
                },
                onChooseAnother = viewModel::chooseAnotherSuggestion,
                onOpenExerciseDetails = { detailExercise = it },
            )
            is SessionUiState.Active -> {
                val activeViewStateHolder = rememberSaveableStateHolder()
                AnimatedContent(
                    targetState = if (peekingLanding) "LANDING" else activeLogPageName,
                    transitionSpec = {
                        val enteringLanding = targetState == "LANDING"
                        val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { width -> if (enteringLanding) -width / 4 else width / 4 } + fadeIn(TimeGoMotion.fadeEnter)
                        val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { width -> if (enteringLanding) width / 4 else -width / 4 } + fadeOut(TimeGoMotion.fadeExit)
                        enter togetherWith exit
                    },
                    label = "activeLogPageTransition",
                ) { page ->
                    if (page == "LANDING") {
                        activeViewStateHolder.SaveableStateProvider("activeLanding") {
                            LogLandingHost(
                                viewModel = viewModel,
                                routineExercisesById = routineExercisesById,
                                isSessionActive = true,
                                onStartOrContinue = { peekingLanding = false },
                                onChooseAnother = {},
                                onOpenExerciseDetails = { detailExercise = it },
                            )
                        }
                    } else if (page == ActiveLogPage.EXERCISE_PICKER.name) {
                        activeViewStateHolder.SaveableStateProvider("exercisePicker") {
                            val activeRoutineId by viewModel.selectedRoutineId.collectAsStateWithLifecycle()
                            val parsedSwaps = sessionSwapPairs.mapNotNull { pair ->
                                pair.split(":").takeIf { it.size == 2 }?.let { (a, b) -> a.toLongOrNull()?.let { x -> b.toLongOrNull()?.let { y -> x to y } } }
                            }
                            val baseSessionIds = (routineExercisesById[activeRoutineId].orEmpty().map { it.id } + selectedExerciseIds).distinct()
                            ExercisePickerContent(
                                exercises = viewModel.exerciseLibrary.collectAsStateWithLifecycle().value,
                                viewModel = viewModel,
                                activeTimer = activeTimer,
                                sessionBaseExerciseIds = baseSessionIds,
                                sessionSwaps = parsedSwaps,
                                listOrder = ExerciseListOrder.valueOf(exerciseListOrderName),
                                onListOrderChange = { exerciseListOrderName = it.name },
                                searchQuery = librarySearchQuery,
                                onSearchQueryChange = { librarySearchQuery = it },
                                favoriteExerciseIds = viewModel.favoriteExerciseIds.collectAsStateWithLifecycle().value,
                                onToggleFavorite = viewModel::toggleFavoriteExercise,
                                onAddCustomExercise = viewModel::addCustomExercise,
                                onMoveExercise = { fromId, toId ->
                                    val (nextSelected, nextSwaps) = com.lsing.timego.domain.applyMoveExercise(selectedExerciseIds, parsedSwaps, fromId, toId)
                                    selectedExerciseIds = nextSelected
                                    sessionSwapPairs = nextSwaps.map { (a, b) -> "$a:$b" }
                                    viewModel.recordSwap(fromId, toId)
                                },
                                onBack = { activeLogPageName = ActiveLogPage.SESSION.name },
                                // First set from the picker: back to the session page with that exercise
                                // expanded, where the next set, rest timer and Log button already live.
                                onSetLogged = { exerciseId ->
                                    if (exerciseId !in selectedExerciseIds) selectedExerciseIds = selectedExerciseIds + exerciseId
                                    expandedExerciseIds = listOf(exerciseId)
                                    activeLogPageName = ActiveLogPage.SESSION.name
                                },
                            )
                        }
                    } else {
                        activeViewStateHolder.SaveableStateProvider("activeLogging") {
                            val activeRoutineId by viewModel.selectedRoutineId.collectAsStateWithLifecycle()
                            LoggingContent(
                                sessionId = state.sessionId,
                                viewModel = viewModel,
                                activeTimer = activeTimer,
                                expandedExerciseIds = expandedExerciseIds,
                                onExpandedExerciseIdsChange = { expandedExerciseIds = it },
                                // The routine's own list comes from the session's routine, so it survives a process death.
                                selectedExerciseIds = (routineExercisesById[activeRoutineId].orEmpty().map { it.id } + selectedExerciseIds).distinct(),
                                onOpenExercisePicker = { activeLogPageName = ActiveLogPage.EXERCISE_PICKER.name },
                                onSelectExercise = { exerciseId ->
                                    if (exerciseId !in selectedExerciseIds) selectedExerciseIds = selectedExerciseIds + exerciseId
                                    expandedExerciseIds = listOf(exerciseId)
                                },
                                swaps = sessionSwapPairs.mapNotNull { pair ->
                                    pair.split(":").takeIf { it.size == 2 }?.let { (a, b) -> a.toLongOrNull()?.let { x -> b.toLongOrNull()?.let { y -> x to y } } }
                                },
                                onSwapExercise = { fromId, toId ->
                                    sessionSwapPairs = sessionSwapPairs + "$fromId:$toId"
                                    viewModel.recordSwap(fromId, toId)
                                    expandedExerciseIds = listOf(toId)
                                },
                                onMoveExercise = { fromId, toId ->
                                    val currentSwaps = sessionSwapPairs.mapNotNull { pair ->
                                        pair.split(":").takeIf { it.size == 2 }?.let { (a, b) -> a.toLongOrNull()?.let { x -> b.toLongOrNull()?.let { y -> x to y } } }
                                    }
                                    val (nextSelected, nextSwaps) = com.lsing.timego.domain.applyMoveExercise(selectedExerciseIds, currentSwaps, fromId, toId)
                                    selectedExerciseIds = nextSelected
                                    sessionSwapPairs = nextSwaps.map { (a, b) -> "$a:$b" }
                                    viewModel.recordSwap(fromId, toId)
                                    expandedExerciseIds = listOf(toId)
                                },
                                onRememberedEquipment = { fromId, toId ->
                                    sessionSwapPairs = sessionSwapPairs + "$fromId:$toId"
                                    viewModel.recordSwap(fromId, toId)
                                },
                                onEndSession = viewModel::endActiveSession,
                                onBackToLanding = { peekingLanding = true },
                            )
                        }
                    }
                }
            }
        }
    }
    }
    detailExercise?.let { exercise ->
        val guidance = baseCatalogueKey(exercise)?.let(guidanceByKey::get)
        val model = buildExerciseDetail(exercise, guidance)
        val easierExercise = model.easierVariationKey?.let { key ->
            exerciseLibrary.firstOrNull { it.catalogueKey == key }
        }
        ExerciseDetailSheet(
            model = model,
            easierName = easierExercise?.name,
            onShowEasier = { easierExercise?.let { detailExercise = it } },
            onDismiss = { detailExercise = null },
        )
    }
}

@Composable
private fun LogLoadingContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.Large),
    ) {
        Text("Today's Workout", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Preparing your session…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.ExtraSmall, bottom = Spacing.Medium),
        )
        SurfaceCard(modifier = Modifier.fillMaxWidth(), hero = true) {
            Column(modifier = Modifier.padding(Spacing.Medium)) {
                ShimmerLine(width = 112.dp, height = 12.dp)
                Spacer(modifier = Modifier.height(Spacing.Small))
                ShimmerLine(width = 210.dp, height = 22.dp)
                Spacer(modifier = Modifier.height(Spacing.Medium))
                ShimmerLine(width = 170.dp, height = 12.dp)
                Spacer(modifier = Modifier.height(Spacing.Medium))
                ShimmerLine(width = 260.dp, height = 44.dp)
            }
        }
        Spacer(modifier = Modifier.height(Spacing.Medium))
        ShimmerLine(width = 150.dp, height = 16.dp)
        ShimmerLine(width = 280.dp, height = 88.dp, modifier = Modifier.padding(top = Spacing.Small))
    }
}

@Composable
private fun LogLandingHost(
    viewModel: LogViewModel,
    routineExercisesById: Map<Long, List<com.lsing.timego.data.Exercise>>,
    isSessionActive: Boolean,
    onStartOrContinue: (routineId: Long?) -> Unit,
    onChooseAnother: () -> Unit,
    onOpenExerciseDetails: (com.lsing.timego.data.Exercise) -> Unit,
) {
    val landingSummary by viewModel.landingSummary.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val landingBalanceTimeframe by viewModel.landingBalanceTimeframe.collectAsStateWithLifecycle()
    val landingMuscleBalance by viewModel.landingMuscleBalance.collectAsStateWithLifecycle()
    val routineLastCompleted by viewModel.routineLastCompleted.collectAsStateWithLifecycle()
    val activeProgramId by viewModel.activeProgramId.collectAsStateWithLifecycle()
    val calisthenicsTier by viewModel.calisthenicsTier.collectAsStateWithLifecycle()
    val blockCountdown by viewModel.blockCountdown.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalBlockCountdown provides blockCountdown) {
        LogLandingContent(
            summary = landingSummary,
            routines = routines,
            routineExercisesById = routineExercisesById,
            isSessionActive = isSessionActive,
            onStartOrContinue = onStartOrContinue,
            onChooseAnother = onChooseAnother,
            activeProgramId = activeProgramId,
            onSetActiveProgramId = viewModel::setActiveProgramId,
            programDiffFor = viewModel::programDiff,
            calisthenicsTier = calisthenicsTier,
            onSetCalisthenicsTier = viewModel::setCalisthenicsTier,
            onOpenExerciseDetails = onOpenExerciseDetails,
            routineLastCompleted = routineLastCompleted,
            balanceTimeframe = landingBalanceTimeframe,
            muscleBalance = landingMuscleBalance,
            onSelectBalanceTimeframe = viewModel::selectLandingBalanceTimeframe,
        )
    }
}

/** Action-centric Command Center landing page: Hero next workout, last session recap, and routines carousel. */
@Composable
private fun LogLandingContent(
    summary: LandingSummary,
    routines: List<com.lsing.timego.data.Routine>,
    routineExercisesById: Map<Long, List<com.lsing.timego.data.Exercise>>,
    isSessionActive: Boolean,
    onStartOrContinue: (routineId: Long?) -> Unit,
    onChooseAnother: () -> Unit,
    activeProgramId: String?,
    onSetActiveProgramId: (String?) -> Unit,
    programDiffFor: (String) -> com.lsing.timego.domain.ProgramDiff,
    calisthenicsTier: com.lsing.timego.data.CalisthenicsTier,
    onSetCalisthenicsTier: (com.lsing.timego.data.CalisthenicsTier) -> Unit,
    routineLastCompleted: Map<Long, LocalDate>,
    balanceTimeframe: ProgressTimeframe,
    muscleBalance: Map<String, Float>,
    onSelectBalanceTimeframe: (ProgressTimeframe) -> Unit,
    onOpenExerciseDetails: (com.lsing.timego.data.Exercise) -> Unit,
) {
    var showLastSessionDetail by remember { mutableStateOf(false) }

    if (showLastSessionDetail && summary.lastSession != null) {
        WorkoutHistoryDialog(
            title = "Last session",
            entries = summary.lastSession.detail,
            groupedEntries = summary.lastSession.groupedDetail,
            onDismiss = { showLastSessionDetail = false },
            label = summary.lastSession.label,
            durationMinutes = summary.lastSession.durationMinutes.toDouble(),
        )
    }

    // Program picker is a filter over already-seeded routines (see SeedRoutines.kt), not a live
    // recommender: "None" shows only user-created routines (programId == null); a seeded program
    // shows just its own routines, narrowed to the selected tier for Calisthenics Progression.
    val filteredRoutines = remember(routines, activeProgramId, calisthenicsTier) {
        routines.filter { routine ->
            when {
                activeProgramId == null -> routine.programId == null
                routine.programId != activeProgramId -> false
                activeProgramId == "calisthenics_progression" -> routine.tier == calisthenicsTier.name
                else -> true
            }
        }
    }
    val today = remember { LocalDate.now() }
    val todaysScheduledRoutine = remember(filteredRoutines, today) {
        routinesForToday(filteredRoutines, today.dayOfWeek).firstOrNull()
    }
    val flexibleRoutinesList = remember(filteredRoutines) {
        flexibleRoutines(filteredRoutines)
    }
    // One selectable list for the Today's Workout card: today's scheduled routine wins, otherwise the
    // flexible routine whose muscles are most recovered, otherwise the first routine of the program.
    val defaultSuggestedRoutine = remember(filteredRoutines, todaysScheduledRoutine, flexibleRoutinesList, routineLastCompleted, routineExercisesById, summary.lastWorkedByGroup, today) {
        todaysScheduledRoutine ?: nextFlexibleRoutineByRecovery(
            flexibleRoutinesList,
            routinePrimaryGroups = routineExercisesById.mapValues { (_, exercises) -> exercises.flatMapTo(mutableSetOf()) { primaryMuscleGroups(it) } },
            lastWorkedByGroup = summary.lastWorkedByGroup,
            routineLastCompleted = routineLastCompleted,
            today = today,
        ) ?: filteredRoutines.firstOrNull()
    }
    var userSelectedRoutineId by remember(filteredRoutines) {
        mutableStateOf<Long?>(null)
    }
    val activeRoutine = remember(filteredRoutines, defaultSuggestedRoutine, userSelectedRoutineId) {
        userSelectedRoutineId?.let { id -> filteredRoutines.firstOrNull { it.id == id } }
            ?: defaultSuggestedRoutine
    }

    // A routine's own exercises are the ground truth for its target muscles -- no recommender
    // needed, unlike the generic Recommended Focus diagram below.
    fun regionsForRoutine(routineId: Long): Set<String> =
        expandMuscleGroupRegions(routineExercisesById[routineId].orEmpty().flatMap { primaryMuscleGroups(it) }.toSet())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = LocalDockHeight.current + LocalRestClearance.current)
            .padding(Spacing.Large),
    ) {
        if (isSessionActive) {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Medium),
                hero = true,
            ) {
                Column(modifier = Modifier.padding(Spacing.Medium)) {
                    Text(
                        "Session In Progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "You have an active workout open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
                    )
                    Button(
                        onClick = { onStartOrContinue(null) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Continue Workout")
                    }
                }
            }
        } else {
            // HERO: Today's Workout Command Center
            val fatigue = LocalLogExtras.current.systemicFatigue
            var fatigueDismissed by rememberSaveable { mutableStateOf(false) }
            if (fatigue != null && !fatigueDismissed) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Medium),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(Spacing.Medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(fatigue.headline, style = MaterialTheme.typography.titleSmall, color = PlateYellow)
                            Text(fatigue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { fatigueDismissed = true }) { Text("Dismiss") }
                    }
                }
            }
            SectionHeader("Today's Workout", topPadding = Spacing.ExtraSmall)
            if (activeRoutine != null) {
                val isScheduledToday = activeRoutine.id == todaysScheduledRoutine?.id
                val isFlexible = activeRoutine.daysOfWeek.isEmpty()
                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = TimeGoMotion.expandEnter)
                        .padding(bottom = Spacing.Medium),
                    hero = true,
                ) {
                    Column(modifier = Modifier.padding(Spacing.Medium)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)) {
                                Text(
                                    when {
                                        isScheduledToday -> "Scheduled for today"
                                        !isFlexible -> "Scheduled · " + activeRoutine.daysOfWeek.joinToString(", ") { it.take(3).lowercase().replaceFirstChar(Char::uppercase) }
                                        activeRoutine.id == defaultSuggestedRoutine?.id && flexibleRoutinesList.size > 1 -> "Next in rotation"
                                        else -> "Flexible routine"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            if (isFlexible) {
                                Icon(
                                    Icons.Filled.AllInclusive,
                                    contentDescription = "Flexible routine",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            activeRoutine.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = Spacing.Small, bottom = Spacing.ExtraSmall),
                        )
                        val lastTrainedStr = formatDaysSince(routineLastCompleted[activeRoutine.id], today)
                        Text(
                            "Last completed: $lastTrainedStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = Spacing.Small),
                        )
                        val routineRegions = regionsForRoutine(activeRoutine.id)
                        val regionLabels = remember(activeRoutine.id, routineExercisesById) {
                            routineExercisesById[activeRoutine.id].orEmpty().map { exerciseDisplayRegion(it) }.distinct()
                        }
                        if (regionLabels.isNotEmpty()) {
                            RegionChipRow(regionLabels, modifier = Modifier.padding(bottom = Spacing.Medium))
                        }
                        if (routineRegions.isNotEmpty()) {
                            CroppedMuscleDiagram(
                                muscleGroups = diagramGroupsForBodyRegionCrop(routineRegions),
                                accentColor = MaterialTheme.colorScheme.primary,
                                highlightGroups = routineRegions,
                                showNeutralContext = true,
                                colorByRegion = true,
                                modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp).padding(bottom = Spacing.Small),
                            )
                        }
                        if (filteredRoutines.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = Spacing.Medium),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
                            ) {
                                filteredRoutines.forEach { routine ->
                                    FilterChip(
                                        selected = routine.id == activeRoutine.id,
                                        onClick = { userSelectedRoutineId = routine.id },
                                        label = { Text(routine.name) },
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { onStartOrContinue(activeRoutine.id) },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) {
                            Text("Start ${activeRoutine.name}", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(
                            onClick = { onStartOrContinue(null) },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(top = 2.dp),
                        ) {
                            Text(
                                "Or start freeform workout",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = TimeGoMotion.expandEnter)
                        .padding(bottom = Spacing.Medium),
                    hero = true,
                ) {
                    Column(modifier = Modifier.padding(Spacing.Medium)) {
                        Text(
                            "Recommended Focus",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (summary.recommendedMuscleGroups.isNotEmpty()) {
                            Text(
                                formatMuscleGroupList(summary.recommendedMuscleGroups),
                                style = LedgerFigureValue,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            summary.suggestedExercise?.let { exercise ->
                                TextButton(
                                    onClick = { onOpenExerciseDetails(exercise) },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.padding(top = Spacing.ExtraSmall).heightIn(min = 48.dp),
                                ) { Text("Try: ${exercise.name}", style = MaterialTheme.typography.bodySmall) }
                                summary.recommendationNote?.let { note ->
                                    Text(
                                        note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                if (!isSessionActive && summary.canChooseAnother) {
                                    TextButton(
                                        onClick = onChooseAnother,
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = Spacing.ExtraSmall),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Choose another", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            if (!isSessionActive && summary.noAlternativesLeft) {
                                Text(
                                    "No other familiar matches found. Start freeform and pick any exercise.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = Spacing.ExtraSmall),
                                )
                            }
                            CroppedMuscleDiagram(
                                muscleGroups = diagramGroupsForBodyRegionCrop(
                                    summary.recommendedMuscleGroups.toSet(),
                                ),
                                accentColor = MaterialTheme.colorScheme.primary,
                                highlightGroups = summary.recommendedMuscleGroups.toSet(),
                                highlightStrengths = summary.recommendationHighlightStrengths,
                                showNeutralContext = true,
                                colorByRegion = true,
                                modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp).padding(vertical = Spacing.Small),
                            )
                        } else {
                            Text(
                                "All muscles recently trained.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = Spacing.ExtraSmall),
                            )
                        }
                        Button(
                            onClick = { onStartOrContinue(null) },
                            modifier = Modifier.fillMaxWidth().padding(top = Spacing.Small),
                        ) {
                            Text("Start Freeform Workout")
                        }
                    }
                }
            }

            // Program filters the seeded routines below. Keep the choice in one compact control so
            // the landing page remains scannable on smaller phones and with larger text settings.
            val selectedProgramName = activeProgramId?.let { id ->
                com.lsing.timego.data.PROGRAM_DISPLAY_NAMES.entries.firstOrNull { it.key == id }?.value
            } ?: "Custom routines"
            var programMenuExpanded by rememberSaveable { mutableStateOf(false) }
            SectionHeader("Program", topPadding = Spacing.Small)
            LocalBlockCountdown.current?.let { countdown ->
                Text("$countdown. Details are under Programs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.ExtraSmall))
            }
            SurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Small),
                hero = false,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(Spacing.Medium)) {
                    Text(
                        text = "Choose a program",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
                    Box {
                        OutlinedButton(
                            onClick = { programMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = Spacing.Medium),
                        ) {
                            Text(
                                text = selectedProgramName,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = if (programMenuExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.ChevronRight,
                                contentDescription = if (programMenuExpanded) "Collapse program list" else "Expand program list",
                            )
                        }
                        DropdownMenu(
                            expanded = programMenuExpanded,
                            onDismissRequest = { programMenuExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.92f),
                        ) {
                            val programItem: @Composable (String?, String) -> Unit = { programId, name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        onSetActiveProgramId(programId)
                                        programMenuExpanded = false
                                    },
                                    leadingIcon = if (activeProgramId == programId) {
                                        { Icon(Icons.Filled.Check, contentDescription = null) }
                                    } else null,
                                )
                            }
                            if (routines.any { it.programId == com.lsing.timego.data.RIR_PROGRAM_ID }) {
                                programItem(com.lsing.timego.data.RIR_PROGRAM_ID, "Upper/Lower AB (RIR) - my program")
                            }
                            programItem(null, "Custom routines")
                            HorizontalDivider()
                            com.lsing.timego.data.PROGRAM_DISPLAY_NAMES
                                .filterKeys { it != com.lsing.timego.data.RIR_PROGRAM_ID }
                                .forEach { (programId, name) -> programItem(programId, name) }
                        }
                    }
                    Text(
                        text = if (activeProgramId == null) {
                            "Showing your custom routines"
                        } else {
                            "Showing routines from this program"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.ExtraSmall),
                    )
                    var showProgramDiff by rememberSaveable { mutableStateOf(false) }
                    if (activeProgramId != null && com.lsing.timego.data.SEED_ROUTINES.any { it.programId == activeProgramId }) {
                        TextButton(onClick = { showProgramDiff = true }) { Text("Compare vs last 30 days") }
                    }
                    val diffProgramId = activeProgramId
                    if (showProgramDiff && diffProgramId != null) {
                        ProgramDiffSheet(
                            programName = selectedProgramName,
                            diff = remember(diffProgramId) { programDiffFor(diffProgramId) },
                            onDismiss = { showProgramDiff = false },
                        )
                    }
                }
            }
            if (activeProgramId == "calisthenics_progression") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Medium),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
                ) {
                    com.lsing.timego.data.CalisthenicsTier.entries.forEach { tier ->
                        FilterChip(
                            selected = calisthenicsTier == tier,
                            onClick = { onSetCalisthenicsTier(tier) },
                            label = { Text(formatEnumLabel(tier.name)) },
                        )
                    }
                }
            }
        }

        // Secondary: Last Session Recap
        SectionHeader("Last Session Recap", topPadding = Spacing.Small)
        if (summary.lastSession == null) {
            Text("No sessions logged yet.", style = MaterialTheme.typography.bodyMedium)
        } else {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth().clickable { showLastSessionDetail = true },
            ) {
                Column(modifier = Modifier.padding(Spacing.Medium)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            summary.lastSession.label,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "View last session details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.Small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LandingMetric("Sets", "${summary.lastSession.sets}", Modifier.weight(1f))
                        androidx.compose.material3.VerticalDivider(
                            modifier = Modifier.height(36.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        LandingMetric(
                            "Duration",
                            "${summary.lastSession.durationMinutes} min",
                            Modifier.weight(1f),
                        )
                    }
                    CroppedMuscleDiagram(
                        muscleGroups = diagramGroupsForBodyRegionCrop(summary.lastSession.muscleGroups),
                        intensities = summary.lastSession.muscleIntensities,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        highlightGroups = summary.lastSession.muscleGroups,
                        showNeutralContext = true,
                        colorByRegion = true,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp).padding(top = Spacing.Small),
                    )
                    if (summary.lastSession.muscleGroups.isNotEmpty()) {
                        RegionChipRow(
                            regionLabelsFor(summary.lastSession.muscleGroups),
                            modifier = Modifier.padding(top = Spacing.Small),
                        )
                        Text(
                            "Brighter means more work this session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.Small),
                        )
                    }
                }
            }
        }

        // Muscle Balance Radar Section on Landing
        SectionHeader("Muscle Balance (${timeframeLabel(balanceTimeframe)})", topPadding = Spacing.Small)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.ExtraSmall)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
        ) {
            ProgressTimeframe.entries.forEach { option ->
                FilterChip(
                    selected = balanceTimeframe == option,
                    onClick = { onSelectBalanceTimeframe(option) },
                    label = { Text(formatEnumLabel(option.name)) },
                )
            }
        }
        SurfaceCard(
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.ExtraSmall),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(Spacing.Small)) {
                RadarChart(
                    values = orderedMuscleDistributionForChart(muscleBalance)
                        .mapKeys { (group, _) -> formatEnumLabel(group) },
                    modifier = Modifier.fillMaxWidth().height(220.dp).padding(vertical = Spacing.Small),
                )
                if (muscleBalance.isEmpty()) {
                    Text(
                        "No strength sets logged in the ${timeframeLabel(balanceTimeframe)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.ExtraSmall),
                    )
                }
            }
        }

        // Bottom spacer
        Spacer(modifier = Modifier.height(Spacing.ExtraLarge + 64.dp))
    }
}

@Composable
private fun LandingMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = Spacing.Small)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = LedgerFigureValue, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class) private fun LoggingContent(
    sessionId: Long,
    viewModel: LogViewModel,
    activeTimer: ActiveTimer?,
    expandedExerciseIds: List<Long>,
    onExpandedExerciseIdsChange: (List<Long>) -> Unit,
    selectedExerciseIds: List<Long>,
    onOpenExercisePicker: () -> Unit,
    onSelectExercise: (Long) -> Unit,
    swaps: List<Pair<Long, Long>>,
    onSwapExercise: (fromId: Long, toId: Long) -> Unit,
    onMoveExercise: (fromId: Long, toId: Long) -> Unit,
    onRememberedEquipment: (fromId: Long, toId: Long) -> Unit,
    onEndSession: () -> Unit,
    onBackToLanding: () -> Unit,
) {
    val libraryExercises by viewModel.exerciseLibrary.collectAsStateWithLifecycle()
    val favoriteExerciseIds by viewModel.favoriteExerciseIds.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val holdSuggestions by viewModel.holdSuggestions.collectAsStateWithLifecycle()
    val lastWorkingSets by viewModel.lastWorkingSets.collectAsStateWithLifecycle()
    val latestBodyWeightKg by viewModel.latestBodyWeightKg.collectAsStateWithLifecycle()
    val holdDelaySeconds by viewModel.holdDelaySeconds.collectAsStateWithLifecycle()
    val setLoggedPulse by viewModel.setLoggedPulse.collectAsStateWithLifecycle()
    val activeSessionSetsByExercise by viewModel.activeSessionSetsByExercise.collectAsStateWithLifecycle()
    val routinePrescriptions by viewModel.activePrescriptions.collectAsStateWithLifecycle()
    val planProfile by viewModel.trainingProfile.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val notificationPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    // Ask once, the first time a rest timer starts, so the end-of-rest alert can reach a backgrounded app.
    // Collecting restTimer with first {} avoids recomposing LoggingContent on timer starts/adjustments.
    LaunchedEffect(askedNotificationPermission) {
        if (askedNotificationPermission ||
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return@LaunchedEffect
        }
        viewModel.restTimer.first { it != null }
        askedNotificationPermission = true
        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    var showEndSessionConfirmation by remember { mutableStateOf(false) }
    var pendingMovePrompt by remember { mutableStateOf<PendingMoveSets?>(null) }
    var pendingDuplicateFamily by remember { mutableStateOf<PendingDuplicateFamily?>(null) }
    val activeListState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.5f),
    )
    val quickAddScrollState = rememberScrollState()
    val neglectedScrollState = rememberScrollState()
    val exercisesById = remember(libraryExercises) { libraryExercises.associateBy { it.id } }
    val selectedExercises = remember(selectedExerciseIds, swaps, activeSessionSetsByExercise, exercisesById) {
        com.lsing.timego.domain.applySessionSwaps(selectedExerciseIds, swaps, activeSessionSetsByExercise.keys)
            .mapNotNull { exercisesById[it] }
    }
    LaunchedEffect(selectedExercises) {
        viewModel.updateActiveSessionExercises(selectedExercises.mapTo(mutableSetOf()) { it.id })
    }
    // Every exercise on screen shows its sets and reps: the routine's numbers first, then starting rules for anything outside a
    // routine (a freestyle workout, or an exercise added on the day).
    val prescriptions = remember(routinePrescriptions, selectedExercises, planProfile) {
        routinePrescriptions + selectedExercises.filter { it.name !in routinePrescriptions }
            .mapNotNull { exercise -> com.lsing.timego.domain.prescribeStandalone(exercise, planProfile)?.let { exercise.name to it } }
    }
    val planLabels = remember(prescriptions) { prescriptions.mapValues { (_, rx) -> com.lsing.timego.domain.prescriptionLabel(rx) } }
    val variantIndex by viewModel.variantIndex.collectAsStateWithLifecycle()
    val lastUsedVariants by viewModel.lastUsedVariants.collectAsStateWithLifecycle()
    val exerciseUsageCounts by viewModel.exerciseUsageCountsFlow.collectAsStateWithLifecycle()
    // Remember the last pick: an exercise whose equipment was chosen before opens on that equipment, once per exercise per workout.
    // It goes through the same swap list as a manual choice, so prescriptions and the next-exercise logic stay in step.
    var rememberedFor by rememberSaveable(sessionId) { mutableStateOf(listOf<Long>()) }
    LaunchedEffect(selectedExerciseIds, lastUsedVariants, variantIndex) {
        selectedExerciseIds.forEach { id ->
            if (id in rememberedFor) return@forEach
            val exercise = libraryExercises.firstOrNull { it.id == id } ?: return@forEach
            val familyKey = variantIndex.infoOf(exercise)?.familyKey ?: return@forEach
            rememberedFor = rememberedFor + id
            val used = lastUsedVariants[familyKey]
            if (used != null && used != id && swaps.none { it.first == id } && activeSessionSetsByExercise[id].isNullOrEmpty()) onRememberedEquipment(id, used)
        }
    }
    var swapTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val swappableNames = remember(selectedExercises, libraryExercises) {
        selectedExercises.filter { com.lsing.timego.domain.alternativesFor(it, libraryExercises).isNotEmpty() }.map { it.name }.toSet()
    }
    swapTargetId?.let { id -> exercisesById[id] }?.let { target ->
        SwapExerciseSheetHost(
            target = target,
            viewModel = viewModel,
            libraryExercises = libraryExercises,
            selectedExercises = selectedExercises,
            lastWorkingSets = lastWorkingSets,
            profile = planProfile,
            onPick = { alternative ->
                swapTargetId = null
                onSwapExercise(target.id, alternative.id)
            },
            onDismiss = { swapTargetId = null },
        )
    }
    val focusedExerciseId = expandedExerciseIds.singleOrNull()
    val familyCounts = remember(selectedExercises, variantIndex) {
        selectedExercises.groupingBy { variantIndex.infoOf(it)?.familyKey }.eachCount()
    }
    fun slotKeyFor(exercise: com.lsing.timego.data.Exercise): String {
        val familyKey = variantIndex.infoOf(exercise)?.familyKey
        return if (familyKey != null && familyCounts[familyKey] == 1) "family-$familyKey" else "exercise-${exercise.id}"
    }
    val focusedSlotKey = selectedExercises.firstOrNull { it.id == focusedExerciseId }?.let(::slotKeyFor)
    val density = LocalDensity.current
    val bottomOcclusionPx by androidx.compose.runtime.rememberUpdatedState(
        with(density) { (LocalDockHeight.current + LocalRestClearance.current).roundToPx() }
    )
    // Each exercise is its own lazy item, so the expanded one can be scrolled to the vertical centre
    // of the usable viewport (between top chrome and dock/rest bar), or anchored at the top with a
    // small gap when taller than the usable space. Keyed by slot key so switching equipment/grip
    // variants inside the same expanded card never re-triggers the scroll-follow loop.
    var focusAppliedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(focusedSlotKey) {
        val index = selectedExercises.indexOfFirst { it.id == focusedExerciseId }
        if (index < 0) return@LaunchedEffect
        val target = FIRST_EXERCISE_ITEM_INDEX + index
        val minTopGapPx = with(density) { Spacing.Small.roundToPx() }
        if (!focusAppliedOnce) {
            // First arrival (e.g. back from the picker after logging): the page is already sliding in, so
            // place the card instantly rather than layering a second scroll animation on top of it.
            focusAppliedOnce = true
            val layoutInfo = activeListState.layoutInfo
            val currentItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
            val initialOffset = if (currentItem != null) {
                centeredCardTopOffsetPx(
                    viewportTopPx = layoutInfo.viewportStartOffset,
                    viewportEndPx = layoutInfo.viewportEndOffset,
                    bottomOcclusionPx = bottomOcclusionPx,
                    itemHeightPx = currentItem.size,
                    minTopGapPx = minTopGapPx,
                )
            } else {
                layoutInfo.viewportStartOffset + minTopGapPx
            }
            activeListState.scrollToItem(target, -initialOffset)
        }
        // The opening card keeps growing and the previously open one shrinks above it, so its position moves for
        // about a second. A one-shot animated scroll aims at where the card is now and overshoots (it leaves the
        // screen, then snaps back). Instead follow it: every frame recompute the centred target from the card's
        // current size and close a fraction of the remaining gap, which stays smooth while the target moves and
        // settles on its own.
        val endNanos = System.nanoTime() + EXPAND_FOLLOW_NANOS
        while (System.nanoTime() < endNanos) {
            withFrameNanos { }
            if (activeListState.isScrollInProgress) break
            val layoutInfo = activeListState.layoutInfo
            val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
            if (item == null) {
                activeListState.scrollToItem(target, -(layoutInfo.viewportStartOffset + minTopGapPx))
            } else {
                val desiredOffset = centeredCardTopOffsetPx(
                    viewportTopPx = layoutInfo.viewportStartOffset,
                    viewportEndPx = layoutInfo.viewportEndOffset,
                    bottomOcclusionPx = bottomOcclusionPx,
                    itemHeightPx = item.size,
                    minTopGapPx = minTopGapPx,
                )
                val gap = (item.offset - desiredOffset).toFloat()
                if (kotlin.math.abs(gap) > 1f) activeListState.scrollBy(gap * EXPAND_FOLLOW_FRACTION)
            }
        }
    }
    LaunchedEffect(focusedSlotKey, selectedExercises.size) {
        if (focusedSlotKey == null) return@LaunchedEffect
        val index = selectedExercises.indexOfFirst { slotKeyFor(it) == focusedSlotKey }
        if (index < 0) return@LaunchedEffect
        val target = FIRST_EXERCISE_ITEM_INDEX + index
        var seenMostlyVisible = false
        androidx.compose.runtime.snapshotFlow {
            val layoutInfo = activeListState.layoutInfo
            val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
            if (item == null || item.size <= 0) {
                0f
            } else {
                val viewportTop = layoutInfo.viewportStartOffset
                val viewportBottom = (layoutInfo.viewportEndOffset - bottomOcclusionPx)
                    .coerceAtLeast(viewportTop)
                val visibleTop = maxOf(item.offset, viewportTop)
                val visibleBottom = minOf(item.offset + item.size, viewportBottom)
                ((visibleBottom - visibleTop).coerceAtLeast(0).toFloat() / item.size)
                    .coerceIn(0f, 1f)
            }
        }.collect { visibleFraction ->
            if (visibleFraction >= AUTO_COLLAPSE_ARM_FRACTION) {
                seenMostlyVisible = true
            } else if (seenMostlyVisible && visibleFraction <= AUTO_COLLAPSE_VISIBLE_FRACTION) {
                onExpandedExerciseIdsChange(emptyList())
            }
        }
    }

    pendingMovePrompt?.let { prompt ->
        TimeGoDialog(
            onDismissRequest = { pendingMovePrompt = null },
            eyebrow = "VARIANT",
            title = com.lsing.timego.domain.moveSetsPromptTitle(prompt.loggedSetCount, prompt.targetLabel),
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(
                    onClick = {
                        dismiss()
                        onSwapExercise(prompt.fromExerciseId, prompt.toExerciseId)
                    },
                ) { Text("Keep separate") }
            },
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                Button(
                    onClick = {
                        dismiss()
                        viewModel.moveActiveSessionSets(prompt.fromExerciseId, prompt.toExerciseId) {
                            onMoveExercise(prompt.fromExerciseId, prompt.toExerciseId)
                        }
                    },
                ) { Text("Move") }
            },
        ) {
            Text(
                "Moving keeps all sets on one card with your timestamps and notes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    pendingDuplicateFamily?.let { prompt ->
        TimeGoDialog(
            onDismissRequest = { pendingDuplicateFamily = null },
            eyebrow = "DUPLICATE EXERCISE",
            title = "Already in this session",
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(
                    onClick = {
                        dismiss()
                        onSelectExercise(prompt.targetExerciseId)
                    },
                ) { Text("Add separately") }
            },
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                Button(
                    onClick = {
                        dismiss()
                        val existingId = prompt.conflict.existingExercise.id
                        if (prompt.conflict.existingSetCount > 0) {
                            viewModel.moveActiveSessionSets(existingId, prompt.targetExerciseId) {
                                onMoveExercise(existingId, prompt.targetExerciseId)
                            }
                        } else {
                            onMoveExercise(existingId, prompt.targetExerciseId)
                        }
                    },
                ) { Text("Move") }
            },
        ) {
            Text(
                com.lsing.timego.domain.duplicateFamilyPromptMessage(prompt.conflict),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showEndSessionConfirmation) {
        TimeGoDialog(
            onDismissRequest = { showEndSessionConfirmation = false },
            eyebrow = "SESSION",
            title = "End workout?",
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(onClick = dismiss) { Text("Keep logging") }
            },
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                Button(
                    onClick = {
                        dismiss()
                        onEndSession()
                    },
                ) { Text("End session") }
            },
        ) {
            Text(
                "Your logged sets are saved. End this session when you are finished adding sets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val requestAddExercise: (Long) -> Unit = { targetId ->
        val target = exercisesById[targetId]
        val conflict = target?.let {
            com.lsing.timego.domain.findSameFamilyConflict(
                target = it,
                sessionExercises = selectedExercises,
                variantIndex = variantIndex,
                sessionSetCountByExercise = activeSessionSetsByExercise.mapValues { (_, sets) -> sets.size },
            )
        }
        if (conflict != null) {
            pendingDuplicateFamily = PendingDuplicateFamily(conflict, targetId)
        } else {
            onSelectExercise(targetId)
        }
    }

    val latestSelectedExercises by androidx.compose.runtime.rememberUpdatedState(selectedExercises)
    val onRequestSwap = remember {
        { name: String -> swapTargetId = latestSelectedExercises.firstOrNull { it.name == name }?.id }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAutoScrollExpandedCard provides false,
        LocalSwappableNames provides swappableNames,
        LocalPlanLabels provides planLabels,
        LocalSwapExercise provides onRequestSwap,
    ) {
    Box(modifier = Modifier.fillMaxSize().imePadding()) {
    val expandScrollRoomState = androidx.compose.animation.core.animateDpAsState(
        targetValue = if (focusedExerciseId != null) 200.dp else 0.dp,
        animationSpec = TimeGoMotion.liftSpec,
        label = "expandScrollRoom",
    )
    val baseBottomPadding = Spacing.ExtraLarge + LocalDockHeight.current + LocalRestClearance.current
    val listContentPadding = remember(baseBottomPadding, expandScrollRoomState) {
        DynamicBottomPaddingValues(baseBottomPadding, expandScrollRoomState)
    }
    LazyColumn(
        state = activeListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.Large),
        contentPadding = listContentPadding,
    ) {
            item(key = "activeHeader") {
                val readinessEnabled by viewModel.readinessEnabled.collectAsStateWithLifecycle()
                val activeReadiness by viewModel.activeReadiness.collectAsStateWithLifecycle()
                var readinessSkipped by rememberSaveable { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
                ) {
                    IconButton(onClick = onBackToLanding, modifier = Modifier.offset(x = (-12).dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to landing")
                    }
                    Text(
                        "Current session",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.offset(x = (-8).dp),
                    )
                }
                SectionHeader(
                    "Active workout",
                    topPadding = Spacing.ExtraSmall,
                    trailing = {
                        TextButton(
                            onClick = { showEndSessionConfirmation = true },
                            contentPadding = PaddingValues(start = 12.dp),
                        ) {
                            Text("End session", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                )
                if (readinessEnabled && activeReadiness == null && !readinessSkipped) {
                    ReadinessPrompt(onRate = viewModel::setReadiness, onSkip = { readinessSkipped = true })
                }
            }
            item(key = "activeSummary") {
                // Live in-session summary of completed sets
                ActiveWorkoutSection(
                    activeSetsByExercise = activeSessionSetsByExercise,
                    exercisesById = exercisesById,
                    selectedExerciseId = expandedExerciseIds.singleOrNull(),
                    onSelectExercise = { exerciseId ->
                        exercisesById[exerciseId]?.let { onSelectExercise(exerciseId) }
                    },
                )
            }
            item(key = "exercisesHeader") {
                if (selectedExercises.isNotEmpty()) {
                    SectionHeader("Exercises", topPadding = Spacing.Small)
                }
            }
            items(
                selectedExercises,
                key = ::slotKeyFor,
                contentType = { it.loggingType },
            ) { exercise ->
                Column {
                run {
                    val currentExerciseSets = activeSessionSetsByExercise[exercise.id].orEmpty()
                    when (exercise.loggingType) {
                        LoggingType.HOLD.name -> HoldLogRow(
                            exerciseId = exercise.id,
                            exerciseName = exercise.name,
                            category = exercise.category,
                            suggestion = holdSuggestions[exercise.id],
                            delaySeconds = holdDelaySeconds,
                            isFavorite = exercise.id in favoriteExerciseIds,
                            onToggleFavorite = { viewModel.toggleFavoriteExercise(exercise.id) },
                            setPulse = setLoggedPulse?.takeIf { it.exerciseId == exercise.id },
                            activeTimer = activeTimer,
                            expanded = exercise.id in expandedExerciseIds,
                            onToggle = {
                                onExpandedExerciseIdsChange(toggleExpandedExerciseIds(expandedExerciseIds, exercise.id))
                            },
                            onLog = { duration, target, isWarmup, targetProvenance -> viewModel.logHoldSet(exercise.id, duration, target, isWarmup, targetProvenance) },
                            onStartTimer = { viewModel.startTimer(exercise.id) },
                            onCancelTimer = { viewModel.clearActiveTimer(exercise.id) },
                            todaySetCount = currentExerciseSets.count { !it.isWarmup },
                        )
                        LoggingType.DURATION_DISTANCE.name -> CardioLogRow(
                            exerciseId = exercise.id,
                            exerciseName = exercise.name,
                            category = exercise.category,
                            met = if (exercise.category == ExerciseCategory.CARDIO.name) MET_CARDIO else MET_WARMUP,
                            bodyWeightKg = latestBodyWeightKg,
                            delaySeconds = holdDelaySeconds,
                            isFavorite = exercise.id in favoriteExerciseIds,
                            onToggleFavorite = { viewModel.toggleFavoriteExercise(exercise.id) },
                            setPulse = setLoggedPulse?.takeIf { it.exerciseId == exercise.id },
                            activeTimer = activeTimer,
                            expanded = exercise.id in expandedExerciseIds,
                            onToggle = {
                                onExpandedExerciseIdsChange(toggleExpandedExerciseIds(expandedExerciseIds, exercise.id))
                            },
                            onLog = { duration, distance -> viewModel.logCardioSet(exercise.id, duration, distance) },
                            onStartTimer = { viewModel.startTimer(exercise.id) },
                            onCancelTimer = { viewModel.clearActiveTimer(exercise.id) },
                            todaySetCount = currentExerciseSets.size,
                        )
                        else -> StrengthLogRow(
                            exerciseId = exercise.id,
                            exerciseName = exercise.name,
                            category = exercise.category,
                            suggestion = suggestions[exercise.id],
                            // A swapped-in exercise with no history of its own borrows the last set of the one it replaced.
                            lastWorkingSet = lastWorkingSets[exercise.id] ?: swaps.lastOrNull { it.second == exercise.id }?.first?.let { lastWorkingSets[it] },
                            currentSessionSets = currentExerciseSets,
                            prescription = prescriptions[exercise.name],
                            equipmentChoices = variantIndex.choicesFor(exercise),
                            selectedEquipment = variantIndex.equipmentOf(exercise),
                            onSelectEquipment = { label ->
                                viewModel.chooseEquipment(exercise, label) { toId ->
                                    if (toId == exercise.id) return@chooseEquipment
                                    val loggedCount = activeSessionSetsByExercise[exercise.id].orEmpty().size
                                    if (loggedCount > 0) {
                                        pendingMovePrompt = PendingMoveSets(exercise.id, toId, label, loggedCount)
                                    } else {
                                        val conflict = exercisesById[toId]?.let {
                                            com.lsing.timego.domain.findSameFamilyConflict(
                                                target = it,
                                                sessionExercises = selectedExercises,
                                                variantIndex = variantIndex,
                                                sessionSetCountByExercise = activeSessionSetsByExercise.mapValues { (_, sets) -> sets.size },
                                                ignoreExerciseId = exercise.id,
                                            )
                                        }
                                        if (conflict != null) {
                                            pendingDuplicateFamily = PendingDuplicateFamily(conflict, toId)
                                        } else {
                                            onSwapExercise(exercise.id, toId)
                                        }
                                    }
                                }
                            },
                            gripChoices = variantIndex.gripChoicesFor(exercise),
                            selectedGrip = variantIndex.gripOf(exercise),
                            onSelectGrip = { label ->
                                viewModel.chooseGrip(exercise, label) { toId ->
                                    if (toId == exercise.id) return@chooseGrip
                                    val loggedCount = activeSessionSetsByExercise[exercise.id].orEmpty().size
                                    if (loggedCount > 0) {
                                        pendingMovePrompt = PendingMoveSets(exercise.id, toId, label, loggedCount)
                                    } else {
                                        val conflict = exercisesById[toId]?.let {
                                            com.lsing.timego.domain.findSameFamilyConflict(
                                                target = it,
                                                sessionExercises = selectedExercises,
                                                variantIndex = variantIndex,
                                                sessionSetCountByExercise = activeSessionSetsByExercise.mapValues { (_, sets) -> sets.size },
                                                ignoreExerciseId = exercise.id,
                                            )
                                        }
                                        if (conflict != null) {
                                            pendingDuplicateFamily = PendingDuplicateFamily(conflict, toId)
                                        } else {
                                            onSwapExercise(exercise.id, toId)
                                        }
                                    }
                                }
                            },
                            variantUsageCounts = exerciseUsageCounts,
                            isBodyweight = exercise.category == ExerciseCategory.CALISTHENICS.name,
                            latestBodyWeightKg = latestBodyWeightKg,
                            isFavorite = exercise.id in favoriteExerciseIds,
                            onToggleFavorite = { viewModel.toggleFavoriteExercise(exercise.id) },
                            expanded = exercise.id in expandedExerciseIds,
                            setPulse = setLoggedPulse?.takeIf { it.exerciseId == exercise.id },
                            onToggle = {
                                onExpandedExerciseIdsChange(toggleExpandedExerciseIds(expandedExerciseIds, exercise.id))
                            },
                            onLog = { weight, reps, target, isWarmup, addedWeightKg, rpe, targetProvenance ->
                                viewModel.logSet(exercise.id, weight, reps, target, isWarmup, addedWeightKg, rpe, targetProvenance)
                            },
                        )
                    }
                }
                if (exercise.name in swappableNames && com.lsing.timego.domain.isStalled(suggestions[exercise.id])) {
                    Text(
                        com.lsing.timego.domain.STALL_NUDGE_TEXT,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { swapTargetId = exercise.id }
                            .padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall),
                    )
                }
                }
            }
            item(key = "favorites") {
                val favoriteExercises = remember(libraryExercises, favoriteExerciseIds) {
                    libraryExercises.filter { it.id in favoriteExerciseIds }
                }
                SectionHeader("Favorites", topPadding = Spacing.Small)
                if (favoriteExercises.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Small),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
                    ) {
                        favoriteExercises.forEach { exercise ->
                            AnimatedAssistChip(
                                onClick = {
                                    requestAddExercise(exercise.id)
                                },
                                label = { Text(LocalDisplayNames.current[exercise.name] ?: exercise.name) },
                            )
                        }
                    }
                } else {
                    Text(
                        "Your starred exercises will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.Small),
                    )
                }
            }
            item(key = "quickAdd") {
                QuickAddSectionItem(
                    viewModel = viewModel,
                    quickAddScrollState = quickAddScrollState,
                    neglectedScrollState = neglectedScrollState,
                    onAddExercise = requestAddExercise,
                )
            }
            item(key = "logExerciseAction") {
                Button(
                    onClick = onOpenExercisePicker,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.ExtraSmall))
                    Text("Log exercise")
                }
            }
            item(key = "activeBottomSpacer") {
                Spacer(modifier = Modifier.height(Spacing.ExtraLarge))
            }
        }
    }
    }
}

private data class PendingDuplicateFamily(
    val conflict: com.lsing.timego.domain.SameFamilyConflict,
    val targetExerciseId: Long,
)

private data class PendingPickerDuplicate(
    val conflict: com.lsing.timego.domain.SameFamilyConflict,
    val targetExerciseId: Long,
    val logAction: () -> Unit,
)

private data class PendingMoveSets(
    val fromExerciseId: Long,
    val toExerciseId: Long,
    val targetLabel: String,
    val loggedSetCount: Int,
)

private class DynamicBottomPaddingValues(
    private val baseBottom: androidx.compose.ui.unit.Dp,
    private val extraBottomState: androidx.compose.runtime.State<androidx.compose.ui.unit.Dp>,
) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) = 0.dp
    override fun calculateTopPadding() = 0.dp
    override fun calculateRightPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) = 0.dp
    override fun calculateBottomPadding() = baseBottom + extraBottomState.value
}

@Composable
private fun QuickAddSectionItem(
    viewModel: LogViewModel,
    quickAddScrollState: androidx.compose.foundation.ScrollState,
    neglectedScrollState: androidx.compose.foundation.ScrollState,
    onAddExercise: (Long) -> Unit,
) {
    val quickAddState by viewModel.quickAddState.collectAsStateWithLifecycle()
    QuickAddCardsSection(
        state = quickAddState,
        onAddExercise = onAddExercise,
        quickAddScrollState = quickAddScrollState,
        neglectedScrollState = neglectedScrollState,
    )
}

@Composable
private fun SwapExerciseSheetHost(
    target: com.lsing.timego.data.Exercise,
    viewModel: LogViewModel,
    libraryExercises: List<com.lsing.timego.data.Exercise>,
    selectedExercises: List<com.lsing.timego.data.Exercise>,
    lastWorkingSets: Map<Long, SetLog>,
    profile: com.lsing.timego.profile.TrainingProfile,
    onPick: (com.lsing.timego.data.Exercise) -> Unit,
    onDismiss: () -> Unit,
) {
    val guidanceByKey by viewModel.guidanceByKey.collectAsStateWithLifecycle()
    val allRoutines by viewModel.routines.collectAsStateWithLifecycle()
    val routineExercisesByRoutine by viewModel.routineExercisesById.collectAsStateWithLifecycle()
    val selectedRoutineId by viewModel.selectedRoutineId.collectAsStateWithLifecycle()
    val rows = remember(target, libraryExercises, selectedExercises, allRoutines, routineExercisesByRoutine, selectedRoutineId, profile, guidanceByKey, lastWorkingSets) {
        val inSession = selectedExercises.mapTo(mutableSetOf()) { it.id }
        val scope = com.lsing.timego.domain.programScope(allRoutines, routineExercisesByRoutine, allRoutines.firstOrNull { it.id == selectedRoutineId }, selectedExercises)
        com.lsing.timego.domain.smartAlternativesFor(target, libraryExercises, scope, emptySet(), profile)
            .filter { it.id !in inSession }
            .map { alternative ->
                AlternativeRow(
                    exercise = alternative,
                    difference = com.lsing.timego.domain.differenceNote(target, guidanceByKey[baseCatalogueKey(target)], alternative, guidanceByKey[alternative.catalogueKey]),
                    ownLast = lastWorkingSets[alternative.id]?.let { com.lsing.timego.domain.ReferenceSet(it, from = null) },
                )
            }
    }
    SwapExerciseSheet(
        original = target,
        mainMuscles = musclesLabel(guidanceByKey[baseCatalogueKey(target)], target, count = 3),
        mainLast = lastWorkingSets[target.id]?.let { com.lsing.timego.domain.ReferenceSet(it, from = null) },
        alternatives = rows,
        onPick = onPick,
        onDismiss = onDismiss,
    )
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ExercisePickerContent(
    exercises: List<com.lsing.timego.data.Exercise>,
    viewModel: LogViewModel,
    activeTimer: ActiveTimer?,
    sessionBaseExerciseIds: List<Long>,
    sessionSwaps: List<Pair<Long, Long>>,
    listOrder: ExerciseListOrder,
    onListOrderChange: (ExerciseListOrder) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    favoriteExerciseIds: Set<Long>,
    onToggleFavorite: (Long) -> Unit,
    onAddCustomExercise: (name: String, muscleGroups: List<String>, category: String) -> Unit,
    onMoveExercise: (fromId: Long, toId: Long) -> Unit,
    onBack: () -> Unit,
    onSetLogged: (exerciseId: Long) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var expandedExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingPickerDuplicate by remember { mutableStateOf<PendingPickerDuplicate?>(null) }
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val holdSuggestions by viewModel.holdSuggestions.collectAsStateWithLifecycle()
    val lastWorkingSets by viewModel.lastWorkingSets.collectAsStateWithLifecycle()
    val latestBodyWeightKg by viewModel.latestBodyWeightKg.collectAsStateWithLifecycle()
    val holdDelaySeconds by viewModel.holdDelaySeconds.collectAsStateWithLifecycle()
    val setLoggedPulse by viewModel.setLoggedPulse.collectAsStateWithLifecycle()
    val activeSessionSetsByExercise by viewModel.activeSessionSetsByExercise.collectAsStateWithLifecycle()
    val routinePrescriptions by viewModel.activePrescriptions.collectAsStateWithLifecycle()
    val planProfile by viewModel.trainingProfile.collectAsStateWithLifecycle()
    // Sets and reps for any exercise opened from the library: the routine's own numbers, else the profile's starting rules.
    val standaloneCache = remember(planProfile) { HashMap<String, com.lsing.timego.data.Prescription?>() }
    val prescriptionFor = { exercise: com.lsing.timego.data.Exercise ->
        routinePrescriptions[exercise.name] ?: standaloneCache.getOrPut(exercise.name) { com.lsing.timego.domain.prescribeStandalone(exercise, planProfile) }
    }
    val variantIndex by viewModel.variantIndex.collectAsStateWithLifecycle()
    val lastUsedVariants by viewModel.lastUsedVariants.collectAsStateWithLifecycle()
    var chosenVariantPairs by rememberSaveable { mutableStateOf(listOf<String>()) }
    val chosenByFamily = remember(chosenVariantPairs) {
        chosenVariantPairs.mapNotNull { entry ->
            val sep = entry.lastIndexOf(':')
            if (sep <= 0) null else entry.substring(0, sep) to (entry.substring(sep + 1).toLongOrNull() ?: return@mapNotNull null)
        }.toMap()
    }
    fun recordChosenVariant(familyKey: String, toId: Long) {
        chosenVariantPairs = chosenVariantPairs.filterNot { it.startsWith("$familyKey:") } + "$familyKey:$toId"
    }
    // One row per exercise, equipment picked on the card; searching shows every version so a specific one can still be found.
    val listedExercises = remember(exercises, variantIndex, lastUsedVariants, chosenByFamily, searchQuery) {
        if (searchQuery.isBlank()) com.lsing.timego.domain.pickerRepresentatives(exercises, variantIndex, lastUsedVariants, chosenByFamily) else exercises
    }
    val muscleContext = expandedExerciseId?.let { id ->
        exercises.firstOrNull { it.id == id }?.muscleGroups?.let(::formatMuscleGroupList)
    }
    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    val activeSessionExercises = remember(sessionBaseExerciseIds, sessionSwaps, activeSessionSetsByExercise, exercisesById) {
        com.lsing.timego.domain.applySessionSwaps(sessionBaseExerciseIds, sessionSwaps, activeSessionSetsByExercise.keys)
            .mapNotNull { exercisesById[it] }
    }
    fun logWithDuplicateCheck(exercise: com.lsing.timego.data.Exercise, action: () -> Unit) {
        val conflict = com.lsing.timego.domain.findSameFamilyConflict(
            target = exercise,
            sessionExercises = activeSessionExercises,
            variantIndex = variantIndex,
            sessionSetCountByExercise = activeSessionSetsByExercise.mapValues { (_, sets) -> sets.size },
        )
        if (conflict != null) {
            pendingPickerDuplicate = PendingPickerDuplicate(conflict, exercise.id, action)
        } else {
            action()
        }
    }
    pendingPickerDuplicate?.let { prompt ->
        TimeGoDialog(
            onDismissRequest = { pendingPickerDuplicate = null },
            eyebrow = "DUPLICATE EXERCISE",
            title = "Already in this session",
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(
                    onClick = {
                        dismiss()
                        prompt.logAction()
                    },
                ) { Text("Add separately") }
            },
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                Button(
                    onClick = {
                        dismiss()
                        val existingId = prompt.conflict.existingExercise.id
                        if (prompt.conflict.existingSetCount > 0) {
                            viewModel.moveActiveSessionSets(existingId, prompt.targetExerciseId) {
                                onMoveExercise(existingId, prompt.targetExerciseId)
                                prompt.logAction()
                            }
                        } else {
                            onMoveExercise(existingId, prompt.targetExerciseId)
                            prompt.logAction()
                        }
                    },
                ) { Text("Move") }
            },
        ) {
            Text(
                com.lsing.timego.domain.duplicateFamilyPromptMessage(prompt.conflict),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (showAddDialog) {
        AddExerciseDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, muscleGroups, category ->
                onAddCustomExercise(name, muscleGroups, category)
                showAddDialog = false
            },
        )
    }
    var showOrderMenu by remember { mutableStateOf(false) }
    // The dock hides behind the keyboard, so its clearance is dead space while the keyboard is up.
    val bottomClearance = if (WindowInsets.isImeVisible) 0.dp else LocalDockHeight.current + LocalRestClearance.current
    Box(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = Spacing.Large)
                .padding(top = Spacing.Small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to current session")
                }
                Box {
                    IconButton(
                        onClick = { showOrderMenu = true },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Change exercise order")
                    }
                    DropdownMenu(
                        expanded = showOrderMenu,
                        onDismissRequest = { showOrderMenu = false },
                    ) {
                        ExerciseListOrder.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    onListOrderChange(option)
                                    showOrderMenu = false
                                },
                                leadingIcon = if (listOrder == option) {
                                    { Icon(Icons.Filled.Check, contentDescription = null) }
                                } else null,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!muscleContext.isNullOrBlank()) {
                        Text(
                            muscleContext,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(Spacing.ExtraSmall))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val dismissPickerKeyboard = com.lsing.timego.ui.common.rememberDismissKeyboard()
                ExerciseSections(
                    exercises = listedExercises,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    showSearchField = false,
                    listOrder = listOrder,
                    favoriteExerciseIds = favoriteExerciseIds,
                ) { exercise ->
                    androidx.compose.runtime.CompositionLocalProvider(LocalKeepCardHeaderVisible provides true) {
                    ExercisePickerRow(
                        exercise = exercise,
                        prescription = if (expandedExerciseId == exercise.id) prescriptionFor(exercise) else null,
                        equipmentChoices = if (expandedExerciseId == exercise.id) variantIndex.choicesFor(exercise) else emptyList(),
                        selectedEquipment = variantIndex.equipmentOf(exercise),
                        onSelectEquipment = { label ->
                            viewModel.chooseEquipment(exercise, label) { toId ->
                                variantIndex.infoOf(exercise)?.let { recordChosenVariant(it.familyKey, toId) }
                                expandedExerciseId = toId
                            }
                        },
                        gripChoices = if (expandedExerciseId == exercise.id) variantIndex.gripChoicesFor(exercise) else emptyList(),
                        selectedGrip = variantIndex.gripOf(exercise),
                        onSelectGrip = { label ->
                            viewModel.chooseGrip(exercise, label) { toId ->
                                variantIndex.infoOf(exercise)?.let { recordChosenVariant(it.familyKey, toId) }
                                expandedExerciseId = toId
                            }
                        },
                        expanded = expandedExerciseId == exercise.id,
                        suggestion = suggestions[exercise.id],
                        holdSuggestion = holdSuggestions[exercise.id],
                        lastWorkingSet = lastWorkingSets[exercise.id],
                        currentSessionSets = activeSessionSetsByExercise[exercise.id].orEmpty(),
                        latestBodyWeightKg = latestBodyWeightKg,
                        holdDelaySeconds = holdDelaySeconds,
                        activeTimer = activeTimer,
                        isFavorite = exercise.id in favoriteExerciseIds,
                        setPulse = setLoggedPulse?.takeIf { it.exerciseId == exercise.id },
                        onToggleFavorite = { onToggleFavorite(exercise.id) },
                        onToggle = {
                            // The search keyboard would leave only a sliver of the card visible.
                            dismissPickerKeyboard()
                            expandedExerciseId = if (expandedExerciseId == exercise.id) null else exercise.id
                        },
                        onLogStrength = { weight, reps, target, isWarmup, addedWeightKg, rpe, provenance ->
                            logWithDuplicateCheck(exercise) {
                                viewModel.logSet(exercise.id, weight, reps, target, isWarmup, addedWeightKg, rpe, provenance)
                                onSetLogged(exercise.id)
                            }
                        },
                        onLogCardio = { duration, distance ->
                            logWithDuplicateCheck(exercise) {
                                viewModel.logCardioSet(exercise.id, duration, distance)
                                onSetLogged(exercise.id)
                            }
                        },
                        onLogHold = { duration, target, isWarmup, provenance ->
                            logWithDuplicateCheck(exercise) {
                                viewModel.logHoldSet(exercise.id, duration, target, isWarmup, provenance)
                                onSetLogged(exercise.id)
                            }
                        },
                        onStartTimer = { viewModel.startTimer(exercise.id) },
                        onCancelTimer = { viewModel.clearActiveTimer(exercise.id) },
                    )
                    }
                }
            }
            Spacer(modifier = Modifier.height(Spacing.ExtraLarge + 72.dp + bottomClearance))
        }
        SurfaceCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // LocalDockHeight already includes the system navigation-bar inset; the rest bar docks
                // at the same spot, so lift the search field above it while a rest is showing.
                .padding(bottom = bottomClearance)
                .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
            hero = true,
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search exercises") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.ExtraSmall, vertical = Spacing.ExtraSmall),
                singleLine = true,
                shape = RoundedCornerShape(20.dp), // concentric with the 24dp card minus its 4dp inset
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
            )
        }
        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Spacing.Large, bottom = bottomClearance + 88.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add custom exercise")
        }
    }
}

@Composable
private fun ExercisePickerRow(
    exercise: com.lsing.timego.data.Exercise,
    prescription: com.lsing.timego.data.Prescription?,
    equipmentChoices: List<com.lsing.timego.domain.EquipmentChoice>,
    selectedEquipment: String?,
    onSelectEquipment: (String) -> Unit,
    gripChoices: List<com.lsing.timego.domain.EquipmentChoice>,
    selectedGrip: String?,
    onSelectGrip: (String) -> Unit,
    expanded: Boolean,
    suggestion: com.lsing.timego.domain.OverloadSuggestion?,
    holdSuggestion: HoldSuggestion?,
    lastWorkingSet: SetLog?,
    currentSessionSets: List<SetLog>,
    latestBodyWeightKg: Double?,
    holdDelaySeconds: Int,
    activeTimer: ActiveTimer?,
    isFavorite: Boolean,
    setPulse: SetLoggedPulse?,
    onToggleFavorite: () -> Unit,
    onToggle: () -> Unit,
    onLogStrength: (Double, Int, Int, Boolean, Double?, Int?, TargetProvenance) -> Unit,
    onLogCardio: (Double, Double?) -> Unit,
    onLogHold: (Int, Int, Boolean, TargetProvenance) -> Unit,
    onStartTimer: () -> Unit,
    onCancelTimer: () -> Unit,
) {
    Column {
    when (exercise.loggingType) {
        LoggingType.HOLD.name -> HoldLogRow(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            category = exercise.category,
            suggestion = holdSuggestion,
            delaySeconds = holdDelaySeconds,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            expanded = expanded,
            setPulse = setPulse,
            activeTimer = activeTimer,
            onToggle = onToggle,
            onLog = onLogHold,
            onStartTimer = onStartTimer,
            onCancelTimer = onCancelTimer,
            todaySetCount = currentSessionSets.count { !it.isWarmup },
        )
        LoggingType.DURATION_DISTANCE.name -> CardioLogRow(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            category = exercise.category,
            met = if (exercise.category == ExerciseCategory.CARDIO.name) MET_CARDIO else MET_WARMUP,
            bodyWeightKg = latestBodyWeightKg,
            delaySeconds = holdDelaySeconds,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            expanded = expanded,
            setPulse = setPulse,
            activeTimer = activeTimer,
            onToggle = onToggle,
            onLog = onLogCardio,
            onStartTimer = onStartTimer,
            onCancelTimer = onCancelTimer,
            todaySetCount = currentSessionSets.size,
        )
        else -> StrengthLogRow(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            category = exercise.category,
            suggestion = suggestion,
            lastWorkingSet = lastWorkingSet,
            currentSessionSets = currentSessionSets,
            prescription = prescription,
            equipmentChoices = equipmentChoices,
            selectedEquipment = selectedEquipment,
            onSelectEquipment = onSelectEquipment,
            gripChoices = gripChoices,
            selectedGrip = selectedGrip,
            onSelectGrip = onSelectGrip,
            isBodyweight = exercise.category == ExerciseCategory.CALISTHENICS.name,
            latestBodyWeightKg = latestBodyWeightKg,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            expanded = expanded,
            setPulse = setPulse,
            onToggle = onToggle,
            onLog = onLogStrength,
        )
    }
    }
}

/** A one-line header (icon + exercise name, plus the suggested target already "penciled in" when
 *  one exists) that expands into the actual logging inputs when tapped. Defaults to collapsed --
 *  rendering full input rows for every exercise in a 119-strong library at once was both visually
 *  overwhelming and wasteful, per user feedback. [suggestionSummary] is shown collapsed, not
 *  gated behind expand: a ledger page has today's target already written on the line, not hidden
 *  until you tap it open. The leading icon is decorative (contentDescription = null): category is
 *  carried by icon shape alone (see categoryVisual), and naming it here would be redundant with
 *  what TalkBack already reads from the exercise name and expand/collapse icon. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ExerciseRowHeader(
    exerciseName: String,
    icon: ImageVector,
    iconTint: Color,
    suggestionSummary: String?,
    expanded: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggle: () -> Unit,
    todaySummary: String? = null,
    todaySetCount: Int = 0,
    targetSetCount: Int? = null,
    hideBadgeWhenExpanded: Boolean = false,
    variantBar: (@Composable () -> Unit)? = null,
) {
    val starScaleState = animateFloatAsState(
        targetValue = if (isFavorite) 1.2f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "starScale",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = Spacing.Medium, vertical = if (expanded && hideBadgeWhenExpanded) 10.dp else Spacing.Medium),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.padding(end = Spacing.Small))
        // Two states, told apart by label and colour: green TODAY once a set is logged, blue TARGET
        // (derived from last session) before that. The badge sits under the name so a long name never fights it.
        // Collapsed: just the next target ("BW + 2.3 kg x 6"). The full plan (sets, reps, rest, effort) is inside the card. Until
        // there is a target to show, the short plan ("3 x 10-15") stands in so a new exercise is never blank.
        val plan = if (LocalKeepCardHeaderVisible.current) null else LocalPlanLabels.current[exerciseName]
        val (badgeLabel, badgeValue, badgeColor) = when {
            todaySummary != null -> Triple("TODAY \u00b7 $todaySetCount ${if (todaySetCount == 1) "SET" else "SETS"}", todaySummary, PlateGreen)
            suggestionSummary != null -> Triple(null, suggestionSummary, PlateBlue)
            plan != null -> Triple(null, plan, Color.Unspecified)
            else -> Triple(null, null, Color.Unspecified)
        }
        Column(modifier = Modifier.weight(1f)) {
            val swapExercise = LocalSwapExercise.current
            val shownName = LocalDisplayNames.current[exerciseName] ?: exerciseName
            if (expanded && swapExercise != null && !LocalKeepCardHeaderVisible.current && exerciseName in LocalSwappableNames.current) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(shownName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                    IconButton(onClick = { swapExercise(exerciseName) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Outlined.SwapHoriz,
                            contentDescription = "Swap exercise",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                Text(shownName, style = MaterialTheme.typography.titleSmall)
            }
            if (!expanded) {
                com.lsing.timego.domain.collapsedCardMeta(
                    qualifier = LocalVariantQualifiers.current[exerciseName],
                    loggedSets = todaySetCount,
                    targetSets = targetSetCount,
                )?.let { collapsedMeta ->
                    Text(
                        collapsedMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            // Picker rows only (LocalKeepCardHeaderVisible is provided there): look-alike names need telling apart before a tap.
            if (LocalKeepCardHeaderVisible.current) LocalExerciseSubtitles.current[exerciseName]?.let { subtitle ->
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (badgeValue != null && !(expanded && hideBadgeWhenExpanded)) {
                // FlowRow so the figure drops to its own line at large text sizes instead of being squeezed into a column.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Small), verticalArrangement = Arrangement.Center) {
                    badgeLabel?.let { Text(it, style = com.lsing.timego.ui.theme.EyebrowStyle, color = badgeColor, modifier = Modifier.alignByBaseline()) }
                    Text(
                        badgeValue,
                        style = LedgerFigureValue.copy(fontSize = 14.sp),
                        color = if (badgeColor == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else badgeColor,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
        }
        val showDetails = LocalShowExerciseDetails.current
        if (!expanded && isFavorite) {
            Icon(
                Icons.Filled.Star,
                contentDescription = "Favorite",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = Spacing.Small).size(14.dp),
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(TimeGoMotion.fadeEnter),
            exit = fadeOut(TimeGoMotion.fadeExit),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showDetails(exerciseName) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "Exercise details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer {
                            val s = starScaleState.value
                            scaleX = s
                            scaleY = s
                        },
                    )
                }
            }
        }
        com.lsing.timego.ui.common.ExpandChevron(expanded)
    }
    if (expanded && variantBar != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.Medium, end = Spacing.Medium, bottom = Spacing.Small),
        ) {
            variantBar()
        }
    }
    }
}

/**
 * Active exercise logging card: CardFill with a 1.dp Hairline border when collapsed, elevating to
 * RaisedFill with a 1.5.dp neutral outline stroke on the exact 24.dp G2 shape when expanded.
 */
/** True inside the exercise picker, where an opened card is scrolled to show its name first. */
private val LocalKeepCardHeaderVisible = androidx.compose.runtime.compositionLocalOf { false }
private val PICKER_VISIBLE_CARD_HEIGHT = 400.dp

@Composable
private fun ExerciseCard(
    expanded: Boolean,
    setPulse: SetLoggedPulse? = null,
    content: @Composable () -> Unit,
) {
    val autoScroll = LocalAutoScrollExpandedCard.current
    val bringIntoViewModifier = if (autoScroll) {
        val bringIntoViewRequester = remember { BringIntoViewRequester() }
        var cardHeight by remember { mutableStateOf(0) }
        var cardWidth by remember { mutableStateOf(0) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val topGapPx = with(density) { 12.dp.toPx() }
        val bottomClearancePx = with(density) { (LocalDockHeight.current + LocalRestClearance.current + 112.dp).toPx() }
        val topChromePx = with(density) { 220.dp.toPx() }
        val windowHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
        val keepHeader = LocalKeepCardHeaderVisible.current
        val headerFirstPx = with(density) { PICKER_VISIBLE_CARD_HEIGHT.toPx() }
        LaunchedEffect(expanded, cardHeight, cardWidth, bottomClearancePx, windowHeightPx) {
            if (expanded && cardHeight > 0 && cardWidth > 0) {
                // Recenter after every animated size change using the actual window viewport. This
                // avoids a second fixed-delay correction and keeps the expanded exercise in the
                // visual middle while the keyboard/insets are changing.
                withFrameNanos { }
                // Keep the whole card clear of what floats over the list (search bar, rest bar, dock), and show
                // its top first when it is taller than the space left.
                val visiblePx = (windowHeightPx - bottomClearancePx - topChromePx).coerceAtLeast(1f)
                val rectBottom = if (cardHeight > visiblePx) visiblePx else cardHeight + bottomClearancePx
                // The picker list is much shorter than the window, so always anchor the card's top when taller than viewport.
                bringIntoViewRequester.bringIntoView(
                    if (keepHeader) androidx.compose.ui.geometry.Rect(0f, 0f, cardWidth.toFloat(), minOf(cardHeight.toFloat(), headerFirstPx))
                    else androidx.compose.ui.geometry.Rect(
                        left = 0f,
                        top = -topGapPx,
                        right = cardWidth.toFloat(),
                        bottom = rectBottom,
                    ),
                )
            }
        }
        Modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onSizeChanged {
                cardWidth = it.width
                cardHeight = it.height
            }
    } else {
        Modifier
    }

    val controller = remember { SetCompletionAnimationController() }
    val animationScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var lastHandledPulseId by rememberSaveable { androidx.compose.runtime.mutableLongStateOf(0L) }

    LaunchedEffect(expanded) {
        if (!expanded) {
            controller.cancelAndSnap(animationScope)
        }
    }
    LaunchedEffect(setPulse?.eventId) {
        val pulse = setPulse ?: return@LaunchedEffect
        if (pulse.eventId > 0L && pulse.eventId != lastHandledPulseId) {
            lastHandledPulseId = pulse.eventId
            if (expanded) {
                controller.trigger(
                    targetDotIndex = pulse.targetDotIndex,
                    animationsEnabled = areSystemAnimationsEnabled(context),
                    scope = animationScope,
                )
            }
        }
    }

    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (expanded) MaterialTheme.colorScheme.outline else Hairline,
        animationSpec = TimeGoMotion.colorFade,
        label = "exerciseCardBorder",
    )

    SurfaceCard(
        hero = expanded,
        borderWidth = if (expanded) 1.5.dp else 1.dp,
        borderColor = borderColor,
        modifier = Modifier
            .fillMaxWidth()
            .then(bringIntoViewModifier)
            .padding(vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { controller.updateCardCoordinates(it) }
                .setCompletionOverlay(
                    controller = controller,
                    cornerRadius = 24.dp,
                    accentColor = SetCompletionAccent,
                    dotColor = PlateGreen,
                    isDark = LocalTimeGoDark.current,
                ),
        ) {
            CompositionLocalProvider(LocalSetCompletionController provides controller) {
                Column {
                    content()
                }
            }
        }
    }
}

@Composable
private fun AnimatedAssistChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    AssistChip(
        onClick = {
            scope.launch {
                scale.animateTo(0.88f, spring(stiffness = Spring.StiffnessHigh))
                scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            }
            onClick()
        },
        label = label,
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    )
}

@Composable
private fun StrengthLogRow(
    exerciseId: Long,
    exerciseName: String,
    category: String,
    suggestion: com.lsing.timego.domain.OverloadSuggestion?,
    lastWorkingSet: SetLog?,
    currentSessionSets: List<SetLog> = emptyList(),
    prescription: com.lsing.timego.data.Prescription? = null,
    isBodyweight: Boolean,
    latestBodyWeightKg: Double?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    expanded: Boolean,
    setPulse: SetLoggedPulse?,
    onToggle: () -> Unit,
    onLog: (weightKg: Double, reps: Int, targetReps: Int, isWarmup: Boolean, addedWeightKg: Double?, rpe: Int?, targetProvenance: TargetProvenance) -> Unit,
    equipmentChoices: List<com.lsing.timego.domain.EquipmentChoice> = emptyList(),
    selectedEquipment: String? = null,
    onSelectEquipment: ((String) -> Unit)? = null,
    gripChoices: List<com.lsing.timego.domain.EquipmentChoice> = emptyList(),
    selectedGrip: String? = null,
    onSelectGrip: ((String) -> Unit)? = null,
    variantUsageCounts: Map<Long, Int> = emptyMap(),
) {
    // Bodyweight exercises (Pull-Up, Push-Up, Dip, ...) ask for just the added weight k (e.g. a
    // weighted vest) -- blank/0 means bodyweight-only, not "no weight logged." weightKg (the
    // absolute bodyweight+k total 1RM/PR/suggester math needs) is computed at log time, not typed.
    val sideModes = LocalSideModes.current
    // Notes and left/right state come from a local so the active list and the exercise picker share them.
    val extras = LocalLogExtras.current
    val routineNote = extras.routineNotes[exerciseId]
    val onDraftNoteChange = extras.onDraftNoteChange?.let { change -> { text: String -> change(exerciseId, text) } }
    val nextSide = if (exerciseId in sideModes.bothSidesIds) extras.nextSides[exerciseId] ?: com.lsing.timego.domain.Side.LEFT else null
    val onToggleSide = extras.onToggleSide?.let { toggle -> { toggle(exerciseId) } }
    val asymmetry = extras.asymmetries[exerciseId]
    // Combined entry only applies to loaded exercises; bodyweight moves keep their added-kg convention.
    val combined = !isBodyweight && exerciseId in sideModes.combinedEntryIds
    fun displayKg(stored: Double) = com.lsing.timego.domain.storedToCombinedEntry(stored, combined)
    // Steps are per hand; the box shows both dumbbells in combined entry, so it moves twice as far.
    val handStepKg = com.lsing.timego.domain.weightStepKg(exerciseName, combined, sideModes.weightSteps[exerciseId])
    val stepKg = displayKg(handStepKg)
    var weightText by rememberSaveable(exerciseName) { mutableStateOf("") }
    var repsText by rememberSaveable(exerciseName) { mutableStateOf("") }
    var rpeText by rememberSaveable(exerciseName) { mutableStateOf("") }
    var isWarmup by rememberSaveable(exerciseName) { mutableStateOf(false) }
    val reps = repsText.toPositiveIntOrNull()
    val rpe = rpeText.toIntOrNull()?.takeIf { it in 1..10 }
    val validRpe = rpeText.isBlank() || rpe != null
    // Resolve each field independently: adjusting one box keeps the other box's ghost target live.
    val targetKg = suggestion?.let {
        if (isBodyweight) com.lsing.timego.domain.targetAddedKg(it.weightKg, latestBodyWeightKg) else displayKg(it.weightKg)
    }
    val enteredWeight = if (isBodyweight) {
        if (weightText.isBlank()) (targetKg ?: 0.0) else weightText.toFiniteDoubleOrNull()
    } else {
        weightText.toPositiveFiniteDoubleOrNull()
    }
    val bodyWeight = latestBodyWeightKg?.takeIf { it.isFinite() && it > 0.0 }
    val totalBodyweightLoad = if (isBodyweight && bodyWeight != null && enteredWeight != null) {
        (bodyWeight + enteredWeight).takeIf { it.isFinite() && it > 0.0 }
    } else {
        null
    }
    val effectiveWeight = if (isBodyweight) enteredWeight else (enteredWeight ?: targetKg)
    val effectiveReps = reps ?: suggestion?.reps ?: prescription?.repMin
    val useTarget = suggestion != null && weightText.isBlank() && repsText.isBlank()
    val canLog = validRpe && effectiveReps != null && if (isBodyweight) totalBodyweightLoad != null else effectiveWeight != null
    val dismissKeyboard = rememberDismissKeyboard()
    val weightFocus = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val rpeFocus = remember { FocusRequester() }
    val logSet: () -> Unit = {
        if (useTarget && suggestion != null) {
            val addedKg = if (isBodyweight) com.lsing.timego.domain.targetAddedKg(suggestion.weightKg, latestBodyWeightKg) else null
            val totalKg = if (addedKg != null) bodyWeight?.let { it + addedKg } ?: suggestion.weightKg else suggestion.weightKg
            onLog(totalKg, suggestion.reps, suggestion.reps, isWarmup, addedKg, rpe, targetProvenanceFor(true))
            rpeText = ""
            isWarmup = false
            dismissKeyboard()
        } else if (isBodyweight) {
            if (effectiveReps != null && enteredWeight != null && totalBodyweightLoad != null) {
                onLog(totalBodyweightLoad, effectiveReps, suggestion?.reps ?: effectiveReps, isWarmup, enteredWeight, rpe, targetProvenanceFor(suggestion != null))
                weightText = ""
                repsText = ""
                rpeText = ""
                isWarmup = false
                dismissKeyboard()
            }
        } else if (effectiveWeight != null && effectiveReps != null) {
            onLog(com.lsing.timego.domain.combinedEntryToStored(effectiveWeight, combined), effectiveReps, suggestion?.reps ?: effectiveReps, isWarmup, null, rpe, targetProvenanceFor(suggestion != null))
            weightText = ""
            repsText = ""
            rpeText = ""
            isWarmup = false
            dismissKeyboard()
        }
    }
    val visual = categoryVisual(category)
    val suggestionHint = suggestion?.let {
        if (isBodyweight) {
            val addedK = com.lsing.timego.domain.targetAddedKg(it.weightKg, latestBodyWeightKg)
            "${formatCalisthenicsWeight(addedK)} x ${it.reps}"
        } else {
            "${displayKg(it.weightKg)}kg x ${it.reps}"
        }
    }
    val lastSetHint = lastWorkingSet?.let { set ->
        val weight = if (isBodyweight && set.addedWeightKg != null) {
            formatCalisthenicsWeight(set.addedWeightKg)
        } else {
            "${displayKg(set.weightKg)}kg"
        }
        "Last time: $weight x ${set.reps}"
    }

    val workingToday = currentSessionSets.filter { !it.isWarmup }
    val todayHint = workingToday.lastOrNull()?.let { set ->
        if (isBodyweight && set.addedWeightKg != null) "${formatCalisthenicsWeight(set.addedWeightKg)} x ${set.reps}" else "${displayKg(set.weightKg)}kg x ${set.reps}"
    }
    val hasVariants = (equipmentChoices.isNotEmpty() && onSelectEquipment != null) ||
        (gripChoices.isNotEmpty() && onSelectGrip != null)
    var activeVariantPicker by rememberSaveable { mutableStateOf(VariantPicker.NONE) }
    LaunchedEffect(expanded) {
        if (!expanded) activeVariantPicker = VariantPicker.NONE
    }
    ExerciseCard(expanded, setPulse) {
        ExerciseRowHeader(
            exerciseName,
            visual.icon,
            visual.accent,
            suggestionHint,
            expanded,
            isFavorite,
            onToggleFavorite,
            onToggle = {
                val (nextPicker, shouldCollapse) = dismissPickerOrCollapseCard(activeVariantPicker)
                activeVariantPicker = nextPicker
                if (shouldCollapse) onToggle()
            },
            todaySummary = todayHint,
            todaySetCount = workingToday.size,
            targetSetCount = prescription?.sets,
            hideBadgeWhenExpanded = true,
            variantBar = if (hasVariants) {
                {
                    VariantPillBar(
                        selectedEquipment = if (equipmentChoices.isNotEmpty() && onSelectEquipment != null) selectedEquipment else null,
                        selectedGrip = if (gripChoices.isNotEmpty() && onSelectGrip != null) selectedGrip else null,
                        activePicker = activeVariantPicker,
                        onTogglePicker = { activeVariantPicker = it },
                    )
                }
            } else null,
        )
        AnimatedExpand(expanded) {
            HorizontalDivider(
                color = Hairline.copy(alpha = 0.5f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = Spacing.Medium),
            )
            if (hasVariants) {
                AnimatedExpand(activeVariantPicker != VariantPicker.NONE) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = activeVariantPicker,
                        transitionSpec = {
                            androidx.compose.animation.fadeIn(TimeGoMotion.fadeEnter) togetherWith
                                androidx.compose.animation.fadeOut(TimeGoMotion.fadeExit)
                        },
                        label = "variantPickerTray",
                    ) { picker ->
                        when (picker) {
                            VariantPicker.EQUIPMENT -> if (equipmentChoices.isNotEmpty() && onSelectEquipment != null) {
                                VariantPickerTray(
                                    eyebrow = "EQUIPMENT",
                                    choices = equipmentChoices,
                                    selected = selectedEquipment,
                                    onSelect = { label ->
                                        activeVariantPicker = VariantPicker.NONE
                                        if (label != selectedEquipment) onSelectEquipment(label)
                                    },
                                    usageCounts = variantUsageCounts,
                                    onDismiss = { activeVariantPicker = VariantPicker.NONE },
                                    modifier = Modifier.padding(horizontal = Spacing.Medium).padding(top = Spacing.Small),
                                )
                            }
                            VariantPicker.GRIP -> if (gripChoices.isNotEmpty() && onSelectGrip != null) {
                                VariantPickerTray(
                                    eyebrow = "GRIP",
                                    choices = gripChoices,
                                    selected = selectedGrip,
                                    onSelect = { label ->
                                        activeVariantPicker = VariantPicker.NONE
                                        if (label != selectedGrip) onSelectGrip(label)
                                    },
                                    usageCounts = variantUsageCounts,
                                    onDismiss = { activeVariantPicker = VariantPicker.NONE },
                                    modifier = Modifier.padding(horizontal = Spacing.Medium).padding(top = Spacing.Small),
                                )
                            }
                            VariantPicker.NONE -> Spacer(modifier = Modifier.height(0.dp))
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedContent(
                targetState = exerciseId,
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    (androidx.compose.animation.fadeIn(TimeGoMotion.fadeEnter) togetherWith
                        androidx.compose.animation.fadeOut(TimeGoMotion.fadeExit)) using
                        androidx.compose.animation.SizeTransform(clip = true) { _, _ -> TimeGoMotion.expandEnter }
                },
                label = "variantBody",
            ) { activeExerciseId ->
            val rpeMode = LocalRpeEntryMode.current
            val workingDone = currentSessionSets.count { !it.isWarmup }
            val lastDisplayKg = lastWorkingSet?.let {
                if (isBodyweight && it.addedWeightKg != null) it.addedWeightKg else displayKg(it.weightKg)
            }
            fun formatKg(value: Double) = "%.1f".format(value).trimEnd('0').trimEnd('.')
            val shownKg = enteredWeight ?: targetKg
            val deltaKg = if (shownKg != null && lastDisplayKg != null) shownKg - lastDisplayKg else null
            val weightCaption = when {
                deltaKg == null -> null
                kotlin.math.abs(deltaKg) < 0.05 -> "same as last"
                deltaKg > 0 -> "+${formatKg(deltaKg)} vs last"
                else -> "${formatKg(deltaKg)} vs last"
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Medium, vertical = Spacing.Small),
                verticalArrangement = Arrangement.spacedBy(Spacing.Small),
            ) {
                val allPrescribedDone = prescription != null && workingDone >= prescription.sets
                val bestE1rm = extras.bestOneRepMaxByExercise[activeExerciseId]
                val sessionPr = if (!isBodyweight) {
                    com.lsing.timego.domain.loggedSessionPr(currentSessionSets, bestE1rm)
                } else null
                val prValueLabel = sessionPr?.let { "${formatKg(displayKg(it.weightKg))}kg x ${it.reps}" }
                // Draft D single telemetry strip: dots + plan/rest + inline PR badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SetTimelineDots(done = workingDone, planned = prescription?.sets)
                    Text(
                        text = when {
                            allPrescribedDone && prescription != null -> "All ${prescription.sets} sets done"
                            prescription != null -> "${com.lsing.timego.domain.prescriptionLabel(prescription)} \u00b7 ${prescription.restText}"
                            else -> "Set ${workingDone + 1}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (allPrescribedDone) PlateGreen else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (prValueLabel != null) {
                        LivePrBadge(prValueLabel = prValueLabel)
                    }
                }
                if (suggestion != null) {
                    Text(
                        suggestion.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                if (isBodyweight && bodyWeight == null) {
                    Text(
                        "Log a valid body weight on Progress before logging calisthenics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                var selectedField by rememberSaveable(exerciseName) { mutableStateOf(EntryField.WEIGHT) }
                val tileCaption = listOfNotNull(weightCaption, suggestion?.let { "target ${it.reps}" } ?: prescription?.let { "target ${it.repMin}-${it.repMax}" })
                    .joinToString("  \u00b7  ").ifEmpty { if (suggestion == null && prescription == null) "No history yet, enter your first set" else null }
                var barWeightKg by rememberSaveable(exerciseName) {
                    mutableStateOf(com.lsing.timego.domain.defaultBarWeightKg(exerciseName))
                }
                val isBarbell = !isBodyweight && !combined && com.lsing.timego.domain.isBarbellExercise(exerciseName)
                SetEntryTile(
                    weightUnit = if (isBodyweight) "added kg" else if (combined) "kg (both)" else "kg",
                    weightText = weightText,
                    onWeightChange = { weightText = it },
                    weightPlaceholder = if (isBodyweight) targetKg?.takeIf { it > 0.0 }?.let(::formatKg) ?: "0" else targetKg?.let(::formatKg) ?: "\u2013",
                    weightError = weightText.isNotBlank() && (enteredWeight == null || (isBodyweight && totalBodyweightLoad == null)),
                    repsText = repsText,
                    onRepsChange = { repsText = it },
                    repsPlaceholder = suggestion?.reps?.toString() ?: prescription?.repMin?.toString() ?: "\u2013",
                    placeholderIsTarget = suggestion != null || prescription != null,
                    repsError = repsText.isNotBlank() && reps == null,
                    selected = selectedField,
                    onSelect = { selectedField = it },
                    caption = tileCaption,
                    captionColor = if ((deltaKg ?: 0.0) > 0.05) PlateGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    weightKeyboardActions = rememberAdvanceKeyboardActions(onNext = { repsFocus.requestFocus() }),
                    repsKeyboardActions = rememberAdvanceKeyboardActions(onDone = { if (canLog) logSet() }),
                    weightFocus = weightFocus,
                    repsFocus = repsFocus,
                    stepper = {
                        StepperStrip(
                            adjusting = if (selectedField == EntryField.WEIGHT) "Adjusting kg" else "Adjusting reps",
                            step = if (selectedField == EntryField.WEIGHT) "${formatKg(stepKg)} kg" else "1 rep",
                            onStepClick = if (selectedField == EntryField.WEIGHT) {
                                { sideModes.setWeightStep(activeExerciseId, com.lsing.timego.domain.nextWeightStep(handStepKg)) }
                            } else null,
                            onMinus = {
                                if (selectedField == EntryField.WEIGHT) {
                                    val next = ((enteredWeight ?: targetKg ?: 0.0) - stepKg).coerceAtLeast(0.0)
                                    weightText = if (next == 0.0 && isBodyweight) "" else formatKg(next)
                                } else {
                                    repsText = ((reps ?: suggestion?.reps ?: prescription?.repMin ?: 1) - 1).coerceAtLeast(1).toString()
                                }
                            },
                            onPlus = {
                                if (selectedField == EntryField.WEIGHT) weightText = formatKg((enteredWeight ?: targetKg ?: 0.0) + stepKg)
                                else repsText = ((reps ?: suggestion?.reps ?: prescription?.repMin ?: 0) + 1).toString()
                            },
                            minusDescription = if (selectedField == EntryField.WEIGHT) "Decrease weight by ${formatKg(stepKg)} kilograms" else "Decrease reps by one",
                            plusDescription = if (selectedField == EntryField.WEIGHT) "Increase weight by ${formatKg(stepKg)} kilograms" else "Increase reps by one",
                            fused = true,
                        )
                    },
                )
                if (isBarbell && shownKg != null) {
                    val plateLoad = com.lsing.timego.domain.calculateBarbellPlates(shownKg, barWeightKg)
                    if (plateLoad != null) {
                        PlateLoadStrip(
                            load = plateLoad,
                            onCycleBarWeight = { barWeightKg = com.lsing.timego.domain.nextBarWeightKg(barWeightKg) },
                        )
                    }
                }
                // Slider mode: the RPE strip is part of the card (it slides in with it). It stays optional.
                androidx.compose.animation.AnimatedVisibility(
                    visible = rpeMode == com.lsing.timego.data.RpeEntryMode.SLIDER,
                    enter = androidx.compose.animation.expandVertically(TimeGoMotion.expandEnter) + androidx.compose.animation.fadeIn(TimeGoMotion.fadeEnter),
                    exit = androidx.compose.animation.shrinkVertically(TimeGoMotion.expandExit) + androidx.compose.animation.fadeOut(TimeGoMotion.fadeExit),
                ) {
                    RpeSlider(
                        value = rpe,
                        defaultValue = (prescription?.rpeLow ?: 8).coerceIn(5, 10),
                        onValueChange = { rpeText = it.toString() },
                        onClear = { rpeText = "" },
                    )
                }
                var noteOpen by rememberSaveable(exerciseName) { mutableStateOf(false) }
                var warmupRampOpen by rememberSaveable(exerciseName) { mutableStateOf(false) }
                val draftNotesFlow = LocalDraftSetNotesFlow.current
                val draftNote = if (draftNotesFlow != null) {
                    draftNotesFlow.collectAsStateWithLifecycle().value[exerciseId].orEmpty()
                } else {
                    ""
                }
                val workingStoredKg = if (!isBodyweight) {
                    (enteredWeight ?: targetKg)?.let { com.lsing.timego.domain.combinedEntryToStored(it, combined) }
                } else null
                val warmupSteps = if (workingStoredKg != null) {
                    com.lsing.timego.domain.generateWarmupSets(
                        workingWeightKg = workingStoredKg,
                        stepKg = handStepKg,
                        barWeightKg = if (isBarbell) barWeightKg else null,
                    )
                } else emptyList()
                val showNoteField = noteOpen || draftNote.isNotBlank()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Small), verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                    FilterChip(
                        selected = isWarmup,
                        onClick = { isWarmup = !isWarmup },
                        label = { Text("Warmup") },
                    )
                    if (workingDone == 0 && warmupSteps.isNotEmpty()) {
                        FilterChip(
                            selected = warmupRampOpen,
                            onClick = { warmupRampOpen = !warmupRampOpen },
                            label = { Text("Warm-up ramp") },
                        )
                    }
                    if (!isBodyweight && (combined || com.lsing.timego.domain.supportsCombinedEntry(exerciseName, selectedEquipment))) {
                        FilterChip(
                            selected = combined,
                            onClick = { sideModes.toggleCombinedEntry(exerciseId) },
                            label = { Text("Both dumbbells") },
                        )
                    }
                    if (onToggleSide != null && (nextSide != null || com.lsing.timego.domain.supportsBothSides(exerciseName))) {
                        FilterChip(
                            selected = nextSide != null,
                            onClick = { sideModes.toggleBothSides(exerciseId) },
                            label = { Text("Left / right") },
                        )
                    }
                    if (nextSide != null && onToggleSide != null) {
                        FilterChip(
                            selected = true,
                            onClick = onToggleSide,
                            label = { Text("Next: ${com.lsing.timego.domain.Side.label(nextSide)}") },
                        )
                    }
                    if (onDraftNoteChange != null && !showNoteField) {
                        FilterChip(selected = false, onClick = { noteOpen = true }, label = { Text("Add note") })
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = warmupRampOpen && warmupSteps.isNotEmpty(),
                    enter = androidx.compose.animation.expandVertically(TimeGoMotion.expandEnter) + androidx.compose.animation.fadeIn(TimeGoMotion.fadeEnter),
                    exit = androidx.compose.animation.shrinkVertically(TimeGoMotion.expandExit) + androidx.compose.animation.fadeOut(TimeGoMotion.fadeExit),
                ) {
                    WarmupRampTray(
                        steps = warmupSteps,
                        loggedWarmups = currentSessionSets.filter { it.isWarmup },
                        displayKg = ::displayKg,
                        onLogWarmup = { step ->
                            onLog(step.weightKg, step.reps, step.reps, true, null, null, TargetProvenance.UNKNOWN)
                        },
                    )
                }
                asymmetry?.let {
                    Text(
                        text = "${it.message}. Start with ${com.lsing.timego.domain.Side.label(it.laggingSide)} first and match the other side.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                // The routine's own note for this exercise wins over the built-in program note.
                val noteLine = routineNote?.takeIf { it.isNotBlank() } ?: prescription?.note
                if (prescription != null || noteLine != null) {
                    Text(
                        text = listOfNotNull(prescription?.detail, noteLine).joinToString(separator = "\u000A"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PrescriptionWhyLink(exerciseName, prescription)
                if (onDraftNoteChange != null && showNoteField) {
                    OutlinedTextField(
                        value = draftNote,
                        onValueChange = onDraftNoteChange,
                        label = { Text("Note for the next set") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val logInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val workingSetNumber = workingDone + 1
                Button(
                    enabled = canLog,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    interactionSource = logInteractionSource,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .tactilePress(pressedScale = 0.97f),
                    onClick = logSet,
                ) {
                    Text(
                        when {
                            !canLog -> if (isBodyweight) "Enter reps" else "Enter weight and reps"
                            isWarmup -> "Log warmup set"
                            allPrescribedDone -> "Log extra set ($workingSetNumber)"
                            else -> "Log set $workingSetNumber \u00b7 ${if (isBodyweight) formatCalisthenicsWeight(enteredWeight ?: 0.0) else formatKg(effectiveWeight ?: 0.0)} x $effectiveReps"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun CardioLogRow(
    exerciseId: Long,
    exerciseName: String,
    category: String,
    met: Double,
    bodyWeightKg: Double?,
    delaySeconds: Int,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    expanded: Boolean,
    setPulse: SetLoggedPulse?,
    activeTimer: ActiveTimer?,
    onToggle: () -> Unit,
    onLog: (durationMinutes: Double, distanceKm: Double?) -> Unit,
    onStartTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    todaySetCount: Int = 0,
) {
    var useTimer by rememberSaveable(exerciseName) { mutableStateOf(false) }
    var durationText by rememberSaveable(exerciseName) { mutableStateOf("") }
    var distanceText by rememberSaveable(exerciseName) { mutableStateOf("") }
    val duration = durationText.toPositiveFiniteDoubleOrNull()
    val distance = distanceText.toPositiveFiniteDoubleOrNull()
    val validDistance = distanceText.isBlank() || distance != null
    // Real cardio needs a distance (pace and speed come from it); a warm-up like skipping does not.
    val distanceRequired = category == ExerciseCategory.CARDIO.name
    val distanceOk = validDistance && (!distanceRequired || distance != null)
    val dismissKeyboardCardio = rememberDismissKeyboard()
    val minutesFocus = remember { FocusRequester() }
    val logCardio: () -> Unit = {
        if (duration != null && distanceOk) {
            onLog(duration, distance)
            durationText = ""
            distanceText = ""
            dismissKeyboardCardio()
        }
    }
    val visual = categoryVisual(category)
    val timerOwnsExercise = activeTimer?.exerciseId == exerciseId
    val timerVisible = useTimer || timerOwnsExercise

    ExerciseCard(expanded, setPulse) {
        ExerciseRowHeader(exerciseName, visual.icon, visual.accent, null, expanded, isFavorite, onToggleFavorite, onToggle)
        AnimatedExpand(expanded) {
            HorizontalDivider(
                color = Hairline.copy(alpha = 0.5f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall),
            )
            var cardioSelected by rememberSaveable(exerciseName) { mutableStateOf(EntryField.WEIGHT) }
            val kmFocus = remember { FocusRequester() }
            val cardioDetails = duration?.let { minutes ->
                val pace = distance?.let { averagePaceMinPerKm(minutes, it) }
                val calories = bodyWeightKg?.let { estimatedCalorieBurn(met, it, minutes) }
                listOfNotNull(
                    pace?.let { "Pace ${"%.1f".format(it)} min/km" },
                    calories?.let { "~${it.toInt()} kcal" },
                ).joinToString("  \u00b7  ").ifEmpty { null }
            }
            fun fmt(value: Double) = "%.1f".format(value).trimEnd('0').trimEnd('.')
            Column(
                modifier = Modifier.fillMaxWidth().padding(Spacing.Medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
            ) {
                SetTimeline(done = todaySetCount, planned = null)
                if (!timerVisible) {
                    SetEntryTile(
                        weightUnit = "minutes",
                        weightText = durationText,
                        onWeightChange = { durationText = it },
                        weightPlaceholder = "\u2013",
                        weightError = durationText.isNotBlank() && duration == null,
                        repsText = distanceText,
                        onRepsChange = { distanceText = it },
                        repsPlaceholder = "\u2013",
                        placeholderIsTarget = false,
                        repsError = !validDistance,
                        selected = cardioSelected,
                        onSelect = { cardioSelected = it },
                        caption = cardioDetails ?: if (distanceRequired) "Add distance to get your pace" else "Distance is optional",
                        captionColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        weightKeyboardActions = rememberAdvanceKeyboardActions(onNext = { kmFocus.requestFocus() }),
                        repsKeyboardActions = rememberAdvanceKeyboardActions(onDone = logCardio),
                        weightFocus = minutesFocus,
                        repsFocus = kmFocus,
                        secondUnit = "km",
                        secondDecimal = true,
                        separator = "\u00b7",
                    )
                    StepperStrip(
                        adjusting = if (cardioSelected == EntryField.WEIGHT) "Adjusting minutes" else "Adjusting km",
                        step = if (cardioSelected == EntryField.WEIGHT) "1 min" else "0.5 km",
                        onMinus = {
                            if (cardioSelected == EntryField.WEIGHT) durationText = fmt(((duration ?: 0.0) - 1.0).coerceAtLeast(0.0)).let { if (it == "0") "" else it }
                            else distanceText = fmt(((distance ?: 0.0) - 0.5).coerceAtLeast(0.0)).let { if (it == "0") "" else it }
                        },
                        onPlus = {
                            if (cardioSelected == EntryField.WEIGHT) durationText = fmt((duration ?: 0.0) + 1.0)
                            else distanceText = fmt((distance ?: 0.0) + 0.5)
                        },
                        minusDescription = if (cardioSelected == EntryField.WEIGHT) "Decrease minutes by one" else "Decrease distance by half a kilometre",
                        plusDescription = if (cardioSelected == EntryField.WEIGHT) "Increase minutes by one" else "Increase distance by half a kilometre",
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                        FilterChip(selected = false, onClick = { useTimer = true }, label = { Text("Use timer") })
                    }
                    val cardioLogInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Button(
                        enabled = duration != null && distanceOk,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        interactionSource = cardioLogInteractionSource,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).tactilePress(pressedScale = 0.97f),
                        onClick = logCardio,
                    ) {
                        Text(
                            when {
                                duration == null -> "Enter minutes"
                                !distanceOk -> if (validDistance) "Enter distance" else "Check distance"
                                else -> "Log set ${todaySetCount + 1} \u00b7 ${fmt(duration)} min${distance?.let { " \u00b7 ${fmt(it)} km" } ?: ""}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        )
                    }
                } else {
                    SingleEntryTile(
                        unit = if (distanceRequired) "km" else "km (optional)",
                        text = distanceText,
                        onTextChange = { distanceText = it },
                        placeholder = "\\u2013",
                        placeholderIsTarget = false,
                        caption = null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = rememberAdvanceKeyboardActions(onDone = {}),
                        focusRequester = kmFocus,
                        isError = !validDistance,
                        filterInput = ::filterDecimal,
                    )
                TimerControls(
                    timerKey = exerciseId,
                    activeTimerKey = activeTimer?.exerciseId,
                    startedAtEpochMillis = activeTimer?.startedAtEpochMillis,
                    delaySeconds = delaySeconds,
                    formatElapsed = ::formatElapsedSeconds,
                    onEnterManually = {
                        useTimer = false
                        onCancelTimer()
                    },
                    onStart = onStartTimer,
                    onCancel = {
                        useTimer = false
                        onCancelTimer()
                    },
                    onStop = { elapsedSeconds ->
                        onLog(elapsedSeconds / 60.0, distance)
                        useTimer = false
                        distanceText = ""
                    },
                )
                }
            }
        }
    }
}

private fun formatElapsedSeconds(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

@Composable
private fun HoldLogRow(
    exerciseId: Long,
    exerciseName: String,
    category: String,
    suggestion: HoldSuggestion?,
    delaySeconds: Int,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    expanded: Boolean,
    setPulse: SetLoggedPulse?,
    activeTimer: ActiveTimer?,
    onToggle: () -> Unit,
    onLog: (durationSeconds: Int, targetDurationSeconds: Int, isWarmup: Boolean, targetProvenance: TargetProvenance) -> Unit,
    onStartTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    todaySetCount: Int = 0,
) {
    val sideModes = LocalSideModes.current
    val bothSides = exerciseId in sideModes.bothSidesIds
    // 0 = first side, 1 = second side; justStopped lets onCancel (fired right after onStop) know the timer
    // ended by logging rather than by the user cancelling.
    var sideIndex by rememberSaveable(exerciseName) { mutableStateOf(0) }
    var justStopped by remember { mutableStateOf(false) }
    var isWarmup by rememberSaveable(exerciseName) { mutableStateOf(false) }
    var useTimer by rememberSaveable(exerciseName) { mutableStateOf(true) }
    var manualDurationText by rememberSaveable(exerciseName) { mutableStateOf("") }
    val visual = categoryVisual(category)
    val timerOwnsExercise = activeTimer?.exerciseId == exerciseId
    val timerVisible = useTimer || timerOwnsExercise

    ExerciseCard(expanded, setPulse) {
        ExerciseRowHeader(
            exerciseName,
            visual.icon,
            visual.accent,
            suggestion?.let { "${it.targetDurationSeconds}s" },
            expanded,
            isFavorite,
            onToggleFavorite,
            onToggle = onToggle,
        )
        AnimatedExpand(expanded) {
            HorizontalDivider(
                color = Hairline.copy(alpha = 0.5f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall),
            )
            val allHoldSetsDone = todaySetCount >= com.lsing.timego.domain.DEFAULT_HOLD_SETS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetTimelineDots(done = todaySetCount, planned = com.lsing.timego.domain.DEFAULT_HOLD_SETS)
                Text(
                    text = com.lsing.timego.domain.holdPlanLine(
                        targetSeconds = suggestion?.targetDurationSeconds,
                        plannedSets = com.lsing.timego.domain.DEFAULT_HOLD_SETS,
                        doneSets = todaySetCount,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (allHoldSetsDone) PlateGreen else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            if (suggestion != null) {
                Text(
                    suggestion.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = Spacing.Medium, vertical = 2.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = Spacing.Medium),
            ) {
                FilterChip(selected = isWarmup, onClick = { isWarmup = !isWarmup }, label = { Text("Warmup") })
                val holdExtras = LocalLogExtras.current
                val onHoldModifierChange = holdExtras.onHoldModifierChange
                if (onHoldModifierChange != null) {
                    val currentModifier = holdExtras.holdModifiers[exerciseId]
                    var modifierMenuOpen by remember { mutableStateOf(false) }
                    Spacer(modifier = Modifier.width(Spacing.Small))
                    Box {
                        FilterChip(
                            selected = currentModifier != null,
                            onClick = { modifierMenuOpen = true },
                            label = { Text(currentModifier?.label ?: "+ Modifier") },
                        )
                        DropdownMenu(expanded = modifierMenuOpen, onDismissRequest = { modifierMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("None (clean hold)") },
                                onClick = { onHoldModifierChange(exerciseId, null); modifierMenuOpen = false },
                            )
                            com.lsing.timego.domain.LEVERAGE_MODIFIER_PRESETS.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label) },
                                    onClick = { onHoldModifierChange(exerciseId, preset); modifierMenuOpen = false },
                                )
                            }
                        }
                    }
                }
                if (bothSides || com.lsing.timego.domain.supportsBothSides(exerciseName)) {
                    Spacer(modifier = Modifier.width(Spacing.Small))
                    FilterChip(
                        selected = bothSides,
                        onClick = { sideModes.toggleBothSides(exerciseId); sideIndex = 0 },
                        label = { Text("Both sides") },
                    )
                }
            }
            if (bothSides && timerVisible) {
                Text(
                    if (sideIndex == 0) "Side 1 of 2: timer covers one side" else "Side 2 of 2: switch sides now",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall),
                )
            }
            if (!timerVisible) {
                val manualDuration = manualDurationText.toPositiveIntOrNull()
                val dismissKeyboardHold = rememberDismissKeyboard()
                val holdTarget = suggestion?.targetDurationSeconds
                val useHoldTarget = holdTarget != null && manualDurationText.isBlank()
                val canLogHold = useHoldTarget || manualDuration != null
                val holdFocus = remember { FocusRequester() }
                val logHold: () -> Unit = {
                    val seconds = if (useHoldTarget) holdTarget else manualDuration
                    if (seconds != null) {
                        onLog(seconds, holdTarget ?: seconds, isWarmup, targetProvenanceFor(suggestion != null))
                        manualDurationText = ""
                        isWarmup = false
                        dismissKeyboardHold()
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.Medium),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
                ) {
                    SingleEntryTile(
                        unit = "seconds",
                        text = manualDurationText,
                        onTextChange = { manualDurationText = it },
                        placeholder = holdTarget?.toString() ?: "\u2013",
                        placeholderIsTarget = holdTarget != null,
                        caption = holdTarget?.let { "target ${it}s" } ?: "No history yet, enter your first hold",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = rememberAdvanceKeyboardActions(onDone = logHold),
                        focusRequester = holdFocus,
                        isError = manualDurationText.isNotBlank() && manualDuration == null,
                        filterInput = { filterWholeNumber(it) },
                    )
                    StepperStrip(
                        adjusting = "Adjusting seconds",
                        step = "5 s",
                        onMinus = { manualDurationText = ((manualDuration ?: holdTarget ?: 0) - 5).coerceAtLeast(5).toString() },
                        onPlus = { manualDurationText = ((manualDuration ?: holdTarget ?: 0) + 5).toString() },
                        minusDescription = "Decrease by five seconds",
                        plusDescription = "Increase by five seconds",
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                        FilterChip(selected = false, onClick = { useTimer = true }, label = { Text("Use timer instead") })
                    }
                    val holdLogInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Button(
                        enabled = canLogHold,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        interactionSource = holdLogInteractionSource,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).tactilePress(pressedScale = 0.97f),
                        onClick = logHold,
                    ) {
                        val seconds = if (useHoldTarget) holdTarget else manualDuration
                        Text(
                            if (seconds != null) "Log set ${todaySetCount + 1} \u00b7 ${seconds}s" else "Enter seconds",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                TimerControls(
                    timerKey = exerciseId,
                    activeTimerKey = activeTimer?.exerciseId,
                    startedAtEpochMillis = activeTimer?.startedAtEpochMillis,
                    delaySeconds = delaySeconds,
                    formatElapsed = { "${it}s" },
                    onEnterManually = {
                        useTimer = false
                        onCancelTimer()
                    },
                    onStart = onStartTimer,
                    onCancel = {
                        if (justStopped) {
                            // Stop & Log finished a side: start the other side (its start delay is the switch
                            // time), or end the exercise if both are done.
                            justStopped = false
                            if (bothSides && sideIndex == 0) {
                                sideIndex = 1
                                onStartTimer()
                            } else {
                                sideIndex = 0
                                onCancelTimer()
                            }
                        } else {
                            useTimer = false
                            sideIndex = 0
                            onCancelTimer()
                        }
                    },
                    onStop = { seconds ->
                        onLog(seconds, suggestion?.targetDurationSeconds ?: seconds, isWarmup, targetProvenanceFor(suggestion != null))
                        justStopped = true
                        if (!bothSides || sideIndex == 1) isWarmup = false
                    },
                )
            }
        }
    }
}
