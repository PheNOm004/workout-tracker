package com.lsing.timego.ui.log

import kotlinx.coroutines.flow.flowOn

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.TargetProvenance
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.Routine
import com.lsing.timego.data.WorkoutSession
import com.lsing.timego.data.SEED_EXERCISES
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.SettingsRepository
import com.lsing.timego.profile.ProfileRepository
import com.lsing.timego.profile.TrainingProfile
import com.lsing.timego.profile.Equipment
import com.lsing.timego.domain.filterCandidates
import com.lsing.timego.data.TimeGoDatabase
import com.lsing.timego.data.CalisthenicsTier
import com.lsing.timego.data.ALL_SEED_ROUTINES
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.data.WorkoutRepository
import com.lsing.timego.data.guidance.CatalogueRepository
import com.lsing.timego.domain.CandidateMetadata
import com.lsing.timego.domain.DEFAULT_WEIGHT_INCREMENT_KG
import com.lsing.timego.domain.HoldPerformance
import com.lsing.timego.domain.HoldSuggestion
import com.lsing.timego.domain.OverloadSuggestion
import com.lsing.timego.domain.RepRange
import com.lsing.timego.domain.RuleBasedHoldSuggester
import com.lsing.timego.domain.ai.AdaptiveOverloadSuggester
import com.lsing.timego.domain.extendedBy
import com.lsing.timego.domain.ai.CategoryPreferenceLearner
import com.lsing.timego.domain.ai.ProgressionRecommender
import com.lsing.timego.domain.ai.WeakLinkDiagnostician
import com.lsing.timego.domain.SessionAutoCloseDecision
import com.lsing.timego.domain.SetPerformance
import com.lsing.timego.domain.checkSessionAutoClose
import com.lsing.timego.domain.expandMuscleGroupRegions
import com.lsing.timego.domain.exerciseUsageFrequency
import com.lsing.timego.domain.exercisesRankedByFrequency
import com.lsing.timego.domain.lastTrainedDatesByMuscleGroup
import com.lsing.timego.domain.lastWorkedDatesByMuscleGroup
import com.lsing.timego.domain.lastWorkingSetByExercise
import com.lsing.timego.domain.latestWeightKg
import com.lsing.timego.domain.workoutTargetGroups
import com.lsing.timego.domain.muscleBalanceForTimeframe
import com.lsing.timego.domain.plannedWeeklyTargetSets
import com.lsing.timego.domain.muscleGroupsAffectedInSession
import com.lsing.timego.domain.muscleGroupsWorkedInSession
import com.lsing.timego.domain.muscleGroupIntensityForSession
import com.lsing.timego.domain.ProgressTimeframe
import com.lsing.timego.domain.recommendSynergisticMuscleGroups
import com.lsing.timego.domain.recommendationHighlightStrengths
import com.lsing.timego.domain.repRangeAtWeight
import com.lsing.timego.domain.adjusted
import com.lsing.timego.domain.continuableSession
import com.lsing.timego.domain.goalRepRange
import com.lsing.timego.domain.inferredRoutineLastDone
import com.lsing.timego.domain.routineLastCompletedDates
import com.lsing.timego.domain.routinesForToday
import com.lsing.timego.domain.sessionTopSetHistory
import com.lsing.timego.domain.sessionWorkingSetHistory
import com.lsing.timego.domain.familiarAlternativesFor
import com.lsing.timego.domain.suggestedExerciseFor
import com.lsing.timego.ui.common.DayHistoryEntry
import com.lsing.timego.ui.common.WorkoutHistoryGroup
import com.lsing.timego.ui.common.buildDayHistoryEntries
import com.lsing.timego.ui.common.buildGroupedDayHistory
import com.lsing.timego.ui.common.sessionDayLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface SessionUiState {
    data object Loading : SessionUiState
    data object NoActiveSession : SessionUiState
    data class Active(val sessionId: Long) : SessionUiState
}

data class LastSessionSummary(
    val sets: Int,
    val muscleGroups: Set<String>,
    val muscleIntensities: Map<String, Float>,
    val label: String,
    val durationMinutes: Long,
    val detail: List<DayHistoryEntry>,
    val groupedDetail: List<WorkoutHistoryGroup> = emptyList(),
)

/** Last-session summary + recommended muscle groups -- kept fresh independently of
 *  [SessionUiState] so the landing page's content (last session, recommendation) can still be
 *  shown when the user backs out of an in-progress session to peek at it, not just when there's
 *  genuinely no active session. */
data class LandingSummary(
    val lastSession: LastSessionSummary?,
    val recommendedMuscleGroups: List<String>,
    val suggestedExercise: Exercise?,
    val recommendationHighlightStrengths: Map<String, Float> = emptyMap(),
    /** Last date each muscle group was loaded (primary or heavy synergist), freeform sessions included. */
    val lastWorkedByGroup: Map<String, LocalDate> = emptyMap(),
    /** At least one more familiar alternative exists beyond [suggestedExercise], so the session-local
     *  "Choose another" action (Coach Memory Phase 1) has somewhere to go. */
    val canChooseAnother: Boolean = false,
    /** The user has rotated through every eligible familiar alternative this recommendation epoch and
     *  none remain; the landing card should point them at the freeform picker instead of looping. */
    val noAlternativesLeft: Boolean = false,
    val recommendationNote: String? = null,
)

/** One-shot visual acknowledgement emitted only after the repository has saved a set. */
data class SetLoggedPulse(
    val exerciseId: Long,
    val eventId: Long,
    /** 0-based index of the set dot earned by this log, or null for warmup sets (glow only). */
    val targetDotIndex: Int? = null,
)

data class ActiveTimer(val exerciseId: Long, val startedAtEpochMillis: Long)

/** Open [exerciseId] next. [userInitiated] is a Done/Skip tap; false means the rest simply ran out, which the
 *  screen ignores while the keyboard is up so it never yanks focus away mid-entry. */
data class AdvanceRequest(val exerciseId: Long, val userInitiated: Boolean)

/** Named holder for the four-way [combine] feeding suggestions/landing balance -- destructured at
 *  the collector, so the positional tuple never escapes this file. */
private data class LandingInputs(
    val exercises: List<Exercise>,
    val setLogs: List<SetLog>,
    val sessions: List<com.lsing.timego.data.WorkoutSession>,
    val timeframe: ProgressTimeframe,
)

/** [selectedRoutineId] null means freeform (all exercises shown, sessions logged with no routine
 *  link); non-null filters [displayedExercises] to that routine's exercises and tags logged
 *  sessions with it. On first load, if today has a scheduled routine, it's auto-selected instead
 *  of defaulting to freeform -- that's the whole point of routine scheduling (Update 1.1). */
private const val DOUBLE_TAP_WINDOW_MILLIS = 600L

class LogViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val database = TimeGoDatabase.getInstance(application)
    private val repository = WorkoutRepository(database)
    private val catalogueRepository = CatalogueRepository(database)
    val guidanceByKey = catalogueRepository.guidanceByKey.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyMap(),
    )
    private val settingsRepository = SettingsRepository(application)

    /** "Accessory swap in 12 days" for the landing page; null until a block exists. */
    val blockCountdown: StateFlow<String?> = combine(settingsRepository.blockStartEpochDay, settingsRepository.blockLengthWeeks) { start, weeks ->
        start?.let { com.lsing.timego.domain.blockCountdownText(com.lsing.timego.domain.blockStatus(it, weeks, java.time.LocalDate.now().toEpochDay())) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val profileRepository = ProfileRepository(application)
    private val suggester: com.lsing.timego.domain.OverloadSuggester = AdaptiveOverloadSuggester()
    private val preferenceLearner = CategoryPreferenceLearner()
    private val progressionRecommender = ProgressionRecommender(preferenceLearner)
    private val weakLinkDiagnostician = WeakLinkDiagnostician()
    private val holdSuggester = RuleBasedHoldSuggester()

    private var allExercises: List<Exercise> = emptyList()
    private var latestSetLogs: List<SetLog> = emptyList()
    private var latestSessions: List<com.lsing.timego.data.WorkoutSession> = emptyList()
    private var exerciseUsageCounts: Map<Long, Int> = emptyMap()
    private val _exerciseUsageCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val exerciseUsageCountsFlow: StateFlow<Map<Long, Int>> = _exerciseUsageCounts.asStateFlow()
    private var hasAutoSelectedTodaysRoutine = false
    private var currentTrainingProfile = TrainingProfile()
    private var latestGuidanceByKey: Map<String, com.lsing.timego.data.guidance.ExerciseGuidance> = emptyMap()

    /** Exercise ids that appear in any saved routine, for ranking "Choose another" candidates. */
    private var routineMemberExerciseIds: Set<Long> = emptySet()
    /** Session-local state for Coach Memory Phase 1's "Choose another": ids the user has clicked past
     *  this recommendation epoch, the last id shown, and the epoch key (the recommended muscle-group
     *  set). Deliberately not persisted -- the feature promises nothing durable, so process death may
     *  clear it. Resets when the recommendation epoch changes or a session starts. */
    private val _suggestionExclusions = MutableStateFlow<Set<Long>>(emptySet())
    private var lastShownSuggestionId: Long? = null
    private var suggestionEpoch: Set<String> = emptySet()

    private val _displayedExercises = MutableStateFlow<List<Exercise>>(emptyList())
    val displayedExercises: StateFlow<List<Exercise>> = _displayedExercises.asStateFlow()

    /** Full catalogue for the dedicated exercise picker. Kept warm in the ViewModel so opening
     * the picker never waits for a second database query, while the picker UI itself is composed
     * only when requested. */
    private val _exerciseLibrary = MutableStateFlow<List<Exercise>>(emptyList())
    val exerciseLibrary: StateFlow<List<Exercise>> = _exerciseLibrary.asStateFlow()

    /** Equipment families over the whole library: which exercises are the same movement on different equipment. */
    val variantIndex: StateFlow<com.lsing.timego.domain.VariantIndex> = combine(_exerciseLibrary, guidanceByKey) { library, guidance ->
        com.lsing.timego.domain.buildVariantIndex(library, { key -> guidance[key]?.equipment })
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.lsing.timego.domain.buildVariantIndex(emptyList(), { null }))

    /** The equipment last logged for each family, offered first next time ("remember my last pick"). */
    val lastUsedVariants: StateFlow<Map<String, Long>> = combine(_exerciseLibrary, repository.setLogs, guidanceByKey) { library, sets, guidance ->
        com.lsing.timego.domain.lastUsedVariantByFamily(library, sets, { key -> guidance[key]?.equipment })
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Switches [exercise] to the version on [label] equipment, creating that version the first time it is picked, and tells the
     *  caller which exercise to use from now on. */
    fun chooseEquipment(exercise: Exercise, label: String, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val index = variantIndex.value
            val choice = index.choicesFor(exercise).firstOrNull { it.label == label } ?: return@launch
            val id = choice.exerciseId ?: run {
                val info = index.infoOf(exercise) ?: return@launch
                repository.ensureVariantExercise(exercise, info, label)
            }
            if (_exerciseLibrary.value.none { it.id == id }) {
                val created = _exerciseLibrary.first { list -> list.any { it.id == id } }.first { it.id == id }
                variantIndex.first { it.infoOf(created) != null }
            }
            onReady(id)
        }
    }

    /** Switches [exercise] to the same exercise with a different grip (an existing version, never created on the fly). */
    fun chooseGrip(exercise: Exercise, label: String, onReady: (Long) -> Unit) {
        val id = variantIndex.value.gripChoicesFor(exercise).firstOrNull { it.label == label }?.exerciseId ?: return
        onReady(id)
    }

    /** Re-attributes sets logged today for [fromExerciseId] to [toExerciseId] in Room and refreshes widgets. */
    fun moveActiveSessionSets(fromExerciseId: Long, toExerciseId: Long, onDone: () -> Unit = {}) {
        val sessionId = (_sessionState.value as? SessionUiState.Active)?.sessionId ?: run {
            onDone()
            return
        }
        viewModelScope.launch {
            repository.moveSessionSets(sessionId, fromExerciseId, toExerciseId)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
            onDone()
        }
    }

    private val _sessionExerciseIds = MutableStateFlow<Set<Long>>(emptySet())

    fun updateActiveSessionExercises(exerciseIds: Set<Long>) {
        if (_sessionExerciseIds.value != exerciseIds) {
            _sessionExerciseIds.value = exerciseIds
        }
    }

    private val _favoriteExerciseIds = MutableStateFlow<Set<Long>>(emptySet())
    val favoriteExerciseIds: StateFlow<Set<Long>> = _favoriteExerciseIds.asStateFlow()

    private val _lastWorkingSets = MutableStateFlow<Map<Long, SetLog>>(emptyMap())
    val lastWorkingSets: StateFlow<Map<Long, SetLog>> = _lastWorkingSets.asStateFlow()

    private val _suggestions = MutableStateFlow<Map<Long, OverloadSuggestion>>(emptyMap())
    private val _readinessEnabled = MutableStateFlow(false)
    val readinessEnabled: StateFlow<Boolean> = _readinessEnabled.asStateFlow()
    private val _activeReadiness = MutableStateFlow<Int?>(null)
    val activeReadiness: StateFlow<Int?> = _activeReadiness.asStateFlow()

    /** Readiness only counts while the setting is on. */
    private fun effectiveReadiness(): Int? = if (_readinessEnabled.value) _activeReadiness.value else null

    fun setReadiness(readiness: Int) {
        val sessionId = (_sessionState.value as? SessionUiState.Active)?.sessionId ?: return
        viewModelScope.launch { repository.setSessionReadiness(sessionId, readiness) }
    }

    /** The overload suggestions, with the low-readiness hold applied on top. */
    val suggestions: StateFlow<Map<Long, OverloadSuggestion>> =
        combine(_suggestions, _readinessEnabled, _activeReadiness, _lastWorkingSets) { raw, enabled, readiness, lastSets ->
            if (!enabled || !com.lsing.timego.domain.readinessIsLow(readiness)) {
                raw
            } else {
                raw.mapValues { (id, suggestion) -> com.lsing.timego.domain.applyReadiness(suggestion, lastSets[id]?.weightKg, readiness) }
            }
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _holdSuggestions = MutableStateFlow<Map<Long, HoldSuggestion>>(emptyMap())
    val holdSuggestions: StateFlow<Map<Long, HoldSuggestion>> = _holdSuggestions.asStateFlow()

    private val _bestOneRepMaxByExercise = MutableStateFlow<Map<Long, Double>>(emptyMap())
    val bestOneRepMaxByExercise: StateFlow<Map<Long, Double>> = _bestOneRepMaxByExercise.asStateFlow()

    private val _systemicFatigue = MutableStateFlow<com.lsing.timego.domain.SystemicFatigueSignal?>(null)
    val systemicFatigue: StateFlow<com.lsing.timego.domain.SystemicFatigueSignal?> = _systemicFatigue.asStateFlow()

    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    /** Each routine's own exercises, in saved order -- lets the landing page pre-populate a
     *  session's exercise list and diagram from a routine without a second query round-trip. */
    private val _routineExercisesById = MutableStateFlow<Map<Long, List<Exercise>>>(emptyMap())
    val routineExercisesById: StateFlow<Map<Long, List<Exercise>>> = _routineExercisesById.asStateFlow()

    private val _selectedRoutineId = MutableStateFlow<Long?>(null)
    val selectedRoutineId: StateFlow<Long?> = _selectedRoutineId.asStateFlow()

    /** The training profile with Body page height and weight, for the swap sheet's program-aware suggestions. */
    val trainingProfile: StateFlow<TrainingProfile> = profileRepository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainingProfile())

    private val _sessionSwaps = MutableStateFlow<List<Pair<Long, Long>>>(emptyList())

    /** Program prescriptions (sets, rep range, target RPE, rest, tempo) for the selected routine, keyed by
     *  exercise name; empty for freeform sessions and programs without prescriptions. */
    val activePrescriptions: StateFlow<Map<String, com.lsing.timego.data.Prescription>> =
        combine(
            combine(_selectedRoutineId, _routines, settingsRepository.prescriptionSources, _sessionSwaps) { routineId, routines, sources, swaps ->
                PrescriptionInputs(routineId, routines, sources, swaps)
            },
            profileRepository.profile,
            _routineExercisesById,
        ) { inputs, profile, exercisesByRoutine ->
            val (routineId, routines, sources, swaps) = inputs
            if (routineId == null) return@combine emptyMap<String, com.lsing.timego.data.Prescription>()
            // The starting rules from the training profile cover every exercise of the routine (see prescribeRoutine). A
            // workout's swapped-in exercises are worked out as part of the routine; the replaced ones keep theirs while still
            // on screen.
            val routineExercises = exercisesByRoutine[routineId].orEmpty()
            val exercises = _exerciseLibrary.value
            val byId = exercises.associateBy { it.id }
            val swapped = routineExercises.map { exercise -> swaps.lastOrNull { it.first == exercise.id }?.let { byId[it.second] } ?: exercise }
            val others = routines.filter { it.id != routineId && it.daysOfWeek.isNotEmpty() }.map { exercisesByRoutine[it.id].orEmpty() }
            val rules = com.lsing.timego.domain.prescribeRoutine(routineExercises, profile, others) + com.lsing.timego.domain.prescribeRoutine(swapped, profile, others)
            if (routines.firstOrNull { it.id == routineId }?.programId == com.lsing.timego.data.RIR_PROGRAM_ID) {
                val base = com.lsing.timego.data.RIR_PROGRAM_PRESCRIPTIONS
                val nameOf = { id: Long -> exercises.firstOrNull { it.id == id }?.name }
                val routineSources = sources.filter { it.routineId == routineId }
                // A swapped-in exercise follows the prescription of the slot it took over: stored for permanent swaps in
                // this routine, and for this workout's swaps from the exercise they replaced.
                // A created equipment version follows the prescription of the exercise it was made from.
                val variantAliases = exercises.filter { it.catalogueKey?.contains('#') == true }.mapNotNull { variant ->
                    exercises.firstOrNull { it.catalogueKey == com.lsing.timego.domain.baseCatalogueKey(variant) }?.let { variant.name to it.name }
                }.toMap()
                val aliases = variantAliases + routineSources.mapNotNull { source -> nameOf(source.exerciseId)?.let { it to source.sourceName } }.toMap() +
                    swaps.mapNotNull { (fromId, toId) ->
                        val toName = nameOf(toId) ?: return@mapNotNull null
                        val source = routineSources.firstOrNull { it.exerciseId == fromId }?.sourceName ?: nameOf(fromId) ?: return@mapNotNull null
                        toName to source
                    }
                // The program's own hand-set numbers win; the starting rules only fill in exercises it does not cover.
                com.lsing.timego.domain.withOwnPrescriptions(rules, com.lsing.timego.domain.prescriptionsWithAliases(base, aliases))
            } else {
                rules
            }
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private data class PrescriptionInputs(
        val routineId: Long?,
        val routines: List<com.lsing.timego.data.Routine>,
        val sources: List<com.lsing.timego.domain.PrescriptionSource>,
        val swaps: List<Pair<Long, Long>>,
    )

    /** This workout's swaps (replaced id to new id), so the new exercise keeps the replaced one's sets and reps. */
    fun recordSwap(fromId: Long, toId: Long) { _sessionSwaps.value = _sessionSwaps.value + (fromId to toId) }

    fun clearSessionSwaps() { _sessionSwaps.value = emptyList() }

    /** Notes for the selected routine's exercises (exerciseId to note); shown under the set card. */
    val routineNotes: StateFlow<Map<Long, String>> =
        combine(_selectedRoutineId, repository.routineExercises) { routineId, links ->
            links.filter { it.routineId == routineId && !it.note.isNullOrBlank() }.associate { it.exerciseId to it.note!! }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The note being typed for each exercise's next logged set; consumed (and cleared) when that set is logged. */
    private val _draftSetNotes = MutableStateFlow<Map<Long, String>>(emptyMap())
    val draftSetNotes: StateFlow<Map<Long, String>> = _draftSetNotes.asStateFlow()
    fun setDraftSetNote(exerciseId: Long, text: String) { _draftSetNotes.value = _draftSetNotes.value + (exerciseId to text.take(140)) }

    /** Which side the next left/right set will be logged on, per exercise (defaults to left); flips after every set. */
    /** The modifier chosen for each hold exercise; it sticks for the rest of the session so it is picked once, not per set. */
    private val _holdModifiers = MutableStateFlow<Map<Long, com.lsing.timego.domain.LeverageModifier?>>(emptyMap())
    val holdModifiers: StateFlow<Map<Long, com.lsing.timego.domain.LeverageModifier?>> = _holdModifiers.asStateFlow()
    fun setHoldModifier(exerciseId: Long, modifier: com.lsing.timego.domain.LeverageModifier?) {
        _holdModifiers.value = _holdModifiers.value + (exerciseId to modifier)
    }

    private val _nextSide = MutableStateFlow<Map<Long, String>>(emptyMap())
    val nextSide: StateFlow<Map<Long, String>> = _nextSide.asStateFlow()
    private val pendingSide = mutableMapOf<Long, String>()
    fun toggleNextSide(exerciseId: Long) {
        val current = _nextSide.value[exerciseId] ?: com.lsing.timego.domain.Side.LEFT
        _nextSide.value = _nextSide.value + (exerciseId to com.lsing.timego.domain.Side.other(current))
    }

    /** Persistent left/right gaps per exercise, from the last 60 days of labelled sets. */
    val asymmetryByExerciseId: StateFlow<Map<Long, com.lsing.timego.domain.AsymmetryInsight>> =
        repository.setLogs
            .map { logs ->
                val cutoff = System.currentTimeMillis() - 60L * 86_400_000L
                logs.filter { it.side != null && it.loggedAtEpochMillis >= cutoff }
                    .groupBy { it.exerciseId }
                    .mapNotNull { (id, sets) -> com.lsing.timego.domain.asymmetryInsight(sets)?.let { id to it } }
                    .toMap()
            }
            .flowOn(kotlinx.coroutines.Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _latestBodyWeightKg = MutableStateFlow<Double?>(null)
    val latestBodyWeightKg: StateFlow<Double?> = _latestBodyWeightKg.asStateFlow()

    private val _trainingLean = MutableStateFlow(TrainingLean.BALANCED)
    private val _activeProgramId = MutableStateFlow<String?>(null)
    val activeProgramId: StateFlow<String?> = _activeProgramId.asStateFlow()

    private val _calisthenicsTier = MutableStateFlow(CalisthenicsTier.BEGINNER)
    val calisthenicsTier: StateFlow<CalisthenicsTier> = _calisthenicsTier.asStateFlow()

    private val _sessionState = MutableStateFlow<SessionUiState>(SessionUiState.Loading)
    val sessionState: StateFlow<SessionUiState> = _sessionState.asStateFlow()

    private val _activeSessionSets = MutableStateFlow<List<SetLog>>(emptyList())
    val activeSessionSets: StateFlow<List<SetLog>> = _activeSessionSets.asStateFlow()

    private val _activeSessionSetsByExercise = MutableStateFlow<Map<Long, List<SetLog>>>(emptyMap())
    val activeSessionSetsByExercise: StateFlow<Map<Long, List<SetLog>>> = _activeSessionSetsByExercise.asStateFlow()

    private data class QuickAddHistoryInputs(
        val exercises: List<Exercise>,
        val setLogs: List<SetLog>,
        val sessions: List<WorkoutSession>,
        val variantIndex: com.lsing.timego.domain.VariantIndex,
        val lastUsedVariants: Map<String, Long>,
    )

    private data class QuickAddSessionInputs(
        val activeSessionId: Long?,
        val sessionExerciseIds: Set<Long>,
        val activeSetExerciseIds: Set<Long>,
        val favoriteIds: Set<Long>,
    )

    private data class QuickAddTargetInputs(
        val suggestions: Map<Long, OverloadSuggestion>,
        val holdSuggestions: Map<Long, HoldSuggestion>,
        val lastWorkingSets: Map<Long, SetLog>,
        val latestBodyWeightKg: Double?,
        val activePrescriptions: Map<String, com.lsing.timego.data.Prescription>,
    )

    private data class QuickAddRoutineSelection(
        val routine: Routine?,
        val routineExerciseIds: Set<Long>,
    )

    private data class QuickAddMetaInputs(
        val routineSelection: QuickAddRoutineSelection,
        val trainingProfile: TrainingProfile,
    )

    val quickAddState: StateFlow<QuickAddUiState> = combine(
        combine(_exerciseLibrary, repository.setLogs, repository.sessions, variantIndex, lastUsedVariants, ::QuickAddHistoryInputs),
        combine(
            _sessionState.map { (it as? SessionUiState.Active)?.sessionId }.distinctUntilChanged(),
            _sessionExerciseIds,
            _activeSessionSetsByExercise.map { it.keys }.distinctUntilChanged(),
            _favoriteExerciseIds,
            ::QuickAddSessionInputs,
        ),
        combine(suggestions, holdSuggestions, _lastWorkingSets, _latestBodyWeightKg, activePrescriptions, ::QuickAddTargetInputs),
        combine(
            combine(_selectedRoutineId, _routines, _routineExercisesById) { id, routines, byId ->
                val routine = id?.let { rid -> routines.firstOrNull { it.id == rid } }
                val routineIds = id?.let { rid -> byId[rid].orEmpty().mapTo(mutableSetOf()) { it.id } }.orEmpty()
                QuickAddRoutineSelection(routine, routineIds)
            }.distinctUntilChanged(),
            trainingProfile,
            ::QuickAddMetaInputs,
        ),
    ) { history, session, targets, meta ->
        val activeSessionId = session.activeSessionId ?: return@combine QuickAddUiState()
        val effectiveSessionIds = resolveEffectiveQuickAddSessionIds(
            sessionExerciseIds = session.sessionExerciseIds,
            activeSetExerciseIds = session.activeSetExerciseIds,
            routineExerciseIds = meta.routineSelection.routineExerciseIds,
        )
        buildQuickAddUiState(
            allExercises = history.exercises,
            setLogs = history.setLogs,
            sessions = history.sessions,
            variantIndex = history.variantIndex,
            lastUsedVariants = history.lastUsedVariants,
            sessionExerciseIds = effectiveSessionIds,
            favoriteExerciseIds = session.favoriteIds,
            selectedRoutine = meta.routineSelection.routine,
            activeSessionId = activeSessionId,
            suggestions = targets.suggestions,
            holdSuggestions = targets.holdSuggestions,
            lastWorkingSets = targets.lastWorkingSets,
            latestBodyWeightKg = targets.latestBodyWeightKg,
            activePrescriptions = targets.activePrescriptions,
            trainingProfile = meta.trainingProfile,
            today = LocalDate.now(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuickAddUiState())

    private val _landingSummary = MutableStateFlow(
        LandingSummary(
            lastSession = null,
            recommendedMuscleGroups = emptyList(),
            suggestedExercise = null,
        ),
    )
    val landingSummary: StateFlow<LandingSummary> = _landingSummary.asStateFlow()

    private val _landingBalanceTimeframe = MutableStateFlow(ProgressTimeframe.MONTH)
    val landingBalanceTimeframe: StateFlow<ProgressTimeframe> = _landingBalanceTimeframe.asStateFlow()

    private val _landingMuscleBalance = MutableStateFlow<Map<String, Float>>(emptyMap())
    val landingMuscleBalance: StateFlow<Map<String, Float>> = _landingMuscleBalance.asStateFlow()

    private val _routineLastCompleted = MutableStateFlow<Map<Long, LocalDate>>(emptyMap())
    val routineLastCompleted: StateFlow<Map<Long, LocalDate>> = _routineLastCompleted.asStateFlow()

    private val _restTimer = MutableStateFlow<com.lsing.timego.domain.RestTimerState?>(null)
    val restTimer: StateFlow<com.lsing.timego.domain.RestTimerState?> = _restTimer.asStateFlow()
    private val _restDefaultSeconds = MutableStateFlow(SettingsRepository.DEFAULT_REST_TIMER_SECONDS)
    private val _restHeadsUpSeconds = MutableStateFlow(SettingsRepository.DEFAULT_REST_HEADS_UP_SECONDS)
    private val _restAdaptive = MutableStateFlow(true)
    private val _rpeEntryMode = MutableStateFlow(com.lsing.timego.data.RpeEntryMode.AFTER_SET)
    val rpeEntryMode: StateFlow<com.lsing.timego.data.RpeEntryMode> = _rpeEntryMode.asStateFlow()
    /** The just-logged working set that is waiting for a "reps left" answer on the rest timer, if any. */
    private val _rpePromptSetId = MutableStateFlow<Long?>(null)
    val rpePromptSetId: StateFlow<Long?> = _rpePromptSetId.asStateFlow()
    private val _combinedEntryExerciseIds = MutableStateFlow<Set<Long>>(emptySet())
    val combinedEntryExerciseIds: StateFlow<Set<Long>> = _combinedEntryExerciseIds.asStateFlow()
    private val _bothSidesExerciseIds = MutableStateFlow<Set<Long>>(emptySet())
    val bothSidesExerciseIds: StateFlow<Set<Long>> = _bothSidesExerciseIds.asStateFlow()
    private val _weightSteps = MutableStateFlow<Map<Long, Double>>(emptyMap())
    val weightSteps: StateFlow<Map<Long, Double>> = _weightSteps.asStateFlow()
    private var restAlertJob: kotlinx.coroutines.Job? = null
    private var restHeadsUpJob: kotlinx.coroutines.Job? = null
    private var autoCloseJob: kotlinx.coroutines.Job? = null
    private var restExerciseId: Long? = null
    private var lastAdvancedEndAtMillis: Long = 0L
    private val _advanceToExercise = kotlinx.coroutines.flow.MutableSharedFlow<AdvanceRequest>(extraBufferCapacity = 1)
    val advanceToExercise: kotlinx.coroutines.flow.SharedFlow<AdvanceRequest> = _advanceToExercise

    private val _holdDelaySeconds = MutableStateFlow(SettingsRepository.DEFAULT_HOLD_DELAY_SECONDS)
    val holdDelaySeconds: StateFlow<Int> = _holdDelaySeconds.asStateFlow()

    private val _activeTimer = MutableStateFlow(
        savedStateHandle.get<Long>(ACTIVE_TIMER_EXERCISE_KEY)?.let { exerciseId ->
            savedStateHandle.get<Long>(ACTIVE_TIMER_STARTED_KEY)?.let { startedAt -> ActiveTimer(exerciseId, startedAt) }
        },
    )
    val activeTimer: StateFlow<ActiveTimer?> = _activeTimer.asStateFlow()

    private var nextPulseEventId = 0L
    private val _setLoggedPulse = MutableStateFlow<SetLoggedPulse?>(null)
    val setLoggedPulse: StateFlow<SetLoggedPulse?> = _setLoggedPulse.asStateFlow()

    private val landingSummaryTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val suggestionsTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val routineLastCompletedTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    @Volatile private var restPrefsRegistered = false
    private val restPrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        syncRestFromPrefs()
    }

    init {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                RestTimerPrefs.registerListener(getApplication(), restPrefsListener)
                restPrefsRegistered = true
                RestTimerPrefs.read(getApplication())
            }
            saved?.let { restoredPref ->
                com.lsing.timego.domain.restorableRest(
                    restoredPref.state.startedAtMillis,
                    restoredPref.state.totalSeconds,
                    System.currentTimeMillis(),
                )?.let { restored ->
                    restExerciseId = restoredPref.exerciseId
                    _restHeadsUpSeconds.value = restoredPref.headsUpSeconds
                    setRest(
                        restored,
                        fallbackExerciseName = restoredPref.exerciseName,
                        fallbackSetLabel = restoredPref.setLabel,
                    )
                }
            }
        }
        // Run idempotent startup seeding, duplicate merges, and block scheduling on IO in parallel
        // with the UI's Room subscriptions so first content does not wait for 6 serial housekeeping steps.
        viewModelScope.launch(Dispatchers.IO) {
            repository.seedMissingExercises(SEED_EXERCISES)
            catalogueRepository.ensureBundledImported()
            repository.seedMissingRoutines(ALL_SEED_ROUTINES)
            repository.mergeDuplicateSessions()
            // After the other seeding so a failed merge (one rolled-back transaction) can never block it.
            runCatching { settingsRepository.repointFavouriteExercises(repository.mergeDuplicateExercises()) }
            // The first launch that knows about blocks starts one today; KEEP avoids churning WorkManager on every start.
            runCatching {
                settingsRepository.ensureBlockStarted(java.time.LocalDate.now().toEpochDay())
                com.lsing.timego.data.BlockRotation.ensureScheduled(getApplication())
            }
        }
        viewModelScope.launch {
            // This ViewModel is activity-scoped by the custom root-tab host. Its session state is
            // always collected while Log is STARTED, so subscriber presence is the lifecycle
            // signal that starts all Room/DataStore work and cancels it off-screen/backgrounded.
            _sessionState.subscriptionCount
                .map { count -> count > 0 }
                .distinctUntilChanged()
                .collectLatest { screenStarted ->
                    if (!screenStarted) return@collectLatest
                    coroutineScope {
                        launch {
                            landingSummaryTriggers.collectLatest {
                                if (allExercises.isNotEmpty()) {
                                    refreshLandingSummary(allExercises, latestSetLogs, latestSessions)
                                }
                            }
                        }
                        launch {
                            suggestionsTriggers.collectLatest {
                                if (allExercises.isNotEmpty()) {
                                    refreshSuggestions(allExercises, latestSetLogs, latestSessions)
                                }
                            }
                        }
                        launch {
                            routineLastCompletedTriggers.collectLatest {
                                if (allExercises.isNotEmpty()) {
                                    refreshRoutineLastCompleted()
                                }
                            }
                        }
                        launch {
                            settingsRepository.readinessTapEnabled.collect { _readinessEnabled.value = it }
                        }
                        launch {
                            combine(_sessionState, repository.sessions) { state, sessions ->
                                (state as? SessionUiState.Active)?.sessionId?.let { id -> sessions.firstOrNull { it.id == id }?.readiness }
                            }.collect { _activeReadiness.value = it }
                        }
                        launch {
                            settingsRepository.holdDelaySeconds.collect { _holdDelaySeconds.value = it }
                        }
                        launch {
                            settingsRepository.restTimerSeconds.collect { _restDefaultSeconds.value = it }
                        }
                        launch {
                            settingsRepository.restHeadsUpSeconds.collect { _restHeadsUpSeconds.value = it }
                        }
                        launch {
                            settingsRepository.restAdaptive.collect { _restAdaptive.value = it }
                        }
                        launch {
                            settingsRepository.rpeEntryMode.collect { _rpeEntryMode.value = it }
                        }
                        launch {
                            settingsRepository.combinedEntryExerciseIds.collect { _combinedEntryExerciseIds.value = it }
                        }
                        launch {
                            settingsRepository.weightStepOverrides.collect {
                                _weightSteps.value = it
                                suggestionsTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            settingsRepository.bothSidesExerciseIds.collect { _bothSidesExerciseIds.value = it }
                        }
                        launch {
                            settingsRepository.favoriteExerciseIds.collect { _favoriteExerciseIds.value = it }
                        }
                        launch {
                            settingsRepository.trainingLean.collect { lean ->
                                _trainingLean.value = lean
                                landingSummaryTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            profileRepository.profile.collect { profile ->
                                currentTrainingProfile = profile
                                landingSummaryTriggers.tryEmit(Unit)
                                suggestionsTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            settingsRepository.activeProgramId.collect { id ->
                                _activeProgramId.value = id
                                landingSummaryTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            catalogueRepository.guidanceByKey.collect { guidance ->
                                latestGuidanceByKey = guidance
                                landingSummaryTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            settingsRepository.calisthenicsTier.collect { tier ->
                                _calisthenicsTier.value = tier
                                landingSummaryTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            combine(
                                repository.exercises,
                                repository.setLogs,
                                repository.sessions,
                                _landingBalanceTimeframe,
                            ) { exercises, setLogs, sessions, timeframe ->
                                LandingInputs(exercises, setLogs, sessions, timeframe)
                            }.collect { (list, setLogs, sessions, timeframe) ->
                                allExercises = list
                                _exerciseLibrary.value = list
                                latestSetLogs = setLogs
                                latestSessions = sessions
                                routineLastCompletedTriggers.tryEmit(Unit)
                                val exercisesById = list.associateBy { it.id }
                                // One full-history usage-frequency pass per emission, shared by
                                // session state (landing summary) and the picker ranks below --
                                // refreshLandingSummary used to repeat this same pass internally.
                                val usageCounts = withContext(Dispatchers.Default) {
                                    exerciseUsageFrequency(setLogs, exercisesById)
                                }
                                exerciseUsageCounts = usageCounts
                                _exerciseUsageCounts.value = usageCounts
                                // Put the saved set on screen before rebuilding whole-history
                                // suggestions, recommendations, and balance data.
                                refreshSessionState(sessions, setLogs, list, usageCounts)
                                _lastWorkingSets.value = withContext(Dispatchers.Default) {
                                    lastWorkingSetByExercise(setLogs, sessions, exercisesById)
                                }
                                // Suggestions read active session state so later working sets stay
                                // locked to the first set's weight/target for this session.
                                suggestionsTriggers.tryEmit(Unit)
                                refreshDisplayedExercises()
                                _landingMuscleBalance.value = withContext(Dispatchers.Default) {
                                    muscleBalanceForTimeframe(
                                        timeframe = timeframe,
                                        sessions = sessions,
                                        sets = setLogs,
                                        exercisesById = exercisesById,
                                        today = LocalDate.now(),
                                        weeklyTargetSets = plannedWeeklyTargetFor(currentTrainingProfile),
                                    )
                                }
                            }
                        }
                        launch {
                            repository.routines.collect { routineList ->
                                _routines.value = routineList
                                routineLastCompletedTriggers.tryEmit(Unit)
                                if (!hasAutoSelectedTodaysRoutine) {
                                    hasAutoSelectedTodaysRoutine = true
                                    routinesForToday(routineList, LocalDate.now().dayOfWeek).firstOrNull()?.let {
                                        selectRoutine(it.id)
                                    }
                                }
                            }
                        }
                        launch {
                            combine(repository.routineExercises, repository.exercises) { members, exerciseList ->
                                withContext(Dispatchers.Default) {
                                    val exercisesById = exerciseList.associateBy { it.id }
                                    members.groupBy { it.routineId }
                                        .mapValues { (_, list) -> list.sortedBy { it.orderIndex }.mapNotNull { exercisesById[it.exerciseId] } }
                                }
                            }.collect { byRoutineId ->
                                _routineExercisesById.value = byRoutineId
                                routineMemberExerciseIds = byRoutineId.values.flatten().mapTo(mutableSetOf()) { it.id }
                                routineLastCompletedTriggers.tryEmit(Unit)
                                landingSummaryTriggers.tryEmit(Unit)
                            }
                        }
                        // Collected, not read once: calisthenics sets compute stored weightKg as
                        // bodyweight + added k, so a Progress update must reach Log without restart.
                        launch {
                            repository.bodyMetrics.collect { metrics ->
                                _latestBodyWeightKg.value = latestWeightKg(metrics)
                                suggestionsTriggers.tryEmit(Unit)
                            }
                        }
                        launch {
                            activePrescriptions.collect {
                                suggestionsTriggers.tryEmit(Unit)
                            }
                        }
                    }
                }
        }
    }

    fun selectRoutine(routineId: Long?) {
        _selectedRoutineId.value = routineId
        viewModelScope.launch { refreshDisplayedExercises() }
    }

    /** Weekly sets per muscle if [programId] were followed as written, against the last 30 days of training. */
    fun programDiff(programId: String): com.lsing.timego.domain.ProgramDiff {
        val exercisesByName = allExercises.associateBy { it.name }
        val routines = com.lsing.timego.data.SEED_ROUTINES.filter { it.programId == programId }
            .map { com.lsing.timego.domain.ProjectedRoutine(it.exerciseNames) }
        return com.lsing.timego.domain.diffWeeklySets(
            projected = com.lsing.timego.domain.projectedWeeklySets(routines, exercisesByName),
            current = com.lsing.timego.domain.trailingWeeklySets(latestSetLogs, latestSessions, allExercises.associateBy { it.id }, java.time.LocalDate.now()),
        )
    }

    fun setActiveProgramId(id: String?) {
        viewModelScope.launch {
            settingsRepository.setActiveProgramId(id)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
        }
    }

    fun setCalisthenicsTier(tier: CalisthenicsTier) {
        viewModelScope.launch {
            settingsRepository.setCalisthenicsTier(tier)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
        }
    }

    fun selectLandingBalanceTimeframe(timeframe: ProgressTimeframe) {
        _landingBalanceTimeframe.value = timeframe
    }

    private suspend fun refreshDisplayedExercises() {
        val routineId = _selectedRoutineId.value
        val exercisesSnapshot = allExercises
        val usageSnapshot = exerciseUsageCounts
        val routineExerciseIds = if (routineId == null) {
            null
        } else {
            repository.exercisesForRoutine(routineId).mapTo(hashSetOf()) { it.exerciseId }
        }
        _displayedExercises.value = withContext(Dispatchers.Default) {
            val filtered = if (routineExerciseIds == null) exercisesSnapshot else exercisesSnapshot.filter { it.id in routineExerciseIds }
            exercisesRankedByFrequency(filtered, usageSnapshot)
        }
    }

    /** Splits suggestion computation by loggingType: WEIGHT_REPS exercises get a weight/reps
     *  suggestion from [suggester], HOLD exercises get a duration suggestion from [holdSuggester] --
     *  an exercise can only produce one kind, so each history is built from the fields that are real
     *  for that exercise (see SetLog's doc comment on its sentinel-field convention). Each exercise's
     *  raw sets are reduced to [sessionWorkingSetHistory] (one representative set per past session)
     *  plus, separately, the active session's own working sets for that exercise so far -- see the
     *  2026-08-12 warmup-session-aware-suggester design for why suggestions no longer look at a flat
     *  raw-set history. */
    private data class SuggestionsResult(
        val suggestions: Map<Long, OverloadSuggestion>,
        val holdSuggestions: Map<Long, HoldSuggestion>,
        val bestOneRepMaxByExercise: Map<Long, Double>,
        val systemicFatigue: com.lsing.timego.domain.SystemicFatigueSignal?,
    )

    private suspend fun refreshSuggestions(
        exerciseList: List<Exercise>,
        allSets: List<SetLog>,
        sessions: List<com.lsing.timego.data.WorkoutSession>,
    ) {
        val activeSessionId = (_sessionState.value as? SessionUiState.Active)?.sessionId
        val result = withContext(Dispatchers.Default) {
            val sessionStartById = sessions.associate { it.id to it.startEpochMillis }
            val setsByExercise = allSets.groupBy { it.exerciseId }
            val map = mutableMapOf<Long, OverloadSuggestion>()
            val holdMap = mutableMapOf<Long, HoldSuggestion>()
            val e1rmMap = mutableMapOf<Long, Double>()
            for (exercise in exerciseList) {
                val exerciseSets = setsByExercise[exercise.id].orEmpty()
                val sessionHistory = sessionWorkingSetHistory(exerciseSets, sessionStartById)
                val currentSessionWorkingSets = if (activeSessionId != null) {
                    exerciseSets.filter { it.sessionId == activeSessionId && !it.isWarmup }.sortedBy { it.loggedAtEpochMillis }
                } else {
                    emptyList()
                }
                if (exercise.loggingType == LoggingType.HOLD.name) {
                    val historyPerf = sessionHistory.map { HoldPerformance(it.holdSeconds ?: 0, it.targetHoldSeconds ?: 0) }
                    val currentPerf = currentSessionWorkingSets.map { HoldPerformance(it.holdSeconds ?: 0, it.targetHoldSeconds ?: 0) }
                    holdSuggester.suggestNext(historyPerf, currentPerf, exercise.name)?.let { holdMap[exercise.id] = it }
                } else if (exercise.loggingType == LoggingType.WEIGHT_REPS.name) {
                    exerciseSets
                        .filter { !it.isWarmup && it.sessionId != activeSessionId && it.weightKg > 0.0 && it.reps in 1..15 }
                        .maxOfOrNull { com.lsing.timego.domain.estimatedOneRepMax(it.weightKg, it.reps) }
                        ?.let { e1rmMap[exercise.id] = it }
                    val strengthHistory = sessionTopSetHistory(exerciseSets, sessionStartById)
                    val isCalisthenics = exercise.category == ExerciseCategory.CALISTHENICS.name
                    val bodyWeightKg = _latestBodyWeightKg.value
                    val prescription = activePrescriptions.value[exercise.name]
                        ?: com.lsing.timego.domain.prescribeStandalone(exercise, currentTrainingProfile)
                    val repRange = com.lsing.timego.domain.effectiveRepRange(
                        prescription = prescription,
                        historyRepRange = repRangeFor(exerciseSets, strengthHistory),
                        goalRepRange = goalRepRange(currentTrainingProfile.goal),
                        isCalisthenics = isCalisthenics,
                    )
                    fun perfFor(set: SetLog): SetPerformance {
                        val effectiveWeight = if (isCalisthenics) {
                            com.lsing.timego.domain.effectiveTotalLoadKg(set.weightKg, set.addedWeightKg, bodyWeightKg)
                        } else {
                            set.weightKg
                        }
                        return SetPerformance(effectiveWeight, set.reps, set.targetReps, set.rpe, set.addedWeightKg)
                    }
                    val historyPerf = strengthHistory.map(::perfFor)
                    val currentPerf = currentSessionWorkingSets.map(::perfFor)
                    val baseSuggestion = suggester.suggestNext(historyPerf, currentPerf, weightIncrementFor(exercise), repRange)
                    if (baseSuggestion != null) {
                        val finalNote = if (baseSuggestion.plateauStatus == com.lsing.timego.domain.PlateauStatus.PLATEAUING || baseSuggestion.plateauStatus == com.lsing.timego.domain.PlateauStatus.REGRESSING) {
                            val recentCutoff = System.currentTimeMillis() - 30L * 86_400_000L
                            val recentSets = allSets.filter { it.loggedAtEpochMillis >= recentCutoff }
                            val bottleneck = weakLinkDiagnostician.diagnoseBottleneck(exercise, exerciseList, recentSets)
                            if (bottleneck != null) {
                                val acc = if (preferenceLearner.getDominantLean() == ExerciseCategory.CALISTHENICS) {
                                    bottleneck.calisthenicsAccessories.firstOrNull()?.name ?: bottleneck.strengthAccessories.firstOrNull()?.name
                                } else {
                                    bottleneck.strengthAccessories.firstOrNull()?.name ?: bottleneck.calisthenicsAccessories.firstOrNull()?.name
                                }
                                val accHint = if (acc != null) "\nBottleneck: ${bottleneck.weakLinkMuscle}. Try: $acc" else ""
                                "${baseSuggestion.note}$accHint"
                            } else {
                                baseSuggestion.note
                            }
                        } else {
                            val upgrade = progressionRecommender.evaluateProgression(exercise, historyPerf)
                            if (upgrade != null) {
                                val upgradeTarget = exerciseList.firstOrNull { it.catalogueKey == upgrade.recommendedCatalogueKey }?.name
                                    ?: upgrade.recommendedCatalogueKey
                                "${baseSuggestion.note}\nNext level: $upgradeTarget"
                            } else {
                                baseSuggestion.note
                            }
                        }
                        map[exercise.id] = baseSuggestion.copy(note = finalNote)
                    }
                }
            }
            val fatigue = com.lsing.timego.domain.detectSystemicFatigue(
                suggestionsByExerciseId = map,
                exercisesById = exerciseList.associateBy { it.id },
                recentSets = allSets,
                nowMillis = System.currentTimeMillis(),
            )
            SuggestionsResult(map, holdMap, e1rmMap, fatigue)
        }
        _suggestions.value = result.suggestions
        _holdSuggestions.value = result.holdSuggestions
        _bestOneRepMaxByExercise.value = result.bestOneRepMaxByExercise
        _systemicFatigue.value = result.systemicFatigue
    }

    private fun scheduleAutoCloseCheck(lastActivityTime: Long) {
        autoCloseJob?.cancel()
        val delayMs = (lastActivityTime + com.lsing.timego.domain.ONE_HOUR_MILLIS + 1_000L - System.currentTimeMillis()).coerceAtLeast(0L)
        autoCloseJob = viewModelScope.launch {
            kotlinx.coroutines.delay(delayMs)
            recheckSessionAutoClose()
        }
    }

    /** Re-evaluates the 1-hour inactivity auto-close rule on foreground resume or deadline expiry. */
    fun recheckSessionAutoClose() {
        viewModelScope.launch {
            if (latestSessions.any { it.endEpochMillis == null }) {
                refreshSessionState(latestSessions, latestSetLogs, allExercises, exerciseUsageCounts)
            }
        }
    }

    private suspend fun refreshSessionState(
        sessions: List<com.lsing.timego.data.WorkoutSession>,
        allSets: List<SetLog>,
        exercises: List<Exercise>,
        usageCounts: Map<Long, Int> = exerciseUsageCounts,
    ) {
        val active = sessions.firstOrNull { it.endEpochMillis == null }
        if (active != null) {
            val sets = allSets.filter { it.sessionId == active.id }.sortedBy { it.loggedAtEpochMillis }
            _activeSessionSets.value = sets
            _activeSessionSetsByExercise.value = sets.groupBy { it.exerciseId }
            val lastSetTime = sets.maxOfOrNull { it.loggedAtEpochMillis }
            val lastActivityTime = lastSetTime ?: active.startEpochMillis
            val decision = checkSessionAutoClose(lastActivityTime, System.currentTimeMillis())
            if (decision == SessionAutoCloseDecision.AUTO_CLOSE) {
                autoCloseJob?.cancel()
                autoCloseJob = null
                val discarded = repository.endOrDiscardSession(active.id, lastActivityTime)
                latestSessions = if (discarded) {
                    sessions.filterNot { it.id == active.id }
                } else {
                    sessions.map { session ->
                        if (session.id == active.id) session.copy(endEpochMillis = lastActivityTime) else session
                    }
                }
                refreshLandingSummary(exercises, allSets, latestSessions, usageCounts)
                _activeSessionSets.value = emptyList()
                _activeSessionSetsByExercise.value = emptyMap()
                _sessionState.value = SessionUiState.NoActiveSession
                return
            }
            scheduleAutoCloseCheck(lastActivityTime)
            // After a process death the session survives in Room but the routine choice did not.
            if (_selectedRoutineId.value != active.routineId) selectRoutine(active.routineId)
            _sessionState.value = SessionUiState.Active(active.id)
        } else {
            autoCloseJob?.cancel()
            autoCloseJob = null
            _activeSessionSets.value = emptyList()
            _activeSessionSetsByExercise.value = emptyMap()
            _sessionExerciseIds.value = emptySet()
            _sessionState.value = SessionUiState.NoActiveSession
        }
        // Publish the active-session UI first. The landing summary is derived in the background
        // so saving a set never waits for recommendation/history work before the row can update.
        landingSummaryTriggers.tryEmit(Unit)
    }

    private suspend fun refreshLandingSummary(
        exercises: List<Exercise>,
        allSets: List<SetLog>,
        sessions: List<com.lsing.timego.data.WorkoutSession>,
        usageCounts: Map<Long, Int> = exerciseUsageCounts,
    ) {
        val trainingLean = _trainingLean.value
        val landingSummary = withContext(Dispatchers.Default) {
            // Empty workouts already in the database are skipped too.
            val loggedSessionIds = allSets.mapTo(hashSetOf()) { it.sessionId }
            val lastSession = sessions
                .asSequence()
                .filter { it.endEpochMillis != null && it.id in loggedSessionIds }
                .maxByOrNull { it.endEpochMillis!! }
            val summary = lastSession?.let { session ->
                val sets = allSets.filter { it.sessionId == session.id }
                val exercisesById = exercises.associateBy { it.id }
                val muscleGroups = muscleGroupsAffectedInSession(session.id, sets, exercises)
                val primaryMuscleGroups = muscleGroupsWorkedInSession(session.id, sets, exercises)
                val muscleIntensities = muscleGroupIntensityForSession(session.id, sets, exercisesById)
                val nameOf: (Exercise) -> String = { variantIndex.value.displayName(it) }
                val detail = buildDayHistoryEntries(sets, exercisesById, nameOf)
                val groupedDetail = buildGroupedDayHistory(sets, exercisesById, nameOf)
                LastSessionSummary(
                    sets = sets.size,
                    muscleGroups = muscleGroups,
                    muscleIntensities = muscleIntensities,
                    label = sessionDayLabel(sets, exercisesById),
                    durationMinutes = (session.endEpochMillis ?: session.startEpochMillis).minus(session.startEpochMillis) / 60_000,
                    detail = detail,
                    groupedDetail = groupedDetail,
                )
            }

            val sessionDateById = sessions.associate { it.id to it.date }
            val exercisesById = exercises.associateBy { it.id }
            val lastTrained = lastTrainedDatesByMuscleGroup(allSets, exercisesById, sessionDateById)
            val lastWorked = lastWorkedDatesByMuscleGroup(allSets, exercisesById, sessionDateById)
            val allGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }.map { it.name }
            val recommendedSeeds = recommendSynergisticMuscleGroups(allGroups, lastTrained, LocalDate.now(), lastWorked)
            val recommended = expandMuscleGroupRegions(recommendedSeeds).toList()
            val highlightStrengths = recommendationHighlightStrengths(recommendedSeeds)
            val exerciseTargetGroups = workoutTargetGroups(recommendedSeeds)
            val recommendedGroups = recommended.toSet()

            // Coach Memory Phase 1: reset the session-local "Choose another" state whenever the
            // recommendation epoch changes, so exclusions never leak across a new day's focus.
            if (recommendedGroups != suggestionEpoch) {
                suggestionEpoch = recommendedGroups
                _suggestionExclusions.value = emptySet()
                lastShownSuggestionId = null
            }
            val exclusions = _suggestionExclusions.value

            val dominantLean = preferenceLearner.getDominantLean()
            val explicitLean = currentTrainingProfile.modality ?: trainingLean
            val effectiveLean = when (dominantLean) {
                ExerciseCategory.CALISTHENICS -> TrainingLean.CALISTHENICS
                ExerciseCategory.STRENGTH -> TrainingLean.STRENGTH
                else -> explicitLean
            }

            val profileCandidates = filterCandidates(
                exercises = exercises,
                profile = currentTrainingProfile,
                metadataByCatalogueKey = latestGuidanceByKey.mapValues { (_, guidance) ->
                    CandidateMetadata(equipment = guidance.equipment.mapNotNull(::equipmentFromCatalogue).toSet())
                },
            ).candidates

            val baseSuggestion = suggestedExerciseFor(
                targetGroups = exerciseTargetGroups,
                exercises = profileCandidates,
                lean = effectiveLean,
                usageCounts = usageCounts,
            )
            val alternatives = familiarAlternativesFor(
                targetGroups = exerciseTargetGroups,
                exercises = profileCandidates,
                lean = effectiveLean,
                usageCounts = usageCounts,
                loggedExerciseIds = allSets.mapTo(mutableSetOf()) { it.exerciseId },
                routineExerciseIds = routineMemberExerciseIds,
                excludedIds = exclusions,
                rejectedId = null,
                lastShownId = lastShownSuggestionId,
            )
            val suggestedExercise = alternatives.firstOrNull()
                ?: if (baseSuggestion?.id !in exclusions) baseSuggestion else null
            val recommendationNote = if (suggestedExercise != null) {
                val leanTitle = dominantLean.name.lowercase().replaceFirstChar { it.uppercase() }
                "Tailored to your $leanTitle preference"
            } else null

            LandingSummary(
                lastSession = summary,
                recommendedMuscleGroups = recommended,
                suggestedExercise = suggestedExercise,
                recommendationHighlightStrengths = highlightStrengths,
                lastWorkedByGroup = lastWorked,
                canChooseAnother = alternatives.any { it.id != suggestedExercise?.id },
                noAlternativesLeft = exclusions.isNotEmpty() && suggestedExercise == null,
                recommendationNote = recommendationNote,
            )
        }
        _landingSummary.value = landingSummary
    }

    private fun equipmentFromCatalogue(value: String): Equipment? = when (value.trim().lowercase()) {
        "bodyweight" -> Equipment.BODYWEIGHT
        "barbell" -> Equipment.BARBELL
        "dumbbell", "dumbbells" -> Equipment.DUMBBELL
        "kettlebell", "kettlebells" -> Equipment.KETTLEBELL
        "cable", "cables" -> Equipment.CABLE
        "resistance band", "resistance bands", "band" -> Equipment.RESISTANCE_BAND
        "machine", "machines" -> Equipment.MACHINE
        "pull-up bar", "pull up bar", "pullup bar" -> Equipment.PULL_UP_BAR
        "bench" -> Equipment.BENCH
        "cardio machine", "cardio machines" -> Equipment.CARDIO_MACHINE
        "pool" -> Equipment.POOL
        else -> null
    }

    /** Coach Memory Phase 1: rotate the landing recommendation to a different familiar exercise for
     *  this session only. Deterministic, non-learning, stores nothing durable. */
    fun chooseAnotherSuggestion() {
        val current = _landingSummary.value.suggestedExercise?.id ?: return
        lastShownSuggestionId = current
        _suggestionExclusions.value = _suggestionExclusions.value + current
        landingSummaryTriggers.tryEmit(Unit)
    }

    /** Set when starting a routine that already has a session finished moments ago today; the UI asks
     *  whether to continue that session (forgotten exercise) or really start a new one. */
    private val _continuePrompt = MutableStateFlow<Pair<WorkoutSession, Long?>?>(null)
    val continuePrompt: StateFlow<Pair<WorkoutSession, Long?>?> = _continuePrompt.asStateFlow()

    fun startSession(routineId: Long?, allowContinue: Boolean = true) {
        if (allowContinue) {
            continuableSession(latestSessions, routineId, LocalDate.now(), System.currentTimeMillis())?.let {
                _continuePrompt.value = it to routineId
                return
            }
        }
        // Coach Memory Phase 1: the pre-session "Choose another" rotation does not carry into a
        // workout; a fresh session starts with a clean recommendation.
        _suggestionExclusions.value = emptySet()
        lastShownSuggestionId = null
        // A new workout starts clean: a band/assist tag, a half-done left/right pair or a typed note from the
        // last one must not silently attach to its first sets (tagged holds never count toward records).
        _holdModifiers.value = emptyMap()
        _draftSetNotes.value = emptyMap()
        _nextSide.value = emptyMap()
        pendingSide.clear()
        _rpePromptSetId.value = null
        clearActiveTimer()
        viewModelScope.launch {
            val session = repository.startSession(routineId)
            selectRoutine(routineId)
            _sessionState.value = SessionUiState.Active(session.id)
        }
    }

    fun continueFinishedSession() {
        val (session, routineId) = _continuePrompt.value ?: return
        _continuePrompt.value = null
        clearActiveTimer()
        viewModelScope.launch {
            repository.reopenSession(session.id)
            latestSessions = latestSessions.map { if (it.id == session.id) it.copy(endEpochMillis = null) else it }
            selectRoutine(routineId)
            _sessionState.value = SessionUiState.Active(session.id)
        }
    }

    fun startNewInstead() {
        val routineId = _continuePrompt.value?.second
        _continuePrompt.value = null
        startSession(routineId, allowContinue = false)
    }

    fun dismissContinuePrompt() { _continuePrompt.value = null }

    private suspend fun refreshRoutineLastCompleted() {
        val exercisesSnapshot = allExercises
        val routinesSnapshot = _routines.value
        val routineExercisesSnapshot = _routineExercisesById.value
        val sessionsSnapshot = latestSessions
        val setLogsSnapshot = latestSetLogs
        _routineLastCompleted.value = withContext(Dispatchers.Default) {
            val exercisesById = exercisesSnapshot.associateBy { it.id }
            // Per program: a freeform session is compared only with routines it could have been recommended
            // alongside, otherwise another program's near-identical routine would steal the credit.
            val inferred = routinesSnapshot.groupBy { it.programId to it.tier }.values.flatMap { group ->
                val steps = routineExercisesSnapshot.filterKeys { id -> group.any { it.id == id } }
                inferredRoutineLastDone(sessionsSnapshot, setLogsSnapshot, steps, exercisesById).entries
            }.associate { it.key to it.value }
            (routineLastCompletedDates(setLogsSnapshot.mapTo(hashSetOf()) { it.sessionId }.let { logged -> sessionsSnapshot.filter { it.id in logged } }).entries + inferred.entries)
                .groupBy({ it.key }, { it.value })
                .mapValues { (_, dates) -> dates.max() }
        }
    }

    fun endActiveSession() {
        val current = _sessionState.value
        if (current !is SessionUiState.Active) return
        clearActiveTimer()
        dismissRest()
        viewModelScope.launch {
            val endedAt = System.currentTimeMillis()
            latestSessions = if (repository.endOrDiscardSession(current.sessionId, endedAt)) {
                latestSessions.filterNot { it.id == current.sessionId }
            } else {
                latestSessions.map { if (it.id == current.sessionId) it.copy(endEpochMillis = endedAt) else it }
            }
            refreshLandingSummary(allExercises, latestSetLogs, latestSessions)
            _sessionExerciseIds.value = emptySet()
            _sessionState.value = SessionUiState.NoActiveSession
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
        }
    }

    private var lastSetLoggedAtMillis = 0L

    /** True for a second tap landing right after a logged set, so a double tap cannot log the set twice. */
    private fun isDoubleTap(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastSetLoggedAtMillis < DOUBLE_TAP_WINDOW_MILLIS) return true
        lastSetLoggedAtMillis = now
        return false
    }

    fun logSet(
        exerciseId: Long,
        weightKg: Double,
        reps: Int,
        targetReps: Int,
        isWarmup: Boolean = false,
        addedWeightKg: Double? = null,
        rpe: Int? = null,
        targetProvenance: TargetProvenance = TargetProvenance.UNKNOWN,
    ) {
        val sessionId = (_sessionState.value as? SessionUiState.Active)?.sessionId ?: return
        if (isDoubleTap()) return
        val exercise = allExercises.firstOrNull { it.id == exerciseId }
        if (exercise != null) {
            try {
                preferenceLearner.recordInteraction(ExerciseCategory.valueOf(exercise.category))
            } catch (_: IllegalArgumentException) {}
        }
        viewModelScope.launch {
            val note = _draftSetNotes.value[exerciseId]
            // Left/right exercises: the first side of a pair does not start the rest; the second one does.
            val side = if (!isWarmup && exerciseId in _bothSidesExerciseIds.value) _nextSide.value[exerciseId] ?: com.lsing.timego.domain.Side.LEFT else null
            var startRestNow = true
            if (side != null) {
                val step = com.lsing.timego.domain.stepSidePair(pendingSide[exerciseId], side)
                if (step.pending == null) pendingSide.remove(exerciseId) else pendingSide[exerciseId] = step.pending
                startRestNow = step.startRest
                _nextSide.value = _nextSide.value + (exerciseId to com.lsing.timego.domain.Side.other(side))
            }
            val targetDotIndex = if (isWarmup) null else _activeSessionSetsByExercise.value[exerciseId].orEmpty().count { !it.isWarmup }
            val setId = repository.logSet(sessionId, exerciseId, weightKg, reps, targetReps, isWarmup, addedWeightKg, rpe, targetProvenance.name, note, side)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
            _draftSetNotes.value = _draftSetNotes.value - exerciseId
            emitSetLoggedPulse(exerciseId, targetDotIndex)
            // A warmup set means the rest is over and the next effort has started; do not leave the old timer counting.
            if (isWarmup) dismissRest() else if (startRestNow) startRest(exerciseId, rpe, justLoggedSetId = setId)
            if (shouldPromptForEffort(isWarmup, rpe, _rpeEntryMode.value)) _rpePromptSetId.value = setId
        }
    }

    fun logCardioSet(exerciseId: Long, durationMinutes: Double, distanceKm: Double?) {
        val sessionId = (_sessionState.value as? SessionUiState.Active)?.sessionId ?: return
        if (isDoubleTap()) return
        preferenceLearner.recordInteraction(ExerciseCategory.CARDIO)
        viewModelScope.launch {
            val targetDotIndex = _activeSessionSetsByExercise.value[exerciseId].orEmpty().size
            repository.logCardioSet(sessionId, exerciseId, durationMinutes, distanceKm)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
            emitSetLoggedPulse(exerciseId, targetDotIndex)
            dismissRest()
        }
    }

    fun logHoldSet(
        exerciseId: Long,
        durationSeconds: Int,
        targetDurationSeconds: Int,
        isWarmup: Boolean = false,
        targetProvenance: TargetProvenance = TargetProvenance.UNKNOWN,
    ) {
        val sessionId = (_sessionState.value as? SessionUiState.Active)?.sessionId ?: return
        viewModelScope.launch {
            val targetDotIndex = if (isWarmup) null else _activeSessionSetsByExercise.value[exerciseId].orEmpty().count { !it.isWarmup }
            val modifier = if (isWarmup) null else _holdModifiers.value[exerciseId]
            val setId = repository.logHoldSet(sessionId, exerciseId, durationSeconds, targetDurationSeconds, isWarmup, targetProvenance.name, modifier?.kind, modifier?.value)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
            emitSetLoggedPulse(exerciseId, targetDotIndex)
            if (!isWarmup) startRest(exerciseId, justLoggedSetId = setId) else dismissRest()
        }
    }

    fun toggleCombinedEntry(exerciseId: Long) {
        viewModelScope.launch { settingsRepository.toggleCombinedEntry(exerciseId) }
    }

    fun setWeightStep(exerciseId: Long, stepKg: Double) {
        viewModelScope.launch { settingsRepository.setWeightStep(exerciseId, stepKg) }
    }

    fun toggleBothSides(exerciseId: Long) {
        viewModelScope.launch { settingsRepository.toggleBothSides(exerciseId) }
    }

    fun toggleFavoriteExercise(exerciseId: Long) {
        viewModelScope.launch { settingsRepository.toggleFavoriteExercise(exerciseId) }
    }

    /** Routine prescription when present, else the standalone starting-rule prescription for ad hoc
     *  and freeform exercises — matching [LogScreen] and [refreshSuggestions]. */
    private fun prescriptionFor(exerciseId: Long): com.lsing.timego.data.Prescription? {
        val exercise = allExercises.firstOrNull { it.id == exerciseId } ?: return null
        return activePrescriptions.value[exercise.name]
            ?: com.lsing.timego.domain.prescribeStandalone(exercise, currentTrainingProfile)
    }

    private fun currentRoutineOrder(): List<Long> {
        val routineId = _selectedRoutineId.value ?: return emptyList()
        val routineIds = _routineExercisesById.value[routineId]?.map { it.id }.orEmpty()
        return com.lsing.timego.domain.effectiveRoutineOrder(routineIds, _sessionSwaps.value)
    }

    /** Starts the rest countdown after a working set: the active program's prescribed rest when there is
     *  one, else the user's default. A default of 0 turns the timer off entirely. */
    private fun startRest(exerciseId: Long, lastRpe: Int? = null, justLoggedSetId: Long? = null) {
        if (_restDefaultSeconds.value <= 0) return
        val order = currentRoutineOrder()
        val shouldStart = com.lsing.timego.domain.shouldStartRestAfterSet(
            routineOrder = order,
            exerciseId = exerciseId,
            doneSets = { id ->
                com.lsing.timego.domain.workingSetCountAfterLog(
                    _activeSessionSetsByExercise.value[id].orEmpty(),
                    justLoggedSetId = if (id == exerciseId) justLoggedSetId else null,
                )
            },
            prescribedSets = { id -> prescriptionFor(id)?.sets },
        )
        if (!shouldStart) {
            dismissRest()
            return
        }
        val seconds = com.lsing.timego.domain.readinessRestSeconds(
            com.lsing.timego.domain.restSecondsFor(prescriptionFor(exerciseId), _restDefaultSeconds.value, _restAdaptive.value, lastRpe),
            effectiveReadiness(),
        )
        restExerciseId = exerciseId
        setRest(
            com.lsing.timego.domain.RestTimerState(System.currentTimeMillis(), seconds),
            justLoggedExerciseId = if (justLoggedSetId != null) exerciseId else null,
            justLoggedSetId = justLoggedSetId,
        )
    }

    private fun setRest(
        state: com.lsing.timego.domain.RestTimerState?,
        justLoggedExerciseId: Long? = null,
        justLoggedSetId: Long? = null,
        fallbackExerciseName: String? = null,
        fallbackSetLabel: String? = null,
    ) {
        val app = getApplication<Application>()
        restAlertJob?.cancel()
        restHeadsUpJob?.cancel()
        if (state == null) {
            RestTimerPrefs.clear(app)
            RestAlert.cancelAll(app)
            restExerciseId = null
            _rpePromptSetId.value = null
            _restTimer.value = null
            com.lsing.timego.widget.TimeGoWidgets.refreshRestWidgets(app)
            return
        }

        val doneSetsFor: (Long) -> Int = { id ->
            com.lsing.timego.domain.workingSetCountAfterLog(
                _activeSessionSetsByExercise.value[id].orEmpty(),
                justLoggedSetId = if (id == justLoggedExerciseId) justLoggedSetId else null,
            )
        }
        val namesById = allExercises.associate { it.id to it.name }
        val order = currentRoutineOrder()
        val display = com.lsing.timego.domain.resolveRestDisplay(
            routineOrder = order,
            restedExerciseId = restExerciseId,
            namesById = namesById,
            doneSets = doneSetsFor,
            prescribedSets = { id -> prescriptionFor(id)?.sets },
            fallbackExerciseName = fallbackExerciseName,
            fallbackSetLabel = fallbackSetLabel,
        )
        val targetExerciseId = display.targetExerciseId
        val exerciseName = display.exerciseName
        val setLabel = display.setLabel

        val headsUpSeconds = _restHeadsUpSeconds.value
        _restTimer.value = state
        RestTimerPrefs.write(app, state, targetExerciseId, exerciseName, setLabel, headsUpSeconds)

        val endAt = with(com.lsing.timego.domain.RestTimerState::class) { state.startedAtMillis + state.totalSeconds * 1000L }
        val remainingMillis = endAt - System.currentTimeMillis()
        if (remainingMillis > 0L) {
            RestAlert.schedule(app, state, exerciseName, setLabel, headsUpSeconds)
            scheduleInAppRestJobs(app, state, headsUpSeconds)
        } else {
            RestAlert.cancelAll(app)
            if (RestAlert.claimAndDeliverFinished(app, endAt) && lastAdvancedEndAtMillis != endAt) {
                lastAdvancedEndAtMillis = endAt
                emitAdvanceAfterRest(userInitiated = false)
            }
        }
        com.lsing.timego.widget.TimeGoWidgets.refreshRestWidgets(app)
    }

    private fun scheduleInAppRestJobs(
        app: Application,
        state: com.lsing.timego.domain.RestTimerState,
        headsUpSeconds: Int,
    ) {
        val now = System.currentTimeMillis()
        val endAt = state.startedAtMillis + state.totalSeconds * 1000L
        restAlertJob?.cancel()
        restHeadsUpJob?.cancel()
        if (endAt > now) {
            com.lsing.timego.domain.headsUpAtMillis(state, headsUpSeconds, now)?.let { headsUp ->
                restHeadsUpJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(headsUp.triggerAtMillis - now)
                    RestAlert.claimAndDeliverHeadsUp(app, endAt, headsUp.triggerAtMillis, headsUp.leadSeconds)
                }
            }
            restAlertJob = viewModelScope.launch {
                kotlinx.coroutines.delay(endAt - now)
                if (RestAlert.claimAndDeliverFinished(app, endAt) && lastAdvancedEndAtMillis != endAt) {
                    lastAdvancedEndAtMillis = endAt
                    emitAdvanceAfterRest(userInitiated = false)
                }
            }
        }
    }

    /** Keeps in-app rest UI synced when notification-shade or widget +15s / Skip / Done fires while alive. */
    private fun syncRestFromPrefs() {
        val app = getApplication<Application>()
        val saved = RestTimerPrefs.read(app)
        if (saved == null) {
            if (_restTimer.value != null) {
                restAlertJob?.cancel()
                restHeadsUpJob?.cancel()
                restExerciseId = null
                _rpePromptSetId.value = null
                _restTimer.value = null
            }
            return
        }
        if (saved.state != _restTimer.value) {
            restExerciseId = saved.exerciseId
            _restTimer.value = saved.state
            scheduleInAppRestJobs(app, saved.state, saved.headsUpSeconds)
        }
    }

    /** Syncs rest state when returning to the app (clears finished notifications and picks up lock-screen/widget +15s or Skip). */
    fun onAppForegrounded() {
        val app = getApplication<Application>()
        com.lsing.timego.widget.TimeGoWidgets.refreshAll(app)
        RestAlert.cancelFinishedNotification(app)
        val saved = RestTimerPrefs.read(app)
        if (saved == null) {
            if (_restTimer.value != null) {
                restAlertJob?.cancel()
                restHeadsUpJob?.cancel()
                restExerciseId = null
                _rpePromptSetId.value = null
                _restTimer.value = null
            }
            return
        }
        val now = System.currentTimeMillis()
        val endAt = saved.state.startedAtMillis + saved.state.totalSeconds * 1000L
        if (com.lsing.timego.domain.isRestTooStaleToRestore(endAt, now)) {
            dismissRest()
            return
        }
        if (saved.state != _restTimer.value) {
            restExerciseId = saved.exerciseId
            _restTimer.value = saved.state
        }
        if (endAt > now) {
            scheduleInAppRestJobs(app, saved.state, saved.headsUpSeconds)
        } else if (saved.alertedEndAt != endAt) {
            if (RestAlert.claimAndDeliverFinished(app, endAt) && lastAdvancedEndAtMillis != endAt) {
                lastAdvancedEndAtMillis = endAt
                emitAdvanceAfterRest(userInitiated = false)
            }
        } else {
            RestAlert.cancelOngoingNotification(app)
            if (lastAdvancedEndAtMillis != endAt) {
                lastAdvancedEndAtMillis = endAt
                emitAdvanceAfterRest(userInitiated = false)
            }
        }
    }

    /** Rest is over (ran out, Done or Skip): tell the Log screen which routine exercise to open next.
     *  Silent for freeform sessions, where there is no order to follow. */
    private fun emitAdvanceAfterRest(userInitiated: Boolean) {
        val restedId = restExerciseId ?: return
        val order = currentRoutineOrder()
        if (order.isEmpty()) return
        val next = com.lsing.timego.domain.nextExerciseAfterRest(
            orderedIds = order,
            restedId = restedId,
            doneSets = { id -> _activeSessionSetsByExercise.value[id].orEmpty().count { !it.isWarmup } },
            prescribedSets = { id -> prescriptionFor(id)?.sets },
        ) ?: return
        _advanceToExercise.tryEmit(AdvanceRequest(next, userInitiated))
    }

    /** Skip/Done on the rest bar: end the rest and advance. */
    fun finishRest() {
        emitAdvanceAfterRest(userInitiated = true)
        dismissRest()
    }

    fun adjustRest(deltaSeconds: Int) {
        val current = _restTimer.value ?: return
        val updated = current.extendedBy(deltaSeconds, System.currentTimeMillis())
        if (updated == current) return
        val saved = RestTimerPrefs.read(getApplication())
        setRest(updated, fallbackExerciseName = saved?.exerciseName, fallbackSetLabel = saved?.setLabel)
    }

    fun dismissRest() = setRest(null)

    override fun onCleared() {
        if (restPrefsRegistered) {
            RestTimerPrefs.unregisterListener(getApplication(), restPrefsListener)
        }
        super.onCleared()
    }

    /** Closes the "reps left" prompt without recording an effort. */
    fun dismissRpePrompt() { _rpePromptSetId.value = null }

    /** Records how hard the set just logged was (RPE 1 to 10) and re-fits the rest to it. */
    fun rateLastSet(rpe: Int) {
        val setId = _rpePromptSetId.value ?: return
        _rpePromptSetId.value = null
        viewModelScope.launch { repository.setSetRpe(setId, rpe) }
        val current = _restTimer.value ?: return
        val prescription = restExerciseId?.let(::prescriptionFor)
        val seconds = com.lsing.timego.domain.readinessRestSeconds(
            com.lsing.timego.domain.restSecondsFor(prescription, _restDefaultSeconds.value, _restAdaptive.value, rpe),
            effectiveReadiness(),
        )
        val saved = RestTimerPrefs.read(getApplication())
        setRest(
            current.copy(totalSeconds = seconds),
            fallbackExerciseName = saved?.exerciseName,
            fallbackSetLabel = saved?.setLabel,
        )
    }

    private fun emitSetLoggedPulse(exerciseId: Long, targetDotIndex: Int? = null) {
        nextPulseEventId += 1
        _setLoggedPulse.value = SetLoggedPulse(exerciseId, nextPulseEventId, targetDotIndex)
    }

    /** [exerciseSets] must be the raw (unreduced) set list for this exercise -- repRangeAtWeight
     *  needs every set at a given weight, not sessionHistory's one-representative-set-per-session
     *  reduction. Null when there's no working weight yet (sessionHistory empty) or not enough
     *  history at that weight -- both cases correctly fall back to today's behavior in the
     *  suggester. */
    private fun repRangeFor(exerciseSets: List<com.lsing.timego.data.SetLog>, sessionHistory: List<com.lsing.timego.data.SetLog>): RepRange? =
        sessionHistory.lastOrNull()?.let { repRangeAtWeight(exerciseSets, it.weightKg) }

    /** Null for calisthenics: their stored weight is bodyweight + added k, which has no plate
     *  granularity to round to. Everything else uses its own step, see weightStepKg. */
    private fun weightIncrementFor(exercise: Exercise): Double? =
        if (exercise.category == ExerciseCategory.CALISTHENICS.name) null
        else com.lsing.timego.domain.weightStepKg(exercise.name, exercise.id in _combinedEntryExerciseIds.value, _weightSteps.value[exercise.id])

    fun addCustomExercise(name: String, muscleGroups: List<String>, category: String) {
        viewModelScope.launch {
            repository.addCustomExercise(name, muscleGroups, category)
        }
    }

    fun startTimer(exerciseId: Long) {
        val timer = ActiveTimer(exerciseId, System.currentTimeMillis())
        _activeTimer.value = timer
        savedStateHandle[ACTIVE_TIMER_EXERCISE_KEY] = timer.exerciseId
        savedStateHandle[ACTIVE_TIMER_STARTED_KEY] = timer.startedAtEpochMillis
    }

    fun clearActiveTimer(exerciseId: Long? = null) {
        if (exerciseId != null && _activeTimer.value?.exerciseId != exerciseId) return
        _activeTimer.value = null
        savedStateHandle.remove<Long>(ACTIVE_TIMER_EXERCISE_KEY)
        savedStateHandle.remove<Long>(ACTIVE_TIMER_STARTED_KEY)
    }
}

private const val ACTIVE_TIMER_EXERCISE_KEY = "timego.activeTimer.exerciseId"
private const val ACTIVE_TIMER_STARTED_KEY = "timego.activeTimer.startedAtEpochMillis"

/** Working sets a session of this length typically holds (real logs average about 15 in a 60+ minute plan). */
private fun plannedWeeklyTargetFor(profile: TrainingProfile): Double = plannedWeeklyTargetSets(
    daysPerWeek = profile.trainingDaysPerWeek,
    setsPerSession = when (profile.sessionDuration) {
        com.lsing.timego.profile.SessionDurationRange.MINUTES_15_TO_30 -> 6
        com.lsing.timego.profile.SessionDurationRange.MINUTES_30_TO_45 -> 10
        com.lsing.timego.profile.SessionDurationRange.MINUTES_45_TO_60 -> 14
        com.lsing.timego.profile.SessionDurationRange.MINUTES_60_PLUS -> 18
        null -> null
    },
)

/** The after-set effort prompt is independent of the rest timer (rest can be off or deferred), so it depends only on the set and the setting. */
internal fun shouldPromptForEffort(isWarmup: Boolean, rpe: Int?, mode: com.lsing.timego.data.RpeEntryMode): Boolean =
    !isWarmup && rpe == null && mode == com.lsing.timego.data.RpeEntryMode.AFTER_SET
