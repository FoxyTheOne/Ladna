package app.planner.navigation

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.planner.R
import app.planner.common.PageWidth
import app.planner.common.UiLink
import app.planner.common.UiMessage
import app.planner.common.fittingStyle
import app.planner.common.isWideWindow
import app.planner.common.resolve
import app.planner.common.windowWidth
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.model.Reminder
import app.planner.feature.diary.DiaryDayScreen
import app.planner.feature.diary.DiaryFeedScreen
import app.planner.feature.diary.DiaryLockGate
import app.planner.feature.goals.GoalScreen
import app.planner.feature.goals.GoalsScreen
import app.planner.feature.habits.HabitsScreen
import app.planner.feature.lists.ListDetailScreen
import app.planner.feature.lists.ListsOverviewScreen
import app.planner.feature.review.ReviewScreen
import app.planner.feature.settings.ReliabilityScreen
import app.planner.feature.settings.SettingsScreen
import app.planner.feature.today.TodayScreen
import app.planner.feature.week.DayScreen
import app.planner.feature.week.WeekScreen
import app.planner.reminders.ExactAlarmOfferDialog
import app.planner.reminders.ReminderQuestion
import app.planner.reminders.ReminderQuestionDialog
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/*
 * КАРКАС ПРИЛОЖЕНИЯ И НАВИГАЦИЯ
 *
 * В приложении одна Activity, а экраны — composable-функции. «Перейти на другой экран» —
 * значит попросить NavHost нарисовать другую функцию на месте текущей.
 *
 * Главные действующие лица:
 * - NavController (navController) — «пульт» навигации. Хранит историю экранов (back stack)
 *   и умеет: navigate("адрес") — открыть экран поверх текущего; popBackStack() — вернуться назад.
 * - NavHost — «рамка», в которой рисуется текущий экран, и одновременно карта:
 *   какой адрес какой функции соответствует (см. PlannerNavHost ниже).
 * - Scaffold — рама Material 3 вокруг экранов: снизу панель вкладок, над ней место для Snackbar.
 *   В широком окне (планшет, телефон боком) вкладки не внизу, а слева — боковой панелью (NavigationRail).
 *
 * Адреса экранов описаны в Routes.kt.
 */

/**
 * Каркас всего приложения: Scaffold с панелью вкладок (внизу или, в широком окне, слева), общий Snackbar
 * и NavHost с экранами.
 *
 * @param messages сообщения для Snackbar («Перенесено на завтра · Отменить») со всех экранов.
 * @param onUndo что сделать, когда в Snackbar нажали «Отменить».
 * Кнопка «Показать» (UiMessage.show) переходит прямо здесь: navController есть только у каркаса.
 * @param reminderQuestions вопросы «задачу перенесли — что с напоминанием?»; [onReminderAnswer] — ответ на них.
 * @param toOpen куда перейти (приложение открыли из уведомления о дневнике или об обзоре); [onOpened] — перешли.
 * @param diaryLockOn включена блокировка дневника — тогда, пока открыт дневник, он не виден в списке недавних приложений.
 */
@Composable
fun PlannerApp(
    messages: SharedFlow<UiMessage>,
    onUndo: (suspend () -> Unit) -> Unit,
    reminderQuestions: SharedFlow<ReminderQuestion>,
    onReminderAnswer: (taskId: Long, reminder: Reminder?) -> Unit,
    showExactAlarmOffer: Boolean,
    onExactAlarmOfferClosed: () -> Unit,
    toOpen: OpenTarget? = null,
    onOpened: () -> Unit = {},
    diaryLockOn: Boolean = false,
) {
    // rememberNavController создаёт «пульт» навигации один раз и помнит его между перерисовками
    val navController = rememberNavController()

    // Состояние Snackbar: какое сообщение сейчас показано. SnackbarHost (ниже) рисует его,
    // а SnackbarMessages кладёт в него новые сообщения
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessages(
        messages = messages,
        snackbar = snackbar,
        onUndo = onUndo,
        // «Показать» — открыть место, куда записали задачу: её день или её список
        onShow = { link ->
            when (link) {
                is UiLink.Day -> navController.navigate(Routes.day(link.date))
                is UiLink.InList -> navController.navigate(Routes.list(link.listId))
            }
        },
    )
    // Окно «задачу перенесли — что с напоминанием?» — тоже одно на всё приложение
    ReminderQuestionDialog(questions = reminderQuestions, onAnswer = onReminderAnswer)
    // Окно «Точное время» — один раз, после первого напоминания (см. MainViewModel.showExactAlarmOffer)
    if (showExactAlarmOffer) ExactAlarmOfferDialog(onClose = onExactAlarmOfferClosed)

    // Какой экран сейчас открыт. currentBackStackEntryAsState — «подписка»: при каждом переходе
    // эта переменная меняется, и Compose перерисовывает панель вкладок (подсветка, видимость)
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination

    // Показывать ли панель вкладок. Здесь перечислено, где панель ЕСТЬ, а не где её нет:
    // «открытый экран находится внутри какой-нибудь вкладки из Tab?»
    // - «Сегодня» (адрес "today") — да, это вкладка TODAY → панель видна;
    // - один список ("list/{listId}") — да, он внутри вкладки LISTS ("lists_tab") → видна;
    // - настройки ("settings") и день ("day/{epochDay}") — ни в одной вкладке их нет → скрыта.
    // Новый экран вне вкладок (как «Обзор недели») тоже будет без панели — сам.
    val showBar = Tab.entries.any { tab -> destination.isInside(tab) }

    // Блокировка дневника включена и открыт дневник — в списке недавних приложений («квадратик»)
    // вместо картинки с записью будет пустая карточка. setRecentsScreenshotEnabled есть с Android 13;
    // на старых телефонах так не умеем. Скриншоты при этом делать можно.
    // Решаем здесь, в одном месте, по открытой вкладке: если бы каждый экран дневника включал
    // и выключал это сам, при переходе «лента → день» старый экран выключал бы то, что включил новый
    val activity = LocalActivity.current
    val inDiary = destination.isInside(Tab.DIARY)
    LaunchedEffect(activity, inDiary, diaryLockOn) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity?.setRecentsScreenshotEnabled(!(inDiary && diaryLockOn))
        }
    }

    // Широкое окно — вкладки слева (SideTabs), узкое — внизу (BottomTabs). Решаем по ширине окна,
    // а не экрана: на планшете с двумя приложениями рядом окно узкое, и панель внизу (см. WindowWidth.kt)
    val sideTabs = showBar && isWideWindow()

    // Row — ряд: слева боковая панель (если она есть), справа всё остальное
    Row(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (sideTabs) SideTabs(navController = navController, destination = destination)
        Scaffold(
            // weight(1f) — «займи всю ширину, что осталась после боковой панели»
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (showBar && !sideTabs) BottomTabs(
                    navController = navController,
                    destination = destination
                )
            },
            contentWindowInsets = screenInsets(sideTabs),
        ) { padding ->
            // padding — отступы, которые Scaffold просит соблюдать: снизу высота панели вкладок,
            // сверху — строка состояния телефона. Каждый экран получает их как contentPadding
            PlannerNavHost(navController = navController, padding = padding)
        }
    }

    // Открыли из уведомления — перейти, куда оно ведёт. Перешли — сообщаем, что просьба выполнена
    // (иначе она осталась бы висеть)
    LaunchedEffect(toOpen) {
        when (val target = toOpen ?: return@LaunchedEffect) {
            // О дневнике — на вкладку «Дневник», к сегодняшней странице. Как переход по вкладке, только без
            // restoreState: даже если в дневнике была открыта лента, уведомление ведёт к вопросу дня
            is OpenTarget.TabHome -> navController.openTab(target.tab, restore = false)
            // Об обзоре — обзор поверх «Сегодня»: «Назад» из него вернёт на «Сегодня»
            is OpenTarget.Review -> {
                navController.openTab(Tab.TODAY, restore = false)
                navController.navigate(Routes.review(target.weekStart))
            }
        }
        onOpened()
    }
}

/**
 * Показывает сообщения из [messages] в Snackbar — по одному, новое вместо старого.
 *
 * Здесь ничего не рисуется: это «эффект», то есть код, который просто работает в фоне,
 * пока каркас приложения на экране.
 */
@Composable
private fun SnackbarMessages(
    messages: SharedFlow<UiMessage>,
    snackbar: SnackbarHostState,
    onUndo: (suspend () -> Unit) -> Unit,
    onShow: (UiLink) -> Unit,
) {
    // Строки берём заранее: внутри LaunchedEffect функции вроде stringResource вызывать нельзя
    // LocalResources, а не LocalContext.current.resources: если сменится язык или тема,
    // Compose узнает об этом и возьмёт строки заново
    val resources = LocalResources.current
    val undoLabel = stringResource(R.string.action_undo)
    val showLabel = stringResource(R.string.action_show)

    // LaunchedEffect запускает корутину, когда эта функция впервые появляется на экране,
    // и отменяет её, когда функция исчезает. Unit — «запустить один раз и не перезапускать».
    LaunchedEffect(Unit) {
        // collect — «жди сообщения и на каждое выполняй блок». Этот цикл не заканчивается:
        // он ждёт новые сообщения всё время, пока приложение открыто.
        messages.collect { message ->
            // 1. Если какое-то сообщение ещё на экране — убираем его.
            //    Иначе новое встало бы в очередь и появилось только через несколько секунд,
            //    а «Отменить» должно относиться к последнему действию человека.
            snackbar.currentSnackbarData?.dismiss()

            // 2. Показываем новое. showSnackbar «ждёт», пока сообщение не исчезнет
            //    (само через несколько секунд, по кнопке или после dismiss), и только потом
            //    возвращает результат. Поэтому запускаем его в отдельной корутине (launch):
            //    иначе collect не смог бы принять следующее сообщение, пока висит текущее.
            launch {
                val result = snackbar.showSnackbar(
                    message = message.text.resolve(resources),
                    // Кнопка одна: «Отменить», если есть что отменять, иначе «Показать», если есть куда вести
                    actionLabel = when {
                        message.undo != null -> undoLabel
                        message.show != null -> showLabel
                        else -> null
                    },
                    duration = SnackbarDuration.Short,
                )
                // 3. ActionPerformed — нажали кнопку. «Отменить» — выполняем отмену.
                //    message.undo?.let(onUndo) — «если undo не null, передай его в onUndo».
                //    ?: — «а если null, то…»: отменять нечего — значит, нажали «Показать»
                if (result == SnackbarResult.ActionPerformed) {
                    message.undo?.let(onUndo) ?: message.show?.let(onShow)
                }
            }
        }
    }
}

/** Нижняя панель с пятью вкладками — в узком окне (телефон, который держат прямо). */
@Composable
private fun BottomTabs(navController: NavHostController, destination: NavDestination?) {
    // Ширина одной вкладки — ширина окна на пять, минус поля по краям подписи
    val labelStyle = tabLabelStyle(width = windowWidth() / Tab.entries.size - 8.dp)
    NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
        Tab.entries.forEach { tab ->
            val selected = destination.isInside(tab)
            NavigationBarItem(
                selected = selected,
                onClick = { navController.onTabClick(tab, selected) },
                icon = { Icon(tab.icon, null) },
                label = { TabLabel(tab, labelStyle) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unselectedIconColor = PlannerTheme.paper.inkMuted,
                    unselectedTextColor = PlannerTheme.paper.inkMuted,
                ),
            )
        }
    }
}

/**
 * Боковая панель с теми же пятью вкладками — в широком окне (планшет, телефон боком).
 * Ведёт себя так же, как нижняя: те же значки, подписи и повторное нажатие (см. [onTabClick]).
 *
 * windowInsets — от чего панели отступать: сверху и снизу от системных полос, а сбоку (Start —
 * слева, в языках «справа налево» — справа) ещё и от выреза камеры и панели навигации, которые у
 * телефона боком бывают как раз там. Экранам справа от панели этот отступ уже не нужен (см. [screenInsets]).
 */
@Composable
private fun SideTabs(navController: NavHostController, destination: NavDestination?) {
    // Панель шириной 80dp: подпись — не шире 72dp (поля по краям)
    val labelStyle = tabLabelStyle(width = 72.dp)
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.background,
        windowInsets = systemInsets().only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
    ) {
        Tab.entries.forEach { tab ->
            val selected = destination.isInside(tab)
            NavigationRailItem(
                selected = selected,
                onClick = { navController.onTabClick(tab, selected) },
                icon = { Icon(tab.icon, null) },
                label = { TabLabel(tab, labelStyle) },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unselectedIconColor = PlannerTheme.paper.inkMuted,
                    unselectedTextColor = PlannerTheme.paper.inkMuted,
                ),
            )
        }
    }
}

/**
 * Размер подписей вкладок. Подписи — в одну строку и одного размера: с крупным шрифтом в настройках
 * телефона или на узком экране «Тыдзень» иначе разрывался бы на «Тыдзен / ь». Не влезают в [width] —
 * все чуть мельче (fittingStyle), но не мельче обычного размера. Не влезает и он — многоточие (см. [TabLabel]).
 */
@Composable
private fun tabLabelStyle(width: Dp): TextStyle = fittingStyle(
    words = Tab.entries.map { stringResource(it.label) },
    width = width,
    base = MaterialTheme.typography.labelMedium,
)

/** Подпись вкладки: одна строка, не влезла — многоточие. */
@Composable
private fun TabLabel(tab: Tab, style: TextStyle) {
    Text(stringResource(tab.label), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * Нажали на вкладку [tab] — в нижней или в боковой панели, поведение одно.
 * @param selected эта вкладка уже открыта.
 */
private fun NavHostController.onTabClick(tab: Tab, selected: Boolean) {
    val home = tab.home
    if (selected && home != null) {
        // Повторное нажатие на открытую вкладку «Списки», «Цели» или «Дневник» — назад к её первому экрану.
        // popBackStack(адрес, inclusive = false) убирает из истории всё,
        // что открыто поверх этого адреса, а сам адрес оставляет
        popBackStack(home, inclusive = false)
    } else if (selected) {
        // Повторное нажатие на вкладку с одним экраном («Сегодня», «Неделя»): сообщаем
        // самому экрану через его savedStateHandle — «Неделя» вернётся к текущей неделе
        currentBackStackEntry?.savedStateHandle?.set(Routes.TAB_RESELECTED, true)
    } else {
        openTab(tab)
    }
}

/**
 * От чего отступать: системные полосы (строка состояния, панель навигации телефона) и вырез камеры.
 * Вырез важен у телефона боком: он оказывается сбоку, и без отступа закрыл бы начало строк.
 */
@Composable
private fun systemInsets(): WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * Отступы для экранов (их Scaffold отдаёт экранам как contentPadding).
 * Есть боковая панель — со стороны панели экрану отступать не надо: от выреза и системной панели
 * уже отступила она сама. Иначе отступ посчитался бы дважды, и между панелью и экраном была бы щель.
 */
@Composable
private fun screenInsets(sideTabs: Boolean): WindowInsets =
    if (sideTabs) systemInsets().only(WindowInsetsSides.Vertical + WindowInsetsSides.End) else systemInsets()

/**
 * Карта экранов: какой адрес какой функции соответствует.
 *
 * `composable("адрес") { ... }` — «когда открыт этот адрес, нарисуй это». `page("адрес") { ... }` — то же,
 * но в широком окне экран колонкой по центру (см. [page]); на всю ширину — только «Неделя».
 * Каждому экрану передаём, что делать при переходах (например, onBack = popBackStack) —
 * сами экраны про навигацию ничего не знают, так их проще переиспользовать и показывать в превью.
 */
@Composable
private fun PlannerNavHost(navController: NavHostController, padding: PaddingValues) {
    // Открыть цель: и с экрана «Цели», и из окна «Добавить» (новую цель открываем сразу) — с пяти экранов
    val openGoal: (Long) -> Unit = { id -> navController.navigate(Routes.goal(id)) }
    // Открыть обзор недели — с карточки на «Сегодня» и с кнопки «Подвести неделю ›» на «Неделе»
    val openReview: (LocalDate) -> Unit =
        { weekStart -> navController.navigate(Routes.review(weekStart)) }
    NavHost(navController, startDestination = Tab.TODAY.route, modifier = Modifier.fillMaxSize()) {
        page(Tab.TODAY.route) {
            TodayScreen(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenHabits = { navController.navigate(Routes.HABITS) },
                onOpenGoal = openGoal,
                onOpenReview = openReview,
                contentPadding = padding
            )
        }

        composable(Tab.WEEK.route) { entry ->
            // getStateFlow — «подписка» на значение в savedStateHandle: панель вкладок пишет туда true,
            // экран это видит, возвращается к текущей неделе и сбрасывает значение в false.
            // Сброс важен: иначе после поворота экрана «Неделя» снова прыгнула бы на текущую неделю
            val reselected by entry.savedStateHandle
                .getStateFlow(Routes.TAB_RESELECTED, false)
                .collectAsStateWithLifecycle()
            // Пришли из обзора недели: какую неделю планировать (epochDay); null — ничего не просили
            val planWeek by entry.savedStateHandle
                .getStateFlow<Long?>(Routes.PLAN_WEEK, null)
                .collectAsStateWithLifecycle()
            WeekScreen(
                onOpenDay = { date -> navController.navigate(Routes.day(date)) },
                onOpenGoal = openGoal,
                contentPadding = padding,
                onOpenReview = openReview,
                tabReselected = reselected,
                onTabReselectHandled = { entry.savedStateHandle[Routes.TAB_RESELECTED] = false },
                planWeek = planWeek?.let(LocalDate::ofEpochDay),
                onPlanWeekHandled = { entry.savedStateHandle[Routes.PLAN_WEEK] = null },
            )
        }

        // Экран дня: адрес "day/{epochDay}". В arguments объясняем навигации, что в {epochDay}
        // лежит число (LongType) — тогда она сама вынет его из адреса "day/20720" и положит в entry.arguments
        page(
            Routes.DAY,
            arguments = listOf(navArgument(Routes.ARG_EPOCH_DAY) { type = NavType.LongType }),
        ) { entry ->
            val epochDay = entry.arguments!!.getLong(Routes.ARG_EPOCH_DAY)
            DayScreen(
                date = LocalDate.ofEpochDay(epochDay),
                onBack = navController::popBackStack,
                onOpenGoal = openGoal,
                contentPadding = padding,
            )
        }

        // Вкладка «Списки» — вложенный граф: группа из двух экранов под одним адресом вкладки.
        // Нижняя панель считает вкладку открытой на обоих (см. isInside)
        navigation(route = Tab.LISTS.route, startDestination = Routes.LISTS_OVERVIEW) {
            page(Routes.LISTS_OVERVIEW) {
                ListsOverviewScreen(
                    onOpenList = { id -> navController.navigate(Routes.list(id)) },
                    onOpenGoal = openGoal,
                    contentPadding = padding,
                )
            }
            // id списка из адреса "list/4" навигация положит в аргумент listId,
            // а ListDetailViewModel достанет его через SavedStateHandle
            page(
                Routes.LIST_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_LIST_ID) { type = NavType.LongType }),
            ) {
                ListDetailScreen(
                    onBack = navController::popBackStack,
                    onOpenGoal = openGoal,
                    contentPadding = padding,
                )
            }
        }

        // Вкладка «Цели» — тоже вложенный граф: все цели и экран одной цели
        navigation(route = Tab.GOALS.route, startDestination = Routes.GOALS_OVERVIEW) {
            page(Routes.GOALS_OVERVIEW) {
                GoalsScreen(
                    onOpenGoal = openGoal,
                    contentPadding = padding,
                )
            }
            page(
                Routes.GOAL_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_GOAL_ID) { type = NavType.LongType }),
            ) {
                GoalScreen(onBack = navController::popBackStack, contentPadding = padding)
            }
        }
        // Вкладка «Дневник» — тоже вложенный граф: сегодняшняя страница, лента и страница прошлого дня.
        // Из ленты открывается любой день — тем же экраном страницы, только с датой в адресе.
        // Каждый экран — внутри DiaryLockGate: если дневник закрыт отпечатком, вместо экрана «Дневник закрыт».
        // Открытому экрану DiaryLockGate отдаёт onLockNow — для значка замка «Закрыть сейчас»
        navigation(route = Tab.DIARY.route, startDestination = Routes.DIARY_TODAY) {
            val openDiaryDay: (LocalDate) -> Unit =
                { date -> navController.navigate(Routes.diaryDay(date)) }
            page(Routes.DIARY_TODAY) {
                DiaryLockGate(contentPadding = padding) { onLockNow ->
                    DiaryDayScreen(
                        contentPadding = padding,
                        onOpenFeed = { navController.navigate(Routes.DIARY_FEED) },
                        onLockNow = onLockNow,
                    )
                }
            }
            page(Routes.DIARY_FEED) {
                DiaryLockGate(contentPadding = padding) { onLockNow ->
                    DiaryFeedScreen(
                        onBack = navController::popBackStack,
                        onLockNow = onLockNow,
                        onOpenDay = openDiaryDay,
                        contentPadding = padding,
                    )
                }
            }
            // Дату из адреса "diary/day/20720" DiaryDayViewModel достанет сама, через SavedStateHandle
            page(
                Routes.DIARY_DAY,
                arguments = listOf(navArgument(Routes.ARG_EPOCH_DAY) { type = NavType.LongType }),
            ) {
                DiaryLockGate(contentPadding = padding) { onLockNow ->
                    DiaryDayScreen(
                        contentPadding = padding,
                        onBack = navController::popBackStack,
                        onLockNow = onLockNow
                    )
                }
            }
        }

        page(Routes.SETTINGS) {
            SettingsScreen(
                onBack = navController::popBackStack,
                onOpenReliability = { navController.navigate(Routes.REMINDER_RELIABILITY) },
                contentPadding = padding,
            )
        }
        page(Routes.HABITS) {
            HabitsScreen(onBack = navController::popBackStack, contentPadding = padding)
        }
        // Неделю из адреса "review/20800" ReviewViewModel достанет сама, через SavedStateHandle
        page(
            Routes.REVIEW,
            arguments = listOf(navArgument(Routes.ARG_EPOCH_DAY) { type = NavType.LongType }),
        ) {
            ReviewScreen(
                onBack = navController::popBackStack,
                // Запись дневника — во вкладке «Дневник»; закрытый дневник там спросит отпечаток (DiaryLockGate)
                onOpenDiaryDay = { date -> navController.navigate(Routes.diaryDay(date)) },
                onOpenGoal = openGoal,
                onPlan = { week ->
                    // Закрываем обзор и идём на «Неделю». Открыли обзор с «Недели» — она уже под ним;
                    // с «Сегодня» — переходим на вкладку, а popBackStack(…, inclusive = false) убирает
                    // то, что могло остаться открытым внутри неё (например, экран дня)
                    navController.popBackStack()
                    if (navController.currentDestination?.route != Tab.WEEK.route) {
                        navController.openTab(Tab.WEEK)
                        navController.popBackStack(Tab.WEEK.route, inclusive = false)
                    }
                    navController.getBackStackEntry(Tab.WEEK.route).savedStateHandle[Routes.PLAN_WEEK] =
                        week.toEpochDay()
                },
                contentPadding = padding,
            )
        }
        page(Routes.REMINDER_RELIABILITY) {
            ReliabilityScreen(onBack = navController::popBackStack, contentPadding = padding)
        }
    }
}

/**
 * Находится ли открытый экран внутри вкладки [tab].
 * hierarchy — экран и все группы, в которые он вложен: для экрана списка это
 * "list/{listId}" и "lists_tab", поэтому вкладка «Списки» подсвечена и там.
 */
private fun NavDestination?.isInside(tab: Tab): Boolean =
    this?.hierarchy?.any { it.route == tab.route } == true

/**
 * Перейти на вкладку [tab] — так же, как нажатием в нижней панели.
 *
 * Стандартный рецепт для вкладок:
 * - popUpTo(начальный экран) — не копить историю: если пройти
 *   Сегодня → Неделя → Списки, «Назад» вернёт на «Сегодня», а не по всем вкладкам;
 * - saveState / restoreState — запомнить, где человек был внутри вкладки
 *   (например, в списке «Книги»), и вернуть туда же при возврате на вкладку;
 * - launchSingleTop — не открывать второй экземпляр той же вкладки.
 *
 * @param restore вернуть то, что было открыто внутри вкладки. false — открыть её первый экран
 *   (уведомление о дневнике ведёт к вопросу дня, даже если в дневнике была открыта лента).
 */
private fun NavController.openTab(tab: Tab, restore: Boolean = true) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = restore
    }
}

/**
 * Экран-«страница»: то же, что composable(адрес), только экран — колонкой не шире PageMaxWidth
 * по центру окна (см. PageWidth). Так — все экраны, кроме «Недели»: ей на широком экране нужна
 * вся ширина под разворот.
 *
 * NavGraphBuilder — тот, кто «строит карту» внутри NavHost { … }; функция-расширение для него
 * позволяет писать там page(…) так же, как composable(…).
 */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route, arguments) { entry -> PageWidth { content(entry) } }
}
