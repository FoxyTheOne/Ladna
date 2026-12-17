package app.planner.feature.review

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import app.planner.core.designsystem.preview.PlannerScreenPreviews
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.Energy
import app.planner.core.domain.model.Mood
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskStatus
import app.planner.core.domain.recurrence.HabitDay
import app.planner.core.domain.recurrence.Recurrence
import app.planner.core.domain.review.GoalWeek
import app.planner.core.domain.review.HabitWeek
import app.planner.core.domain.review.WeekSummary
import app.planner.preview.SampleData
import java.time.LocalTime

/*
 * Превью обзора недели. Откройте файл в Android Studio и включите вид «Split».
 */

/** Воскресенье: неделя с делами, двумя привычками, шагом цели, записями дневника и предложением уведомления. */
@PlannerScreenPreviews
@Composable
private fun ReviewPreview() {
    val weekStart = SampleData.today.minusDays(SampleData.today.dayOfWeek.value - 1L) // понедельник
    val sunday = weekStart.plusDays(6)
    val (water, stretch) = SampleData.habitRules
    // Отметки привычек: вода — почти каждый день, зарядка — дважды
    val marks = listOf(0L, 1L, 2L, 4L, 5L).map { water to weekStart.plusDays(it) } +
        listOf(1L, 4L).map { stretch to weekStart.plusDays(it) }
    val instances = marks.map { (rule, date) ->
        Recurrence.toTask(Recurrence.occurrence(rule, date)!!, TaskStatus.DONE)
    }
    val summary = WeekSummary(
        tasks = listOf("Позвонить маме", "Купить эпин", "Врач, каб. 214", "Полить цветы"),
        habits = listOf(water, stretch).map { HabitWeek(it, HabitDay.lastDays(it, sunday, instances, count = 7)) },
        goals = listOf(GoalWeek(SampleData.repairGoal, listOf("Выбрать плитку"))),
        diary = listOf(
            DiaryEntry(weekStart, mood = Mood.EVEN, energy = Energy.NORMAL),
            DiaryEntry(weekStart.plusDays(1), mood = Mood.GOOD, energy = Energy.HIGH),
            DiaryEntry(weekStart.plusDays(2), mood = Mood.LOW, energy = Energy.LOW),
            DiaryEntry(weekStart.plusDays(4), mood = Mood.GREAT, energy = Energy.NORMAL),
        ),
        goodDays = listOf(weekStart.plusDays(1), weekStart.plusDays(4)),
    )
    PlannerTheme {
        ReviewContent(
            // Внизу — тихое предложение включить уведомление (первый обзор)
            state = ReviewUiState(weekStart = weekStart, today = sunday, summary = summary, reminderOffer = LocalTime.of(18, 0)),
            contentPadding = PaddingValues(),
            onBack = {},
            onStep = {},
            onPlan = {},
        )
    }
}

/** Неделя без единой отметки — одна спокойная строка. */
@PlannerScreenPreviews
@Composable
private fun ReviewEmptyPreview() {
    val weekStart = SampleData.today.minusDays(SampleData.today.dayOfWeek.value - 1L)
    PlannerTheme {
        ReviewContent(
            state = ReviewUiState(
                weekStart = weekStart,
                today = weekStart.plusDays(6),
                summary = WeekSummary(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            ),
            contentPadding = PaddingValues(),
            onBack = {},
            onStep = {},
            onPlan = {},
        )
    }
}

/** Шаг «Разбор»: две незавершённые задачи (одна — шаг цели) и цель, которая ждёт шага. */
@PlannerScreenPreviews
@Composable
private fun ReviewCleanupPreview() {
    val weekStart = SampleData.today.minusDays(SampleData.today.dayOfWeek.value - 1L)
    val overdue = listOf(
        Task(id = 1, title = "Оплатить интернет", date = weekStart.plusDays(1)),
        Task(id = 2, title = "Выбрать плитку", date = weekStart.plusDays(2), goalId = SampleData.repairGoal.id),
    )
    PlannerTheme {
        ReviewContent(
            state = ReviewUiState(
                weekStart = weekStart,
                today = weekStart.plusDays(6),
                summary = WeekSummary(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
                step = ReviewStep.CLEANUP,
                overdue = overdue,
                staleGoals = listOf(SampleData.spanishGoal),
            ),
            contentPadding = PaddingValues(),
            onBack = {},
            onStep = {},
            onPlan = {},
        )
    }
}
