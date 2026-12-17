package app.planner.core.domain.sample

import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Repeat
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskList
import app.planner.core.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Кнопка «Удалить все примеры»: удаляет только примеры и не трогает то, что стало своим. */
class SamplesTest {

    private val today = LocalDate.of(2026, 12, 17)

    private val inbox = TaskList(id = 1, name = "", isInbox = true)
    private val shopping = TaskList(id = 2, name = "Покупки", isSample = true)
    private val home = TaskList(id = 3, name = "Дом")

    private val closet = Goal(id = 10, title = "Порядок в шкафу", isSample = true)

    private val water = RecurrenceRule(
        id = 20, title = "Стакан воды", repeat = Repeat.Daily, startDate = today, isHabit = true, isSample = true,
    )
    private val flowers = RecurrenceRule(
        id = 21, title = "Полить цветы", repeat = Repeat.EveryNDays(3), startDate = today, isSample = true,
    )

    private val bread = Task(id = 100, title = "Хлеб", listId = 2, isSample = true)
    private val shelf = Task(id = 101, title = "Разобрать полку", goalId = 10, isSample = true)
    private val dentist = Task(id = 102, title = "Записаться к стоматологу", date = today, isSample = true)

    /** Отметка привычки-примера: сама задача примером не помечена — её создало приложение. */
    private val waterDone = Task(
        id = 103, title = "Стакан воды", date = today, ruleId = 20, occurrenceDate = today, status = TaskStatus.DONE,
    )

    private val yesterday = DiaryEntry(date = today.minusDays(1), isSample = true)
    private val myEntry = DiaryEntry(date = today)

    private fun cleanup(
        tasks: List<Task> = listOf(bread, shelf, dentist, waterDone),
        rules: List<RecurrenceRule> = listOf(water, flowers),
        goals: List<Goal> = listOf(closet),
        lists: List<TaskList> = listOf(inbox, shopping, home),
        diary: List<DiaryEntry> = listOf(yesterday, myEntry),
    ) = Samples.cleanup(tasks, rules, goals, lists, diary)

    @Test
    fun `only samples - everything goes, with marks of sample habits`() {
        val result = cleanup()

        assertEquals(listOf(bread, shelf, dentist, waterDone), result.tasks)
        assertEquals(listOf(water, flowers), result.rules)
        assertEquals(listOf(closet), result.goals)
        assertEquals(listOf(shopping), result.lists)
        assertEquals(listOf(yesterday), result.diary)
        assertTrue(result.keptGoals.isEmpty() && result.keptLists.isEmpty())
    }

    @Test
    fun `own things are never touched`() {
        val milk = Task(id = 200, title = "Молоко", listId = 3)
        val gym = RecurrenceRule(id = 30, title = "Зал", repeat = Repeat.Daily, startDate = today)

        val result = cleanup(tasks = listOf(bread, milk), rules = listOf(water, gym))

        assertEquals(listOf(bread), result.tasks)
        assertEquals(listOf(water), result.rules)
        assertTrue(home !in result.lists)
        assertTrue(myEntry !in result.diary)
    }

    @Test
    fun `sample list with my own task stays, only sample tasks go`() {
        val milk = Task(id = 200, title = "Молоко", listId = 2)

        val result = cleanup(tasks = listOf(bread, milk))

        assertEquals(listOf(bread), result.tasks)
        assertTrue(result.lists.isEmpty())
        assertEquals(listOf(shopping), result.keptLists)
    }

    @Test
    fun `sample list with my own repeat stays`() {
        val gym = RecurrenceRule(id = 30, title = "Зал", repeat = Repeat.Daily, startDate = today, listId = 2)

        val result = cleanup(rules = listOf(water, gym))

        assertEquals(listOf(shopping), result.keptLists)
    }

    @Test
    fun `sample goal with my own step or habit stays`() {
        val myStep = Task(id = 200, title = "Отвезти вещи", goalId = 10)
        assertEquals(listOf(closet), cleanup(tasks = listOf(shelf, myStep)).keptGoals)

        val myHabit = RecurrenceRule(id = 30, title = "5 минут уборки", repeat = Repeat.Daily, startDate = today, goalId = 10)
        val result = cleanup(rules = listOf(water, myHabit))
        assertEquals(listOf(closet), result.keptGoals)
        assertTrue(result.goals.isEmpty())
    }

    @Test
    fun `edited sample is mine - no mark, not deleted`() {
        // Поправили в редакторе — пометка снята (TaskCommands.save)
        val editedBread = bread.copy(title = "Хлеб и сыр", isSample = false)

        val result = cleanup(tasks = listOf(editedBread, shelf))

        assertTrue(editedBread !in result.tasks)
        // В списке «Покупки» теперь своё дело — список остаётся
        assertEquals(listOf(shopping), result.keptLists)
    }

    @Test
    fun `inbox is never deleted, even if marked`() {
        val result = cleanup(lists = listOf(inbox.copy(isSample = true)))

        assertTrue(result.lists.isEmpty() && result.keptLists.isEmpty())
    }

    @Test
    fun `nothing marked - nothing to delete`() {
        val result = Samples.cleanup(
            tasks = listOf(Task(id = 1, title = "Своё")),
            rules = emptyList(),
            goals = listOf(Goal(id = 1, title = "Своя")),
            lists = listOf(inbox, home),
            diary = listOf(myEntry),
        )

        assertTrue(result.nothingToDelete)
        assertTrue(!cleanup().nothingToDelete)
    }
}
