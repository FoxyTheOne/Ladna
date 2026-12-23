package app.planner.core.domain.backup

import java.io.InputStream
import java.io.OutputStream

/**
 * Резервная копия: сохранить все данные в файл и восстановить их из файла.
 *
 * Здесь — только ЧТО умеет копия. Как она записана (JSON) и как попадает в базу (Room), знает модуль data
 * (`BackupManager`). Тот же приём, что с репозиториями: интерфейс в domain, реализация в data, связывает их Hilt.
 * Поэтому экранам и ViewModel не нужно знать про модуль data.
 *
 * Файл приходит потоком байтов ([InputStream] / [OutputStream]), а не адресом: это обычные классы Java,
 * они есть и без Android. Открыть сам файл по адресу (Uri) — дело модуля app.
 */
interface IBackupManager {
    /** Записать все данные в [output]. */
    suspend fun export(output: OutputStream)

    /**
     * Прочитать копию, не трогая данные: показать человеку, что в ней, до восстановления.
     * Бросает исключение, если это не копия, файл повреждён или сделан более новой версией приложения.
     */
    fun read(input: InputStream): BackupCopy

    /**
     * Полностью заменить данные содержимым [copy]. «Всё или ничего»: если что-то пошло не так,
     * бросает исключение, а прежние данные остаются как были.
     */
    suspend fun restore(copy: BackupCopy)
}

/**
 * Прочитанная копия, которая ждёт подтверждения «Восстановить».
 *
 * @param taskCount сколько в ней задач — для окна подтверждения.
 * @param listCount сколько в ней списков (без системного «Без списка») — туда же.
 * @param content содержимое файла как есть. Что внутри, понимает только [IBackupManager].
 */
class BackupCopy(
    val taskCount: Int,
    val listCount: Int,
    val content: String,
)
