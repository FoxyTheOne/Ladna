package app.planner.feature.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.planner.common.TodayClock
import app.planner.core.domain.diary.DiaryDay
import app.planner.core.domain.model.DiaryEntry
import app.planner.core.domain.repository.IDiaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/**
 * Состояние ленты дневника.
 *
 * @param entries все записи, от новых к старым.
 * @param today сегодня по календарю — самый поздний день, который можно выбрать в «Записать за другой день».
 * @param yearAgo запись ровно год назад от дня дневника; null — в тот день не писали.
 * @param loaded записи прочитаны из базы. До этого не показываем «Записей пока нет» — иначе на миг
 *   мелькнуло бы, что записей нет, хотя они есть.
 */
data class DiaryFeedUiState(
    val entries: List<DiaryEntry> = emptyList(),
    val today: LocalDate,
    val yearAgo: DiaryEntry? = null,
    val loaded: Boolean = false,
)

/**
 * ViewModel ленты: все записи дневника, «подписка» на базу — дописали день и вернулись в ленту,
 * а карточка уже обновилась.
 *
 * Поиск — на экране (DiaryFeedScreen): искать нужно и по текстам вопросов и словам эмоций,
 * а они на языке приложения, в ресурсах, которые есть у экрана.
 *
 * «Год назад» считаем от дня дневника (DiaryDay): в час ночи это ещё вчерашний день —
 * как и страница, которую дневник в это время открывает. И день, и «сегодня» берём из потока часов
 * (TodayClock.nowFlow): лента, открытая с вечера, утром сама покажет новый «год назад»
 * и разрешит выбрать новое «сегодня».
 */
@HiltViewModel
class DiaryFeedViewModel @Inject constructor(
    diary: IDiaryRepository,
    todayClock: TodayClock,
) : ViewModel() {

    /**
     * Пара «сегодня по календарю, день дневника». Часы тикают раз в минуту, а дальше пропускаем
     * только перемены (distinctUntilChanged): в полночь меняется первое, в 5 утра — второе.
     */
    private val days = todayClock.nowFlow
        .map { now -> now.toLocalDate() to DiaryDay.of(now) }
        .distinctUntilChanged()

    // combine — новое состояние, когда изменилось любое из двух: записи в базе или день
    val state: StateFlow<DiaryFeedUiState> = combine(diary.observeEntries(), days) { entries, (today, diaryDay) ->
        DiaryFeedUiState(
            entries = entries,
            today = today,
            yearAgo = DiaryFeed.yearAgo(entries, diaryDay),
            loaded = true,
        )
    }
        // WhileSubscribed(5000) — держать подписку ещё 5 секунд после ухода с экрана:
        // при повороте экрана она не рвётся и база не перечитывается
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiaryFeedUiState(today = todayClock.today()))
}
