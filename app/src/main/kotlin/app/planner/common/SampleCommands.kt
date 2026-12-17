package app.planner.common

import android.content.Context
import androidx.annotation.StringRes
import app.planner.R
import app.planner.core.domain.diary.DiaryDay
import app.planner.core.domain.model.DiaryAnswer
import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.Emotion
import app.planner.core.domain.model.Energy
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.ListColor
import app.planner.core.domain.model.Mood
import app.planner.core.domain.model.PartOfDay
import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Repeat
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskList
import app.planner.core.domain.model.TaskStatus
import app.planner.core.domain.repository.IDiaryRepository
import app.planner.core.domain.repository.IGoalRepository
import app.planner.core.domain.repository.IRecurrenceRepository
import app.planner.core.domain.repository.ITaskListRepository
import app.planner.core.domain.repository.ITaskRepository
import app.planner.core.domain.sample.SampleCleanup
import app.planner.core.domain.sample.Samples
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Примеры из знакомства с приложением: добавить их ([add]), посмотреть, что удалит кнопка
 * «Удалить все примеры» ([observeCleanup]), и удалить ([deleteAll]).
 * Какие примеры удалять, а какие уже стали своими, решает правило Samples.cleanup (domain, с тестами);
 * здесь — только чтение из базы и запись в неё.
 */
@Singleton
class SampleCommands @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val tasks: ITaskRepository,
    private val rules: IRecurrenceRepository,
    private val goals: IGoalRepository,
    private val lists: ITaskListRepository,
    private val diary: IDiaryRepository,
    private val goalCommands: GoalCommands,
    private val todayClock: TodayClock,
) {
    /**
     * Добавить примеры — по «Да» на последнем экране знакомства. По одному примеру на каждую часть
     * приложения, чтобы ни одна вкладка не открылась пустой:
     * - «Сегодня»: дело на утро, дело со временем, дело из списка и две «таблетки» сверху (повторение и привычка);
     * - «Неделя»: дело и шаг цели на завтра, полив раз в 3 дня;
     * - «Списки»: «Покупки» с тремя делами;
     * - «Цели»: цель с «зачем» и тремя шагами, первый уже сделан — видно, как растёт прогресс;
     * - «Дневник»: запись за вчера — в ленте сразу видно, как выглядит день с настроением.
     *
     * Тексты — из ресурсов: примеры записываются на языке, который был при знакомстве (сменят язык —
     * они останутся как есть, это уже обычные данные). Напоминаний у примеров нет: иначе первым,
     * что увидит человек, была бы просьба разрешить уведомления.
     */
    suspend fun add() {
        val today = todayClock.today()
        val tomorrow = today.plusDays(1)

        // Список «Покупки» — в конец ряда списков. Свой цвет, чтобы его точка была заметна у «Хлеба» в «Сегодня»
        val shopping = lists.upsert(
            TaskList(
                name = text(R.string.sample_list_shopping), color = ListColor.OCHRE,
                position = lists.observeLists().first().count { !it.isInbox }, isSample = true,
            )
        )
        val plain = listOf(
            Task(title = text(R.string.sample_dentist), date = today, partOfDay = PartOfDay.MORNING),
            // Со временем часть дня не нужна: её определит само время (PlannerSettings.partOfDayFor)
            Task(title = text(R.string.sample_call), date = today, time = LocalTime.of(19, 0)),
            Task(title = text(R.string.sample_parcel), date = tomorrow),
            Task(title = text(R.string.sample_bread), date = today, listId = shopping),
            Task(title = text(R.string.sample_apples), listId = shopping),
            Task(title = text(R.string.sample_batteries), listId = shopping),
        )
        plain.forEach { tasks.addOrUpdate(it.copy(isSample = true)) }

        // Повторение и привычка встают в конец ряда — как новые правила из редактора (TaskCommands.save)
        val rulePosition = rules.observeRules().first().size
        rules.save(
            RecurrenceRule(
                title = text(R.string.sample_flowers), repeat = Repeat.EveryNDays(3), startDate = today,
                position = rulePosition, isSample = true,
            )
        )
        rules.save(
            RecurrenceRule(
                title = text(R.string.sample_water), repeat = Repeat.Daily, startDate = today, isHabit = true,
                position = rulePosition + 1, isSample = true,
            )
        )

        // Цель и её шаги. Шаг принадлежит цели, а не списку: listId у него пустой
        val goalId = goalCommands.create(
            Goal(title = text(R.string.sample_goal), why = text(R.string.sample_goal_why), isSample = true)
        )
        val steps = listOf(
            Task(title = text(R.string.sample_step_shelf), status = TaskStatus.DONE, doneAt = Instant.now()),
            Task(title = text(R.string.sample_step_give), date = tomorrow),
            Task(title = text(R.string.sample_step_take)),
        )
        steps.forEachIndexed { index, step ->
            tasks.addOrUpdate(step.copy(goalId = goalId, position = index, isSample = true))
        }

        // Запись дневника — за день до того, который дневник открывает сейчас (после полуночи это ещё вчера, см.
        // DiaryDay). Не за сегодня: иначе человек дописывал бы свой день прямо в пример
        val diaryDay = DiaryDay.of(LocalDateTime.now(todayClock.clock))
        diary.save(
            DiaryEntry(
                date = diaryDay.minusDays(1),
                mood = Mood.GOOD,
                energy = Energy.NORMAL,
                emotions = setOf(Emotion.CALM, Emotion.GRATITUDE),
                answers = listOf(DiaryAnswer(questionKey = null, text = text(R.string.sample_diary))),
                isSample = true,
            )
        )
    }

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

    private fun text(@StringRes id: Int): String = context.getString(id)
}
