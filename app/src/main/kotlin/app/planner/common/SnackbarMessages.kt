package app.planner.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import app.planner.R
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

/**
 * Показывает сообщения из [messages] в Snackbar — по одному, новое вместо старого.
 *
 * Здесь ничего не рисуется: это «эффект», то есть код, который просто работает в фоне,
 * пока на экране тот, кто её вызвал: каркас приложения (PlannerApp) или знакомство (OnboardingScreen).
 *
 * @param snackbar состояние Snackbar; рисует его SnackbarHost там же, где вызвали эту функцию.
 * @param onUndo нажали «Отменить» — выполнить отмену из сообщения.
 * @param onShow нажали «Показать» — перейти, куда ведёт сообщение.
 */
@Composable
fun SnackbarMessages(
    messages: SharedFlow<UiMessage>,
    snackbar: SnackbarHostState,
    onUndo: (suspend () -> Unit) -> Unit,
    onShow: (UiLink) -> Unit,
) {
    // Строки берём заранее: внутри LaunchedEffect функции вроде stringResource вызывать нельзя
    // LocalResources, а не LocalContext.current.resources: если сменится язык или тема,
    // Compose узнает об этом и возьмёт строки заново
    val resources = LocalResources.current
    val undoLabel = stringResource(R.string.action_undo)
    val showLabel = stringResource(R.string.action_show)

    // LaunchedEffect запускает корутину, когда эта функция впервые появляется на экране,
    // и отменяет её, когда функция исчезает. Unit — «запустить один раз и не перезапускать».
    LaunchedEffect(Unit) {
        // collect — «жди сообщения и на каждое выполняй блок». Этот цикл не заканчивается:
        // он ждёт новые сообщения всё время, пока приложение открыто.
        messages.collect { message ->
            // 1. Если какое-то сообщение ещё на экране — убираем его.
            //    Иначе новое встало бы в очередь и появилось только через несколько секунд,
            //    а «Отменить» должно относиться к последнему действию человека.
            snackbar.currentSnackbarData?.dismiss()

            // 2. Показываем новое. showSnackbar «ждёт», пока сообщение не исчезнет
            //    (само через несколько секунд, по кнопке или после dismiss), и только потом
            //    возвращает результат. Поэтому запускаем его в отдельной корутине (launch):
            //    иначе collect не смог бы принять следующее сообщение, пока висит текущее.
            launch {
                val result = snackbar.showSnackbar(
                    message = message.text.resolve(resources),
                    // Кнопка одна: «Отменить», если есть что отменять, иначе «Показать», если есть куда вести
                    actionLabel = when {
                        message.undo != null -> undoLabel
                        message.show != null -> showLabel
                        else -> null
                    },
                    duration = SnackbarDuration.Short,
                )
                // 3. ActionPerformed — нажали кнопку. «Отменить» — выполняем отмену.
                //    message.undo?.let(onUndo) — «если undo не null, передай его в onUndo».
                //    ?: — «а если null, то…»: отменять нечего — значит, нажали «Показать»
                if (result == SnackbarResult.ActionPerformed) {
                    message.undo?.let(onUndo) ?: message.show?.let(onShow)
                }
            }
        }
    }
}
