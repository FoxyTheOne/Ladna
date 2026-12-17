package app.planner.core.domain.sample

import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskList

/*
 * Примеры из знакомства с приложением и кнопка «Удалить все примеры» в настройках.
 *
 * Примеры помечены (isSample у задач, повторений, целей, списков и записей дневника).
 * Опасность кнопки одна: человек оставил примеры себе, пользовался ими, забыл, что это примеры, —
 * и через месяц кнопка удалила бы то, что уже стало его. Поэтому здесь три правила:
 * 1. Поправили пример в редакторе — пометка снимается, пример свой (это делают места, где сохраняют).
 * 2. Список или цель-пример, где лежит хоть что-то своё (дело, шаг, повторение), не удаляется:
 *    удаляются только примеры внутри, а сам список или цель остаются — уже без пометки.
 * 3. Перед удалением кнопка показывает, что именно удалится ([SampleCleanup]), и спрашивает.
 *
 * Чистые функции — ничего не читают из базы, проверяются тестами (SamplesTest).
 */

/**
 * Что сделает кнопка «Удалить все примеры».
 *
 * @param tasks какие задачи удалятся: примеры и все дни повторений-примеров (отмеченные, перенесённые) —
 *   без своего повторения день сам по себе ничего не значит.
 * @param rules повторения и привычки — примеры.
 * @param goals цели-примеры, в которых не осталось ничего своего.
 * @param lists списки-примеры, в которых не осталось ничего своего.
 * @param diary записи дневника — примеры.
 * @param keptGoals цели-примеры, куда добавили свой шаг или привычку: они остаются, с них снимается пометка.
 * @param keptLists списки-примеры, куда положили своё дело или повторение: так же остаются.
 */
data class SampleCleanup(
    val tasks: List<Task> = emptyList(),
    val rules: List<RecurrenceRule> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val lists: List<TaskList> = emptyList(),
    val diary: List<DiaryEntry> = emptyList(),
    val keptGoals: List<Goal> = emptyList(),
    val keptLists: List<TaskList> = emptyList(),
) {
    /** Удалять нечего. Тогда и кнопку в настройках не показываем. */
    val nothingToDelete: Boolean
        get() = tasks.isEmpty() && rules.isEmpty() && goals.isEmpty() && lists.isEmpty() && diary.isEmpty()
}

object Samples {

    /**
     * Что удалит кнопка «Удалить все примеры» и что останется (см. [SampleCleanup]).
     * На вход — всё, что есть в приложении: задачи (все, и сделанные), повторения, цели, списки, записи дневника.
     */
    fun cleanup(
        tasks: List<Task>,
        rules: List<RecurrenceRule>,
        goals: List<Goal>,
        lists: List<TaskList>,
        diary: List<DiaryEntry>,
    ): SampleCleanup {
        // partition делит список на два: (кто подходит под условие, кто нет)
        val (sampleRules, ownRules) = rules.partition { it.isSample }
        val sampleRuleIds = sampleRules.map { it.id }.toSet()

        // День повторения-примера — тоже пример, даже если его отметили или перенесли
        val (goneTasks, ownTasks) = tasks.partition { task ->
            task.isSample || listOfNotNull(task.ruleId, task.afterRuleId, task.prepRuleId).any { it in sampleRuleIds }
        }

        // В цели осталось своё: шаг или привычка, которые не удаляются
        val goalsInUse = (ownTasks.mapNotNull { it.goalId } + ownRules.mapNotNull { it.goalId }).toSet()
        val (keptGoals, goneGoals) = goals.filter { it.isSample }.partition { it.id in goalsInUse }

        // В списке осталось своё: дело или повторение
        val listsInUse = (ownTasks.mapNotNull { it.listId } + ownRules.mapNotNull { it.listId }).toSet()
        val (keptLists, goneLists) = lists.filter { it.isSample && !it.isInbox }.partition { it.id in listsInUse }

        return SampleCleanup(
            tasks = goneTasks,
            rules = sampleRules,
            goals = goneGoals,
            lists = goneLists,
            diary = diary.filter { it.isSample },
            keptGoals = keptGoals,
            keptLists = keptLists,
        )
    }
}
