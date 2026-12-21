package app.planner.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

/**
 * Время в тексте: «18:30» или «6:30 PM» — по настройке телефона 12/24.
 *
 * Настоящую настройку телефона в юнит-тесте не спросить (телефона нет), поэтому подменяем
 * «вопрос» [DateTexts.is24Hour] на готовый ответ. Язык — американский английский, там
 * 12-часовой формат привычен. После теста всё возвращаем как было, чтобы не влиять на другие тесты.
 */
class DateTextsTimeTest {

    private val savedLocale = Locale.getDefault()
    private val savedIs24Hour = DateTexts.is24Hour

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(savedLocale)
        DateTexts.is24Hour = savedIs24Hour
    }

    @Test
    fun `24 часа — с ведущим нулём`() {
        DateTexts.is24Hour = { true }
        assertEquals("18:30", DateTexts.time(LocalTime.of(18, 30)))
        assertEquals("08:05", DateTexts.time(LocalTime.of(8, 5)))
        assertEquals("09", DateTexts.hour(9))
    }

    @Test
    fun `12 часов — без ведущего нуля и с AM или PM`() {
        DateTexts.is24Hour = { false }
        assertEquals("6:30 PM", DateTexts.time(LocalTime.of(18, 30)))
        assertEquals("12:00 AM", DateTexts.time(LocalTime.MIDNIGHT))
        assertEquals("12:00 PM", DateTexts.time(LocalTime.NOON))
        assertEquals("9 AM", DateTexts.hour(9))
    }

    @Test
    fun `настройка телефона важнее языка`() {
        assertEquals(true, DateTexts.is24HourFor("24", Locale.US))
        assertEquals(false, DateTexts.is24HourFor("12", Locale.forLanguageTag("ru-RU")))
    }

    @Test
    fun `без настройки — как принято для языка`() {
        // В США пишут «6:30 PM», в России и Беларуси — «18:30»
        assertEquals(false, DateTexts.is24HourFor(null, Locale.US))
        assertEquals(true, DateTexts.is24HourFor(null, Locale.forLanguageTag("ru-RU")))
        assertEquals(true, DateTexts.is24HourFor(null, Locale.forLanguageTag("be-BY")))
    }
}
