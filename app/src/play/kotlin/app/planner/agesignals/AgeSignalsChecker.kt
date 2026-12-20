package app.planner.agesignals

import android.app.Activity
import android.util.Log
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature

/**
 * Запрос возрастного диапазона пользователя у Google Play (Play Age Signals API) — только там, где этого требует закон.
 *
 * Зачем ежедневнику: с января 2027 года Google Play обязательно передаёт возраст пользователей в Калифорнии
 * (закон AB 1043: разработчик должен запросить «возрастной сигнал» при запуске приложения) и в Бразилии
 * (закон Digital ECA). Сигнал — диапазон вроде «13–15» или «18+», не дата рождения.
 * Подробно: https://developer.android.com/google/play/age-signals/overview
 *
 * Этот файл лежит в `src/play` — он есть только в сборке для Google Play. В сборке для RuStore
 * (`src/rustore`) — одноимённый объект, который ничего не делает: там Google Play может и не быть.
 * Так MainActivity вызывает [checkOnLaunch] одинаково, не проверяя, какая сборка.
 *
 * Как сделано, чтобы не собирать лишнего и никого не настораживать (так же, как в RadioJourney):
 * 1. Сначала спрашиваем Google Play, действует ли для этого пользователя обязательная передача возраста
 *    (getApplicableAgeFeatures → MANDATORY_SHARING). Решает это сам Google — по стране и штату пользователя;
 *    нам регион не сообщается. Не действует (весь остальной мир) — больше ничего не делаем. Поэтому окно
 *    «Поделиться возрастом с Ладной?», которое Google Play показывает там, где передача — выбор
 *    пользователя, у нас не появится никогда.
 * 2. Действует — запрашиваем доступ (requestAgeSignalsAccess). Там окно в приложении Google не показывает:
 *    возраст человек подтверждает в самом Play Маркете.
 * 3. Возраст передан (SHARED) — получаем диапазон (checkAgeSignals).
 *
 * Что с диапазоном делаем: ничего. В ежедневнике нечего ограничивать по возрасту. Диапазон не сохраняется,
 * не пишется в журнал (Log) и никуда не отправляется — живёт только в памяти, пока работает обработчик ответа.
 * Условия Google и так запрещают использовать его для рекламы, аналитики и профилей.
 *
 * Интернет приложению для этого не нужен: библиотека разговаривает с приложением Play Маркет на этом же
 * телефоне, а уже оно — с серверами Google.
 *
 * Ошибки (нет Play Маркета, приложение установлено не из Google Play — например, из Android Studio)
 * ничему не мешают: ежедневник работает и без ответа.
 */
object AgeSignalsChecker {
    private const val TAG = "AgeSignalsChecker"

    /**
     * Запросить возрастной сигнал, если закон этого требует. Вызывать при запуске приложения
     * (MainActivity.onCreate, только первый раз — не при повороте экрана).
     *
     * Ответы Google Play приходят через Task — «обещание результата» из библиотек Google: метод сразу
     * возвращает Task, а addOnSuccessListener / addOnFailureListener вызываются позже, когда ответ придёт.
     * Первым параметром передаём activity: тогда обработчики снимутся сами, если экран закроют раньше ответа,
     * и Activity не «утечёт» (не останется в памяти из-за ссылки в обработчике).
     */
    fun checkOnLaunch(activity: Activity) {
        val manager = AgeSignalsManagerFactory.create(activity.applicationContext)

        manager.getApplicableAgeFeatures(ApplicableAgeFeaturesRequest.builder().build())
            .addOnSuccessListener(activity) { result ->
                // features() — набор чисел-констант. Пустой набор — для пользователя никакие правила не действуют
                if (ApplicableAgeFeature.MANDATORY_SHARING in result.features()) {
                    requestAccess(activity, manager)
                } else {
                    Log.d(TAG, "Обязательная передача возраста не действует — ничего не запрашиваем")
                }
            }
            .addOnFailureListener(activity) { e -> Log.d(TAG, "Play Age Signals недоступен: ${e.message}") }
    }

    private fun requestAccess(activity: Activity, manager: AgeSignalsManager) {
        // setActivity нужен библиотеке, чтобы при необходимости показать своё окно. Там, где передача возраста
        // обязательна, Google его не показывает (см. описание объекта)
        val request = AgeSignalsAccessRequest.builder().setActivity(activity).build()
        manager.requestAgeSignalsAccess(request)
            .addOnSuccessListener(activity) { access ->
                when (access.ageSignalsStatus()) {
                    AgeSignalsStatus.SHARED -> checkAgeSignals(activity, manager)
                    // Возраст ещё не подтверждён в Play Маркете. Google советует отправить человека туда,
                    // но ежедневнику возраст ни для чего не нужен — не беспокоим
                    AgeSignalsStatus.VERIFICATION_REQUIRED -> Log.d(TAG, "Возраст не подтверждён в Google Play")
                    else -> Log.d(TAG, "Возраст не передан")
                }
            }
            .addOnFailureListener(activity) { e -> Log.d(TAG, "Запрос доступа не удался: ${e.message}") }
    }

    private fun checkAgeSignals(activity: Activity, manager: AgeSignalsManager) {
        manager.checkAgeSignals(AgeSignalsRequest.builder().build())
            .addOnSuccessListener(activity) {
                // Сам диапазон (it.ageLower(), it.ageUpper()) не используем и не пишем в журнал: см. описание объекта.
                // Если когда-нибудь появится что-то не для всех возрастов, ограничивать его нужно здесь
                Log.d(TAG, "Возрастной сигнал получен")
            }
            .addOnFailureListener(activity) { e -> Log.d(TAG, "Возрастной сигнал не получен: ${e.message}") }
    }
}
