package app.planner.feature.review

import app.planner.common.DateTexts
import app.planner.core.domain.repository.ISettingsRepository
import app.planner.core.domain.review.WeeklyReview
import java.time.LocalDate

/**
 * Обзор недели «по сегодняшнему дню»: правила WeeklyReview вместе с началом недели по языку телефона
 * (DateTexts.startOfWeek). Сами правила живут в domain, а язык телефона знает только приложение —
 * здесь они соединяются.
 *
 * Зачем отдельный объект: о том же спрашивают три места — карточка на «Сегодня» (TodayViewModel),
 * уведомление в шторке (ReminderSync) и нажатие на него (MainActivity). Если каждое считает само,
 * легко поправить одно и забыть другое — и уведомление начнёт говорить не то, что карточка.
 */
object ReviewWeeks {

    /** Какую неделю подводить в день [today]: обычно текущую, в первый день недели — прошедшую. */
    fun current(today: LocalDate): LocalDate = WeeklyReview.weekFor(today, DateTexts.startOfWeek(today))

    /**
     * Неделя для карточки «Подвести неделю?» — или null, если сегодня карточки нет: не последний и не первый
     * день недели или неделю уже подвели ([handledWeek]). Уведомление в шторке живёт ровно столько же.
     */
    fun card(today: LocalDate, handledWeek: LocalDate?): LocalDate? =
        current(today).takeIf { WeeklyReview.cardVisible(today, DateTexts.startOfWeek(today), handledWeek) }

    /**
     * Запомнить, что неделю [week] подвели (или закрыли карточку): карточка и уведомление о ней
     * больше не спросят. Только вперёд — см. WeeklyReview.handled.
     */
    suspend fun markHandled(settings: ISettingsRepository, week: LocalDate) {
        settings.update { it.copy(reviewHandledWeek = WeeklyReview.handled(it.reviewHandledWeek, week)) }
    }
}
