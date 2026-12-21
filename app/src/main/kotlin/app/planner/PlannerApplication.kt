package app.planner

import android.app.Application
import android.provider.Settings
import app.planner.common.DateTexts
import app.planner.reminders.ReminderNotifications
import app.planner.reminders.ReminderSync
import app.planner.widget.WidgetUpdater
import dagger.hilt.android.HiltAndroidApp
import java.util.Locale
import javax.inject.Inject

/**
 * Класс приложения — создаётся Android первым, раньше любого экрана, и живёт, пока жив процесс.
 * Указан в AndroidManifest.xml (`android:name=".PlannerApplication"`).
 *
 * `@HiltAndroidApp` запускает Hilt: отсюда начинается «дерево» зависимостей,
 * из которого потом получают базу, репозитории и ViewModel все экраны.
 *
 * При запуске здесь же включаются напоминания: создаются каналы уведомлений и запускается
 * [ReminderSync] — он следит за задачами с напоминаниями и держит будильники в порядке.
 * И [WidgetUpdater] — он перерисовывает виджет «Сегодня», когда меняются дела.
 * Процесс приложения запускается и без экранов — например, когда сработал будильник или
 * телефон перезагрузили, — поэтому это место надёжнее, чем MainActivity.
 */
@HiltAndroidApp
class PlannerApplication : Application() {

    // Поля с @Inject Hilt заполняет сам — к моменту onCreate они уже готовы
    @Inject
    lateinit var reminderNotifications: ReminderNotifications

    @Inject
    lateinit var reminderSync: ReminderSync

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    override fun onCreate() {
        super.onCreate()
        // Язык дат — такой же, как у экранов, даже если язык Ладны поменяли, пока она была в фоне
        registerActivityLifecycleCallbacks(LocaleSync)
        // Время в тексте — «18:30» или «6:30 PM», как выбрано в настройках телефона.
        // Здесь, а не в MainActivity: время пишут и виджет, и уведомления, а они живут без экранов.
        // Не DateFormat.is24HourFormat(this): если в настройках выбрано «как принято для языка»,
        // он смотрит на язык самого Application, а тот после смены языка в фоне остаётся старым
        // (см. LocaleSync). Поэтому язык берём из Locale.getDefault() — его LocaleSync держит свежим
        DateTexts.is24Hour = {
            DateTexts.is24HourFor(
                Settings.System.getString(contentResolver, Settings.System.TIME_12_24),
                Locale.getDefault(),
            )
        }
        reminderNotifications.createChannels()
        reminderSync.start()
        widgetUpdater.start()
    }
}
