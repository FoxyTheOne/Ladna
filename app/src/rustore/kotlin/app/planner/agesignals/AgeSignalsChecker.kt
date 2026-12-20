package app.planner.agesignals

import android.app.Activity

/**
 * Сборка для RuStore: запрос возраста у Google Play не нужен — эта сборка ставится мимо Google Play,
 * и Play Маркета на телефоне может не быть. Объект ничего не делает.
 *
 * Настоящий запрос — в одноимённом файле `src/play/.../AgeSignalsChecker.kt`. Два файла с одним именем
 * и одинаковым [checkOnLaunch] нужны, чтобы MainActivity (общий код в `src/main`) вызывал его одинаково
 * в обеих сборках: Gradle берёт в сборку только файл своего варианта (play или rustore).
 */
object AgeSignalsChecker {
    /** Ничего не делает — см. описание объекта. */
    fun checkOnLaunch(activity: Activity) = Unit
}
