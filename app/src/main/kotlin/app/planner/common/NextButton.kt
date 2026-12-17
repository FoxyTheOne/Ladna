package app.planner.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Кнопка следующего шага со стрелкой: «Дальше ›», «Дальше: планирование ›». Одна на обзор недели
 * и знакомство с приложением — шаги везде выглядят одинаково. Где она стоит, решает тот, кто её
 * ставит ([modifier]).
 *
 * Стрелка «automirrored» — в языках, где пишут справа налево, она сама повернётся в другую сторону.
 * Для TalkBack она лишняя (null): всё сказано текстом кнопки.
 */
@Composable
fun NextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier) {
        Text(text)
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
            Modifier
                .padding(start = 4.dp)
                .size(18.dp),
        )
    }
}
