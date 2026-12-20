package app.planner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.planner.agesignals.AgeSignalsChecker
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.model.ThemeMode
import app.planner.feature.onboarding.OnboardingScreen
import app.planner.feature.review.ReviewWeeks
import app.planner.navigation.OpenTarget
import app.planner.navigation.PlannerApp
import app.planner.navigation.Tab
import app.planner.security.DiaryLock
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject

/**
 * Единственная Activity приложения — «окно», в котором рисуется весь интерфейс на Compose.
 * Переходы между экранами делает навигация внутри неё (см. `PlannerApp`), а не новые Activity.
 *
 * Сама Activity ничего не знает о хранилищах: настройки темы ей отдаёт [MainViewModel].
 * `@AndroidEntryPoint` разрешает Hilt создавать для неё ViewModel с зависимостями.
 *
 * FragmentActivity, а не просто ComponentActivity: системному окну «отпечаток или пароль»
 * (BiometricPrompt, блокировка дневника) нужна именно она. Всё остальное работает так же —
 * FragmentActivity «наследует» ComponentActivity и только добавляет к ней.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    companion object {
        /**
         * Открыть не «Сегодня», а другое место: уведомление кладёт это «дополнение» (extra) в Intent,
         * с которым запускает приложение (см. ReminderNotifications.openApp). Значение — куда: [OPEN_DIARY], [OPEN_REVIEW].
         */
        const val EXTRA_OPEN = "planner.open"
        const val OPEN_DIARY = "diary"
        const val OPEN_REVIEW = "review"

        /** Действие такого Intent — чтобы Android не путал его с обычным «открыть приложение». */
        const val ACTION_OPEN = "app.planner.action.OPEN"
    }

    // `by viewModels()` — получить ViewModel этого окна. Hilt сам передаст ей репозиторий настроек.
    // При повороте экрана вернётся тот же объект, а не новый.
    private val viewModel: MainViewModel by viewModels()

    /** Открыт ли дневник (если включена его блокировка). Hilt кладёт сюда общий объект — @Inject. */
    @Inject
    lateinit var diaryLock: DiaryLock

    /**
     * «Экран погас» — телефон заблокировали или он уснул: дневник закрываем сразу, не дожидаясь минуты.
     * Слушаем, только пока окно существует (registerReceiver в onCreate, unregisterReceiver в onDestroy).
     */
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = diaryLock.lock()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Заставку нужно включить до super.onCreate: она заменяет тему Theme.Planner.Starting на основную
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Открыли из уведомления — запомнить, куда перейти. Только при настоящем запуске
        // (savedInstanceState == null): после поворота экрана Activity создаётся заново с тем же Intent,
        // и без этой проверки дневник открывался бы снова при каждом повороте
        if (savedInstanceState == null) handleOpen(intent)

        // Возрастной сигнал Google Play — только где его требует закон (см. AgeSignalsChecker), и тоже только
        // при настоящем запуске, а не при каждом пересоздании экрана (поворот, смена темы).
        // В сборке для RuStore этот вызов ничего не делает
        if (savedInstanceState == null) AgeSignalsChecker.checkOnLaunch(this)

        // Сигнал системы, а не другого приложения, поэтому RECEIVER_NOT_EXPORTED: чужим он не нужен
        ContextCompat.registerReceiver(
            this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        // Держим заставку, пока настройки не прочитаны с диска — тогда первый кадр
        // сразу будет в выбранной теме, без мигания «графит → чернильная»
        splash.setKeepOnScreenCondition { viewModel.settings.value == null }

        // Рисуем под статус-баром и панелью навигации; отступы от них даёт Scaffold в PlannerApp.
        // Цвет значков в этих панелях подстраивается под тему приложения ниже, в setContent
        enableEdgeToEdge()

        // setContent — с этого места интерфейс описывается на Compose
        setContent {
            // ПОДПИСКА — именно эта строка, а не PlannerTheme ниже. collectAsStateWithLifecycle — это как observe:
            // collectAsStateWithLifecycle() подписывается на StateFlow настроек и кладёт последнее
            // значение в State. Compose запоминает, что этот блок setContent ПРОЧИТАЛ settings,
            // и когда приходят новые настройки (например, в «Настройках» выбрали другую тему),
            // заново выполняет весь блок — и PlannerTheme вызывается ещё раз с новыми аргументами.
            // «WithLifecycle» — пока приложение свёрнуто, подписка ставится на паузу.
            //
            // null бывает только пока видна заставка, поэтому до PlannerApp дело не дойдёт без настроек
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val current = settings ?: return@setContent

            // Тёмная ли сейчас тема приложения: «как в системе» — смотрим на телефон, иначе — на выбор человека
            val dark = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Цвет значков в строке состояния (часы, батарея) и в нижней системной панели.
            // По умолчанию Android подбирает их под тему ТЕЛЕФОНА, и если в приложении выбрана
            // тёмная тема, а в телефоне светлая, тёмные значки терялись на тёмном фоне.
            // LaunchedEffect(dark) — выполнить при запуске и заново каждый раз, когда dark меняется
            LaunchedEffect(dark) {
                val transparent = Color.TRANSPARENT
                val style = if (dark) {
                    SystemBarStyle.dark(transparent) // светлые значки на тёмном фоне
                } else {
                    SystemBarStyle.light(transparent, transparent) // тёмные значки на светлом
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            // Окно «Точное время» — один раз, после первого напоминания
            val showExactAlarmOffer by viewModel.showExactAlarmOffer.collectAsStateWithLifecycle()
            // Куда перейти (из уведомления); null — никуда
            val toOpen by viewModel.toOpen.collectAsStateWithLifecycle()

            PlannerTheme(
                mode = current.themeMode,
                darkVariant = current.darkVariant,
                systemColors = current.systemColors,
            ) {
                // Первый запуск — сначала знакомство. Его закончили (onboardingDone = true) — настройки
                // придут заново, этот блок выполнится ещё раз и покажет уже само приложение
                if (!current.onboardingDone) {
                    OnboardingScreen()
                } else {
                    // Сообщения и «Отменить» отдаём каркасу приложения из этой же ViewModel
                    PlannerApp(
                        messages = viewModel.messages,
                        onUndo = viewModel::runUndo,
                        reminderQuestions = viewModel.reminderQuestions,
                        onReminderAnswer = viewModel::answerReminder,
                        showExactAlarmOffer = showExactAlarmOffer,
                        onExactAlarmOfferClosed = viewModel::closeExactAlarmOffer,
                        toOpen = toOpen,
                        onOpened = viewModel::opened,
                        diaryLockOn = current.diaryLock,
                    )
                }
            }
        }
    }

    /**
     * Окно снова на экране — вернулись в приложение. Отсутствовали дольше минуты — дневник закрывается
     * (DiaryLock.onReturn). Время — SystemClock.elapsedRealtime: «сколько прошло с включения телефона»,
     * его нельзя перевести, как часы.
     */
    override fun onStart() {
        super.onStart()
        diaryLock.onReturn(SystemClock.elapsedRealtime())
    }

    /**
     * Окно ушло с экрана — свернули приложение или открыли другое. Поворот экрана тоже «уводит» окно
     * (оно создаётся заново), но это не уход из приложения: isChangingConfigurations отличает его.
     */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) diaryLock.onLeave(SystemClock.elapsedRealtime())
    }

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        super.onDestroy()
    }

    /**
     * Приложение уже было открыто, и его снова открыли — например, нажав на уведомление.
     * Тогда Android не создаёт окно заново, а присылает новый Intent сюда.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOpen(intent)
    }

    /** Если в [intent] есть «открыть …» ([EXTRA_OPEN]) — попросить навигацию туда перейти. */
    private fun handleOpen(intent: Intent?) {
        when (intent?.getStringExtra(EXTRA_OPEN)) {
            OPEN_DIARY -> viewModel.open(OpenTarget.TabHome(Tab.DIARY))
            // Какую неделю подводить, считаем в момент нажатия: уведомление пришло в воскресенье вечером,
            // а открыли в понедельник утром — это всё ещё обзор прошедшей недели (WeeklyReview.weekFor)
            OPEN_REVIEW -> viewModel.open(OpenTarget.Review(ReviewWeeks.current(LocalDate.now())))
        }
    }
}
