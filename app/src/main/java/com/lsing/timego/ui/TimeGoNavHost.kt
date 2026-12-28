package com.lsing.timego.ui

import com.lsing.timego.ui.common.ScreenOverlayHost
import com.lsing.timego.ui.common.LocalScreenOverlayHost
import com.lsing.timego.ui.common.LocalRestClearance
import com.lsing.timego.ui.log.RestTimerBarContent
import com.lsing.timego.ui.log.RestTimerChipContent
import com.lsing.timego.ui.log.LogViewModel
import com.lsing.timego.domain.RestTimerState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.unit.IntSize
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.lsing.timego.ui.common.LocalDockHeight
import com.lsing.timego.ui.common.LocalHazeState
import com.lsing.timego.ui.common.frosted
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import com.lsing.timego.ui.log.EFFORT_CONFIRM_HOLD_MILLIS
import com.lsing.timego.ui.log.EffortPromptPresentation
import com.lsing.timego.ui.log.RepsLeftPrompt
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.TimeGoMotion
import com.lsing.timego.profile.ProfileRepository
import com.lsing.timego.profile.TrainingProfile
import com.lsing.timego.ui.onboarding.OnboardingScreen
import com.lsing.timego.ui.onboarding.OnboardingViewModel

private data class TimeGoDestination(val route: String, val label: String, val icon: ImageVector)

private val destinations = listOf(
    TimeGoDestination("log", "Log", Icons.Filled.FitnessCenter),
    TimeGoDestination("progress", "Progress", Icons.AutoMirrored.Filled.ShowChart),
    TimeGoDestination("routines", "Routines", Icons.AutoMirrored.Filled.List),
)

/**
 * Deliberately not `NavHost` for these three root tabs: the standard bottom-nav pattern
 * (`popUpTo` + `saveState`/`restoreState`) hits a real Navigation-Compose limitation where
 * restore-path navigations skip `enterTransition`/`exitTransition`/`pop*Transition` entirely, no
 * matter how they're configured -- confirmed by testing with all four explicitly set and still
 * getting an instant cut. Driving the switch with our own [AnimatedContent] sidesteps that path
 * completely. None of Log/Progress/Routines push further destinations today, so there's no
 * back-stack to lose; [BackHandler] below restores the one piece of back-button behavior a real
 * NavController would have given for free (back returns to Log rather than exiting).
 */
private const val EXIT_BACK_WINDOW_MILLIS = 2_000L

@Composable
fun TimeGoNavHost(
    requestedRoute: String? = null,
    onConsumeRequestedRoute: () -> Unit = {},
) {
    val context = LocalContext.current
    val profileRepository = remember { ProfileRepository(context.applicationContext) }
    // null until the saved profile has actually loaded. Defaulting to an empty TrainingProfile here made
    // every launch look like a first run, flashing the questions page until DataStore answered.
    // Read storedProfile (DataStore-only) so the root shell does not wait for Room to open body_metrics.
    val loadedProfile by profileRepository.storedProfile.collectAsStateWithLifecycle<TrainingProfile?>(initialValue = null)
    var onboardingDismissedForSession by rememberSaveable { mutableStateOf(false) }
    val profile = loadedProfile
    if (profile == null) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        )
        return
    }
    if (
        profile.onboardingVersion < ProfileRepository.CURRENT_ONBOARDING_VERSION &&
        !profile.invitationDismissed &&
        !onboardingDismissedForSession
    ) {
        val onboardingViewModel: OnboardingViewModel = viewModel(key = "root_onboarding")
        OnboardingScreen(
            viewModel = onboardingViewModel,
            onFinished = { onboardingDismissedForSession = true },
        )
        return
    }

    var selectedRoute by rememberSaveable { mutableStateOf("log") }
    LaunchedEffect(requestedRoute) {
        if (requestedRoute != null) {
            selectedRoute = requestedRoute
            onConsumeRequestedRoute()
        }
    }
    BackHandler(enabled = selectedRoute != "log") { selectedRoute = "log" }
    // Registered before any screen's handler, so a deeper layer (e.g. Log's picker/session) always wins;
    // this only fires once the user is at the Log landing page. Two backs within 2s exit, like games.
    var lastExitBackAtMillis by remember { mutableStateOf(0L) }
    BackHandler(enabled = selectedRoute == "log") {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastExitBackAtMillis <= EXIT_BACK_WINDOW_MILLIS) {
            (context as? android.app.Activity)?.finish()
        } else {
            lastExitBackAtMillis = now
            android.widget.Toast.makeText(context, "Press back again to exit", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // Content runs under the floating dock so its glass has something to blur; the dock height is shared
    // so each scrolling screen can pad its last item clear of it.
    val hazeState = rememberHazeState()
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val dockHeight = with(LocalDensity.current) { dockHeightPx.toDp() }
    // The rest timer belongs to the whole app, not the Log tab: full bar on Log, a corner circle elsewhere.
    val logViewModel: LogViewModel = viewModel()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, logViewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
                logViewModel.recheckSessionAutoClose()
                logViewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val restTimer by logViewModel.restTimer.collectAsStateWithLifecycle()
    val rpePromptSetId by logViewModel.rpePromptSetId.collectAsStateWithLifecycle()
    var restExpandedOffLog by rememberSaveable { mutableStateOf(false) }
    val hasRestTimer = restTimer != null
    LaunchedEffect(selectedRoute, !hasRestTimer) { restExpandedOffLog = false }
    var effortPrompt by remember { mutableStateOf(EffortPromptPresentation()) }
    LaunchedEffect(rpePromptSetId, hasRestTimer) {
        effortPrompt = effortPrompt.onPromptSourceChanged(rpePromptSetId, hasRestTimer)
    }
    LaunchedEffect(effortPrompt.confirmingSetId) {
        val setId = effortPrompt.confirmingSetId ?: return@LaunchedEffect
        delay(EFFORT_CONFIRM_HOLD_MILLIS)
        effortPrompt = effortPrompt.onConfirmHoldFinished(setId)
    }
    val showRestBarEffortPrompt = effortPrompt.isVisibleForRestBar(hasRestTimer = hasRestTimer)
    val standalonePromptShowing = effortPrompt.isVisibleForStandalone(hasRestTimer = hasRestTimer, onLogTab = selectedRoute == "log")
    val restBarShowing = standalonePromptShowing || (hasRestTimer && (selectedRoute == "log" || restExpandedOffLog))
    val overlayHost = remember { ScreenOverlayHost() }
    var restBarHeightPx by remember { mutableIntStateOf(0) }
    val restBarHeight = with(LocalDensity.current) { restBarHeightPx.toDp() }
    LaunchedEffect(standalonePromptShowing, hasRestTimer) {
        if (!standalonePromptShowing && !hasRestTimer) restBarHeightPx = 0
    }
    Scaffold(contentWindowInsets = WindowInsets.statusBars) { innerPadding ->
        CompositionLocalProvider(
            LocalHazeState provides hazeState,
            LocalDockHeight provides dockHeight,
            LocalRestClearance provides if (restBarShowing) restBarHeight else 0.dp,
            LocalScreenOverlayHost provides overlayHost,
        ) {
            // In landscape the system bars and cutout sit at the sides; keep content (and the dock) clear of them.
            val sideInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(sideInsets)) {
                RetainedNavContent(
                    selectedRoute = selectedRoute,
                    modifier = Modifier.padding(innerPadding).hazeSource(hazeState),
                )
                overlayHost.content?.let { overlay -> Box(modifier = Modifier.fillMaxSize()) { overlay() } }
                RestTimerOverlay(
                    timer = restTimer,
                    onLogTab = selectedRoute == "log",
                    expandedOffLog = restExpandedOffLog,
                    onExpandedOffLogChange = { restExpandedOffLog = it },
                    onAdjust = logViewModel::adjustRest,
                    onDismiss = {
                        // Skipping or finishing a rest means you are about to log: take them to the logging page.
                        effortPrompt = effortPrompt.onSkipTapped()
                        logViewModel.finishRest()
                        selectedRoute = "log"
                    },
                    onBarHeightChange = { restBarHeightPx = it },
                    showEffortPrompt = showRestBarEffortPrompt,
                    selectedEffortRpe = effortPrompt.displaySelectedRpe,
                    onRateEffort = { rpe ->
                        val (next, accepted) = effortPrompt.onRateTapped(rpe, inRestBar = true)
                        effortPrompt = next
                        if (accepted) logViewModel.rateLastSet(rpe)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = dockHeight),
                )
                AnimatedVisibility(
                    visible = standalonePromptShowing,
                    enter = slideInVertically(TimeGoMotion.navigationInOffset) { it / 2 } + fadeIn(TimeGoMotion.fadeEnter),
                    exit = slideOutVertically(TimeGoMotion.navigationOutOffset) { it / 2 } + fadeOut(TimeGoMotion.fadeExit),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = dockHeight),
                    label = "effortPromptCardVisibility",
                ) {
                    EffortPromptCard(
                        onRate = { rpe ->
                            val (next, accepted) = effortPrompt.onRateTapped(rpe, inRestBar = false)
                            effortPrompt = next
                            if (accepted) logViewModel.rateLastSet(rpe)
                        },
                        onSkip = {
                            effortPrompt = effortPrompt.onSkipTapped()
                            logViewModel.dismissRpePrompt()
                        },
                        selectedRpe = effortPrompt.displaySelectedRpe,
                        modifier = Modifier.onSizeChanged { if (standalonePromptShowing) restBarHeightPx = it.height },
                    )
                }
                TimeGoBottomDock(
                    selectedRoute = selectedRoute,
                    onSelectRoute = { selectedRoute = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { dockHeightPx = it.height },
                )
            }
        }
    }
}

private val FloatingBarShape = G2RoundedCornerShape(28.dp)
private val DockShape = G2RoundedCornerShape(32.dp)
private val DockPillShape = G2RoundedCornerShape(24.dp)

/** The "reps left" prompt on its own, for when no rest bar is showing (rest timer off or deferred). */
@Composable
private fun EffortPromptCard(
    onRate: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    selectedRpe: Int? = null,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .frosted(FloatingBarShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RepsLeftPrompt(onRate = onRate, selectedRpe = selectedRpe)
        TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.End)) { Text("Skip") }
    }
}

private const val REST_MORPH_DAMPING = 1f
private const val REST_MORPH_STIFFNESS = Spring.StiffnessMediumLow
private val RestMorphDpSpec: FiniteAnimationSpec<androidx.compose.ui.unit.Dp> = spring(
    dampingRatio = REST_MORPH_DAMPING,
    stiffness = REST_MORPH_STIFFNESS,
)
private val RestMorphSizeSpec: FiniteAnimationSpec<IntSize> = spring(
    dampingRatio = REST_MORPH_DAMPING,
    stiffness = REST_MORPH_STIFFNESS,
    visibilityThreshold = IntSize.VisibilityThreshold,
)
/** 28.dp matches the bar corner radius and equals half the 56.dp chip size, so it morphs continuously into a true circle without a shape swap. */
private val RestOverlayMorphShape = RoundedCornerShape(28.dp)

private enum class RestOverlayMode { Hidden, Chip, Bar }

/** Hosts the rest timer above the dock: the full bar on the Log tab (or when expanded), a circle at the lower
 *  left elsewhere. Uses context-aware entry/exit and a single frosted container that morphs width between chip and bar. */
@Composable
private fun RestTimerOverlay(
    timer: RestTimerState?,
    onLogTab: Boolean,
    expandedOffLog: Boolean,
    onExpandedOffLogChange: (Boolean) -> Unit,
    onAdjust: (Int) -> Unit,
    onDismiss: () -> Unit,
    onBarHeightChange: (Int) -> Unit,
    showEffortPrompt: Boolean,
    selectedEffortRpe: Int?,
    onRateEffort: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Keep the last timer and visible mode so exit animations still have content and direction after clearing.
    var lastTimer by remember { mutableStateOf<RestTimerState?>(null) }
    if (timer != null) lastTimer = timer
    val mode = when {
        timer == null -> RestOverlayMode.Hidden
        onLogTab || expandedOffLog -> RestOverlayMode.Bar
        else -> RestOverlayMode.Chip
    }
    var lastVisibleMode by remember { mutableStateOf(RestOverlayMode.Bar) }
    if (mode != RestOverlayMode.Hidden) lastVisibleMode = mode

    LaunchedEffect(mode) { if (mode != RestOverlayMode.Bar) onBarHeightChange(0) }

    val isBar = lastVisibleMode == RestOverlayMode.Bar
    AnimatedVisibility(
        visible = mode != RestOverlayMode.Hidden && lastTimer != null,
        modifier = modifier,
        enter = if (isBar) {
            slideInVertically(TimeGoMotion.navigationInOffset) { it / 2 } + fadeIn(TimeGoMotion.fadeEnter)
        } else {
            scaleIn(TimeGoMotion.contentEnter, initialScale = 0.82f, transformOrigin = TransformOrigin.Center) +
                fadeIn(TimeGoMotion.fadeEnter)
        },
        exit = if (isBar) {
            slideOutVertically(TimeGoMotion.navigationOutOffset) { it / 2 } + fadeOut(TimeGoMotion.fadeExit)
        } else {
            scaleOut(TimeGoMotion.contentExit, targetScale = 0.82f, transformOrigin = TransformOrigin.Center) +
                fadeOut(TimeGoMotion.fadeExit)
        },
        label = "restOverlayVisibility",
    ) {
        val shown = lastTimer ?: return@AnimatedVisibility
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { if (isBar) onBarHeightChange(it.height) }
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            val barWidth = (maxWidth - 24.dp).coerceAtLeast(56.dp)
            val containerWidth by animateDpAsState(
                targetValue = if (isBar) barWidth else 56.dp,
                animationSpec = RestMorphDpSpec,
                label = "restMorphWidth",
            )
            val startPad by animateDpAsState(
                targetValue = if (isBar) 12.dp else 16.dp,
                animationSpec = RestMorphDpSpec,
                label = "restMorphStartPad",
            )
            Box(
                modifier = Modifier
                    .padding(start = startPad)
                    .width(containerWidth)
                    .frosted(RestOverlayMorphShape),
            ) {
                AnimatedContent(
                    targetState = isBar,
                    contentAlignment = Alignment.BottomStart,
                    transitionSpec = {
                        fadeIn(TimeGoMotion.fadeEnter) togetherWith fadeOut(TimeGoMotion.fadeExit) using
                            SizeTransform(clip = true) { _, _ -> RestMorphSizeSpec }
                    },
                    label = "restMorphContent",
                ) { expandedBar ->
                    if (expandedBar) {
                        RestTimerBarContent(
                            state = shown,
                            onAdjust = onAdjust,
                            onDismiss = onDismiss,
                            onMinimize = if (onLogTab) null else ({ onExpandedOffLogChange(false) }),
                            showEffortPrompt = showEffortPrompt,
                            selectedEffortRpe = selectedEffortRpe,
                            onRateEffort = onRateEffort,
                            modifier = Modifier
                                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                                .width(barWidth),
                        )
                    } else {
                        RestTimerChipContent(
                            state = shown,
                            onClick = { onExpandedOffLogChange(true) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetainedNavContent(
    selectedRoute: String,
    modifier: Modifier = Modifier,
) {
    val stateHolder = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = selectedRoute,
        transitionSpec = {
            val movingForward = destinations.indexOfRoute(targetState) >= destinations.indexOfRoute(initialState)
            val enter = slideInHorizontally(TimeGoMotion.navigationInOffset) { width -> if (movingForward) width / 5 else -width / 5 } +
                fadeIn(TimeGoMotion.fadeEnter)
            val exit = slideOutHorizontally(TimeGoMotion.navigationOutOffset) { width -> if (movingForward) -width / 5 else width / 5 } +
                fadeOut(TimeGoMotion.fadeExit)
            enter togetherWith exit
        },
        contentKey = { it },
        label = "rootDestinationTransition",
        modifier = modifier.fillMaxSize(),
    ) { route ->
        stateHolder.SaveableStateProvider(route) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (route) {
                    "log" -> com.lsing.timego.ui.log.LogScreen()
                    "progress" -> com.lsing.timego.ui.progress.ProgressScreen()
                    "routines" -> com.lsing.timego.ui.routines.RoutinesScreen()
                }
            }
        }
    }
}

@Composable
private fun TimeGoBottomDock(
    selectedRoute: String,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = destinations.indexOfRoute(selectedRoute).coerceAtLeast(0)
    val shape = DockShape
    val pillShape = DockPillShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .frosted(shape)
                .padding(8.dp),
        ) {
            val tabWidth = maxWidth / destinations.size
            val indicatorX by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "navIndicatorOffset",
            )

            // The active pill slides between tabs; its offset is read in the layout phase, so the spring
            // never recomposes the dock.
            Box(
                modifier = Modifier
                    .offset { IntOffset(indicatorX.roundToPx(), 0) }
                    .width(tabWidth)
                    .height(56.dp)
                    .clip(pillShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), pillShape),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { destination ->
                    val isSelected = selectedRoute == destination.route
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = TimeGoMotion.colorFade,
                        label = "navColor",
                    )
                    val iconScale = remember { Animatable(1f) }
                    var wasSelected by remember { mutableStateOf(isSelected) }
                    LaunchedEffect(isSelected) {
                        if (isSelected && !wasSelected) {
                            iconScale.animateTo(1.10f, tween(durationMillis = 70, easing = LinearOutSlowInEasing))
                            iconScale.animateTo(1f, TimeGoMotion.rotate)
                        }
                        wasSelected = isSelected
                    }
                    val iconAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0.80f,
                        animationSpec = TimeGoMotion.fadeEnter,
                        label = "navIconAlpha",
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(pillShape)
                            .then(if (isSelected) Modifier else Modifier.tactilePress(pressedScale = 0.94f))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectRoute(destination.route) },
                            )
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = destination.label
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale.value
                                    scaleY = iconScale.value
                                    alpha = iconAlpha
                                },
                        )
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun List<TimeGoDestination>.indexOfRoute(route: String): Int = indexOfFirst { it.route == route }
