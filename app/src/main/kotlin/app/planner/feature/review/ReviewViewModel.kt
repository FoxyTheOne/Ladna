package app.planner.feature.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.planner.common.TaskCommands
import app.planner.common.TodayClock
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Состояние обзора недели.
 *
 * @param weekStart первый день недели, которую подводим.
 * @param today сегодня — кружки привычек выделяют его, а будущие дни недели отметить нельзя.
 * @param summary итоги (WeeklyReview.summary); null — ещё читаем базу.
 * @param diaryHidden дневник закрыт блокировкой — график настроения и хорошие дни не показываем:
 *   настроение — тоже часть дневника.
 */
data class ReviewUiState(
    val weekStart: LocalDate,
    val today: LocalDate,
    val summary: WeekSummary? = null,
    val diaryHidden: Boolean = false,
)

/**
 * ViewModel обзора недели. Какую неделю подводить, приходит в адресе экрана
 * ([Routes.ARG_EPOCH_DAY] — первый день недели), её достаём через [SavedStateHandle].
 *
 * Итоги собираются из шести «подписок» на базу: правила повторений, отметки дней повторений
 * за неделю, сделанное за неделю, цели, их шаги и дневник. Изменилось любое — итоги пересчитываются
 * (например, отметили забытую привычку прямо здесь — кружок сразу закрашен).
 * combine умеет соединять до пяти потоков с разными типами, поэтому сперва соединяем цели с шагами
 * и правила с отметками, а потом — всё вместе.
 */
@HiltViewModel
class ReviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    tasks: ITaskRepository,
    recurrence: IRecurrenceRepository,
    goals: IGoalRepository,
    diary: IDiaryRepository,
    settings: ISettingsRepository,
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

    // Дневник закрыт — так же, как решает DiaryLockGate: блокировка включена, а отпечатком не открывали
    private val diaryHidden = combine(settings.settings, diaryLock.unlocked) { s, unlocked -> s.diaryLock && !unlocked }

    val state: StateFlow<ReviewUiState> = combine(
        habitsSource,
        tasks.observeDoneBetween(WeeklyReview.doneFrom(weekStart, zone), WeeklyReview.doneUntil(weekStart, zone)),
        goalsSource,
        diary.observeEntries(),
        diaryHidden,
    ) { (rules, marks), done, (allGoals, steps), entries, hidden ->
        initial.copy(
            today = todayClock.today(),
            summary = WeeklyReview.summary(weekStart, rules, marks, done, allGoals, steps, entries, zone),
            diaryHidden = hidden,
        )
    }
        // WhileSubscribed(5000) — держать подписку ещё 5 секунд после ухода с экрана:
        // при повороте экрана она не рвётся и база не перечитывается
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    /** Отметить привычку или снять отметку — как на экране «Привычки». */
    fun toggleHabit(habit: HabitDay) = viewModelScope.launch { commands.toggleHabit(habit) }
}
