package app.planner.core.domain.usecase

import app.planner.core.domain.model.TaskList
import app.planner.core.domain.repository.ISettingsRepository
import app.planner.core.domain.repository.ITaskListRepository
import javax.inject.Inject

/**
 * Удалить список «Когда-нибудь».
 *
 * Шаги:
 * 1. Удаляем сам список. Его задачи не пропадают: база сама уберёт им список (внешний ключ SET_NULL),
 *    а утренняя уборка положит их в «Без списка».
 * 2. Если это был последний открытый список (его приложение открывает при запуске), — забываем его.
 *
 * Удалить список можно из двух мест: со страницы самого списка и из окна списка на экране «Списки».
 * Раньше каждое место удаляло по-своему, и второе забывало про шаг 2. Теперь оба зовут этот сценарий.
 */
class DeleteListUseCase @Inject constructor(
    private val lists: ITaskListRepository,
    private val settings: ISettingsRepository,
) {
    suspend operator fun invoke(list: TaskList) {
        lists.delete(list)
        settings.update { if (it.lastListId == list.id) it.copy(lastListId = null) else it }
    }
}
