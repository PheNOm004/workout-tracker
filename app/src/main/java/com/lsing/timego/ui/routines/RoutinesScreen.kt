package com.lsing.timego.ui.routines

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import com.lsing.timego.ui.theme.LedgerFigureValue
import com.lsing.timego.ui.common.exerciseDisplayRegion
import com.lsing.timego.ui.common.regionColor
import com.lsing.timego.ui.common.RegionChipRow
import com.lsing.timego.ui.common.InfoChip
import androidx.compose.foundation.layout.PaddingValues
import com.lsing.timego.ui.common.LocalDockHeight
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.lsing.timego.ui.common.ExpandableCard
import com.lsing.timego.ui.common.ExpandableHeader
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material.icons.outlined.Settings
import com.lsing.timego.ui.common.TimeGoDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lsing.timego.data.TIMEGO_BACKUP_MIME_TYPE
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.TimeGoDatabase
import com.lsing.timego.data.guidance.CatalogueRepository
import com.lsing.timego.ui.common.SectionHeader
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.RoutineCardSkeleton
import com.lsing.timego.ui.common.formatEnumLabel
import com.lsing.timego.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.lsing.timego.ui.onboarding.OnboardingScreen
import com.lsing.timego.ui.onboarding.OnboardingViewModel
import androidx.compose.ui.platform.LocalContext
import com.lsing.timego.account.AccountViewModel
import com.lsing.timego.account.FirebaseAuthRepository
import com.lsing.timego.ui.account.AccountScreen
import com.lsing.timego.account.AuthState
import com.lsing.timego.report.ReportViewModel
import com.lsing.timego.ui.report.ReportSettingsScreen
import com.lsing.timego.sync.CloudBackupViewModel
import com.lsing.timego.ui.account.CloudBackupScreen
import com.lsing.timego.ui.exercise.ExerciseDetailSheet
import com.lsing.timego.ui.exercise.buildExerciseDetail

private val SESSION_HISTORY_DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMM yyyy")

private data class PendingRestore(val uri: Uri, val displayName: String?)

internal fun extractBackupFileName(rawSegment: String?): String? =
    rawSegment
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.substringAfterLast('/')
        ?.substringAfterLast(':')
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

private fun resolveBackupDisplayName(context: Context, uri: Uri): String? {
    val queried = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    return queried ?: extractBackupFileName(uri.lastPathSegment)
}

@Composable
fun RoutinesScreen(viewModel: RoutinesViewModel = viewModel()) {
    val isHydrated by viewModel.isHydrated.collectAsStateWithLifecycle()
    val routines = viewModel.routines.collectAsStateWithLifecycle().value
    val routineExercisesById by viewModel.routineExercisesById.collectAsStateWithLifecycle()
    val routineNotesById by viewModel.routineNotesById.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val blockStartEpochDay by viewModel.blockStartEpochDay.collectAsStateWithLifecycle()
    val blockLengthWeeks by viewModel.blockLengthWeeks.collectAsStateWithLifecycle()
    var showRotation by rememberSaveable { mutableStateOf(false) }
    val lastRotation by viewModel.lastRotation.collectAsStateWithLifecycle()
    val prescriptionSources by viewModel.prescriptionSources.collectAsStateWithLifecycle()
    val activeProgramId by viewModel.activeProgramId.collectAsStateWithLifecycle()
    val untrainedGroups by viewModel.untrainedGroups.collectAsStateWithLifecycle()
    val holdDelaySeconds by viewModel.holdDelaySeconds.collectAsStateWithLifecycle()
    val restTimerSeconds by viewModel.restTimerSeconds.collectAsStateWithLifecycle()
    val restHeadsUpSeconds by viewModel.restHeadsUpSeconds.collectAsStateWithLifecycle()
    val restAdaptive by viewModel.restAdaptive.collectAsStateWithLifecycle()
    val readinessTapEnabled by viewModel.readinessTapEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val rpeEntryMode by viewModel.rpeEntryMode.collectAsStateWithLifecycle()
    val trainingLean by viewModel.trainingLean.collectAsStateWithLifecycle()
    val sessionHistory by viewModel.sessionHistory.collectAsStateWithLifecycle()
    val backupResult by viewModel.backupResult.collectAsStateWithLifecycle()
    var showRoutineForm by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<com.lsing.timego.data.Routine?>(null) }
    var expandedProgramIds by remember { mutableStateOf(setOf<String>()) }
    var showPreinstalled by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = showPreinstalled) { showPreinstalled = false }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSessionHistory by remember { mutableStateOf(false) }
    var pendingDeleteSessionId by remember { mutableStateOf<Long?>(null) }
    var showTrainingProfile by remember { mutableStateOf(false) }
    var showAccount by remember { mutableStateOf(false) }
    var showReports by remember { mutableStateOf(false) }
    var showCloudBackup by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val trainingProfile by remember(context) { com.lsing.timego.profile.ProfileRepository(context.applicationContext).profile }
        .collectAsStateWithLifecycle(initialValue = com.lsing.timego.profile.TrainingProfile())
    val accountRepository = remember(context) { FirebaseAuthRepository.createIfConfigured(context) }
    val accountViewModel: AccountViewModel = viewModel(key = "account", factory = AccountViewModel.factory(accountRepository))
    val cloudBackupViewModel: CloudBackupViewModel = viewModel(key = "cloud_backup")
    val cloudConsent by cloudBackupViewModel.consent.collectAsStateWithLifecycle()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    val catalogueRepository = remember(context) { CatalogueRepository(TimeGoDatabase.getInstance(context)) }
    val guidanceByKey by catalogueRepository.guidanceByKey.collectAsStateWithLifecycle(initialValue = emptyMap())
    var detailExercise by remember { mutableStateOf<Exercise?>(null) }

    if (showCloudBackup) {
        CloudBackupScreen(
            viewModel = cloudBackupViewModel,
            emailVerified = (accountState.authState as? AuthState.SignedIn)?.verified == true,
            onBack = { showCloudBackup = false },
        )
        return
    }

    // These screens are plain state, not destinations, so system Back must be handled or it leaves the tab.
    androidx.activity.compose.BackHandler(enabled = showAccount || showCloudBackup || showReports) {
        when {
            showReports -> showReports = false
            showCloudBackup -> showCloudBackup = false
            else -> showAccount = false
        }
    }

    if (showReports) {
        val reportViewModel: ReportViewModel = viewModel(key = "reports")
        ReportSettingsScreen(
            viewModel = reportViewModel,
            emailVerified = (accountState.authState as? AuthState.SignedIn)?.verified == true,
            cloudBackupEnabled = cloudConsent.enabled,
            onBack = { showReports = false },
        )
        return
    }

    if (showAccount) {
        AccountScreen(accountViewModel, onOpenCloudBackup = { showCloudBackup = true }, onOpenReports = { showReports = true }, onDeleteLocalData = { viewModel.clearLocalWorkoutData() }, onBack = { showAccount = false })
        return
    }

    if (showTrainingProfile) {
        val profileViewModel: OnboardingViewModel = viewModel(key = "settings_onboarding")
        OnboardingScreen(
            viewModel = profileViewModel,
            onFinished = { showTrainingProfile = false },
        )
        return
    }

    var pendingRestore by remember { mutableStateOf<PendingRestore?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(TIMEGO_BACKUP_MIME_TYPE)) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { pendingRestore = PendingRestore(it, resolveBackupDisplayName(context, it)) }
    }

    if (!isHydrated) {
        LazyColumn(modifier = Modifier.padding(Spacing.Large)) {
            item {
                Text(
                    "Programs & Routines",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
                )
                Text(
                    "Loading your training plan…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RoutineCardSkeleton()
                RoutineCardSkeleton()
            }
        }
        return
    }

    pendingRestore?.let { pending ->
        TimeGoDialog(
            onDismissRequest = { pendingRestore = null },
            eyebrow = "RESTORE BACKUP",
            title = "Restore from backup?",
            subtitle = pending.displayName,
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(onClick = {
                    viewModel.restoreBackup(pending.uri)
                    dismiss()
                }) {
                    Text("Restore")
                }
            },
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(onClick = dismiss) {
                    Text("Cancel")
                }
            },
        ) {
            Text(
                "Restoring only adds missing sessions, routines, and body metrics from this backup. Existing data on your device is never overwritten or deleted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    backupResult?.let { result ->
        TimeGoDialog(
            onDismissRequest = viewModel::clearBackupResult,
            eyebrow = "DATABASE",
            title = if (result.isError) "Backup problem" else "Backup complete",
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(onClick = {
                    dismiss()
                }) { Text("OK") }
            },
        ) {
            Text(result.message, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (showRoutineForm) {
        RoutineFormDialog(
            exercises = exercises,
            onDismiss = { showRoutineForm = false },
            onCreate = { name, exerciseIds, days, notes -> viewModel.createRoutine(name, exerciseIds, days, notes) },
            guidanceByKey = guidanceByKey,
            programOthers = com.lsing.timego.domain.programScopeOthers(routines, routineExercisesById, null),
            profile = trainingProfile,
        )
    }

    editingRoutine?.let { routine ->
        RoutineFormDialog(
            exercises = exercises,
            onDismiss = { editingRoutine = null },
            onCreate = { name, exerciseIds, days, notes -> viewModel.updateRoutine(routine.id, name, exerciseIds, days, notes) },
            guidanceByKey = guidanceByKey,
            onSwapped = { viewModel.carryPrescriptions(routine.id, it) },
            programOthers = com.lsing.timego.domain.programScopeOthers(routines, routineExercisesById, routine),
            profile = trainingProfile,
            initial = RoutineFormInitial(
                name = routine.name,
                exerciseIds = routineExercisesById[routine.id].orEmpty().map { it.id },
                days = routine.daysOfWeek.toSet(),
                notes = routineNotesById[routine.id].orEmpty(),
                nameEditable = routine.programId == null || routine.programId == com.lsing.timego.data.RIR_PROGRAM_ID,
            ),
        )
    }

    if (showRotation) {
        RotationSheet(
            routines = routines.filter { it.programId == null || it.programId == activeProgramId },
            routineExercisesById = routineExercisesById,
            exercises = exercises,
            guidanceByKey = guidanceByKey,
            lengthWeeks = blockLengthWeeks,
            profile = trainingProfile,
            prescriptionFor = { routine, exercise ->
                if (routine.programId == com.lsing.timego.data.RIR_PROGRAM_ID) {
                    val source = prescriptionSources.firstOrNull { it.routineId == routine.id && it.exerciseId == exercise.id }?.sourceName ?: exercise.name
                    com.lsing.timego.data.RIR_PROGRAM_PRESCRIPTIONS[source]
                } else {
                    val others = routines.filter { it.id != routine.id && it.daysOfWeek.isNotEmpty() }.map { routineExercisesById[it.id].orEmpty() }
                    com.lsing.timego.domain.prescribeRoutine(routineExercisesById[routine.id].orEmpty(), trainingProfile, others)[exercise.name]
                }
            },
            replacementPrescriptionFor = { routine, from, to ->
                if (routine.programId == com.lsing.timego.data.RIR_PROGRAM_ID) {
                    val source = prescriptionSources.firstOrNull { it.routineId == routine.id && it.exerciseId == from.id }?.sourceName ?: from.name
                    com.lsing.timego.data.RIR_PROGRAM_PRESCRIPTIONS[to.name] ?: com.lsing.timego.data.RIR_PROGRAM_PRESCRIPTIONS[source]
                } else {
                    val others = routines.filter { it.id != routine.id && it.daysOfWeek.isNotEmpty() }.map { routineExercisesById[it.id].orEmpty() }
                    val replaced = routineExercisesById[routine.id].orEmpty().map { if (it.id == from.id) to else it }
                    com.lsing.timego.domain.prescribeRoutine(replaced, trainingProfile, others)[to.name]
                }
            },
            onApply = viewModel::applyRotation,
            onStartNewBlock = viewModel::startNewBlock,
            onDismiss = { showRotation = false },
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            holdDelaySeconds = holdDelaySeconds,
            onSetHoldDelaySeconds = viewModel::setHoldDelaySeconds,
            blockLengthWeeks = blockLengthWeeks,
            onSetBlockLengthWeeks = viewModel::setBlockLengthWeeks,
            restTimerSeconds = restTimerSeconds,
            onSetRestTimerSeconds = viewModel::setRestTimerSeconds,
            restHeadsUpSeconds = restHeadsUpSeconds,
            onSetRestHeadsUpSeconds = viewModel::setRestHeadsUpSeconds,
            restAdaptive = restAdaptive,
            onSetRestAdaptive = viewModel::setRestAdaptive,
            readinessTapEnabled = readinessTapEnabled,
            onSetReadinessTapEnabled = viewModel::setReadinessTapEnabled,
            rpeEntryMode = rpeEntryMode,
            onSetRpeEntryMode = viewModel::setRpeEntryMode,
            themeMode = themeMode,
            onSetThemeMode = viewModel::setThemeMode,
            trainingLean = trainingLean,
            onSetTrainingLean = viewModel::setTrainingLean,
            onExportBackup = {
                exportLauncher.launch("timego-backup-${LocalDate.now()}.db")
            },
            onRestoreBackup = {
                restoreLauncher.launch(arrayOf("*/*"))
            },
            trainingProfile = trainingProfile,
            onEditTrainingProfile = {
                showTrainingProfile = true
            },
            onOpenAccount = { showAccount = true },
            sessionHistoryCount = sessionHistory.size,
            onViewSessionHistory = {
                showSessionHistory = true
            },
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showSessionHistory) {
        SessionHistoryDialog(
            sessions = sessionHistory,
            onDismiss = { showSessionHistory = false },
            onDeleteRequest = { pendingDeleteSessionId = it },
        )
    }

    pendingDeleteSessionId?.let { sessionId ->
        TimeGoDialog(
            onDismissRequest = { pendingDeleteSessionId = null },
            eyebrow = "HISTORY",
            title = "Delete this session?",
            confirmButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(onClick = {
                    viewModel.deleteSession(sessionId)
                    dismiss()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
                TextButton(onClick = dismiss) {
                    Text("Cancel")
                }
            },
        ) {
            Text(
                "This permanently removes the session and every set logged in it. This can't be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // Same horizontal slide the Log pages use, so drilling into the preinstalled list reads as going deeper.
    androidx.compose.animation.AnimatedContent(
        targetState = showPreinstalled,
        transitionSpec = {
            val deeper = targetState
            val enter = androidx.compose.animation.slideInHorizontally(com.lsing.timego.ui.theme.TimeGoMotion.navigationInOffset) { width -> if (deeper) width / 4 else -width / 4 } +
                androidx.compose.animation.fadeIn(com.lsing.timego.ui.theme.TimeGoMotion.fadeEnter)
            val exit = androidx.compose.animation.slideOutHorizontally(com.lsing.timego.ui.theme.TimeGoMotion.navigationOutOffset) { width -> if (deeper) -width / 4 else width / 4 } +
                androidx.compose.animation.fadeOut(com.lsing.timego.ui.theme.TimeGoMotion.fadeExit)
            enter togetherWith exit
        },
        label = "programsPageTransition",
    ) { onPreinstalledPage ->
        LazyColumn(
            modifier = Modifier.padding(horizontal = Spacing.Large),
            contentPadding = PaddingValues(top = Spacing.Large, bottom = Spacing.Large + LocalDockHeight.current),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
                ) {
                    Text(
                        "Programs & Routines",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = "Settings & Preferences",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    "Prepare the next session before you step in.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Spacing.Small),
                )
                blockStartEpochDay?.let { start ->
                    val status = com.lsing.timego.domain.blockStatus(start, blockLengthWeeks, LocalDate.now().toEpochDay())
                    if (!onPreinstalledPage) {
                        BlockCard(
                            countdown = com.lsing.timego.domain.blockCountdownText(status),
                            due = status.due,
                            lengthWeeks = blockLengthWeeks,
                            canRestore = lastRotation.isNotEmpty(),
                            onSetLengthWeeks = viewModel::setBlockLengthWeeks,
                            onReview = { showRotation = true },
                            onRestore = viewModel::restoreLastRotation,
                            onRestartCountdown = viewModel::startNewBlock,
                        )
                    }
                }
                if (onPreinstalledPage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.ExtraSmall),
                    ) {
                        IconButton(onClick = { showPreinstalled = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Programs & Routines")
                        }
                        Text("Preinstalled programs", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    SectionHeader(title = "My programs", topPadding = Spacing.ExtraSmall)
                }
            }
            val programCardCallbacks = ProgramCardCallbacks(
                onToggle = { expandedProgramIds = expandedProgramIds.toggle(it) },
                onOpenDetails = { detailExercise = it },
                onEdit = { editingRoutine = it },
            )
            if (onPreinstalledPage) {
                com.lsing.timego.data.PROGRAM_DISPLAY_NAMES.filterKeys { it != com.lsing.timego.data.RIR_PROGRAM_ID }.forEach { (programId, name) ->
                    item(key = "program-$programId") {
                        ProgramCard(
                            title = name,
                            programRoutines = routines.filter { it.programId == programId },
                            expanded = programId in expandedProgramIds,
                            programKey = programId,
                            routineExercisesById = routineExercisesById,
                            callbacks = programCardCallbacks,
                            onDelete = null,
                            onReset = { viewModel.resetSeededRoutine(it.id) },
                        )
                    }
                }
            } else {
                // The owner's personal program only exists on the owner's installs; nobody else sees an empty card.
                if (routines.any { it.programId == com.lsing.timego.data.RIR_PROGRAM_ID }) item(key = "program-${com.lsing.timego.data.RIR_PROGRAM_ID}") {
                    ProgramCard(
                        title = "Upper/Lower AB (RIR)",
                        programRoutines = routines.filter { it.programId == com.lsing.timego.data.RIR_PROGRAM_ID },
                        expanded = com.lsing.timego.data.RIR_PROGRAM_ID in expandedProgramIds,
                        programKey = com.lsing.timego.data.RIR_PROGRAM_ID,
                        routineExercisesById = routineExercisesById,
                        callbacks = programCardCallbacks,
                        onDelete = { viewModel.deleteRoutine(it.id) },
                        onReset = null,
                    )
                }
                item(key = "program-custom") {
                    ProgramCard(
                        title = "Custom routines",
                        programRoutines = routines.filter { it.programId == null },
                        expanded = "custom" in expandedProgramIds,
                        programKey = "custom",
                        routineExercisesById = routineExercisesById,
                        callbacks = programCardCallbacks,
                        onDelete = { viewModel.deleteRoutine(it.id) },
                        onReset = null,
                        onNewRoutine = { showRoutineForm = true },
                    )
                }
                item(key = "preinstalledEntry") {
                    SurfaceCard(modifier = Modifier.fillMaxWidth().padding(top = Spacing.Large, bottom = 4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPreinstalled = true }
                                .padding(Spacing.Medium),
                        ) {
                            Text("Preinstalled programs", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                "${com.lsing.timego.data.PROGRAM_DISPLAY_NAMES.size - 1} programs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = Spacing.Small),
                            )
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
            if (!onPreinstalledPage && untrainedGroups.isNotEmpty()) {
                item(key = "neglectedMuscles") {
                    NeglectedMusclesSection(
                        groups = untrainedGroups,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.Large, bottom = Spacing.Medium),
                    )
                }
            }
        }
    }
    detailExercise?.let { exercise ->
        val model = buildExerciseDetail(exercise, com.lsing.timego.domain.baseCatalogueKey(exercise)?.let(guidanceByKey::get))
        val easierExercise = model.easierVariationKey?.let { key -> exercises.firstOrNull { it.catalogueKey == key } }
        ExerciseDetailSheet(
            model = model,
            easierName = easierExercise?.name,
            onShowEasier = { easierExercise?.let { detailExercise = it } },
            onDismiss = { detailExercise = null },
        )
    }
}

@Composable
private fun RoutineSteps(exercises: List<Exercise>, onOpenDetails: (Exercise) -> Unit) {
    Column(modifier = Modifier.padding(Spacing.Medium, 0.dp, Spacing.Medium, Spacing.Medium)) {
        Text(
            "Workout order",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
        )
        exercises.forEachIndexed { index, exercise ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onOpenDetails(exercise) }
                    .padding(vertical = Spacing.ExtraSmall),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Text(
                        text = (index + 1).toString(),
                        style = LedgerFigureValue.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    exercise.name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(start = Spacing.Medium),
                )
                Box(Modifier.size(9.dp).clip(CircleShape).background(regionColor(exerciseDisplayRegion(exercise))))
            }
        }
    }
}

/** Popup listing every closed session with a per-row delete affordance -- kept out of the main
 *  Routines list (rather than inline) since it's a maintenance action, not something to see by
 *  default every time the page opens. [onDeleteRequest] hands the tapped session's id back to the
 *  caller rather than deleting directly, so the confirmation dialog stays owned by [RoutinesScreen]
 *  and can layer on top of this one. */
@Composable
private fun SessionHistoryDialog(
    sessions: List<SessionHistoryEntry>,
    onDismiss: () -> Unit,
    onDeleteRequest: (Long) -> Unit,
) {
    TimeGoDialog(
        onDismissRequest = onDismiss,
        eyebrow = "ROUTINES",
        title = "Session history",
        subtitle = if (sessions.isNotEmpty()) "${sessions.size} session${if (sessions.size == 1) "" else "s"} recorded" else null,
        confirmButton = {
            val dismiss = com.lsing.timego.ui.common.LocalTimeGoDialogDismiss.current
            TextButton(onClick = dismiss) { Text("Close") }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (sessions.isEmpty()) {
                Text(
                    "No sessions recorded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                sessions.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.ExtraSmall)) {
                            Text(entry.date.format(SESSION_HISTORY_DATE_FORMATTER), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${entry.setCount} set${if (entry.setCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteRequest(entry.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete session on ${entry.date.format(SESSION_HISTORY_DATE_FORMATTER)}", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

/** Accordion: opening a program closes the others; tapping the open one closes it. */
private fun Set<String>.toggle(key: String): Set<String> = if (key in this) emptySet() else setOf(key)

private class ProgramCardCallbacks(
    val onToggle: (String) -> Unit,
    val onOpenDetails: (Exercise) -> Unit,
    val onEdit: (com.lsing.timego.data.Routine) -> Unit,
)

/** One program as an [ExpandableCard] (same look as the Log exercise rows): the header shows the name and
 *  routine count, the body lists its routines with edit plus delete (own routines) or reset (preinstalled). */
@Composable
private fun ProgramCard(
    title: String,
    programRoutines: List<com.lsing.timego.data.Routine>,
    expanded: Boolean,
    programKey: String,
    routineExercisesById: Map<Long, List<Exercise>>,
    callbacks: ProgramCardCallbacks,
    onDelete: ((com.lsing.timego.data.Routine) -> Unit)?,
    onReset: ((com.lsing.timego.data.Routine) -> Unit)?,
    onNewRoutine: (() -> Unit)? = null,
) {
    ExpandableCard(
        expanded = expanded,
        header = {
            ExpandableHeader(
                title = title,
                expanded = expanded,
                onToggle = { callbacks.onToggle(programKey) },
                summary = "${programRoutines.size} routine${if (programRoutines.size == 1) "" else "s"}",
            )
        },
    ) {
        onNewRoutine?.let {
            Button(onClick = it, modifier = Modifier.padding(horizontal = Spacing.Medium, vertical = Spacing.ExtraSmall)) { Text("+ New routine") }
        }
        if (programRoutines.isEmpty()) {
            Text(
                "No routines here yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing.Medium),
            )
        }
        programRoutines.forEach { routine ->
            RoutineBody(
                routine = routine,
                steps = routineExercisesById[routine.id].orEmpty(),
                onOpenDetails = callbacks.onOpenDetails,
                onEdit = { callbacks.onEdit(routine) },
                onDelete = onDelete?.let { { it(routine) } },
                onReset = onReset?.let { { it(routine) } },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineBody(
    routine: com.lsing.timego.data.Routine,
    steps: List<Exercise>,
    onOpenDetails: (Exercise) -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
    onReset: (() -> Unit)?,
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                routine.name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(Spacing.Medium, Spacing.Medium, Spacing.Medium, Spacing.ExtraSmall),
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit ${routine.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            onReset?.let {
                IconButton(onClick = it) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset ${routine.name} to default", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            onDelete?.let {
                IconButton(onClick = it) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete ${routine.name}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        FlowRow(
            modifier = Modifier.padding(Spacing.Medium, 0.dp, Spacing.Medium, Spacing.Small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
            verticalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            when {
                routine.daysOfWeek.isEmpty() -> InfoChip("Flexible · Any day", icon = Icons.Filled.AllInclusive)
                routine.daysOfWeek.size >= 7 -> InfoChip("Every day (Mon–Sun)")
                else -> routine.daysOfWeek.forEach { day -> InfoChip(day.take(3).lowercase().replaceFirstChar(Char::uppercase)) }
            }
        }
        val regionLabels = remember(steps) { steps.map { exerciseDisplayRegion(it) }.distinct() }
        if (regionLabels.isNotEmpty()) {
            RegionChipRow(regionLabels, modifier = Modifier.padding(Spacing.Medium, 0.dp, Spacing.Medium, Spacing.Small))
        }
        if (steps.isNotEmpty()) RoutineSteps(steps, onOpenDetails = onOpenDetails)
    }
}
