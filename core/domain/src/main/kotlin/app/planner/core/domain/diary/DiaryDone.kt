package app.planner.core.domain.diary

import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Task
import app.planner.core.domain.recurrence.HabitDay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Что сделано за день — тихая строка «Сделано» внизу страницы дневника.
 *
 * Только сделанное, без оценок: ни «N дел», ни пропущенных привычек. Ничего не сделано — [isEmpty],
 * и строки на странице нет совсем.
 *
 * @param habits названия отмеченных в этот день привычек («зарядка, вода»), в порядке, как на «Сегодня».
 * @param tasks названия сделанных дел — обычных задач, шагов целей и дней повторений, — в порядке отметки.
 */
data class DoneOfDay(val habits: List<String>, val tasks: List<String>) {
    val isEmpty: Boolean get() = habits.isEmpty() && tasks.isEmpty()
}

/**
 * Как собрать [DoneOfDay] для страницы дневника.
 *
 * «День» здесь тот же, что у дневника (см. [DiaryDay]): с пяти утра до пяти утра следующего дня.
 * Дело, отмеченное в 01:00 ночи, — во вчерашней записи: о нём и будут писать, вспоминая вечер.
 *
 * Привычки считаются по дню привычки (отметила «вчерашнюю» зарядку сегодня на экране «Привычки» —
 * она во вчерашней записи), а дела — по моменту отметки (doneAt): дело со вторника, сделанное в среду,
 * — в среде. Так «Сделано» отвечает на вопрос «что я сделала в этот день».
 */
object DiaryDone {

    /** Начало дня [date] для дневника — пять утра этого дня (HabitDay.YESTERDAY_UNTIL) в поясе [zone]. */
    fun start(date: LocalDate, zone: ZoneId): Instant =
        date.atTime(HabitDay.YESTERDAY_UNTIL).atZone(zone).toInstant()

    /** Конец дня [date] (не включая) — начало следующего. */
    fun end(date: LocalDate, zone: ZoneId): Instant = start(date.plusDays(1), zone)

    /**
     * Сделанное за день [date].
     *
     * @param rules все правила повторений — из них берутся привычки.
     * @param occurrenceTasks задачи дней повторений на [date] (ITaskRepository.observeOccurrenceTasks) —
     *   в них отметки привычек.
     * @param doneTasks задачи, отмеченные сделанными от [start] до [end] (ITaskRepository.observeDoneBetween).
     *   Отметки привычек среди них пропускаем: привычки уже посчитаны отдельно, по своему дню.
     */
    fun of(
        date: LocalDate,
        rules: List<RecurrenceRule>,
        occurrenceTasks: List<Task>,
        doneTasks: List<Task>,
    ): DoneOfDay {
        val habits = HabitDay.on(rules, date, occurrenceTasks).filter { it.isDone }
        val habitIds = rules.filter { it.isHabit }.map { it.id }.toSet()
        val tasks = doneTasks.filter { it.isDone && it.ruleId !in habitIds }
        return DoneOfDay(
            habits = habits.map { it.rule.title },
            tasks = tasks.sortedBy { it.doneAt }.map { it.title },
        )
    }
}
