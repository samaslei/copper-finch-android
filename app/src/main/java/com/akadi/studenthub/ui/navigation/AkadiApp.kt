package com.akadi.studenthub.ui.navigation

import androidx.compose.runtime.mutableIntStateOf
import androidx.navigation.NavBackStackEntry
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CoroutineStart
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.lifecycle.compose.LifecycleStartEffect
import com.akadi.studenthub.data.sync.settledChanges
import com.akadi.studenthub.ui.screens.home.accountLabel
import kotlin.time.Duration.Companion.seconds
import com.akadi.studenthub.ui.screens.profile.SignInSheet
import com.akadi.studenthub.ui.screens.start.CoachAccount
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import com.akadi.studenthub.ui.components.Celebration
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.rememberSfx
import com.akadi.studenthub.data.SubjectState
import com.akadi.studenthub.ui.screens.start.LocalCoach
import com.akadi.studenthub.ui.screens.start.COACH_STEPS
import com.akadi.studenthub.ui.screens.start.CoachPlace
import com.akadi.studenthub.ui.screens.start.CoachEvent
import com.akadi.studenthub.ui.screens.start.CoachCard
import com.akadi.studenthub.ui.screens.start.CoachWelcome
import com.akadi.studenthub.ui.screens.start.CoachLock
import com.akadi.studenthub.ui.screens.start.CoachTargets
import com.akadi.studenthub.ui.screens.start.LocalCoachTargets
import com.akadi.studenthub.ui.screens.start.COACH_UI
import com.akadi.studenthub.ui.screens.start.coachPart
import com.akadi.studenthub.ui.screens.start.coachTarget
import com.akadi.studenthub.data.sync.sendFeedback
import com.akadi.studenthub.data.sync.deleteAccount
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.akadi.studenthub.BuildConfig
import com.akadi.studenthub.ui.whatsnew.WhatsNewDialog
import com.akadi.studenthub.ui.whatsnew.unseen
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.data.AkadiUiState
import com.akadi.studenthub.data.AkadiViewModel
import com.akadi.studenthub.data.NewSubject
import com.akadi.studenthub.ui.screens.schedule.ScheduleActions
import com.akadi.studenthub.ui.screens.focus.FocusActions
import com.akadi.studenthub.ui.screens.focus.FocusScreen
import com.akadi.studenthub.ui.screens.profile.ProfileScreen
import com.akadi.studenthub.AkadiApplication
import androidx.compose.ui.platform.LocalContext
import com.akadi.studenthub.ui.screens.schedule.ScheduleScreen
import com.akadi.studenthub.ui.screens.addsubject.AddSubjectScreen
import com.akadi.studenthub.ui.screens.start.EmptyState
import com.akadi.studenthub.ui.screens.start.LoadingState
import com.akadi.studenthub.ui.screens.start.NewTermSheet
import com.akadi.studenthub.ui.screens.start.NoSubjectsState
import com.akadi.studenthub.ui.screens.start.NoTermState
import com.akadi.studenthub.ui.shapes.SubjectShape
import com.akadi.studenthub.ui.screens.home.HomeScreen
import com.akadi.studenthub.ui.screens.home.HomeLayout
import com.akadi.studenthub.ui.screens.subject.SubjectActions
import com.akadi.studenthub.ui.screens.subject.SubjectScreen
import com.akadi.studenthub.ui.screens.subjects.SubjectsScreen
import com.akadi.studenthub.ui.theme.AkColor
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.akadi.studenthub.reminders.ClassReminders

private const val SUBJECT_ROUTE = "subject/{id}"
private const val ADD_SUBJECT_ROUTE = "subjects/new"
private const val EDIT_SUBJECT_ROUTE = "subject/{id}/edit"
private val NO_BAR = setOf(SUBJECT_ROUTE, ADD_SUBJECT_ROUTE, EDIT_SUBJECT_ROUTE)
private val SLIDE = tween<IntOffset>(300, easing = FastOutSlowInEasing)
private val RISE = tween<IntOffset>(280, easing = FastOutSlowInEasing)

internal fun NavController.openTab(dest: Destination) {
    // Subject pages sit above the tabs; leave every one first, or they are saved with the tab and reopen on it.
    while (currentDestination?.route in NO_BAR) if (!popBackStack()) break
    navigate(dest.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        // Home is always at the bottom and has no saved screens; restoring could bring back the tab just left.
        restoreState = dest != Destination.Home
    }
}

/** Drops every tab's saved screens. Not Home's: clearing it makes the next tap on Home reopen the tab just left. */
internal fun NavController.forgetTabs() =
    Destination.entries.filter { it != Destination.Home }.forEach { clearBackStack(it.route) }

/** Home with nothing behind it and no tab's saved screens, so none can reopen on a subject that is gone. */
internal fun NavController.startOver() {
    forgetTabs()
    navigate(Destination.Home.route) { popUpTo(graph.findStartDestination().id) { inclusive = true } }
}

/** For a subject page whose subject is gone, such as one deleted on another phone: back to where it was opened. */
@Composable
private fun NavController.LeaveIfOpen(entry: NavBackStackEntry) {
    val top by currentBackStackEntryAsState()
    if (top?.id == entry.id) LaunchedEffect(entry.id) { popBackStack() }
}

@Composable
fun AkadiApp(
    vm: AkadiViewModel = viewModel(factory = AkadiViewModel.Factory),
    openRoute: String? = null,
    onOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination
    val uiState by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var newTerm by rememberSaveable { mutableStateOf(false) }
    // Profile has two sides; going to its tab always lands on the account side.
    var inSettings by rememberSaveable { mutableStateOf(false) }
    val openTab: (Destination) -> Unit = { if (it == Destination.Profile) inSettings = false; navController.openTab(it) }
    val showBar = current?.route !in NO_BAR
    val openSubject: (String) -> Unit = { navController.navigate("subject/$it") }
    val addSubject: () -> Unit = { navController.navigate(ADD_SUBJECT_ROUTE) }
    val container = (LocalContext.current.applicationContext as AkadiApplication).container
    val settings = container.settings
    val account = container.account
    val sync = container.sync
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Refused or not, reminders keep being scheduled; they just aren't shown.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    // Auto sync: when the app opens or comes back, right after signing in, and a few seconds after any change.
    val userId = account.session?.userId
    val canSync = userId != null && sync.configured
    LifecycleStartEffect(userId) {
        if (canSync) scope.launch { sync.run(catchUp = true) }
        onStopOrDispose {}
    }
    LaunchedEffect(userId) { if (canSync) vm.state.settledChanges(3.seconds).collect { sync.run() } }

    // Another account has other subjects, so no page or tab may reopen on one of the last account's.
    var lastUser by rememberSaveable { mutableStateOf(userId) }
    LaunchedEffect(userId) {
        if (userId != lastUser) {
            lastUser = userId
            if (navController.currentDestination?.route in NO_BAR) navController.startOver()
            else navController.forgetTabs()
        }
    }

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val sfx = rememberSfx { settings.sound }
    val view = LocalView.current
    SideEffect { view.isHapticFeedbackEnabled = settings.haptics == 1 }
    var celebrate by remember { mutableStateOf(false) }

    // The guide: a welcome, then steps on a sample semester, each done when it's tried or on Next.
    val showcase = container.showcase
    val guideOn = settings.tourDone == 0
    // Leaving the sample: back to Home on the student's own records, as the sample's screens are gone.
    val leaveSample = { scope.launch { runCatching { navController.startOver() }; showcase.end() } }
    if (guideOn && settings.tourStep == 0) {
        // Filling the sample takes a moment; neither button may act again until it's done.
        var starting by remember { mutableStateOf(false) }
        CoachWelcome(
            onStart = {
                starting = true
                scope.launch {
                    try {
                        showcase.start()
                        runCatching { navController.openTab(Destination.Home) }
                        settings.tourStep = 1
                    } finally {
                        starting = false
                    }
                }
            },
            onSkip = {
                // someone new has nothing to catch up on
                if (settings.seenVersion == 0) settings.seenVersion = BuildConfig.VERSION_CODE
                settings.tourDone = 1
                // replayed from inside the guide: the sample must not stay behind as if it were theirs
                if (showcase.running.value) leaveSample()
            },
            enabled = !starting,
        )
        return
    }
    // What's new: after an update, once the guide is done. A new install's guide covers it, so mark it seen.
    LaunchedEffect(guideOn) { if (guideOn && settings.seenVersion == 0) settings.seenVersion = BuildConfig.VERSION_CODE }
    val news = if (guideOn) emptyList() else unseen(settings.seenVersion, BuildConfig.VERSION_CODE)
    if (news.isNotEmpty()) WhatsNewDialog(news) { settings.seenVersion = BuildConfig.VERSION_CODE }

    val data = (uiState as? AkadiUiState.Ready)?.data
    val stepIndex = if (guideOn) settings.tourStep - 1 else -1
    // "Plan your final" starts from the list: the subject left open by the step before may already be graded.
    var ledStep by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(stepIndex) {
        if (stepIndex != ledStep) {
            ledStep = stepIndex
            if (COACH_STEPS.getOrNull(stepIndex)?.event == CoachEvent.TargetPicked && navController.currentDestination?.route in NO_BAR) {
                openTab(Destination.Subjects)
            }
        }
    }
    val endGuide = { finished: Boolean ->
        settings.tourDone = 1
        settings.tourStep = 0
        leaveSample()
        if (finished) scope.launch { snackbar.showSnackbar("That's the guide done. Replay it from the settings on Profile any time.") }
    }
    // After the last step: offer an account, unless the student already has one.
    if (stepIndex >= COACH_STEPS.size) {
        LaunchedEffect(Unit) { leaveSample() }
        // true creates an account, false signs in to one
        var signing by rememberSaveable { mutableStateOf<Boolean?>(null) }
        LaunchedEffect(account.session) { if (account.session != null) endGuide(true) }
        CoachAccount(account.configured, onCreate = { signing = true }, onSignIn = { signing = false }, onNotNow = { endGuide(true) })
        signing?.let { create -> SignInSheet(account, create, onDismiss = { signing = null }) }
        return
    }
    val coach: (CoachEvent) -> Unit = { event ->
        if (COACH_STEPS.getOrNull(stepIndex)?.event == event) {
            settings.tourStep = stepIndex + 2
            // After the action's own sound, as the next card slides up.
            scope.launch { delay(300); sfx(Sfx.Blip) }
        }
    }

    // While a step runs, the screen is held to it: its control is ringed and other taps wait.
    val coachTargets = remember { CoachTargets() }
    val coachStep = COACH_STEPS.getOrNull(stepIndex)
    val coachPartAt = coachStep?.let { coachPart(it, coachTargets.present) }
    val held = coachPartAt?.let { coachStep.parts[it].targets }
    val heldNote = "Try the ringed control, or tap Next."
    val onHeld: () -> Unit = {
        if (snackbar.currentSnackbarData?.visuals?.message != heldNote) scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(heldNote)
        }
    }

    CompositionLocalProvider(LocalCoach provides coach, LocalSfx provides sfx, LocalCoachTargets provides coachTargets) {
    CoachLock(coachTargets, held, onHeld) {
    Scaffold(
        containerColor = AkColor.Bg,
        snackbarHost = { SnackbarHost(snackbar, Modifier.coachTarget(COACH_UI)) },
        bottomBar = {
            if (showBar) {
                InkPillBar(
                    selected = Destination.entries.firstOrNull { d -> current?.hierarchy?.any { it.route == d.route } == true },
                    onOpen = { if (current?.hierarchy?.any { r -> r.route == it.route } != true) sfx(Sfx.Tap); openTab(it) },
                )
            }
        },
    ) { padding ->
        val ready = uiState as? AkadiUiState.Ready
        val state = ready?.data

        val noTerm = @Composable {
            NoTermState(
                onStartTerm = { newTerm = true },
                onLoadSample = if (BuildConfig.DEBUG) vm::loadSample else null,
            )
        }

        /** Shows [content] once records load and a term exists; otherwise the matching state. */
        @Composable
        fun WithTerm(needSubjects: Boolean, archiveOk: Boolean = false, content: @Composable (AkadiState) -> Unit) {
            when {
                uiState is AkadiUiState.Loading -> LoadingState()
                uiState is AkadiUiState.Failed -> EmptyState(
                    shape = SubjectShape.Sunny,
                    title = "Something went wrong",
                    body = (uiState as AkadiUiState.Failed).message + " Your data is still on this phone.",
                    action = "Try again",
                    onAction = { navController.navigate(Destination.Home.route) { popUpTo(0) } },
                )
                state == null -> noTerm()
                // a new, still empty semester doesn't hide the others
                archiveOk && (state.terms.size > 1 || state.terms.size == 1 && state.currentOrNull?.subjects?.isEmpty() != true) -> content(state)
                state.currentOrNull == null -> noTerm()
                needSubjects && state.current.subjects.isEmpty() -> NoSubjectsState(state.current, onAddSubject = addSubject)
                else -> content(state)
            }
        }

        Column(Modifier.padding(padding)) {
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.weight(1f),
            // Subject screens slide in from the right over a list that eases back; a new tab rises in as the capsule glides.
            enterTransition = {
                if (targetState.destination.route in NO_BAR) slideInHorizontally(SLIDE) { it } else slideInVertically(RISE) { it / 40 } + fadeIn(tween(280))
            },
            exitTransition = {
                if (targetState.destination.route in NO_BAR) slideOutHorizontally(SLIDE) { -it / 4 } + fadeOut(tween(200)) else fadeOut(tween(150))
            },
            popEnterTransition = {
                if (initialState.destination.route in NO_BAR) slideInHorizontally(SLIDE) { -it / 4 } + fadeIn(tween(200)) else fadeIn(tween(200))
            },
            popExitTransition = { if (initialState.destination.route in NO_BAR) slideOutHorizontally(SLIDE) { it } else fadeOut(tween(150)) },
        ) {
            composable(Destination.Home.route) {
                WithTerm(needSubjects = true) { s ->
                    HomeScreen(
                        state = s,
                        onOpenSubject = openSubject,
                        onOpenProfile = { openTab(Destination.Profile) },
                        onStartFocus = { navController.openTab(Destination.Focus) },
                        onOpenTasks = { navController.openTab(Destination.Schedule) },
                        // the guide points at cards, so it shows them all and holds them still
                        layout = if (guideOn) HomeLayout.DEFAULT else HomeLayout.decode(settings.homeOrder, settings.homeHidden),
                        canEdit = !guideOn,
                        onLayoutChange = { settings.homeOrder = it.encode().first; settings.homeHidden = it.encode().second },
                        editHintSeen = settings.homeEditSeen == 1,
                        onEditUsed = { settings.homeEditSeen = 1 },
                        account = accountLabel(userId != null, ended = account.ended, failed = sync.error != null, synced = sync.configured && sync.lastSynced != null),
                    )
                }
            }
            composable(Destination.Subjects.route) {
                WithTerm(needSubjects = true, archiveOk = true) { s ->
                    SubjectsScreen(
                        s,
                        onOpenSubject = openSubject,
                        onAddSubject = addSubject,
                        onNewTerm = { newTerm = true },
                        onFinishTerm = { vm.finishTerm(it); sfx(Sfx.Finish); celebrate = true },
                        canFinish = !guideOn,
                        onlyCurrent = guideOn && stepIndex > 0,
                        onSetDates = { id, start, end -> vm.setTermDates(id, start, end); coach(CoachEvent.TermChanged) },
                    )
                }
            }
            composable(ADD_SUBJECT_ROUTE) {
                WithTerm(needSubjects = false) { s ->
                    val term = s.current
                    AddSubjectScreen(
                        termLabel = term.label,
                        initial = NewSubject("", weights = settings.weights),
                        others = term.subjects,
                        onAdd = { input ->
                            vm.addSubject(term.id, input) { id ->
                                sfx(Sfx.Save)
                                coach(CoachEvent.SubjectAdded)
                                navController.navigate("subject/$id") { popUpTo(ADD_SUBJECT_ROUTE) { inclusive = true } }
                            }
                        },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable(SUBJECT_ROUTE) { entry ->
                WithTerm(needSubjects = false, archiveOk = true) { s ->
                    SubjectScreen(
                        state = s,
                        defaultScale = settings.scale,
                        startId = entry.arguments?.getString("id").orEmpty(),
                        actions = SubjectActions(
                            setMidterm = { id, grade -> vm.setMidterm(id, grade); if (grade != null) { sfx(Sfx.Save); coach(CoachEvent.GradeSet) } },
                            setFinal = { id, grade -> vm.setFinal(id, grade); if (grade != null) { sfx(Sfx.Save); coach(CoachEvent.GradeSet) } },
                            resolveInc = vm::resolveInc,
                            setWeights = vm::setWeights,
                            setDropped = vm::setDropped,
                            edit = { navController.navigate("subject/$it/edit") },
                            delete = { vm.deleteSubject(it) {}; sfx(Sfx.Delete) },
                            saveScores = { id, sheet -> vm.saveScores(id, sheet); if (sheet.midterm.percent != null || sheet.finals.percent != null) coach(CoachEvent.GradeSet) },
                        ),
                        onBack = { navController.popBackStack() },
                        onGone = { navController.LeaveIfOpen(entry) },
                    )
                }
            }
            composable(EDIT_SUBJECT_ROUTE) { entry ->
                WithTerm(needSubjects = false, archiveOk = true) { s ->
                    val subject = s.subject(entry.arguments?.getString("id").orEmpty())
                    if (subject == null) navController.LeaveIfOpen(entry) else {
                        AddSubjectScreen(
                            termLabel = s.termOf(subject.id)?.label.orEmpty(),
                            initial = NewSubject(subject.name, subject.code, subject.units, subject.shape, subject.weights),
                            editing = true,
                            others = s.termOf(subject.id)?.subjects.orEmpty().filter { it.id != subject.id },
                            onAdd = { input -> vm.updateSubject(subject.id, input) { navController.popBackStack(); sfx(Sfx.Save) } },
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
            composable(Destination.Schedule.route) {
                if (state == null) LoadingState() else ScheduleScreen(
                    state,
                    ScheduleActions(
                        toggle = { id, done ->
                            vm.setWorkDone(id, done)
                            if (done) {
                                sfx(Sfx.Tick); coach(CoachEvent.WorkTicked)
                                // a mis-tap is one tap from undone
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    if (snackbar.showSnackbar("Marked done", actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) { vm.setWorkDone(id, false); sfx(Sfx.Undo) }
                                }
                            }
                        },
                        saveWork = { id, input, done -> vm.saveWorkItem(id, input) { done(); sfx(Sfx.Save); coach(CoachEvent.WorkSaved) } },
                        deleteWork = { vm.deleteWorkItem(it); sfx(Sfx.Delete) },
                        saveClass = { id, input, done ->
                            vm.saveClassTime(id, input) {
                                done()
                                sfx(Sfx.Save)
                                coach(CoachEvent.ClassSaved)
                                // Ask once, when a saved class first has a reminder to show.
                                if (input.remindMinutes > 0 && settings.notifyAsked == 0 && ClassReminders.needsPermission(context)) {
                                    settings.notifyAsked = 1
                                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        },
                        deleteClass = { vm.deleteClassTime(it); sfx(Sfx.Delete) },
                    ),
                )
            }
            composable(Destination.Focus.route) {
                if (state == null) LoadingState() else FocusScreen(
                    state,
                    workMinutes = settings.pomodoroMinutes,
                    breakMinutes = settings.breakMinutes,
                    actions = FocusActions(
                        start = { mode, subject ->
                            vm.startFocus(mode, subject, settings.pomodoroMinutes * 60, settings.breakMinutes * 60)
                            sfx(Sfx.Start)
                            coach(CoachEvent.FocusStarted)
                        },
                        setRunning = vm::setFocusRunning,
                        end = vm::endFocus,
                        setWorkMinutes = { settings.pomodoroMinutes = it },
                        setBreakMinutes = { settings.breakMinutes = it },
                    ),
                )
            }
            composable(Destination.Profile.route) {
                val clearPhone = {
                    // Signed out first, so a sync that is running stops instead of writing to the emptied space.
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { account.signOut() }
                    vm.clearAll {
                        settings.reset()
                        sync.reset()
                        navController.navigate(Destination.Home.route) { popUpTo(0) }
                    }
                }
                ProfileScreen(
                    settings, account, sync,
                    term = state?.currentOrNull,
                    onSetDates = { id, start, end -> vm.setTermDates(id, start, end); sfx(Sfx.Save) },
                    onClearAll = clearPhone,
                    // only this account's space goes; the guest's records stay
                    onDeleteAccount = {
                        val id = account.session?.userId
                        // Once the server has deleted it, this phone is cleared even if the screen goes away.
                        withContext(NonCancellable) {
                            container.api.deleteAccount()
                            account.signOut()
                            container.spaces.clear(id)
                        }
                        navController.navigate(Destination.Home.route) { popUpTo(0) }
                    },
                    onSendFeedback = { container.api.sendFeedback(it) },
                    inSettings = inSettings,
                    onSettings = { inSettings = it },
                    onReplayTour = { settings.tourDone = 0; settings.tourStep = 0 },
                )
            }
        }
        // After NavHost, so its graph is set before a tapped reminder opens a tab.
        LaunchedEffect(openRoute) {
            Destination.entries.firstOrNull { it.route == openRoute }?.let { openTab(it); onOpened() }
        }

        if (stepIndex in COACH_STEPS.indices) {
            AnimatedContent(
                targetState = stepIndex,
                transitionSpec = {
                    (slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200))) togetherWith
                        (slideOutVertically(tween(200)) { it } + fadeOut(tween(150)))
                },
                label = "coach",
            ) { i ->
                CoachCard(
                    i,
                    part = if (i == stepIndex) coachPartAt ?: 0 else 0,
                    onShowMe = {
                        val current = data?.currentOrNull
                        val subjects = current?.subjects.orEmpty()
                        when (COACH_STEPS[i].place) {
                            CoachPlace.NewTerm -> if (current == null) newTerm = true else navController.openTab(Destination.Subjects)
                            CoachPlace.AddSubject -> if (current == null) newTerm = true else addSubject()
                            CoachPlace.Subject -> subjects.firstOrNull()?.let { openSubject(it.id) } ?: navController.openTab(Destination.Subjects)
                            CoachPlace.MidtermOnlySubject -> (subjects.firstOrNull { it.status == SubjectState.MidtermOnly } ?: subjects.firstOrNull())
                                ?.let { openSubject(it.id) } ?: navController.openTab(Destination.Subjects)
                            CoachPlace.Subjects -> navController.openTab(Destination.Subjects)
                            CoachPlace.Home -> navController.openTab(Destination.Home)
                            CoachPlace.Tasks -> navController.openTab(Destination.Schedule)
                            CoachPlace.Focus -> navController.openTab(Destination.Focus)
                            CoachPlace.Profile -> openTab(Destination.Profile)
                        }
                    },
                    onNext = { settings.tourStep = i + 2 },
                    onEnd = { endGuide(false) },
                )
            }
        }
        }

        if (celebrate) Celebration(onDone = { celebrate = false })

        if (newTerm && state != null) {
            NewTermSheet(
                existing = state.terms,
                onCreate = { key -> vm.createTerm(key) { newTerm = false; coach(CoachEvent.TermChanged) } },
                onDismiss = { newTerm = false },
            )
        }
    }
    }
    }
}
