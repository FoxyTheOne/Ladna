package app.planner.common

import app.planner.core.domain.repository.IDiaryRepository
import app.planner.core.domain.repository.IGoalRepository
import app.planner.core.domain.repository.IRecurrenceRepository
import app.planner.core.domain.repository.ITaskListRepository
import app.planner.core.domain.repository.ITaskRepository
import app.planner.core.domain.sample.SampleCleanup
import app.planner.core.domain.sample.Samples
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Примеры из знакомства с приложением: что удалит кнопка «Удалить все примеры» и само удаление.
 * Какие примеры удалять, а какие уже стали своими, решает правило Samples.cleanup (domain, с тестами);
 * здесь — только чтение из базы и запись в неё.
 */
@Singleton
class SampleCommands @Inject constructor(
    private val tasks: ITaskRepository,
    private val rules: IRecurrenceRepository,
    private val goals: IGoalRepository,
    private val lists: ITaskListRepository,
    private val diary: IDiaryRepository,
) {
    /**
     * Что сейчас удалит кнопка — пересчитывается при каждом изменении в базе. Настройки по нему решают,
     * показывать ли кнопку (SampleCleanup.nothingToDelete), и перечисляют в окне подтверждения, что удалится.
     */
    fun observeCleanup(): Flow<SampleCleanup> = combine(
        tasks.observeAll(),
        rules.observeRules(),
        goals.observeGoals(),
        lists.observeLists(),
        diary.observeEntries(),
    ) { allTasks, allRules, allGoals, allLists, entries ->
        Samples.cleanup(allTasks, allRules, allGoals, allLists, entries)
    }

    /**
     * Удалить все примеры. Порядок важен: сначала задачи (дни повторений ссылаются на правила, шаги — на цели),
     * потом правила, цели и списки. Цели и списки, где есть своё, остаются — с них только снимается пометка,
     * чтобы кнопка больше их не учитывала.
     *
     * Без «Отменить»: перед удалением окно уже показало, что именно удалится, и спросило.
     */
    suspend fun deleteAll() {
        val cleanup = observeCleanup().first()
        cleanup.tasks.forEach { tasks.delete(it) }
        cleanup.rules.forEach { rules.delete(it) }
        cleanup.goals.forEach { goals.delete(it) }
        cleanup.lists.forEach { lists.delete(it) }
        cleanup.diary.forEach { diary.delete(it.date) }
        cleanup.keptGoals.forEach { goals.save(it.copy(isSample = false)) }
        cleanup.keptLists.forEach { lists.upsert(it.copy(isSample = false)) }
    }
}
