package app.planner.core.domain.review

import app.planner.core.domain.diary.DiaryDone
import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.Mood
import app.planner.core.domain.model.PlannerSettings
import app.planner.core.domain.model.RecurrenceRule
import app.planner.core.domain.model.Task
import app.planner.core.domain.model.TaskStatus
import app.planner.core.domain.recurrence.HabitDay
import app.planner.core.domain.recurrence.RecentDay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Привычка в итогах недели: 7 кружков, по одному на день (без «5 из 7» — см. [WeekSummary]).
 *
 * @param days дни недели от первого к последнему; у дня без привычки (не её день, пауза) [RecentDay.habit] — null.
 */
data class HabitWeek(val rule: RecurrenceRule, val days: List<RecentDay>)

/** Цель в итогах недели: какие её шаги сделаны за неделю — по порядку отметки. */
data class GoalWeek(val goal: Goal, val steps: List<String>)

/**
 * Итоги недели — первый шаг обзора.
 *
 * Без счётчиков, нарочно: «Сделано 3 дела» или «Зарядка — 2 из 7» в трудную неделю звучат как оценка.
 * Поэтому только то, что сделано, — названиями и кружками; пропущенное нигде не считается.
 *
 * @param tasks сделанные дела — обычные задачи и дни повторений (не привычки и не шаги целей:
 *   у них свои разделы), по порядку отметки.
 * @param habits привычки, которые на этой неделе хоть раз выпадали по правилу.
 * @param goals цели, у которых за неделю сделан хотя бы один шаг.
 * @param diary записи дневника за неделю — для маленького графика настроения.
 * @param goodDays дни с настроением «хорошо» или «отлично». В обзоре только ссылка на них, без текста
 *   записей: обзор могут видеть другие, а дневник — личное.
 */
data class WeekSummary(
    val tasks: List<String>,
    val habits: List<HabitWeek>,
    val goals: List<GoalWeek>,
    val diary: List<DiaryEntry>,
    val goodDays: List<LocalDate>,
) {
    /** За неделю не отмечено ничего — ни дел, ни привычек, ни шагов, ни записей. */
    val isEmpty: Boolean
        get() = tasks.isEmpty() && habits.none { week -> week.days.any { it.isDone } } &&
            goals.isEmpty() && diary.isEmpty()
}

/**
 * Правила еженедельного обзора: какую неделю подводить, когда предложить, что попадает в итоги
 * и в разбор. Чистая логика без Android и базы — проверяется обычными тестами (WeeklyReviewTest).
 *
 * Неделя здесь задаётся своим первым днём ([weekStart]). С какого дня неделя начинается
 * (понедельник или воскресенье), решает язык телефона — это знает экран (DateTexts.startOfWeek),
 * сюда приходит уже готовая дата.
 */
object WeeklyReview {

    /** Сколько дней без шагов, чтобы цель попала в разбор: «Давно не было шагов». */
    const val STALE_GOAL_DAYS = 21L

    /**
     * Какую неделю подводить в день [today]; [thisWeekStart] — первый день текущей недели.
     * Обычно текущую. Но в первый день недели — прошедшую: в воскресенье вечером не дошли,
     * подводим в понедельник утром.
     */
    fun weekFor(today: LocalDate, thisWeekStart: LocalDate): LocalDate =
        if (today == thisWeekStart) thisWeekStart.minusWeeks(1) else thisWeekStart

    /**
     * Показывать ли на «Сегодня» карточку «Подвести неделю?».
     *
     * Только в последний день недели и, если тогда не дошли, в первый день следующей. И только пока
     * эту неделю не подвели и карточку не закрыли ([handledWeek] — первый день последней такой недели;
     * null — ни разу). Закрыли — до следующей недели не появится.
     */
    fun cardVisible(today: LocalDate, thisWeekStart: LocalDate, handledWeek: LocalDate?): Boolean {
        val lastDay = today == thisWeekStart.plusDays(6)
        val firstDay = today == thisWeekStart
        if (!lastDay && !firstDay) return false
        val week = weekFor(today, thisWeekStart)
        return handledWeek == null || handledWeek < week
    }

    /**
     * Что запомнить как последнюю подведённую неделю, когда подвели (или закрыли карточку) неделю [week].
     * Только вперёд: подвели прошлую неделю уже после текущей — текущая так и остаётся подведённой,
     * карточка про неё снова не спросит.
     */
    fun handled(handledWeek: LocalDate?, week: LocalDate): LocalDate =
        if (handledWeek != null && handledWeek > week) handledWeek else week

    /**
     * Когда прозвонить уведомлению «Подвести неделю?»: ближайший последний день недели в [time]
     * (сегодня, если сегодня последний день и время ещё не прошло). [firstDayOfWeek] — с какого дня
     * начинается неделя (по языку телефона): последний — день перед ним.
     */
    fun reminderAt(now: LocalDateTime, time: LocalTime, firstDayOfWeek: DayOfWeek): LocalDateTime {
        val lastDay = firstDayOfWeek.minus(1)
        var date = now.toLocalDate().with(TemporalAdjusters.nextOrSame(lastDay))
        if (date.atTime(time) <= now) date = date.plusWeeks(1)
        return date.atTime(time)
    }

    /**
     * Показать ли уведомление сейчас, в день [today]: это последний день недели, и её ещё не подвели
     * и не закрыли карточку ([handledWeek]). Подвела днём — вечером уведомление не придёт.
     * То есть в последний день недели — ровно когда видна карточка ([cardVisible]).
     */
    fun remindToday(today: LocalDate, thisWeekStart: LocalDate, handledWeek: LocalDate?): Boolean =
        today == thisWeekStart.plusDays(6) && cardVisible(today, thisWeekStart, handledWeek)

    /**
     * Предложить ли внизу итогов «Напоминать об обзоре?»: уведомление не включено и ещё ни разу
     * не предлагали. Ответили «Напоминать» или «Не надо» — больше не появится.
     */
    fun offerVisible(settings: PlannerSettings): Boolean =
        !settings.reviewReminder && !settings.reviewReminderOfferShown

    /**
     * С какого момента считать дела недели [weekStart] сделанными — как в дневнике, с пяти утра
     * первого дня (DiaryDone): дело, отмеченное в час ночи, относится к вчерашнему дню.
     */
    fun doneFrom(weekStart: LocalDate, zone: ZoneId): Instant = DiaryDone.start(weekStart, zone)

    /** До какого момента (не включая) — до пяти утра дня после недели. */
    fun doneUntil(weekStart: LocalDate, zone: ZoneId): Instant = DiaryDone.end(weekStart.plusDays(6), zone)

    /**
     * Итоги недели [weekStart].
     *
     * @param rules все правила повторений — из них берутся привычки.
     * @param occurrenceTasks задачи дней повторений за неделю — в них отметки привычек.
     * @param doneTasks задачи, отмеченные сделанными от [doneFrom] до [doneUntil] — уже отобранные
     *   базой (ITaskRepository.observeDoneBetween), здесь время отметки не проверяем.
     *   Шаги целей приходят все ([goalSteps]), поэтому их по времени отбираем сами.
     * @param goals все цели; [goalSteps] — все шаги целей.
     * @param entries записи дневника (хватит и всех: лишние отбросим).
     */
    fun summary(
        weekStart: LocalDate,
        rules: List<RecurrenceRule>,
        occurrenceTasks: List<Task>,
        doneTasks: List<Task>,
        goals: List<Goal>,
        goalSteps: List<Task>,
        entries: List<DiaryEntry>,
        zone: ZoneId,
    ): WeekSummary {
        val weekEnd = weekStart.plusDays(6)
        val from = doneFrom(weekStart, zone)
        val until = doneUntil(weekStart, zone)
        val habitIds = rules.filter { it.isHabit }.map { it.id }.toSet()

        val habits = rules.filter { it.isHabit }
            .map { rule -> HabitWeek(rule, HabitDay.lastDays(rule, weekEnd, occurrenceTasks, count = 7)) }
            .filter { week -> week.days.any { it.habit != null } }

        val tasks = doneTasks
            .filter { it.isDone && it.ruleId !in habitIds && it.goalId == null }
            .sortedBy { it.doneAt }
            .map { it.title }

        val stepsDone = goalSteps.filter { step ->
            step.isDone && step.doneAt != null && step.doneAt >= from && step.doneAt < until
        }
        val goalWeeks = goals.mapNotNull { goal ->
            val steps = stepsDone.filter { it.goalId == goal.id }.sortedBy { it.doneAt }
            if (steps.isEmpty()) null else GoalWeek(goal, steps.map { it.title })
        }

        val diary = entries.filter { it.date in weekStart..weekEnd }.sortedBy { it.date }
        return WeekSummary(
            tasks = tasks,
            habits = habits,
            goals = goalWeeks,
            diary = diary,
            goodDays = diary.filter { it.mood == Mood.GOOD || it.mood == Mood.GREAT }.map { it.date },
        )
    }

    /**
     * Цели для разбора: «Давно не было шагов — добавить шаг?».
     *
     * Цель попадает сюда, если она в работе, заведена больше [STALE_GOAL_DAYS] дней назад, за это время
     * не сделано и не записано ни одного её шага и ни один шаг не стоит на сегодня или позже. Стоит шаг
     * на четверг — цель движется, напоминать незачем. Записали новый шаг, пусть пока без дня (нажали
     * «Добавить шаг» прямо в обзоре), — тоже движется: его разложат по дням на шаге «План».
     *
     * @param since момент [STALE_GOAL_DAYS] дней назад (считает тот, кто знает часовой пояс).
     */
    fun staleGoals(goals: List<Goal>, goalSteps: List<Task>, today: LocalDate, since: Instant): List<Goal> =
        goals.filter { goal ->
            val steps = goalSteps.filter { it.goalId == goal.id }
            !goal.isAchieved &&
                goal.createdAt < since &&
                steps.none { it.isDone && it.doneAt != null && it.doneAt >= since } &&
                steps.none { it.createdAt >= since } &&
                steps.none { it.status == TaskStatus.OPEN && it.date != null && it.date >= today }
        }
}
