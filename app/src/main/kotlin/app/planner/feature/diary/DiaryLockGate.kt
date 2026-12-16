package app.planner.feature.diary

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.planner.R
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.repository.ISettingsRepository
import app.planner.security.DiaryLock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * ViewModel «замка» дневника: закрыт ли он сейчас.
 *
 * Закрыт — если блокировка включена в настройках, а отпечатком дневник ещё не открывали (или он
 * снова закрылся, см. DiaryLock). null — настройки ещё читаются: тогда не рисуем ничего, чтобы
 * на миг не мелькнула запись до того, как станет ясно, что она закрыта.
 */
@HiltViewModel
class DiaryLockViewModel @Inject constructor(
    settings: ISettingsRepository,
    private val lock: DiaryLock,
) : ViewModel() {

    // Eagerly — начать читать сразу: экран дневника ждёт ответа, прежде чем что-то показать
    val locked: StateFlow<Boolean?> = combine(settings.settings, lock.unlocked) { s, unlocked ->
        s.diaryLock && !unlocked
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun unlock() = lock.unlock()
}

/**
 * Обёртка вокруг каждого экрана дневника: открыт — показывает сам экран ([content]),
 * закрыт — спокойный экран «Дневник закрыт» с кнопкой «Открыть».
 *
 * Закрытый экран сам, один раз, показывает окно «отпечаток или пароль»: пришла в дневник — сразу
 * просят подтвердить, нажимать «Открыть» не нужно. Отменила — окно больше само не всплывает
 * (иначе из него не выйти), открыть можно кнопкой. Флаг «уже спрашивали» — в rememberSaveable:
 * при повороте экрана окно не появится второй раз. Открыли — флаг сбрасывается, и когда дневник
 * снова закроется, окно опять появится само.
 *
 * Если на телефоне нет блокировки экрана (её сняли уже после того, как закрыли дневник), подтверждать
 * нечем — дневник показываем открытым, а не запираем навсегда. Включить блокировку снова подскажут настройки.
 *
 * Пока закрыт, [content] не рисуется вовсе — значит, и запись дня из базы не читается.
 */
@Composable
fun DiaryLockGate(
    contentPadding: PaddingValues,
    viewModel: DiaryLockViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    val available = DiaryLock.available(LocalContext.current)
    when {
        locked == null -> Unit
        locked == true && available -> {
            val activity = LocalActivity.current as? FragmentActivity
            val title = stringResource(R.string.nav_diary)
            val subtitle = stringResource(R.string.diary_unlock_prompt)
            val ask = {
                activity?.let { DiaryLock.authenticate(it, title, subtitle, onSuccess = viewModel::unlock) }
            }
            var asked by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!asked) {
                    asked = true
                    ask()
                }
            }
            LockedDiary(contentPadding, onOpen = { ask() })
        }

        else -> content()
    }
}

/** «🔒 Дневник закрыт · Открыть» — посередине экрана, без записи. */
@Composable
private fun LockedDiary(contentPadding: PaddingValues, onOpen: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
    ) {
        Icon(Icons.Outlined.Lock, null, tint = PlannerTheme.paper.inkMuted, modifier = Modifier.size(40.dp))
        Text(
            stringResource(R.string.diary_locked),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        TextButton(onClick = onOpen, modifier = Modifier.padding(top = 4.dp)) {
            Text(stringResource(R.string.diary_unlock))
        }
    }
}
