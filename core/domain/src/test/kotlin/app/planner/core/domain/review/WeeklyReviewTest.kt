package app.planner.core.domain.review

import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.Mood
import app.planner.core.domain.model.PlannerSettings
import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Repeat
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskStatus
import app.planner.core.domain.recurrence.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** Еженедельный обзор: какая неделя, когда карточка, что в итогах и какие цели в разборе. */
class WeeklyReviewTest {

    private val zone = ZoneOffset.UTC
    private val monday = LocalDate.of(2026, 12, 14) // неделя 14–20 декабря
    private val sunday = monday.plusDays(6)

    private fun at(date: LocalDate, hour: Int) = LocalDateTime.of(date, LocalTime.of(hour, 0)).toInstant(zone)

    // --- Какая неделя и когда карточка ---

    @Test
    fun `обычный день — текущая неделя, первый день — прошедшая`() {
        assertEquals(monday, WeeklyReview.weekFor(sunday, monday))
        assertEquals(monday, WeeklyReview.weekFor(monday.plusDays(3), monday))
        assertEquals(monday.minusWeeks(1), WeeklyReview.weekFor(monday, monday))
    }

    @Test
    fun `карточка — только в последний и первый день недели`() {
        assertTrue(WeeklyReview.cardVisible(sunday, monday, handledWeek = null))
        assertTrue(WeeklyReview.cardVisible(monday, monday, handledWeek = null))
        assertFalse(WeeklyReview.cardVisible(monday.plusDays(2), monday, handledWeek = null))
    }

    @Test
    fun `подвели или закрыли неделю — карточки нет до следующей`() {
        // Подвели в воскресенье — в понедельник (тот же обзор прошедшей недели) карточки нет
        assertFalse(WeeklyReview.cardVisible(sunday, monday, handledWeek = monday))
        assertFalse(WeeklyReview.cardVisible(sunday.plusDays(1), sunday.plusDays(1), handledWeek = monday))
        // А в следующее воскресенье — снова есть
        assertTrue(WeeklyReview.cardVisible(sunday.plusWeeks(1), monday.plusWeeks(1), handledWeek = monday))
    }

    // --- Уведомление ---

    private val six = LocalTime.of(18, 0)

    @Test
    fun `уведомление — в ближайший последний день недели`() {
        // Среда — в это воскресенье; воскресенье днём — сегодня; воскресенье после шести — через неделю
        assertEquals(sunday.atTime(six), WeeklyReview.reminderAt(monday.plusDays(2).atTime(9, 0), six, DayOfWeek.MONDAY))
        assertEquals(sunday.atTime(six), WeeklyReview.reminderAt(sunday.atTime(12, 0), six, DayOfWeek.MONDAY))
        assertEquals(sunday.plusWeeks(1).atTime(six), WeeklyReview.reminderAt(sunday.atTime(18, 0), six, DayOfWeek.MONDAY))
        // Неделя с воскресенья — последний день суббота
        assertEquals(sunday.minusDays(1).atTime(six), WeeklyReview.reminderAt(monday.atTime(9, 0), six, DayOfWeek.SUNDAY))
    }

    @Test
    fun `уведомление — только в последний день и если неделю не подвели`() {
        assertTrue(WeeklyReview.remindToday(sunday, monday, handledWeek = null))
        assertTrue(WeeklyReview.remindToday(sunday, monday, handledWeek = monday.minusWeeks(1)))
        assertFalse(WeeklyReview.remindToday(sunday, monday, handledWeek = monday)) // подвела днём
        assertFalse(WeeklyReview.remindToday(monday.plusDays(4), monday, handledWeek = null))
        // В первый день следующей недели уведомления нет — только карточка на «Сегодня»
        assertFalse(WeeklyReview.remindToday(sunday.plusDays(1), sunday.plusDays(1), handledWeek = null))
    }

    @Test
    fun `предложение включить уведомление — один раз`() {
        assertTrue(WeeklyReview.offerVisible(PlannerSettings()))
        assertFalse(WeeklyReview.offerVisible(PlannerSettings(reviewReminderOfferShown = true)))
        assertFalse(WeeklyReview.offerVisible(PlannerSettings(reviewReminder = true)))
    }

    @Test
    fun `подведённая неделя запоминается только вперёд`() {
        assertEquals(monday, WeeklyReview.handled(null, monday))
        assertEquals(monday, WeeklyReview.handled(monday.minusWeeks(1), monday))
        // Подвели текущую, потом зашли в обзор прошлой — текущая остаётся подведённой
        assertEquals(monday, WeeklyReview.handled(monday, monday.minusWeeks(1)))
    }

    // --- Итоги ---

    private val stretch =
        RecurrenceRule(id = 1, title = "Зарядка", repeat = Repeat.Daily, startDate = monday.minusMonths(1), isHabit = true)
    private val clean = stretch.copy(id = 2, title = "Уборка", isHabit = false)

    private fun mark(rule: RecurrenceRule, date: LocalDate) =
        Recurrence.toTask(Recurrence.occurrence(rule, date)!!, TaskStatus.DONE).copy(doneAt = at(date, 9))

    private fun summary(
        rules: List<RecurrenceRule> = listOf(stretch, clean),
        occurrenceTasks: List<Task> = emptyList(),
        doneTasks: List<Task> = emptyList(),
        goals: List<Goal> = emptyList(),
        goalSteps: List<Task> = emptyList(),
        entries: List<DiaryEntry> = emptyList(),
    ) = WeeklyReview.summary(monday, rules, occurrenceTasks, doneTasks, goals, goalSteps, entries, zone)

    @Test
    fun `дела — без привычек и шагов целей, по порядку отметки`() {
        val bread = Task(id = 10, title = "Купить хлеб", status = TaskStatus.DONE, doneAt = at(monday.plusDays(2), 12))
        val call = Task(id = 11, title = "Позвонить маме", status = TaskStatus.DONE, doneAt = at(monday, 18))
        val step = Task(id = 12, title = "Шаг", goalId = 5, status = TaskStatus.DONE, doneAt = at(monday, 10))
        val habit = mark(stretch, monday)
        val cleaning = mark(clean, monday.plusDays(1))

        val result = summary(doneTasks = listOf(bread, call, step, habit, cleaning))

        assertEquals(listOf("Позвонить маме", "Уборка", "Купить хлеб"), result.tasks)
    }

    @Test
    fun `привычка — семь дней недели, отмеченные дни видны`() {
        val marks = listOf(mark(stretch, monday), mark(stretch, monday.plusDays(4)))

        val week = summary(occurrenceTasks = marks).habits.single()

        assertEquals(stretch, week.rule)
        assertEquals((0L..6L).map { monday.plusDays(it) }, week.days.map { it.date })
        assertEquals(listOf(true, false, false, false, true, false, false), week.days.map { it.isDone })
    }

    @Test
    fun `привычка, которой на этой неделе не было, в итоги не попадает`() {
        val later = stretch.copy(startDate = sunday.plusDays(1))

        assertTrue(summary(rules = listOf(later)).habits.isEmpty())
    }

    @Test
    fun `цели — только с шагами, сделанными на этой неделе`() {
        val spanish = Goal(id = 5, title = "Испанский")
        val repair = Goal(id = 6, title = "Ремонт")
        val steps = listOf(
            Task(id = 20, title = "Урок 2", goalId = 5, status = TaskStatus.DONE, doneAt = at(monday.plusDays(3), 10)),
            Task(id = 21, title = "Урок 1", goalId = 5, status = TaskStatus.DONE, doneAt = at(monday, 10)),
            Task(id = 22, title = "Старый шаг", goalId = 6, status = TaskStatus.DONE, doneAt = at(monday.minusDays(3), 10)),
            Task(id = 23, title = "Открытый", goalId = 6),
        )

        val goals = summary(goals = listOf(spanish, repair), goalSteps = steps).goals

        assertEquals(listOf(GoalWeek(spanish, listOf("Урок 1", "Урок 2"))), goals)
    }

    @Test
    fun `граница недели — пять утра, как в дневнике`() {
        // Неделя — с пяти утра понедельника до пяти утра следующего понедельника.
        // Шаг в понедельник в 2 ночи — ещё прошлая неделя; в следующий понедельник в 3 ночи — ещё эта
        val goal = Goal(id = 5, title = "Испанский")
        val early = Task(id = 30, title = "Ранний шаг", goalId = 5, status = TaskStatus.DONE, doneAt = at(monday, 2))
        val night = Task(id = 31, title = "Ночной шаг", goalId = 5, status = TaskStatus.DONE, doneAt = at(sunday.plusDays(1), 3))

        assertEquals(at(monday, 5), WeeklyReview.doneFrom(monday, zone))
        assertEquals(at(sunday.plusDays(1), 5), WeeklyReview.doneUntil(monday, zone))
        assertEquals(
            listOf(GoalWeek(goal, listOf("Ночной шаг"))),
            summary(goals = listOf(goal), goalSteps = listOf(early, night)).goals,
        )
    }

    @Test
    fun `дневник — записи недели и хорошие дни`() {
        val entries = listOf(
            DiaryEntry(monday.minusDays(1), mood = Mood.GREAT), // прошлая неделя
            DiaryEntry(monday.plusDays(1), mood = Mood.GOOD),
            DiaryEntry(monday.plusDays(2), mood = Mood.HARD),
            DiaryEntry(monday.plusDays(3), mood = Mood.GREAT),
            DiaryEntry(monday.plusDays(4)), // без настроения
        )

        val result = summary(entries = entries)

        assertEquals(4, result.diary.size)
        assertEquals(listOf(monday.plusDays(1), monday.plusDays(3)), result.goodDays)
    }

    @Test
    fun `пустая неделя`() {
        assertTrue(summary().isEmpty)
        assertFalse(summary(occurrenceTasks = listOf(mark(stretch, monday))).isEmpty)
    }

    // --- Цели для разбора ---

    private val today = sunday
    private val since = at(today.minusDays(WeeklyReview.STALE_GOAL_DAYS), 0)
    private val oldGoal = Goal(id = 7, title = "Книга", createdAt = at(today.minusDays(60), 0))

    // createdAt — когда шаг записали; по умолчанию «сейчас», а записанный недавно шаг сам по себе
    // убирает цель из разбора. Поэтому шагам, которые проверяют другое, ставим старую дату явно
    private val longAgo = at(today.minusDays(50), 0)

    private fun stale(goals: List<Goal> = listOf(oldGoal), steps: List<Task> = emptyList()) =
        WeeklyReview.staleGoals(goals, steps, today, since)

    @Test
    fun `давно без шагов — в разборе`() {
        val oldStep = Task(id = 40, title = "Глава 1", goalId = 7, status = TaskStatus.DONE, doneAt = at(today.minusDays(40), 0), createdAt = longAgo)
        val unplanned = Task(id = 41, title = "Глава 2", goalId = 7, createdAt = longAgo)

        assertEquals(listOf(oldGoal), stale(steps = listOf(oldStep, unplanned)))
    }

    @Test
    fun `недавний шаг, шаг в планах, новый шаг, новая или достигнутая цель — не в разборе`() {
        val recent = Task(id = 42, title = "Глава 3", goalId = 7, status = TaskStatus.DONE, doneAt = at(today.minusDays(5), 0), createdAt = longAgo)
        val planned = Task(id = 43, title = "Глава 4", goalId = 7, date = today.plusDays(3), createdAt = longAgo)
        val added = Task(id = 44, title = "Глава 5", goalId = 7, createdAt = at(today.minusDays(1), 0))
        val fresh = oldGoal.copy(createdAt = at(today.minusDays(5), 0))
        val achieved = oldGoal.copy(achievedOn = today.minusDays(30))

        assertTrue(stale(steps = listOf(recent)).isEmpty())
        assertTrue(stale(steps = listOf(planned)).isEmpty())
        assertTrue(stale(steps = listOf(added)).isEmpty()) // записали шаг без дня — разложат на «Плане»
        assertTrue(stale(goals = listOf(fresh)).isEmpty())
        assertTrue(stale(goals = listOf(achieved)).isEmpty())
    }
}
