package app.planner.common

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.planner.R
import app.planner.core.designsystem.component.DashedRule
import app.planner.core.designsystem.theme.PlannerTheme

/**
 * Тихое предложение включить напоминание: пунктир, текст [text] («Напоминать о дневнике в 21:00?…»)
 * и две кнопки — «Напоминать» и «Не надо». Им пользуются страница дня в дневнике (DiaryReminder.offerVisible)
 * и итоги обзора недели (WeeklyReview.offerVisible). Появляется один раз: после любого ответа
 * исчезает навсегда, дальше напоминание включают только в настройках.
 *
 * «Напоминать» сперва спрашивает разрешение на уведомления (Android 13+, см. NotificationAccess) —
 * сейчас понятно, зачем оно, — а потом включает напоминание, что бы ни ответили: выключенные уведомления
 * видно в настройках, и там же их можно включить.
 *
 * Кнопки — в FlowRow: с крупным шрифтом вторая переносится на новую строку, а не обрезается.
 *
 * @param onAnswer ответ: true — «Напоминать», false — «Не надо».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderOffer(text: String, onAnswer: (on: Boolean) -> Unit) {
    val notifications = rememberNotificationAccess()
    DashedRule(Modifier.padding(top = 16.dp, bottom = 8.dp))
    Text(
        text,
        color = PlannerTheme.paper.inkMuted,
        style = MaterialTheme.typography.bodyMedium,
    )
    FlowRow {
        TextButton(onClick = { notifications.requestIfNeeded { onAnswer(true) } }) {
            Text(stringResource(R.string.reminder_offer_on))
        }
        TextButton(onClick = { onAnswer(false) }) {
            Text(stringResource(R.string.reminder_offer_no))
        }
    }
}
