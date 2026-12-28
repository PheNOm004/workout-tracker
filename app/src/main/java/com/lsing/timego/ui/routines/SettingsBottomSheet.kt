package com.lsing.timego.ui.routines

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lsing.timego.data.RpeEntryMode
import com.lsing.timego.data.SettingsRepository
import com.lsing.timego.data.ThemeMode
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.profile.AgeRange
import com.lsing.timego.profile.TrainingProfile
import com.lsing.timego.ui.common.TimeGoBottomSheet
import com.lsing.timego.ui.common.profileLabel
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.log.RestAlert
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.LedgerFigureEmphasis
import com.lsing.timego.ui.theme.LedgerMonoFamily
import com.lsing.timego.ui.theme.LocalTimeGoDark
import com.lsing.timego.ui.theme.LocalTimeGoPalette
import com.lsing.timego.ui.theme.Spacing
import com.lsing.timego.ui.theme.TimeGoMotion
import kotlinx.coroutines.launch

internal const val REST_TIMER_MIN_SECONDS = 0
internal const val REST_TIMER_MAX_SECONDS = 600
internal const val REST_TIMER_STEP_SECONDS = 15

internal const val HOLD_DELAY_MIN_SECONDS = 0
internal const val HOLD_DELAY_MAX_SECONDS = 30
internal const val HOLD_DELAY_STEP_SECONDS = 1

private val QuickTileShape = G2RoundedCornerShape(16.dp)
private val TrackShape = G2RoundedCornerShape(12.dp)
private val SegmentThumbShape = G2RoundedCornerShape(9.dp)
private val ExplainerBoxShape = G2RoundedCornerShape(12.dp)

private val PRESCRIPTION_EXPLAINER_RULES = listOf(
    "Goal and exercise type set the rep range, rest and effort. A heavy compound lift (squat, bench, deadlift) gets fewer reps and longer rests than an isolation move or a small-muscle exercise.",
    "Experience sets how many hard sets each muscle gets per week: about 8 for a beginner up to 18 for advanced, scaled down for strength, endurance and general fitness goals.",
    "Those weekly sets are split over the sessions that train the muscle, then over the exercises in the routine that share it.",
    "Days per week and session length cap the sets. A 60+ minute session holds about 18 sets, a 15 to 30 minute one about 6. Smaller exercises are trimmed first, never below 2 sets.",
    "Areas you avoid soften moves that lean on them: more reps with lighter loads and lower effort, with a note. The worst offenders are set light and a swap is suggested. Nothing is removed from your routines.",
    "Your Upper/Lower AB (RIR) program keeps its own hand-set numbers. Tap Why these numbers? on any exercise to see its reasons.",
    "These are fixed starting rules. The adaptive coach, when it is switched on, will tune them from your logged sessions.",
)

internal fun formatRestTimerValue(seconds: Int): String = if (seconds == 0) "Off" else "$seconds s"

internal fun formatHoldDelayValue(seconds: Int): String = "$seconds s"

internal fun formatBlockLengthValue(weeks: Int): String = "$weeks wks"

internal fun formatSessionCount(count: Int): String = if (count == 1) "1 session" else "$count sessions"

internal fun formatTrainingProfileSummary(profile: TrainingProfile): String {
    val parts = listOfNotNull(
        profile.goal?.let { profileLabel(it) },
        profile.trainingDaysPerWeek?.let { "$it d/wk" },
        profile.experience?.let { profileLabel(it) },
        profile.modality?.let { profileLabel(it) },
        profile.sessionDuration?.let { profileLabel(it) },
    ).take(2)
    if (parts.isNotEmpty()) return parts.joinToString(" · ")
    val hasOtherDetails = profile.equipment.isNotEmpty() ||
        profile.movementLimitations.isNotEmpty() ||
        profile.heightCm != null ||
        profile.weightKg != null ||
        !profile.displayName.isNullOrBlank() ||
        (profile.ageRange != null && profile.ageRange != AgeRange.PREFER_NOT_TO_SAY)
    return if (hasOtherDetails) "Edit profile" else "Not set up"
}

internal fun canDecrementStep(value: Int, min: Int): Boolean = value > min

internal fun canIncrementStep(value: Int, max: Int): Boolean = value < max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    holdDelaySeconds: Int,
    onSetHoldDelaySeconds: (Int) -> Unit,
    blockLengthWeeks: Int,
    onSetBlockLengthWeeks: (Int) -> Unit,
    restTimerSeconds: Int,
    onSetRestTimerSeconds: (Int) -> Unit,
    restHeadsUpSeconds: Int,
    onSetRestHeadsUpSeconds: (Int) -> Unit,
    restAdaptive: Boolean,
    onSetRestAdaptive: (Boolean) -> Unit,
    readinessTapEnabled: Boolean,
    onSetReadinessTapEnabled: (Boolean) -> Unit,
    rpeEntryMode: RpeEntryMode,
    onSetRpeEntryMode: (RpeEntryMode) -> Unit,
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    trainingLean: TrainingLean,
    onSetTrainingLean: (TrainingLean) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    trainingProfile: TrainingProfile,
    onEditTrainingProfile: () -> Unit,
    onOpenAccount: () -> Unit,
    sessionHistoryCount: Int,
    onViewSessionHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var actionInFlight by remember { mutableStateOf(false) }

    fun dismissThen(action: () -> Unit) {
        if (actionInFlight) return
        actionInFlight = true
        scope.launch {
            sheetState.hide()
            action()
            onDismiss()
        }
    }

    TimeGoBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        title = "Settings",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.ExtraLarge + 24.dp),
        ) {
            // 2-up quick-access strip for non-preference destinations
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Spacing.Large, end = Spacing.Large, top = Spacing.Medium, bottom = Spacing.ExtraSmall),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickAccessTile(
                    title = "Workout history",
                    subtitle = formatSessionCount(sessionHistoryCount),
                    useMonoSubtitle = true,
                    onClick = { dismissThen(onViewSessionHistory) },
                    modifier = Modifier.weight(1f),
                )
                QuickAccessTile(
                    title = "Training profile",
                    subtitle = formatTrainingProfileSummary(trainingProfile),
                    useMonoSubtitle = false,
                    onClick = { dismissThen(onEditTrainingProfile) },
                    modifier = Modifier.weight(1f),
                )
            }

            // 1. REST TIMER
            SettingsSectionHeader("REST TIMER")
            SettingStepper(
                label = "Default rest",
                supporting = "Countdown between working sets.",
                value = formatRestTimerValue(restTimerSeconds),
                canDecrement = canDecrementStep(restTimerSeconds, REST_TIMER_MIN_SECONDS),
                canIncrement = canIncrementStep(restTimerSeconds, REST_TIMER_MAX_SECONDS),
                onMinus = { onSetRestTimerSeconds((restTimerSeconds - REST_TIMER_STEP_SECONDS).coerceAtLeast(REST_TIMER_MIN_SECONDS)) },
                onPlus = { onSetRestTimerSeconds((restTimerSeconds + REST_TIMER_STEP_SECONDS).coerceAtMost(REST_TIMER_MAX_SECONDS)) },
                minusDescription = "Decrease rest time",
                plusDescription = "Increase rest time",
            )
            SettingsInsetDivider()
            SettingSwitch(
                label = "Adaptive rest",
                supporting = if (restAdaptive) {
                    "Adjusts from program rest and last RPE."
                } else {
                    "Always uses the fixed time above."
                },
                checked = restAdaptive,
                onChange = onSetRestAdaptive,
            )
            SettingsInsetDivider()
            SettingsChoiceRow(
                label = "Rest heads-up",
                options = listOf(0 to "Off", 5 to "5 s", 10 to "10 s", 15 to "15 s"),
                selected = restHeadsUpSeconds,
                onSelect = onSetRestHeadsUpSeconds,
                supporting = if (restHeadsUpSeconds == 0) {
                    "Alert only when rest ends."
                } else {
                    "Quiet buzz $restHeadsUpSeconds s before rest ends."
                },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                var exactAllowed by remember {
                    mutableStateOf(RestAlert.canScheduleExactAlarms(context))
                }
                DisposableEffect(lifecycleOwner, context) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            exactAllowed = RestAlert.canScheduleExactAlarms(context)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                SettingsInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(role = Role.Button) {
                            context.startActivity(RestAlert.exactAlarmSettingsIntent(context))
                        }
                        .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            "Exact rest alerts",
                            style = RowTitleStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            if (exactAllowed) {
                                "Fires on time when the screen is off."
                            } else {
                                "Allow Alarms & reminders for lock-screen alerts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (exactAllowed) "On" else "Allow",
                        style = if (exactAllowed) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        color = if (exactAllowed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }

            SettingsSectionRule()

            // 2. LOGGING
            SettingsSectionHeader("LOGGING")
            SettingsChoiceRow(
                label = "Rate effort (RPE)",
                options = listOf(
                    RpeEntryMode.AFTER_SET to "After set",
                    RpeEntryMode.SLIDER to "Slider",
                    RpeEntryMode.OFF to "Off",
                ),
                selected = rpeEntryMode,
                onSelect = onSetRpeEntryMode,
                supporting = when (rpeEntryMode) {
                    RpeEntryMode.AFTER_SET -> "One-tap reps-in-reserve prompt during rest."
                    RpeEntryMode.SLIDER -> "RPE slider on the set card before logging."
                    RpeEntryMode.OFF -> "Skipped; adaptive rest uses program targets only."
                },
            )
            SettingsInsetDivider()
            SettingSwitch(
                label = "Readiness check",
                supporting = if (readinessTapEnabled) {
                    "1–5 start check-in; low days hold load and add 15 s rest."
                } else {
                    "Ask for a 1–5 check-in at session start."
                },
                checked = readinessTapEnabled,
                onChange = onSetReadinessTapEnabled,
            )
            SettingsInsetDivider()
            SettingStepper(
                label = "Hold-exercise start delay",
                supporting = "Countdown before a timed hold begins.",
                value = formatHoldDelayValue(holdDelaySeconds),
                canDecrement = canDecrementStep(holdDelaySeconds, HOLD_DELAY_MIN_SECONDS),
                canIncrement = canIncrementStep(holdDelaySeconds, HOLD_DELAY_MAX_SECONDS),
                onMinus = { onSetHoldDelaySeconds((holdDelaySeconds - HOLD_DELAY_STEP_SECONDS).coerceAtLeast(HOLD_DELAY_MIN_SECONDS)) },
                onPlus = { onSetHoldDelaySeconds((holdDelaySeconds + HOLD_DELAY_STEP_SECONDS).coerceAtMost(HOLD_DELAY_MAX_SECONDS)) },
                minusDescription = "Decrease delay",
                plusDescription = "Increase delay",
            )

            SettingsSectionRule()

            // 3. PROGRAMME
            SettingsSectionHeader("PROGRAMME")
            SettingStepper(
                label = "Training block length",
                supporting = "Weeks before accessory swaps; main lifts stay fixed.",
                value = formatBlockLengthValue(blockLengthWeeks),
                canDecrement = canDecrementStep(blockLengthWeeks, SettingsRepository.MIN_BLOCK_WEEKS),
                canIncrement = canIncrementStep(blockLengthWeeks, SettingsRepository.MAX_BLOCK_WEEKS),
                onMinus = { onSetBlockLengthWeeks((blockLengthWeeks - 1).coerceAtLeast(SettingsRepository.MIN_BLOCK_WEEKS)) },
                onPlus = { onSetBlockLengthWeeks((blockLengthWeeks + 1).coerceAtMost(SettingsRepository.MAX_BLOCK_WEEKS)) },
                minusDescription = "Shorten training block",
                plusDescription = "Lengthen training block",
            )
            SettingsInsetDivider()
            SettingsChoiceRow(
                label = "Suggested exercise style",
                options = listOf(
                    TrainingLean.STRENGTH to "Strength",
                    TrainingLean.BALANCED to "Balanced",
                    TrainingLean.CALISTHENICS to "Calisthenics",
                ),
                selected = trainingLean,
                onSelect = onSetTrainingLean,
            )
            SettingsInsetDivider()
            PrescriptionExplainerRow()

            SettingsSectionRule()

            // 4. APPEARANCE
            SettingsSectionHeader("APPEARANCE")
            SettingsChoiceRow(
                label = "Theme",
                options = listOf(
                    ThemeMode.SYSTEM to "System",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.DARK to "Dark",
                ),
                selected = themeMode,
                onSelect = onSetThemeMode,
            )

            SettingsSectionRule()

            // 5. DATA & BACKUP
            SettingsSectionHeader("DATA & BACKUP")
            SettingsLinkRow(
                title = "Export local backup",
                supporting = "Save an on-device SQLite copy to your storage.",
                onClick = { dismissThen(onExportBackup) },
            )
            SettingsInsetDivider()
            SettingsLinkRow(
                title = "Restore from backup",
                supporting = "Merges missing sessions and routines; never overwrites.",
                onClick = { dismissThen(onRestoreBackup) },
            )
            SettingsInsetDivider()
            SettingsLinkRow(
                title = "Account & email reports",
                supporting = "Optional sign-in, cloud backup, and reports.",
                onClick = { dismissThen(onOpenAccount) },
            )
        }
    }
}

private val RowTitleStyle
    @Composable
    get() = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
    )

@Composable
private fun recessedTrackColor(): Color =
    if (LocalTimeGoDark.current) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

@Composable
private fun segmentedActiveThumbColor(): Color =
    if (LocalTimeGoDark.current) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        LocalTimeGoPalette.current.card
    }

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    useMonoSubtitle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTimeGoPalette.current
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(QuickTileShape)
            .background(palette.card, QuickTileShape)
            .border(1.dp, palette.hairline, QuickTileShape)
            .tactilePress(pressedScale = 0.97f)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.Medium, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = subtitle,
            style = if (useMonoSubtitle) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = LedgerMonoFamily)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = EyebrowStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Spacing.Large, end = Spacing.Large, top = Spacing.Large, bottom = 6.dp),
    )
}

@Composable
private fun SettingsInsetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = Spacing.Large),
        thickness = 1.dp,
        color = LocalTimeGoPalette.current.hairline,
    )
}

@Composable
private fun SettingsSectionRule() {
    HorizontalDivider(
        modifier = Modifier.padding(top = Spacing.Medium),
        thickness = 1.dp,
        color = LocalTimeGoPalette.current.hairline,
    )
}

@Composable
private fun <T> SettingsChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    supporting: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Large, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = RowTitleStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        SettingsSegmentedControl(
            options = options,
            selected = selected,
            onSelect = onSelect,
        )
        if (supporting != null) {
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun <T> SettingsSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTimeGoPalette.current
    val trackColor = recessedTrackColor()
    val activeThumbColor = segmentedActiveThumbColor()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(TrackShape)
            .background(trackColor, TrackShape)
            .border(1.dp, palette.hairline, TrackShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val thumbBg by animateColorAsState(
                targetValue = if (isSelected) activeThumbColor else Color.Transparent,
                animationSpec = TimeGoMotion.colorFade,
                label = "segmentThumbBg",
            )
            val thumbBorder by animateColorAsState(
                targetValue = if (isSelected) palette.hairline else Color.Transparent,
                animationSpec = TimeGoMotion.colorFade,
                label = "segmentThumbBorder",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = TimeGoMotion.colorFade,
                label = "segmentTextColor",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(SegmentThumbShape)
                    .background(thumbBg, SegmentThumbShape)
                    .border(1.dp, thumbBorder, SegmentThumbShape)
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(value) },
                        role = Role.RadioButton,
                    )
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SettingStepper(
    label: String,
    supporting: String,
    value: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusDescription: String,
    plusDescription: String,
) {
    val palette = LocalTimeGoPalette.current
    val trackColor = recessedTrackColor()
    val buttonColors = IconButtonDefaults.iconButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurface,
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = RowTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(TrackShape)
                .background(trackColor, TrackShape)
                .border(1.dp, palette.hairline, TrackShape)
                .padding(2.dp),
        ) {
            IconButton(
                onClick = onMinus,
                enabled = canDecrement,
                colors = buttonColors,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = minusDescription,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = value,
                style = LedgerFigureEmphasis.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(min = 52.dp),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            IconButton(
                onClick = onPlus,
                enabled = canIncrement,
                colors = buttonColors,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = plusDescription,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    supporting: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onChange,
            )
            .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = RowTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun SettingsLinkRow(
    title: String,
    supporting: String?,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = RowTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Expandable disclosure explaining where routine sets, reps, rest and effort come from. */
@Composable
private fun PrescriptionExplainerRow() {
    var open by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (open) 90f else 0f,
        animationSpec = TimeGoMotion.rotate,
        label = "explainerChevron",
    )
    val palette = LocalTimeGoPalette.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                .clickable(role = Role.Button) { open = !open }
                .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "How sets & reps are worked out",
                    style = RowTitleStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (open) {
                        "Hide prescription rules"
                    } else {
                        "See how volume, reps, and limits are calculated."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(chevronRotation),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(TimeGoMotion.expandEnter) + fadeIn(TimeGoMotion.fadeEnter),
            exit = shrinkVertically(TimeGoMotion.expandExit) + fadeOut(TimeGoMotion.fadeExit),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Spacing.Large, end = Spacing.Large, top = Spacing.ExtraSmall, bottom = 10.dp)
                    .clip(ExplainerBoxShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, ExplainerBoxShape)
                    .border(1.dp, palette.hairline, ExplainerBoxShape)
                    .padding(horizontal = 10.dp, vertical = Spacing.Small),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PRESCRIPTION_EXPLAINER_RULES.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
