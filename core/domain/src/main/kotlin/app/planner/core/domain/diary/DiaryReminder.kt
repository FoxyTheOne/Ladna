package app.planner.core.domain.diary

import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.DiaryQuestion
import app.planner.core.domain.model.PlannerSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Правила вечернего напоминания о дневнике (решили 2026-12-15). Чистые функции — проверяются тестами
 * (DiaryReminderTest), а будильник, уведомление и экран только ими пользуются.
 *
 * Тон — «напомнить, но не навязывать»:
 * - по умолчанию напоминание выключено;
 * - в этот день уже что-то записала (хоть одно настроение) — молчим: незачем напоминать о сделанном;
 * - в уведомлении — вопрос дня, а не «Вы не заполнили дневник».
 */
object DiaryReminder {

    /** После скольких записей в дневнике предложить напоминание на странице дня. */
    const val OFFER_AFTER_ENTRIES = 3

    /**
     * Когда звонить: сегодня в [time], а если это время уже прошло — завтра.
     * Так же ставится будильник вечерней сводки.
     */
    fun nextAt(now: LocalDateTime, time: LocalTime): LocalDateTime {
        val todayAt = now.toLocalDate().atTime(time)
        return if (todayAt > now) todayAt else todayAt.plusDays(1)
    }

    /**
     * Вопрос для уведомления о дне [date]; null — напоминать не нужно.
     *
     * Запись уже есть ([entry] не null — пустые записи не хранятся) — молчим. Иначе — тот же вопрос дня,
     * что встанет на странице при открытии (DiaryPage.open): трудных среди них не бывает.
     * Вопросов нет совсем (банк пуст) — тоже молчим: без вопроса уведомление вышло бы пустым.
     */
    fun question(
        entry: DiaryEntry?,
        date: LocalDate,
        bank: List<DiaryQuestion>,
        answered: List<AnsweredQuestion>,
    ): DiaryQuestion? =
        if (entry != null) null else DiaryQuestions.pick(bank, date, answered, ofTheDay = true)

    /**
     * Показывать ли на странице дня тихое предложение «Напоминать вечером?»: человек уже пишет
     * в дневник ([entries] записей — не меньше [OFFER_AFTER_ENTRIES]), напоминание не включено
     * и мы ещё ни разу не предлагали. Ответила «Включить» или «Не надо» — больше не появится.
     */
    fun offerVisible(entries: Int, settings: PlannerSettings): Boolean =
        entries >= OFFER_AFTER_ENTRIES && !settings.diaryReminder && !settings.diaryReminderOfferShown
}
