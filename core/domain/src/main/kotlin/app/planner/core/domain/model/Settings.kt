package app.planner.core.domain.model

import java.time.LocalDate
import java.time.LocalTime

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Какая тёмная тема выбрана: тёплый графит, чернильная или чёрная (AMOLED). */
enum class DarkVariant { GRAPHITE, INK, BLACK }

/** Что делать с несделанным: утренний баннер с выбором или автоперенос на сегодня. */
enum class OverdueMode { BANNER, AUTO_MOVE_TO_TODAY }

/**
 * Все настройки приложения одним объектом. Значения по умолчанию — те, с которыми
 * приложение открывается впервые. Хранятся в DataStore (см. `DataStoreSettingsRepository`).
 */
data class PlannerSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkVariant: DarkVariant = DarkVariant.GRAPHITE,
    val systemColors: Boolean = false,
    val overdueMode: OverdueMode = OverdueMode.BANNER,
    val returnAfterDays: Int = 7,
    val dayStart: LocalTime = LocalTime.of(12, 0),
    val eveningStart: LocalTime = LocalTime.of(18, 0),
    /** «Не сейчас» в баннере незавершённого прячет его до конца этого дня. */
    val overdueBannerHiddenOn: LocalDate? = null,
    /** Последний открытый список — при следующем запуске приложение вернётся в него. */
    val lastListId: Long? = null,
    /**
     * Уже предлагали включить «точное время» (окно после первого напоминания). Предлагаем один раз:
     * ответили «Разрешить» или «Не сейчас» — больше не спрашиваем, дальше — страница «Надёжность напоминаний».
     */
    val exactAlarmOfferShown: Boolean = false,
    /**
     * Звучат ли напоминания о делах (задачи и повторения). Без звука они тихо появляются в шторке.
     * Звук выбирают здесь, в приложении, а не в настройках Android: там на каждом телефоне
     * всё устроено по-своему, и выключить звук бывает непросто (см. ReminderNotifications).
     */
    val tasksSound: Boolean = true,
    /** Звучат ли напоминания о привычках. По умолчанию нет: привычка — мягкий повод, а не срочное дело. */
    val habitsSound: Boolean = false,
    /** Звучат ли напоминания о лекарствах. По умолчанию да: приём важно не пропустить. */
    val medicationsSound: Boolean = true,
    /**
     * Вечерняя сводка: в [eveningSummaryTime] — что завтра (дела со временем и «и ещё N»). Приходит,
     * только если завтра есть дела со временем: к чему готовиться заранее. По умолчанию включена, в 20:00.
     */
    val eveningSummary: Boolean = true,
    val eveningSummaryTime: LocalTime = LocalTime.of(20, 0),
    /** Звучит ли сводка. По умолчанию нет: это спокойный взгляд на завтра, а не срочное напоминание. */
    val eveningSummarySound: Boolean = false,
    /**
     * Напоминание о дневнике: в [diaryReminderTime] — вопрос дня. Приходит, только если в этот день
     * в дневнике ещё ничего не записано (см. DiaryReminder). По умолчанию выключено: дневник — по желанию,
     * включают в настройках или в тихом предложении на странице дня.
     */
    val diaryReminder: Boolean = false,
    val diaryReminderTime: LocalTime = LocalTime.of(21, 0),
    /** Звучит ли напоминание о дневнике. По умолчанию нет — как и сводка, это мягкий повод. */
    val diaryReminderSound: Boolean = false,
    /** Уже предлагали включить напоминание на странице дня. Предлагаем один раз (см. DiaryReminder.offerVisible). */
    val diaryReminderOfferShown: Boolean = false,
    /**
     * Закрывать дневник отпечатком или паролем телефона (см. DiaryLockRules). По умолчанию нет.
     * Закрыт только дневник: задачи, неделя и списки открываются как обычно.
     */
    val diaryLock: Boolean = false,
    /**
     * Первый день последней недели, которую подвели в обзоре или у которой закрыли карточку
     * «Подвести неделю?» на «Сегодня»; null — ещё ни разу. По ней карточка понимает, что спрашивать
     * про эту неделю больше не надо (см. WeeklyReview.cardVisible).
     */
    val reviewHandledWeek: LocalDate? = null,
    /**
     * Уведомление «Подвести неделю?» в последний день недели, в [reviewReminderTime]. Приходит, только если
     * неделю ещё не подвели (см. WeeklyReview.remindToday). По умолчанию выключено: включают в настройках
     * или в тихом предложении внизу итогов обзора.
     */
    val reviewReminder: Boolean = false,
    val reviewReminderTime: LocalTime = LocalTime.of(18, 0),
    /** Звучит ли уведомление обзора. По умолчанию нет — мягкий повод, как дневник. */
    val reviewReminderSound: Boolean = false,
    /** Уже предлагали включить уведомление внизу итогов. Предлагаем один раз (WeeklyReview.offerVisible). */
    val reviewReminderOfferShown: Boolean = false,
    /**
     * Знакомство с приложением уже прошли (или пропустили). Пока false, при запуске вместо «Сегодня»
     * открываются три экрана знакомства. Тем, у кого в приложении уже есть свои дела, знакомство
     * не показываем: ставим true сами, не спрашивая (см. MainViewModel).
     */
    val onboardingDone: Boolean = false,
) {
    /** В какую часть дня попадает задача с точным временем. */
    fun partOfDayFor(time: LocalTime): PartOfDay = when {
        time < dayStart -> PartOfDay.MORNING
        time < eveningStart -> PartOfDay.DAY
        else -> PartOfDay.EVENING
    }
}
