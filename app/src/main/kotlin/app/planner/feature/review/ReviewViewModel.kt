package app.planner.feature.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.planner.common.TaskCommands
import app.planner.common.TodayClock
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.Task
import app.planner.core.domain.recurrence.HabitDay
import app.planner.core.domain.repository.IDiaryRepository
import app.planner.core.domain.repository.IGoalRepository
import app.planner.core.domain.repository.IRecurrenceRepository
import app.planner.core.domain.repository.ISettingsRepository
import app.planner.core.domain.repository.ITaskRepository
import app.planner.core.domain.review.WeekSummary
import app.planner.core.domain.review.WeeklyReview
import app.planner.navigation.Routes
import app.planner.security.DiaryLock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/**
 * Шаги обзора. Третий шаг — «План» — идёт уже на «Неделе», в режиме планирования, поэтому
 * своего экрана у него нет: «Дальше: планирование» уводит туда (ReviewScreen, onPlan).
 */
enum class ReviewStep { SUMMARY, CLEANUP }

/**
 * Состояние обзора недели.
 *
 * @param weekStart первый день недели, которую подводим.
 * @param today сегодня — кружки привычек выделяют его, а будущие дни недели отметить нельзя.
 * @param summary итоги (WeeklyReview.summary); null — ещё читаем базу.
 * @param diaryHidden дневник закрыт блокировкой — график настроения и хорошие дни не показываем:
 *   настроение — тоже часть дневника.
 * @param step какой шаг на экране.
 * @param overdue незавершённые задачи для разбора — те же, что в лотке планирования (Overdue.isOverdue).
 * @param staleGoals цели, где давно не было шагов (WeeklyReview.staleGoals), без закрытых «Не сейчас».
 * @param reminderOffer время уведомления, если внизу итогов предложить его включить (WeeklyReview.offerVisible);
 *   null — не предлагаем.
 */
data class ReviewUiState(
    val weekStart: LocalDate,
    val today: LocalDate,
    val summary: WeekSummary? = null,
    val diaryHidden: Boolean = false,
    val step: ReviewStep = ReviewStep.SUMMARY,
    val overdue: List<Task> = emptyList(),
    val staleGoals: List<Goal> = emptyList(),
    val reminderOffer: LocalTime? = null,
) {
    /** Разбирать нечего — шаг «Разбор» пропускаем. */
    val nothingToClean: Boolean get() = overdue.isEmpty() && staleGoals.isEmpty()
}

/**
 * ViewModel обзора недели. Какую неделю подводить, приходит в адресе экрана
 * ([Routes.ARG_EPOCH_DAY] — первый день недели), её достаём через [SavedStateHandle].
 *
 * Итоги собираются из шести «подписок» на базу: правила повторений, отметки дней повторений
 * за неделю, сделанное за неделю, цели, их шаги и дневник. Изменилось любое — итоги пересчитываются
 * (например, отметили забытую привычку прямо здесь — кружок сразу закрашен).
 * combine умеет соединять до пяти потоков с разными типами, поэтому сперва соединяем цели с шагами
 * и правила с отметками, потом — всё для итогов, и уже к ним добавляем разбор.
 *
 * Шаг (итоги или разбор) тоже хранится в [SavedStateHandle]: после поворота экрана или когда Android
 * выгрузил приложение из памяти, человек вернётся на тот же шаг, а не на начало.
 */
@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    tasks: ITaskRepository,
    recurrence: IRecurrenceRepository,
    goals: IGoalRepository,
    diary: IDiaryRepository,
    private val settings: ISettingsRepository,
    diaryLock: DiaryLock,
    private val commands: TaskCommands,
    todayClock: TodayClock,
) : ViewModel() {

    private val weekStart: LocalDate = LocalDate.ofEpochDay(checkNotNull(savedStateHandle.get<Long>(Routes.ARG_EPOCH_DAY)))
    private val zone = todayClock.clock.zone
    private val initial = ReviewUiState(weekStart = weekStart, today = todayClock.today())

    private val habitsSource = combine(
        recurrence.observeRules(),
        tasks.observeOccurrenceTasks(weekStart, weekStart.plusDays(6)),
    ) { rules, marks -> rules to marks }

    private val goalsSource = combine(goals.observeGoals(), tasks.observeAllGoalSteps()) { all, steps -> all to steps }

    // Из настроек — две вещи: закрыт ли дневник (так же, как решает DiaryLockGate: блокировка включена,
    // а отпечатком не открывали) и предлагать ли уведомление (тогда — в какое время)
    private val settingsSource = combine(settings.settings, diaryLock.unlocked) { s, unlocked ->
        (s.diaryLock && !unlocked) to s.reviewReminderTime.takeIf { WeeklyReview.offerVisible(s) }
    }

    // Незавершённое на сегодня. flatMapLatest: наступил новый день — переподписываемся с новой датой
    @OptIn(ExperimentalCoroutinesApi::class)
    private val overdue = todayClock.todayFlow.flatMapLatest { tasks.observeOverdue(it) }

    // Цели, которые в этот раз попросили «Не сейчас». Только на этот обзор — в следующий раз спросим снова
    private val goalsNotNow = MutableStateFlow(emptySet<Long>())

    private val step = savedStateHandle.getStateFlow(KEY_STEP, ReviewStep.SUMMARY)

    private val summaryState = combine(
        habitsSource,
        tasks.observeDoneBetween(WeeklyReview.doneFrom(weekStart, zone), WeeklyReview.doneUntil(weekStart, zone)),
        goalsSource,
        diary.observeEntries(),
        settingsSource,
    ) { (rules, marks), done, (allGoals, steps), entries, (hidden, offer) ->
        val today = todayClock.today()
        val since = todayClock.clock.instant().minus(Duration.ofDays(WeeklyReview.STALE_GOAL_DAYS))
        initial.copy(
            today = today,
            summary = WeeklyReview.summary(weekStart, rules, marks, done, allGoals, steps, entries, zone),
            diaryHidden = hidden,
            reminderOffer = offer,
            staleGoals = WeeklyReview.staleGoals(allGoals, steps, today, since),
        )
    }

    val state: StateFlow<ReviewUiState> = combine(summaryState, overdue, goalsNotNow, step) { s, overdue, notNow, step ->
        s.copy(step = step, overdue = overdue, staleGoals = s.staleGoals.filter { it.id !in notNow })
    }
        // WhileSubscribed(5000) — держать подписку ещё 5 секунд после ухода с экрана:
        // при повороте экрана она не рвётся и база не перечитывается
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    /** Перейти к шагу (вперёд по «Дальше», назад — стрелкой или жестом «назад»). */
    fun showStep(step: ReviewStep) {
        savedStateHandle[KEY_STEP] = step
    }

    /** Отметить привычку или снять отметку — как на экране «Привычки». */
    fun toggleHabit(habit: HabitDay) = viewModelScope.launch { commands.toggleHabit(habit) }

    /** «Сделано»: как «Готово» в «Незавершённом» — задача переносится на сегодня уже сделанной. */
    fun complete(task: Task) = viewModelScope.launch { commands.completeOverdue(task) }

    /** «В список» (шаг цели — «В цель»): у задачи больше нет дня. Внизу — «Отменить». */
    fun returnToList(task: Task) = viewModelScope.launch { commands.returnToList(task) }

    /** «Удалить» — с «Отменить» внизу, как везде. */
    fun delete(task: Task) = viewModelScope.launch { commands.delete(task) }

    /**
     * «Дальше: планирование» (или «Пропустить»): обзор пройден. Запоминаем неделю, чтобы карточка
     * «Подвести неделю?» на «Сегодня» больше о ней не спрашивала, и отдаём, какую неделю планировать, —
     * следующую за подведённой.
     *
     * Сохраняем не в viewModelScope: экран обзора сейчас закроется, ViewModel уничтожится вместе с ним
     * и отменила бы ещё не законченную запись. Отдельный CoroutineScope доживёт до конца записи
     * (так же сохраняется дневник при уходе со страницы, см. DiaryDayViewModel).
     */
    fun finish(): LocalDate {
        CoroutineScope(Dispatchers.IO).launch {
            settings.update { it.copy(reviewHandledWeek = WeeklyReview.handled(it.reviewHandledWeek, weekStart)) }
        }
        return weekStart.plusWeeks(1)
    }

    /** Ответ на предложение внизу итогов: true — «Напоминать», false — «Не надо». Больше не предлагаем. */
    fun answerReminderOffer(on: Boolean) = viewModelScope.launch {
        settings.update { it.copy(reviewReminder = it.reviewReminder || on, reviewReminderOfferShown = true) }
    }

    /** «Не сейчас» у цели без шагов: до конца этого обзора больше не спрашиваем. */
    fun goalNotNow(goal: Goal) = goalsNotNow.update { it + goal.id }

    private companion object {
        /** Ключ шага в SavedStateHandle. */
        const val KEY_STEP = "review_step"
    }
}
