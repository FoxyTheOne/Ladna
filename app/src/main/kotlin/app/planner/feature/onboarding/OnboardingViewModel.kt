package app.planner.feature.onboarding

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.planner.common.RestoreFlow
import app.planner.common.SampleCommands
import app.planner.core.data.backup.BackupSnapshot
import app.planner.core.domain.repository.ISettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel знакомства с приложением: закончить знакомство (с примерами или без) и восстановить
 * данные из файла копии («У меня есть копия» на первом экране).
 *
 * Знакомство заканчивается, когда в настройках записано onboardingDone = true: главное окно
 * (MainActivity) следит за настройками и само переключится с знакомства на приложение.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: ISettingsRepository,
    private val samples: SampleCommands,
    private val restore: RestoreFlow,
) : ViewModel() {

    /** Прочитанная копия ждёт подтверждения — сначала показываем, что в ней (см. RestoreFlow). */
    val pendingRestore: StateFlow<BackupSnapshot?> = restore.pending

    /**
     * Уже заканчиваем. Защита от двойного нажатия: пока примеры пишутся в базу, кнопка ещё на экране,
     * и второе нажатие «Добавить примеры» добавило бы их дважды.
     */
    private var finishing = false

    /** Закончить знакомство: «Добавить примеры» ([withSamples] = true) или «Начать с чистого листа». */
    fun finish(withSamples: Boolean) {
        if (finishing) return
        finishing = true
        viewModelScope.launch {
            // Сначала примеры, потом отметка: приложение откроется уже с ними, а не пустым на долю секунды
            if (withSamples) samples.add()
            settings.update { it.copy(onboardingDone = true) }
        }
    }

    fun readForRestore(resolver: ContentResolver, uri: Uri) = viewModelScope.launch { restore.read(resolver, uri) }

    /**
     * Восстановили из копии — знакомиться больше не с чем: сразу в приложение, к своим делам. Примеров не добавляем.
     * Сообщение «Данные восстановлены» здесь не покажется: его некому показать, пока на экране знакомство
     * (MessageBus не хранит сообщения). Это не страшно — приложение открывается уже со своими делами.
     */
    fun confirmRestore() = viewModelScope.launch {
        if (restore.confirm()) finish(withSamples = false)
    }

    fun cancelRestore() = restore.cancel()
}
