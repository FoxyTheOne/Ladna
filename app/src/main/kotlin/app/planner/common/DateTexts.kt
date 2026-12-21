package app.planner.common

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** Даты по-человечески с учётом языка приложения (`Locale.getDefault()`, свежим его держит [app.planner.LocaleSync]). */
object DateTexts {
    private val locale: Locale get() = Locale.getDefault()

    /** «Четверг» */
    fun weekday(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            .replaceFirstChar { it.titlecase(locale) }

    /** «Чт» */
    fun weekdayShort(day: DayOfWeek): String =
        day.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            .replaceFirstChar { it.titlecase(locale) }

    /** «24 сентября» */
    fun dayMonth(date: LocalDate): String =
        DateTimeFormatter.ofPattern("d MMMM", locale).format(date)

    /**
     * «31 декабря», а если дата не в этом году — «31 марта 2027».
     * Для сроков целей: они бывают и через год, и «до 31 марта» без года сбивало бы с толку.
     */
    fun dayMonthYear(date: LocalDate, today: LocalDate): String =
        if (date.year == today.year) dayMonth(date)
        else DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(date)

    /**
     * «Декабрь», а если месяц не этого года — «Декабрь 2025». Для заголовков месяцев в ленте дневника.
     * FULL_STANDALONE — месяц «сам по себе» (декабрь), а не «4 декабря»: в русском и белорусском они разные.
     */
    fun month(month: YearMonth, today: LocalDate): String {
        val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
        return if (month.year == today.year) name else "$name ${month.year}"
    }

    /** «Чт 24» */
    fun shortDay(date: LocalDate): String = "${weekdayShort(date.dayOfWeek)} ${date.dayOfMonth}"

    /** «Вт, 29 сентября» — день недели без числа: число уже есть в «29 сентября». */
    fun weekdayDayMonth(date: LocalDate): String = "${weekdayShort(date.dayOfWeek)}, ${dayMonth(date)}"

    /** «21 — 27 сентября» или «28 сент. — 4 окт.» */
    fun weekRange(start: LocalDate): String {
        val end = start.plusDays(6)
        return if (start.month == end.month) {
            "${start.dayOfMonth} — ${dayMonth(end)}"
        } else {
            val f = DateTimeFormatter.ofPattern("d MMM", locale)
            "${f.format(start)} — ${f.format(end)}"
        }
    }

    /**
     * 24-часовой ли формат времени выбран в настройках телефона.
     *
     * Это «вопрос», а не готовый ответ: функция спрашивает телефон каждый раз заново, поэтому
     * если человек переключит 12/24 в настройках, Ладна сразу начнёт писать время по-новому.
     * Настройку телефона можно прочитать только через Context, а у DateTexts его нет — поэтому
     * настоящий «вопрос» (через [is24HourFor]) подставляет [app.planner.PlannerApplication]
     * при запуске. До этого (и в юнит-тестах, где телефона нет) — 24 часа, как у нас было всегда.
     */
    var is24Hour: () -> Boolean = { true }

    /**
     * Решает «12 или 24 часа» по настройке телефона `setting` и языку `locale`.
     *
     * В настройках Android (Settings.System.TIME_12_24) лежит "24", "12" или ничего —
     * «как принято для языка». Тогда смотрим, как этот язык сам пишет короткое время:
     * если в образце есть «H» (часы 0–23, как в «HH:mm»), то 24 часа; если «h» («h:mm a») — 12.
     * Так делает и Android (`DateFormat.is24HourFormat`), только он берёт язык из Context,
     * а нам нужен свежий язык процесса — см. [app.planner.LocaleSync].
     * Отдельная функция без Android — чтобы проверить её юнит-тестом.
     */
    fun is24HourFor(setting: String?, locale: Locale): Boolean = when (setting) {
        "24" -> true
        "12" -> false
        else -> DateTimeFormatterBuilder.getLocalizedDateTimePattern(
            null, FormatStyle.SHORT, IsoChronology.INSTANCE, locale
        ).let { 'H' in it || 'k' in it }
    }

    /**
     * «18:30» или «6:30 PM» — по настройке телефона ([is24Hour]).
     * В 24-часовом формате ведущий ноль есть («08:00» — так ровнее столбик времени),
     * в 12-часовом его не пишут («8:00 AM»). «AM»/«PM» Java берёт из языка телефона.
     */
    fun time(time: LocalTime): String =
        DateTimeFormatter.ofPattern(if (is24Hour()) "HH:mm" else "h:mm a", locale).format(time)

    /**
     * Подпись часа в сетке дня: «18» или «6 PM». Минут нет — в сетке только целые часы.
     */
    fun hour(hour: Int): String =
        if (is24Hour()) "%02d".format(locale, hour)
        else DateTimeFormatter.ofPattern("h a", locale).format(LocalTime.of(hour, 0))

    /** С какого дня начинается неделя по языку телефона: в России и Беларуси — пн, в США — вс. */
    fun firstDayOfWeek(): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

    fun startOfWeek(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(WeekFields.of(locale).firstDayOfWeek))

    /** Ближайшая суббота (если сегодня выходной — сегодня). */
    fun nearestWeekend(today: LocalDate): LocalDate =
        if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) today
        else today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))

    fun nextWeekStart(today: LocalDate): LocalDate = startOfWeek(today).plusWeeks(1)

    /**
     * «Следующая неделя» для задачи: тот же день недели, что был у задачи, но на следующей неделе
     * (считая от сегодня). Вторник → вторник, четверг → четверг. Так перенос «на следующую неделю»
     * не сваливает все дела в понедельник. Нет даты (задача из списка) — начало недели.
     */
    fun nextWeekSameDay(today: LocalDate, from: LocalDate?): LocalDate {
        val start = nextWeekStart(today)
        // Неделя может начинаться и с воскресенья (по языку телефона): ищем нужный день от её начала
        return from?.let { start.with(TemporalAdjusters.nextOrSame(it.dayOfWeek)) } ?: start
    }
}
