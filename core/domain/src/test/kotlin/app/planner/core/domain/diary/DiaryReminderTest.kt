package app.planner.core.domain.diary

import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.model.DiaryQuestion
import app.planner.core.domain.model.Mood
import app.planner.core.domain.model.PlannerSettings
import app.planner.core.domain.model.QuestionTheme.GOOD
import app.planner.core.domain.model.QuestionTheme.HARD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Вечернее напоминание о дневнике: когда звонить, о чём спросить, когда предложить. */
class DiaryReminderTest {

    private val dec15 = LocalDate.of(2026, 12, 15)
    private val nine = LocalTime.of(21, 0)

    private val bank = listOf(
        DiaryQuestion("good_1", GOOD),
        DiaryQuestion("good_2", GOOD),
        DiaryQuestion("hard_1", HARD),
    )

    @Test
    fun `rings today if the time is still ahead, otherwise tomorrow`() {
        assertEquals(dec15.atTime(nine), DiaryReminder.nextAt(dec15.atTime(18, 0), nine))
        // Ровно в 21:00 будильник уже сработал — следующий завтра
        assertEquals(dec15.plusDays(1).atTime(nine), DiaryReminder.nextAt(dec15.atTime(nine), nine))
        assertEquals(dec15.plusDays(1).atTime(nine), DiaryReminder.nextAt(dec15.atTime(23, 30), nine))
    }

    @Test
    fun `asks the question of the day when nothing is written yet`() {
        val question = DiaryReminder.question(entry = null, dec15, bank, answered = emptyList())
        // Тот же вопрос, что встанет на странице, — и не трудный
        assertEquals(DiaryQuestions.pick(bank, dec15, emptyList(), ofTheDay = true), question)
        assertEquals(GOOD, question?.theme)
    }

    @Test
    fun `stays silent when something is already written that day`() {
        val entry = DiaryEntry(date = dec15, mood = Mood.EVEN)
        assertNull(DiaryReminder.question(entry, dec15, bank, answered = emptyList()))
    }

    @Test
    fun `stays silent when there is nothing to ask`() {
        assertNull(DiaryReminder.question(entry = null, dec15, bank = emptyList(), answered = emptyList()))
    }

    @Test
    fun `offer appears from the third entry and only once`() {
        val fresh = PlannerSettings()
        assertFalse(DiaryReminder.offerVisible(entries = 2, fresh))
        assertTrue(DiaryReminder.offerVisible(entries = 3, fresh))
        // Ответила «Не надо» — больше не предлагаем
        assertFalse(DiaryReminder.offerVisible(entries = 10, fresh.copy(diaryReminderOfferShown = true)))
        // Уже включила в настройках — предлагать нечего
        assertFalse(DiaryReminder.offerVisible(entries = 10, fresh.copy(diaryReminder = true)))
    }
}
