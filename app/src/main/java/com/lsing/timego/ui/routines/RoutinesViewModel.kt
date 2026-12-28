package com.lsing.timego.ui.routines

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lsing.timego.data.BackupManager
import com.lsing.timego.data.backupMessage
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.RestoreSummary
import com.lsing.timego.data.Routine
import com.lsing.timego.data.SettingsRepository
import com.lsing.timego.data.TimeGoDatabase
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.data.WorkoutRepository
import com.lsing.timego.domain.MuscleTrainingRhythm
import com.lsing.timego.domain.exerciseUsageFrequency
import com.lsing.timego.domain.exercisesRankedByFrequency
import com.lsing.timego.domain.lastMeaningfullyTrainedDatesByMuscleGroup
import com.lsing.timego.domain.muscleTrainingRhythms
import com.lsing.timego.domain.untrainedMuscleGroups
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One closed past session, for the Routines page's deletable session-history list. Deliberately
 *  excludes the active session (endEpochMillis == null) -- see [WorkoutRepository.deleteSession]'s
 *  doc comment for why deleting an in-progress session isn't a supported case. */
@androidx.compose.runtime.Immutable
data class SessionHistoryEntry(val id: Long, val date: LocalDate, val setCount: Int)

/** Outcome of the last export/restore action, shown once as a dialog then cleared. [message] is
 *  a plain, user-readable summary; [isError] only styles the dialog, it doesn't change what's
 *  already been safely written -- export/restore either fully succeed or make no live change. */
data class BackupResult(val message: String, val isError: Boolean)

class RoutinesViewModel(application: Application) : AndroidViewModel(application) {
    private val database = TimeGoDatabase.getInstance(application)
    private val repository = WorkoutRepository(database)
    private val settingsRepository = SettingsRepository(application)
    private val backupManager = BackupManager(application, database)

    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    private val _routineExercisesById = MutableStateFlow<Map<Long, List<Exercise>>>(emptyMap())
    val routineExercisesById: StateFlow<Map<Long, List<Exercise>>> = _routineExercisesById.asStateFlow()

    /** routineId to (exerciseId to note) for routine exercises that have a note. */
    private val _routineNotesById = MutableStateFlow<Map<Long, Map<Long, String>>>(emptyMap())
    val routineNotesById: StateFlow<Map<Long, Map<Long, String>>> = _routineNotesById.asStateFlow()

    private val _exercises = MutableStateFlow<List<Exercise>>(emptyList())
    val exercises: StateFlow<List<Exercise>> = _exercises.asStateFlow()

    private val _untrainedGroups = MutableStateFlow<List<MuscleTrainingRhythm>>(emptyList())
    val untrainedGroups: StateFlow<List<MuscleTrainingRhythm>> = _untrainedGroups.asStateFlow()

    private val _themeMode = MutableStateFlow(com.lsing.timego.data.ThemeMode.DARK)
    val themeMode: StateFlow<com.lsing.timego.data.ThemeMode> = _themeMode.asStateFlow()

    private val _readinessTapEnabled = MutableStateFlow(false)
    val readinessTapEnabled: StateFlow<Boolean> = _readinessTapEnabled.asStateFlow()
    private val _restAdaptive = MutableStateFlow(true)
    val restAdaptive: StateFlow<Boolean> = _restAdaptive.asStateFlow()

    private val _rpeEntryMode = MutableStateFlow(com.lsing.timego.data.RpeEntryMode.AFTER_SET)
    val rpeEntryMode: StateFlow<com.lsing.timego.data.RpeEntryMode> = _rpeEntryMode.asStateFlow()

    private val _restTimerSeconds = MutableStateFlow(SettingsRepository.DEFAULT_REST_TIMER_SECONDS)
    val restTimerSeconds: StateFlow<Int> = _restTimerSeconds.asStateFlow()

    private val _restHeadsUpSeconds = MutableStateFlow(SettingsRepository.DEFAULT_REST_HEADS_UP_SECONDS)
    val restHeadsUpSeconds: StateFlow<Int> = _restHeadsUpSeconds.asStateFlow()

    private val _holdDelaySeconds = MutableStateFlow(SettingsRepository.DEFAULT_HOLD_DELAY_SECONDS)
    val holdDelaySeconds: StateFlow<Int> = _holdDelaySeconds.asStateFlow()

    private val _trainingLean = MutableStateFlow(TrainingLean.BALANCED)
    val trainingLean: StateFlow<TrainingLean> = _trainingLean.asStateFlow()

    private val _sessionHistory = MutableStateFlow<List<SessionHistoryEntry>>(emptyList())
    val sessionHistory: StateFlow<List<SessionHistoryEntry>> = _sessionHistory.asStateFlow()

    private val _backupResult = MutableStateFlow<BackupResult?>(null)
    val backupResult: StateFlow<BackupResult?> = _backupResult.asStateFlow()

    private val _isHydrated = MutableStateFlow(false)
    val isHydrated: StateFlow<Boolean> = _isHydrated.asStateFlow()

    suspend fun clearLocalWorkoutData() {
        repository.clearLocalWorkoutData()
        com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
    }

    init {
        viewModelScope.launch {
            // RoutinesViewModel is activity-scoped, so it survives after its tab leaves
            // composition. Stop every reactive input when its always-collected screen state has
            // no STARTED subscriber; returning to the tab immediately receives fresh Flow values.
            _routines.subscriptionCount
                .map { count -> count > 0 }
                .distinctUntilChanged()
                .collectLatest { screenStarted ->
                    if (!screenStarted) return@collectLatest
                    coroutineScope {
                        launch {
                            combine(
                                repository.routines,
                                repository.routineExercises,
                                repository.exercises,
                                repository.setLogs,
                                repository.sessions,
                            ) { routines, routineExercises, exercises, setLogs, sessions ->
                                withContext(Dispatchers.Default) {
                                    val exercisesById = exercises.associateBy { it.id }
                                    val routineLinksById = routineExercises.groupBy { it.routineId }

                                    _routines.value = routines
                                    _routineNotesById.value = routineExercises.filter { !it.note.isNullOrBlank() }
                                        .groupBy { it.routineId }
                                        .mapValues { (_, links) -> links.associate { it.exerciseId to it.note!! } }
                                    _routineExercisesById.value = routines.associate { routine ->
                                        routine.id to routineLinksById[routine.id].orEmpty()
                                            .mapNotNull { exercisesById[it.exerciseId] }
                                    }
                                    _exercises.value = exercisesRankedByFrequency(
                                        exercises,
                                        exerciseUsageFrequency(setLogs, exercisesById),
                                    )
                                    refreshUntrainedGroups(exercisesById, setLogs, sessions)

                                    val countsBySession = setLogs.groupingBy { it.sessionId }.eachCount()
                                    _sessionHistory.value = sessions
                                        .filter { it.endEpochMillis != null }
                                        .sortedByDescending { it.endEpochMillis }
                                        .map { SessionHistoryEntry(it.id, it.date, countsBySession[it.id] ?: 0) }
                                    _isHydrated.value = true
                                }
                            }.collect {}
                        }
                        launch {
                            settingsRepository.holdDelaySeconds.collect { _holdDelaySeconds.value = it }
                        }
                        launch {
                            settingsRepository.restTimerSeconds.collect { _restTimerSeconds.value = it }
                        }
                        launch {
                            settingsRepository.restHeadsUpSeconds.collect { _restHeadsUpSeconds.value = it }
                        }
                        launch {
                            settingsRepository.restAdaptive.collect { _restAdaptive.value = it }
                        }
                        launch {
                            settingsRepository.readinessTapEnabled.collect { _readinessTapEnabled.value = it }
                        }
                        launch {
                            settingsRepository.themeMode.collect { _themeMode.value = it }
                        }
                        launch {
                            settingsRepository.rpeEntryMode.collect { _rpeEntryMode.value = it }
                        }
                        launch {
                            settingsRepository.trainingLean.collect { _trainingLean.value = it }
                        }
                    }
                }
        }
    }

    fun setThemeMode(mode: com.lsing.timego.data.ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setRpeEntryMode(mode: com.lsing.timego.data.RpeEntryMode) {
        viewModelScope.launch { settingsRepository.setRpeEntryMode(mode) }
    }

    fun setReadinessTapEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReadinessTapEnabled(enabled) }
    }

    fun setRestAdaptive(adaptive: Boolean) {
        viewModelScope.launch { settingsRepository.setRestAdaptive(adaptive) }
    }

    val activeProgramId: StateFlow<String?> = settingsRepository.activeProgramId
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), null)

    val blockStartEpochDay: StateFlow<Long?> = settingsRepository.blockStartEpochDay
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null)
    val blockLengthWeeks: StateFlow<Int> = settingsRepository.blockLengthWeeks
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, SettingsRepository.DEFAULT_BLOCK_WEEKS)

    fun startNewBlock() {
        viewModelScope.launch {
            settingsRepository.startNewBlock(java.time.LocalDate.now().toEpochDay())
            com.lsing.timego.data.BlockRotation.reschedule(getApplication())
        }
    }

    fun setBlockLengthWeeks(weeks: Int) {
        viewModelScope.launch {
            settingsRepository.setBlockLengthWeeks(weeks)
            com.lsing.timego.data.BlockRotation.reschedule(getApplication())
        }
    }

    val lastRotation: StateFlow<List<com.lsing.timego.domain.RotationSwap>> = settingsRepository.lastRotation
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    val prescriptionSources: StateFlow<List<com.lsing.timego.domain.PrescriptionSource>> = settingsRepository.prescriptionSources
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    /** After permanent swaps in [routineId] (replaced id to new id), the new exercises keep the replaced ones' sets and reps. */
    fun carryPrescriptions(routineId: Long, swaps: List<Pair<Long, Long>>) {
        if (swaps.isEmpty()) return
        viewModelScope.launch {
            val names = exercises.value.associate { it.id to it.name }
            val sources = swaps.fold(settingsRepository.prescriptionSources.first()) { acc, (fromId, toId) ->
                com.lsing.timego.domain.carrySource(
                    existing = acc,
                    routineId = routineId,
                    fromId = fromId,
                    fromName = names[fromId].orEmpty(),
                    toId = toId,
                    hasPrescription = { it in com.lsing.timego.data.RIR_PROGRAM_PRESCRIPTIONS },
                    toName = names[toId],
                )
            }
            settingsRepository.savePrescriptionSources(sources)
        }
    }

    /** Applies a reviewed rotation in one go and remembers it so it can be undone. */
    fun applyRotation(swaps: List<com.lsing.timego.domain.RotationSwap>) {
        if (swaps.isEmpty()) return
        viewModelScope.launch {
            swaps.forEach { repository.replaceRoutineExercise(it.routineId, it.fromId, it.toId) }
            swaps.groupBy { it.routineId }.forEach { (routineId, group) -> carryPrescriptions(routineId, group.map { it.fromId to it.toId }) }
            settingsRepository.saveLastRotation(swaps)
        }
    }

    /** Puts the previous accessories back and forgets the record. */
    fun restoreLastRotation() {
        viewModelScope.launch {
            lastRotation.value.forEach { swap -> swap.reversed().let { repository.replaceRoutineExercise(it.routineId, it.fromId, it.toId) } }
            lastRotation.value.groupBy { it.routineId }.forEach { (routineId, group) -> carryPrescriptions(routineId, group.map { it.toId to it.fromId }) }
            settingsRepository.saveLastRotation(emptyList())
        }
    }

    fun setRestTimerSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setRestTimerSeconds(seconds.coerceIn(0, 600)) }
    }

    fun setRestHeadsUpSeconds(seconds: Int) {
        val allowed = if (seconds in setOf(0, 5, 10, 15)) seconds else SettingsRepository.DEFAULT_REST_HEADS_UP_SECONDS
        viewModelScope.launch { settingsRepository.setRestHeadsUpSeconds(allowed) }
    }

    fun setHoldDelaySeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setHoldDelaySeconds(seconds.coerceIn(0, 30)) }
    }

    fun setTrainingLean(lean: TrainingLean) {
        viewModelScope.launch { settingsRepository.setTrainingLean(lean) }
    }

    private fun refreshUntrainedGroups(
        exercisesById: Map<Long, Exercise>,
        setLogs: List<com.lsing.timego.data.SetLog>,
        sessions: List<com.lsing.timego.data.WorkoutSession>,
    ) {
        val sessionDateById = sessions.associate { it.id to it.date }
        val lastTrained = lastMeaningfullyTrainedDatesByMuscleGroup(setLogs, exercisesById, sessionDateById)
        val allGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }.map { it.name }
        val today = LocalDate.now()
        val staleGroups = untrainedMuscleGroups(allGroups, lastTrained, today)
        _untrainedGroups.value = muscleTrainingRhythms(
            groups = staleGroups,
            setLogs = setLogs,
            exercisesById = exercisesById,
            sessionDateById = sessionDateById,
            today = today,
            lastWorkedByGroup = lastTrained,
        )
    }

    fun createRoutine(name: String, exerciseIds: List<Long>, daysOfWeek: List<String>, notes: Map<Long, String> = emptyMap()) {
        viewModelScope.launch { repository.createRoutine(name, exerciseIds, daysOfWeek, notes) }
    }

    fun updateRoutine(routineId: Long, name: String, exerciseIds: List<Long>, daysOfWeek: List<String>, notes: Map<Long, String>? = null) {
        viewModelScope.launch { repository.updateRoutine(routineId, name, exerciseIds, daysOfWeek, notes) }
    }

    fun resetSeededRoutine(routineId: Long) {
        viewModelScope.launch { repository.resetSeededRoutine(routineId) }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch { repository.deleteRoutine(routineId) }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
        }
    }

    fun exportBackup(destination: Uri) {
        viewModelScope.launch {
            backupManager.export(destination).fold(
                onSuccess = { _backupResult.value = BackupResult("Backup saved.", isError = false) },
                onFailure = { e -> _backupResult.value = BackupResult(e.backupMessage("Backup could not be saved. Check the location and try again."), isError = true) },
            )
        }
    }

    fun restoreBackup(source: Uri) {
        viewModelScope.launch {
            backupManager.restore(source).fold(
                onSuccess = { summary ->
                    _backupResult.value = BackupResult(summary.toMessage(), isError = false)
                    com.lsing.timego.widget.TimeGoWidgets.refreshAll(getApplication())
                },
                onFailure = { e -> _backupResult.value = BackupResult(e.backupMessage("That file could not be restored. Pick a backup made by TimeGo."), isError = true) },
            )
        }
    }

    fun clearBackupResult() {
        _backupResult.value = null
    }

    private fun RestoreSummary.toMessage(): String {
        val parts = mutableListOf(
            "Imported $importedSessions session${if (importedSessions == 1) "" else "s"} ($importedSets sets)",
        )
        if (skippedSessions > 0) parts += "$skippedSessions session${if (skippedSessions == 1) "" else "s"} already present, skipped"
        if (importedRoutines > 0) parts += "$importedRoutines routine${if (importedRoutines == 1) "" else "s"} imported"
        if (skippedRoutines > 0) parts += "$skippedRoutines routine${if (skippedRoutines == 1) "" else "s"} already present, skipped"
        if (importedBodyMetrics > 0) parts += "$importedBodyMetrics body metric${if (importedBodyMetrics == 1) "" else "s"} imported"
        if (skippedBodyMetrics > 0) parts += "$skippedBodyMetrics body metric${if (skippedBodyMetrics == 1) "" else "s"} already present, skipped"
        if (skippedSetsUnknownExercise > 0) parts += "$skippedSetsUnknownExercise set${if (skippedSetsUnknownExercise == 1) "" else "s"} skipped (exercise not found)"
        return parts.joinToString(". ") + "."
    }
}
