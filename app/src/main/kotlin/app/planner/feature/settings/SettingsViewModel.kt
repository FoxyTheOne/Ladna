package app.planner.feature.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.planner.R
import app.planner.common.MessageBus
import app.planner.common.RestoreFlow
import app.planner.common.SampleCommands
import app.planner.common.UiMessage
import app.planner.common.UiText
import app.planner.core.domain.backup.BackupCopy
import app.planner.core.domain.backup.IBackupManager
import app.planner.core.domain.model.PlannerSettings
import app.planner.core.domain.repository.ISettingsRepository
import app.planner.core.domain.sample.SampleCleanup
import app.planner.security.DiaryLock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * ViewModel настроек: меняет настройки, делает экспорт в файл и восстановление из файла
 * (восстановление — в два шага, с подтверждением, см. RestoreFlow),
 * удаляет примеры из знакомства с приложением.
 *
 * Экспорт идёт в `Dispatchers.IO` — отдельных потоках для диска и сети,
 * чтобы интерфейс не подвисал.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: ISettingsRepository,
    private val backup: IBackupManager,
    private val restore: RestoreFlow,
    private val samples: SampleCommands,
    private val messages: MessageBus,
    private val diaryLock: DiaryLock,
) : ViewModel() {

    val settings: StateFlow<PlannerSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlannerSettings())

    /** Прочитанная копия ждёт подтверждения — сначала показываем, что в ней. */
    val pendingRestore: StateFlow<BackupCopy?> = restore.pending

    /**
     * Что удалит «Удалить все примеры» (см. Samples). Удалять нечего (или ещё не прочитали) — строки в настройках нет.
     */
    val sampleCleanup: StateFlow<SampleCleanup?> =
        samples.observeCleanup().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(transform: (PlannerSettings) -> PlannerSettings) = viewModelScope.launch {
        settingsRepository.update(transform)
    }

    /**
     * Включить или выключить блокировку дневника — уже после того, как подтвердили отпечатком или паролем
     * (это делает экран, см. SettingsScreen). Включили — дневник сейчас открыт: только что подтвердили,
     * второй раз спрашивать незачем. Закроется он, как обычно, когда свернут приложение или погаснет экран.
     */
    fun setDiaryLock(on: Boolean) {
        if (on) diaryLock.unlock()
        update { it.copy(diaryLock = on) }
    }

    fun export(resolver: ContentResolver, uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            withContext(Dispatchers.IO) {
                // "wt" — write + truncate: записать, сначала очистив файл. С обычным "w" Android 10+ может
                // не очищать его: копию сохранили поверх старой, более длинной, — и в конце остался бы
                // её «хвост», а такой файл уже не прочитать
                resolver.openOutputStream(uri, "wt")?.use { backup.export(it) } ?: error("No stream")
            }
        }.isSuccess
        messages.post(UiMessage(UiText.Res(if (ok) R.string.export_done else R.string.export_error)))
    }

    fun readForRestore(resolver: ContentResolver, uri: Uri) = viewModelScope.launch { restore.read(resolver, uri) }

    fun confirmRestore() = viewModelScope.launch { restore.confirm() }

    fun cancelRestore() = restore.cancel()

    /** «Удалить» в окне подтверждения: удалить все примеры и сказать об этом внизу экрана. */
    fun deleteSamples() = viewModelScope.launch {
        samples.deleteAll()
        messages.post(UiMessage(UiText.Res(R.string.samples_deleted)))
    }
}
