package com.uniplan.app.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.uniplan.app.ui.achievements.AchievementScreen
import com.uniplan.app.ui.achievements.AchievementViewModel
import com.uniplan.app.ui.coinjar.CoinJarScreen
import com.uniplan.app.ui.components.BottomNavItem
import com.uniplan.app.ui.components.TiimoBottomBar
import com.uniplan.app.ui.coinjar.CoinJarViewModel
import com.uniplan.app.ui.focus.FocusScreen
import com.uniplan.app.ui.focus.FocusViewModel
import com.uniplan.app.ui.mood.MoodHistoryScreen
import com.uniplan.app.ui.mood.MoodHistoryViewModel
import com.uniplan.app.ui.navigation.Screen
import com.uniplan.app.ui.notes.NoteFormScreen
import com.uniplan.app.ui.notes.NoteFormViewModel
import com.uniplan.app.ui.notes.NoteListScreen
import com.uniplan.app.ui.notes.NoteListViewModel
import com.uniplan.app.ui.onboarding.OnboardingScreen
import com.uniplan.app.ui.onboarding.OnboardingViewModel
import com.uniplan.app.ui.schedule.*
import com.uniplan.app.ui.search.SearchScreen
import com.uniplan.app.ui.search.SearchViewModel
import com.uniplan.app.ui.settings.*
import com.uniplan.app.ui.stats.StatsScreen
import com.uniplan.app.ui.stats.StatsViewModel
import com.uniplan.app.ui.tasks.*
import com.uniplan.app.ui.theme.UniPlanTheme
import com.uniplan.app.ui.timeline.TimeBlockFormScreen
import com.uniplan.app.ui.timeline.TimeBlockFormViewModel
import com.uniplan.app.ui.today.TodayScreen
import com.uniplan.app.ui.today.TodayViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val themeMode by mainViewModel.themeMode.collectAsState()
            val accentColor by mainViewModel.accentColor.collectAsState()
            val dynamicColor by mainViewModel.dynamicColor.collectAsState()
            val isDark = when (themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }

            UniPlanTheme(
                darkTheme = isDark,
                accentColor = accentColor,
                dynamicColor = dynamicColor
            ) {
                val onboardingDoneState by mainViewModel.onboardingDone.collectAsState()

                if (onboardingDoneState != null) {
                    UniPlanAppContent(startDestination = if (onboardingDoneState == true) Screen.Today.route else Screen.Onboarding.route)
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniPlanAppContent(startDestination: String) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomBarRoutes = listOf(
        Screen.Today.route,
        Screen.Schedule.route,
        Screen.Tasks.route,
        Screen.Stats.route,
        Screen.Settings.route
    )

    val bottomItems = listOf(
        BottomNavItem(Screen.Today.route, "Hôm nay", Icons.Rounded.Home),
        BottomNavItem(Screen.Schedule.route, "Lịch", Icons.Rounded.CalendarMonth),
        BottomNavItem(Screen.Tasks.route, "Việc", Icons.Rounded.Checklist),
        BottomNavItem(Screen.Stats.route, "Thống kê", Icons.Rounded.Insights),
        BottomNavItem(Screen.Settings.route, "Cài đặt", Icons.Rounded.Settings)
    )

    Scaffold(
        // Mỗi màn tự xử lý status bar; thanh điều hướng tự xử lý navigation bar
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute in bottomBarRoutes) {
                TiimoBottomBar(
                    items = bottomItems,
                    currentRoute = currentRoute,
                    centerIcon = Icons.Rounded.AutoAwesome,
                    centerLabel = "Trợ lý AI",
                    onCenterClick = { navController.navigate(Screen.Assistant.createRoute(false)) },
                    onSelect = { item ->
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding)
        ) {
            composable(Screen.Onboarding.route) {
                val vm: OnboardingViewModel = hiltViewModel()
                OnboardingScreen(viewModel = vm, onFinished = {
                    navController.navigate(Screen.Today.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                })
            }

            composable(Screen.Today.route) {
                val vm: TodayViewModel = hiltViewModel()
                TodayScreen(
                    viewModel = vm,
                    onNavigateToSchedule = { navController.navigate(Screen.Schedule.route) },
                    onNavigateToTasks = { navController.navigate(Screen.Tasks.route) },
                    onNavigateToCoinJar = { navController.navigate(Screen.CoinJar.route) },
                    onNavigateToClassForm = { id -> navController.navigate(Screen.ClassForm.createRoute(id)) },
                    onNavigateToTaskForm = { id -> navController.navigate(Screen.TaskForm.createRoute(id)) },
                    onNavigateToExamForm = { id -> navController.navigate(Screen.ExamForm.createRoute(id)) },
                    onNavigateToTimeBlockForm = { id -> navController.navigate(Screen.TimeBlockForm.createRoute(id)) },
                    onNavigateToCreateSemester = { navController.navigate(Screen.SemesterList.route) },
                    onNavigateToSearch = { navController.navigate(Screen.Search.route) },
                    onNavigateToNoteForm = { id -> navController.navigate(Screen.NoteForm.createRoute(id)) },
                    onNavigateToMoodHistory = { navController.navigate(Screen.MoodHistory.route) },
                    onStartFocus = { id -> navController.navigate(Screen.Focus.createRoute(id)) },
                    onOpenAssistant = { navController.navigate(Screen.Assistant.createRoute(false)) },
                    onOpenAssistantVoice = { navController.navigate(Screen.Assistant.createRoute(true)) },
                    onOpenAcademic = { navController.navigate(Screen.Academic.route) },
                    onOpenStudyPlan = { navController.navigate(Screen.StudyPlan.route) },
                    onOpenGroup = { navController.navigate(Screen.Group.route) }
                )
            }

            composable(Screen.Academic.route) {
                val vm: com.uniplan.app.ui.academic.AcademicViewModel = hiltViewModel()
                com.uniplan.app.ui.academic.AcademicScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onLinkSlink = { navController.navigate(Screen.SlinkSync.route) },
                    onOpenStudyPlan = { navController.navigate(Screen.StudyPlan.route) }
                )
            }

            composable(Screen.StudyPlan.route) {
                val vm: com.uniplan.app.ui.plan.StudyPlanViewModel = hiltViewModel()
                com.uniplan.app.ui.plan.StudyPlanScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onAddExam = { navController.navigate(Screen.ExamForm.createRoute(0L)) },
                    onStartFocus = { navController.navigate(Screen.Focus.createRoute(0L)) }
                )
            }

            composable(Screen.Group.route) {
                val vm: com.uniplan.app.ui.group.GroupViewModel = hiltViewModel()
                com.uniplan.app.ui.group.GroupScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.Assistant.route,
                arguments = listOf(navArgument("voice") { type = NavType.BoolType; defaultValue = false })
            ) { backStackEntry ->
                val vm: com.uniplan.app.ui.assistant.AssistantViewModel = hiltViewModel()
                com.uniplan.app.ui.assistant.AssistantScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    startWithVoice = backStackEntry.arguments?.getBoolean("voice") ?: false
                )
            }

            composable(Screen.Schedule.route) {
                val vm: ScheduleViewModel = hiltViewModel()
                ScheduleScreen(
                    viewModel = vm,
                    onNavigateToClassDetail = { sessionId, _ ->
                        navController.navigate(Screen.ClassForm.createRoute(sessionId))
                    },
                    onNavigateToClassForm = { id -> navController.navigate(Screen.ClassForm.createRoute(id)) },
                    onNavigateToTimeBlockForm = { id -> navController.navigate(Screen.TimeBlockForm.createRoute(id)) },
                    onOpenSlinkSync = { navController.navigate(Screen.SlinkSync.route) }
                )
            }

            composable(Screen.SlinkSync.route) {
                val vm: com.uniplan.app.ui.slink.SlinkSyncViewModel = hiltViewModel()
                com.uniplan.app.ui.slink.SlinkSyncScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onFinished = { navController.popBackStack() }
                )
            }

            composable(Screen.Tasks.route) {
                val vm: TasksViewModel = hiltViewModel()
                TasksScreen(
                    viewModel = vm,
                    onNavigateToTaskForm = { id -> navController.navigate(Screen.TaskForm.createRoute(id)) },
                    onNavigateToExamForm = { id -> navController.navigate(Screen.ExamForm.createRoute(id)) },
                    onStartFocus = { id -> navController.navigate(Screen.Focus.createRoute(id)) }
                )
            }

            composable(Screen.Stats.route) {
                val vm: StatsViewModel = hiltViewModel()
                StatsScreen(
                    viewModel = vm,
                    onNavigateToCoinJar = { navController.navigate(Screen.CoinJar.route) },
                    onNavigateToFocus = { navController.navigate(Screen.Focus.createRoute(0L)) },
                    onNavigateToAchievements = { navController.navigate(Screen.Achievements.route) },
                    onNavigateToMoodHistory = { navController.navigate(Screen.MoodHistory.route) },
                    onOpenAcademic = { navController.navigate(Screen.Academic.route) },
                    onOpenStudyPlan = { navController.navigate(Screen.StudyPlan.route) },
                    onOpenGroup = { navController.navigate(Screen.Group.route) }
                )
            }

            composable(Screen.Settings.route) {
                val vm: SettingsViewModel = hiltViewModel()
                SettingsScreen(
                    viewModel = vm,
                    onNavigateToSemesters = { navController.navigate(Screen.SemesterList.route) },
                    onNavigateToSubjects = { navController.navigate(Screen.SubjectList.route) },
                    onNavigateToPeriods = { navController.navigate(Screen.PeriodConfig.route) },
                    onNavigateToReminders = { navController.navigate(Screen.ReminderSettings.route) },
                    onNavigateToBackup = { navController.navigate(Screen.Backup.route) },
                    onNavigateToNotes = { navController.navigate(Screen.NoteList.route) },
                    onNavigateToAchievements = { navController.navigate(Screen.Achievements.route) }
                )
            }

            composable(Screen.SemesterList.route) {
                val vm: SemesterListViewModel = hiltViewModel()
                SemesterListScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.SubjectList.route) {
                val vm: SubjectListViewModel = hiltViewModel()
                SubjectListScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.PeriodConfig.route) {
                val vm: PeriodConfigViewModel = hiltViewModel()
                PeriodConfigScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.ReminderSettings.route) {
                val vm: ReminderSettingsViewModel = hiltViewModel()
                ReminderSettingsScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.Backup.route) {
                val vm: BackupViewModel = hiltViewModel()
                BackupScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.CoinJar.route) {
                val vm: CoinJarViewModel = hiltViewModel()
                CoinJarScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.ClassForm.route,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType; defaultValue = 0L })
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: 0L
                val vm: ClassFormViewModel = hiltViewModel()
                ClassFormScreen(viewModel = vm, sessionId = sessionId, onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.TaskForm.route,
                arguments = listOf(navArgument("taskId") { type = NavType.LongType; defaultValue = 0L })
            ) { backStackEntry ->
                val taskId = backStackEntry.arguments?.getLong("taskId") ?: 0L
                val vm: TaskFormViewModel = hiltViewModel()
                TaskFormScreen(viewModel = vm, taskId = taskId, onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.ExamForm.route,
                arguments = listOf(navArgument("examId") { type = NavType.LongType; defaultValue = 0L })
            ) { backStackEntry ->
                val examId = backStackEntry.arguments?.getLong("examId") ?: 0L
                val vm: ExamFormViewModel = hiltViewModel()
                ExamFormScreen(viewModel = vm, examId = examId, onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.TimeBlockForm.route,
                arguments = listOf(navArgument("blockId") { type = NavType.LongType; defaultValue = 0L })
            ) { backStackEntry ->
                val blockId = backStackEntry.arguments?.getLong("blockId") ?: 0L
                val vm: TimeBlockFormViewModel = hiltViewModel()
                TimeBlockFormScreen(viewModel = vm, blockId = blockId, onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.Focus.route,
                arguments = listOf(navArgument("taskId") { type = NavType.LongType; defaultValue = 0L })
            ) { backStackEntry ->
                val taskId = backStackEntry.arguments?.getLong("taskId") ?: 0L
                val vm: FocusViewModel = hiltViewModel()
                FocusScreen(viewModel = vm, taskId = taskId, onBack = { navController.popBackStack() })
            }

            composable(Screen.MoodHistory.route) {
                val vm: MoodHistoryViewModel = hiltViewModel()
                MoodHistoryScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.NoteList.route) {
                val vm: NoteListViewModel = hiltViewModel()
                NoteListScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onNavigateToNoteForm = { id -> navController.navigate(Screen.NoteForm.createRoute(id)) }
                )
            }

            composable(
                route = Screen.NoteForm.route,
                arguments = listOf(navArgument("noteId") { type = NavType.LongType; defaultValue = 0L })
            ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
                val vm: NoteFormViewModel = hiltViewModel()
                NoteFormScreen(viewModel = vm, noteId = noteId, onBack = { navController.popBackStack() })
            }

            composable(Screen.Achievements.route) {
                val vm: AchievementViewModel = hiltViewModel()
                AchievementScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Screen.Search.route) {
                val vm: SearchViewModel = hiltViewModel()
                SearchScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onNavigateToTask = { id -> navController.navigate(Screen.TaskForm.createRoute(id)) },
                    onNavigateToNote = { id -> navController.navigate(Screen.NoteForm.createRoute(id)) }
                )
            }
        }
    }
}
