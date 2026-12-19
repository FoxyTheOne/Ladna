package app.planner.security

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.planner.core.domain.diary.DiaryLockRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Открыт ли сейчас дневник — когда включена его блокировка (PlannerSettings.diaryLock).
 *
 * Это память, а не настройка: [unlocked] живёт, пока живёт процесс приложения, и нигде не записывается.
 * Поэтому, если Android выгрузит приложение из памяти, дневник снова будет закрыт — так и задумано.
 *
 * Кто её меняет:
 * - окно отпечатка ([authenticate]) — удачно: [unlock];
 * - MainActivity — свернули приложение ([onLeave]), вернулись ([onReturn]: прошло больше минуты —
 *   закрыть, см. DiaryLockRules), погас экран ([lock]);
 * - значок замка «Закрыть сейчас» в дневнике ([lockByHand]).
 *
 * @Singleton — один объект на всё приложение: и экраны дневника, и настройки, и MainActivity
 * видят одно и то же «открыт / закрыт».
 */
@Singleton
class DiaryLock @Inject constructor() {

    private val _unlocked = MutableStateFlow(false)

    /** Дневник открыт отпечатком или паролем. Пока блокировка выключена, это ни на что не влияет. */
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    /**
     * Дневник закрыли значком замка, а не сам он закрылся. Тогда окно отпечатка не всплывает само
     * ни на одном экране дневника (DiaryLockGate): человек только что сам закрыл дневник — окно сразу
     * после этого выглядело бы так, будто замок не сработал. Открыть можно кнопкой «Открыть».
     * Сбрасывается, когда дневник открыли или он закрылся сам (погас экран, долго не было в приложении).
     */
    var lockedByHand: Boolean = false
        private set

    /** Когда свернули приложение (по SystemClock.elapsedRealtime); null — не сворачивали. */
    private var leftAt: Long? = null

    fun unlock() {
        _unlocked.value = true
        lockedByHand = false
    }

    fun lock() {
        _unlocked.value = false
        lockedByHand = false
    }

    /** Значок замка в дневнике: закрыть сразу, не дожидаясь, пока погаснет экран. */
    fun lockByHand() {
        lock()
        lockedByHand = true
    }

    /** Приложение ушло с экрана в момент [now]. */
    fun onLeave(now: Long) {
        leftAt = now
    }

    /** Приложение снова на экране в момент [now]: отсутствовали дольше минуты — закрыть дневник. */
    fun onReturn(now: Long) {
        if (DiaryLockRules.relockOnReturn(leftAt, now)) lock()
        leftAt = null
    }

    companion object {
        /**
         * Чем можно подтвердить, что это вы: отпечаток или лицо (BIOMETRIC_WEAK) ИЛИ PIN, графический ключ,
         * пароль телефона (DEVICE_CREDENTIAL). Именно такая пара работает на всех версиях Android с 8-й:
         * «сильная» биометрия вместе с паролем на Android 9–10 не поддерживается.
         * Шифровать мы ничего не шифруем (только «пустить или нет»), поэтому «слабой» биометрии хватает.
         */
        private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

        /**
         * Можно ли закрыть дневник: на телефоне есть блокировка экрана (хотя бы PIN или пароль).
         * Нет её — и «отпечатком или паролем» подтверждать нечем.
         */
        fun available(context: Context): Boolean =
            BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

        /** Настройки телефона, где включают блокировку экрана, — если её нет (см. [available]). */
        fun screenLockSettings(): Intent = Intent(Settings.ACTION_SECURITY_SETTINGS)

        /**
         * Показать системное окно «отпечаток или пароль телефона» с заголовком [title] и подписью [subtitle].
         * Подтвердили — [onSuccess]. Отменили или ошиблись слишком много раз — ничего не делаем:
         * окно закроется, а дневник останется закрытым (повторить — кнопкой «Открыть»).
         *
         * BiometricPrompt умеет работать только с окном-FragmentActivity — поэтому MainActivity именно такая.
         * Кнопки «Отмена» в окне нет: когда разрешён пароль телефона, Android рисует её сам («Использовать пароль»).
         */
        fun authenticate(activity: FragmentActivity, title: String, subtitle: String, onSuccess: () -> Unit) {
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
            // Executor — «на каком потоке позвать callback»: на главном, как и всё, что меняет экран
            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build()
            prompt.authenticate(info)
        }
    }
}
