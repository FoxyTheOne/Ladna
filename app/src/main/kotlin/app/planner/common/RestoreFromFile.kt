package app.planner.common

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.planner.R
import app.planner.core.domain.backup.BackupCopy
import app.planner.core.domain.backup.IBackupManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * «Восстановить из файла» — в настройках и на первом экране знакомства («У меня есть копия»).
 *
 * Восстановление идёт в два шага, чтобы не заменить данные по ошибке: сначала файл читается
 * и показывается, что в нём ([pending], окно [RestoreConfirmDialog]), и только после подтверждения
 * ([confirm]) данные заменяются.
 *
 * Не @Singleton: у каждой ViewModel свой RestoreFlow — прочитанная в настройках копия не всплывёт
 * окном на другом экране. Hilt создаёт новый объект для каждого, кто его попросил.
 *
 * Работа с файлом идёт в `Dispatchers.IO` — отдельных потоках для диска и сети, чтобы интерфейс не подвисал.
 */
class RestoreFlow @Inject constructor(
    private val backup: IBackupManager,
    private val messages: MessageBus,
) {
    /** Прочитанная копия ждёт подтверждения; null — ничего не ждёт. */
    private val _pending = MutableStateFlow<BackupCopy?>(null)
    val pending: StateFlow<BackupCopy?> = _pending.asStateFlow()

    /** Прочитать выбранный файл. Не получилось — «Не удалось прочитать файл», базу не трогаем. */
    suspend fun read(resolver: ContentResolver, uri: Uri) {
        val copy = runCatching {
            withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)?.use { backup.read(it) } ?: error("No stream")
            }
        }.getOrNull()
        if (copy == null) {
            messages.post(UiMessage(UiText.Res(R.string.import_error)))
        } else {
            _pending.value = copy
        }
    }

    /**
     * «Восстановить» в окне: заменить данные копией. Возвращает true, если данные восстановлены.
     *
     * Файл мог прочитаться, но оказаться испорченным внутри: например, вместо даты — случайный текст.
     * Это видно только сейчас, когда записи раскладываются по таблицам. Тогда — «Не удалось прочитать файл»,
     * а прежние данные целы: restore работает одной транзакцией, «всё или ничего».
     */
    suspend fun confirm(): Boolean {
        val copy = _pending.value ?: return false
        _pending.value = null
        try {
            backup.restore(copy)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("RestoreFlow", "Не удалось восстановить копию", e)
            messages.post(UiMessage(UiText.Res(R.string.import_error)))
            return false
        }
        messages.post(UiMessage(UiText.Res(R.string.import_done)))
        return true
    }

    fun cancel() {
        _pending.value = null
    }
}

/**
 * Системное окно выбора файла копии (Storage Access Framework). Приложению не нужно разрешение
 * на доступ ко всей памяти: человек сам выбирает, что открыть. Возвращает функцию «открыть окно»;
 * выбранный файл приходит в [onPicked] вместе с ContentResolver — «посредником», через который он читается
 * (в том числе с Google Диска или флешки). Закрыли окно без выбора — ничего не происходит.
 *
 * Типы файлов — с запасом: некоторые телефоны и облака отдают .json как «двоичный» или «текст».
 */
@Composable
fun rememberRestorePicker(onPicked: (ContentResolver, Uri) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPicked(resolver, uri)
    }
    return { launcher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
}

/** Окно «Восстановить из файла?»: сколько в копии задач и списков и что текущие данные заменятся. */
@Composable
fun RestoreConfirmDialog(copy: BackupCopy, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_confirm_title)) },
        text = {
            Text(
                stringResource(
                    R.string.import_confirm_text,
                    copy.taskCount,
                    copy.listCount,
                )
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.import_confirm_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
