package app.planner.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable

/**
 * Состояние шторки снизу (ModalBottomSheet), которая открывается сразу целиком — без «полуоткрытого»
 * положения. Так открываются все шторки приложения: редакторы, «Запланировать», «Пауза», «Добавить»…
 *
 * Шторка Material 3 умеет стоять в трёх положениях ([SheetValue]):
 * - Hidden — спрятана;
 * - PartiallyExpanded — открыта наполовину (как карта в навигаторе: видно начало, остальное — потянуть вверх);
 * - Expanded — открыта целиком.
 *
 * Нам половинка не нужна: в редакторе важно видеть кнопки «Готово» и «Отмена» сразу, а не искать их
 * под краем экрана. Поэтому разрешаем только [SheetValue.Hidden] и [SheetValue.Expanded] (enabledValues),
 * а начинаем со спрятанной: ModalBottomSheet сам плавно выдвинет её при появлении.
 *
 * Раньше для этого была rememberModalBottomSheetState(skipPartiallyExpanded = true). В Material 3 1.5
 * (Compose BOM 2026.12) её объявили устаревшей и заменили общей rememberBottomSheetState, где положения
 * перечисляются явно. Одна функция здесь — чтобы девять шторок не повторяли одни и те же три строки.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFullSheetState(): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
)
