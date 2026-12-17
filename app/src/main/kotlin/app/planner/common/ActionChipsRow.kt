package app.planner.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.planner.core.designsystem.component.DashedRule
import app.planner.core.designsystem.theme.PlannerTheme
import java.time.LocalDate

/**
 * Строка с кнопками-«таблетками» под названием: [title], справа — день ([date], «Вт 15»), ниже — что
 * с этим сделать ([actions]). Общая для шторки «Незавершённое» на «Сегодня» (OverdueSheet) и для разбора
 * в обзоре недели (ReviewScreen): там так выглядят и незавершённые задачи, и цели, которые ждут шага, —
 * у всех разные кнопки, а строка одна.
 *
 * @param date день задачи; null — без него (у цели дня нет).
 *
 * @param note тихая подпись под кнопками (в обзоре — «пойдёт в план»); null — без неё.
 * @param actions кнопки. Они стоят в FlowRow — ряду, который сам переносит кнопки на вторую строку,
 *   если в одну не влезают (узкий телефон, крупный шрифт). `FlowRowScope.() -> Unit` — лямбда,
 *   внутри которой «this» — этот ряд: кнопки пишутся просто подряд.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionChipsRow(
    title: String,
    date: LocalDate? = null,
    note: String? = null,
    actions: @Composable FlowRowScope.() -> Unit,
) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            date?.let { date ->
                Text(
                    DateTexts.shortDay(date),
                    color = PlannerTheme.paper.inkMuted,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp, bottom = if (note == null) 8.dp else 4.dp),
            content = actions,
        )
        if (note != null) {
            Text(
                note,
                color = PlannerTheme.paper.inkMuted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        DashedRule()
    }
}
