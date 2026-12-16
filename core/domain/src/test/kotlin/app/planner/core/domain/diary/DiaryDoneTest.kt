package app.planner.core.domain.diary

import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Repeat
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskStatus
import app.planner.core.domain.recurrence.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** «Сделано» внизу страницы дневника: что попадает, что нет и где граница дня. */
class DiaryDoneTest {

    private val day = LocalDate.of(2026, 12, 16)
    private val zone = ZoneOffset.UTC

    private val water =
        RecurrenceRule(id = 1, title = "Вода", repeat = Repeat.Daily, startDate = day.minusMonths(1), isHabit = true)
    private val stretch = water.copy(id = 2, title = "Зарядка")
    private val clean = water.copy(id = 3, title = "Уборка", isHabit = false) // повторяющееся дело, не привычка

    /** Отметка привычки или дня повторения на [date] в момент [at]. */
    private fun mark(rule: RecurrenceRule, date: LocalDate, at: LocalDateTime, status: TaskStatus = TaskStatus.DONE) =
        Recurrence.toTask(Recurrence.occurrence(rule, date)!!, status).copy(doneAt = at.toInstant(zone).takeIf {
            status == TaskStatus.DONE
        })

    private fun task(title: String, at: LocalDateTime) =
        Task(title = title, status = TaskStatus.DONE, doneAt = at.toInstant(zone))

    @Test
    fun `habits by their day, tasks by the moment they were done`() {
        val evening = day.atTime(20, 0)
        val waterMark = mark(water, day, evening)
        val cleanMark = mark(clean, day, day.atTime(9, 0))
        val done = listOf(task("Позвонить маме", day.atTime(8, 0)), cleanMark, waterMark)

        val result = DiaryDone.of(day, listOf(water, stretch, clean), listOf(waterMark, cleanMark), done)

        // Зарядку не отмечали — её просто нет: пропущенное не показываем
        assertEquals(listOf("Вода"), result.habits)
        // Отметка привычки не повторяется среди дел; повторяющееся дело — среди дел, по порядку отметки
        assertEquals(listOf("Позвонить маме", "Уборка"), result.tasks)
    }

    @Test
    fun `a habit marked for yesterday counts for yesterday`() {
        // Сегодня утром отметила вчерашнюю воду на экране «Привычки»
        val lateMark = mark(water, day.minusDays(1), day.atTime(10, 0))

        val today = DiaryDone.of(day, listOf(water), occurrenceTasks = emptyList(), doneTasks = listOf(lateMark))
        val yesterday = DiaryDone.of(day.minusDays(1), listOf(water), listOf(lateMark), emptyList())

        assertTrue(today.isEmpty)
        assertEquals(listOf("Вода"), yesterday.habits)
    }

    @Test
    fun `the diary day runs from five in the morning to five in the morning`() {
        assertEquals(day.atTime(5, 0).toInstant(zone), DiaryDone.start(day, zone))
        assertEquals(day.plusDays(1).atTime(5, 0).toInstant(zone), DiaryDone.end(day, zone))
    }

    @Test
    fun `nothing done means empty`() {
        val skipped = mark(water, day, day.atTime(9, 0), TaskStatus.SKIPPED)

        val result = DiaryDone.of(day, listOf(water), listOf(skipped), emptyList())

        assertTrue(result.isEmpty)
    }
}
