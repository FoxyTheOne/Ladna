package app.planner.core.domain.usecase

import app.planner.core.domain.model.PlannerSettings
import app.planner.core.domain.model.TaskList
import app.planner.core.domain.repository.ISettingsRepository
import app.planner.core.domain.repository.ITaskListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Тесты сценария удаления списка: вместо базы и настроек — «ненастоящие» хранилища в памяти. */
class DeleteListUseCaseTest {

    private class FakeListRepository(initial: List<TaskList>) : ITaskListRepository {
        val lists = MutableStateFlow(initial)
        override fun observeLists(): Flow<List<TaskList>> = lists
        override suspend fun upsert(list: TaskList): Long = list.id
        override suspend fun delete(list: TaskList) {
            lists.value = lists.value.filter { it.id != list.id }
        }
        override suspend fun reorder(ids: List<Long>) {}
        override suspend fun inboxId(): Long = 1
    }

    private class FakeSettings(initial: PlannerSettings) : ISettingsRepository {
        override val settings = MutableStateFlow(initial)
        override suspend fun update(transform: (PlannerSettings) -> PlannerSettings) {
            settings.value = transform(settings.value)
        }
    }

    private val home = TaskList(id = 2, name = "Дом")
    private val books = TaskList(id = 3, name = "Книги")

    @Test
    fun `deleting the last opened list forgets it`() = runBlocking {
        val lists = FakeListRepository(listOf(home, books))
        val settings = FakeSettings(PlannerSettings(lastListId = 3))

        DeleteListUseCase(lists, settings)(books)

        assertEquals(listOf(home), lists.lists.value)
        assertNull(settings.settings.value.lastListId)
    }

    @Test
    fun `deleting another list keeps the last opened one`() = runBlocking {
        val lists = FakeListRepository(listOf(home, books))
        val settings = FakeSettings(PlannerSettings(lastListId = 3))

        DeleteListUseCase(lists, settings)(home)

        assertEquals(listOf(books), lists.lists.value)
        assertEquals(3L, settings.settings.value.lastListId)
    }
}
