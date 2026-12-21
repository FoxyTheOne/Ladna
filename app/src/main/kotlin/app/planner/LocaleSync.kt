package app.planner

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.LocaleList

/**
 * Держит «язык процесса» (`Locale.getDefault()`) таким же, как язык экранов приложения.
 *
 * Зачем это нужно. У каждого окна (Activity) своя конфигурация с языком — из неё берутся строки
 * `strings.xml`. А даты и время ([app.planner.common.DateTexts]) пишутся на языке процесса —
 * `Locale.getDefault()`. Обычно они совпадают: Android выставляет язык процесса при запуске.
 *
 * Но если язык Ладны поменяли в настройках телефона, пока процесс жил в фоне без единого окна
 * (его разбудили напоминание или виджет), Android обновит язык только у новых окон, а язык
 * процесса оставит старым. Получалось «21 December · 1 из 6»: строки русские, даты английские.
 *
 * Поэтому при создании каждого окна копируем его языки в язык процесса. Окно пересоздаётся
 * и при смене языка, так что этого достаточно. `LocaleList.setDefault` меняет и список языков,
 * и `Locale.getDefault()` — так же делает сам Android при запуске процесса.
 *
 * Подключается в [PlannerApplication] через `registerActivityLifecycleCallbacks` — так её
 * получают все окна сразу (и главное, и окно настройки виджета), без кода в каждом из них.
 * Остальные методы «жизненного цикла» окна нам не нужны — они пустые.
 */
object LocaleSync : Application.ActivityLifecycleCallbacks {

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        LocaleList.setDefault(activity.resources.configuration.locales)
    }

    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
