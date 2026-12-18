package app.planner.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * ШИРИНА ОКНА: УЗКОЕ ИЛИ ШИРОКОЕ
 *
 * Приложение рисуется по-разному в узком окне (телефон, который держат прямо) и в широком
 * (планшет, раскрытый складной телефон, обычный телефон, повёрнутый боком):
 * в широком вкладки — боковой панелью слева, а не внизу, а экраны — колонкой по центру (PageWidth).
 *
 * Смотрим на ширину именно окна, а не экрана: на планшете приложение может занимать
 * половину экрана (два приложения рядом) — тогда оно узкое, хотя экран большой.
 */

/**
 * С какой ширины окно считается широким. 600dp — граница, которую советует Google
 * (так называемый «средний» класс ширины окна): на ней кончаются телефоны в обычном положении.
 */
val WideWindowWidth: Dp = 600.dp

/**
 * Ширина окна приложения в dp.
 *
 * LocalWindowInfo.containerSize — размер окна в пикселях; LocalDensity переводит пиксели в dp.
 * Когда окно меняется (повернули телефон, раскрыли складной), Compose перерисует того,
 * кто сюда смотрел, с новой шириной.
 */
@Composable
fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

/** Широкое ли окно (см. [WideWindowWidth]): вкладки сбоку, а не внизу. */
@Composable
fun isWideWindow(): Boolean = windowWidth() >= WideWindowWidth

/**
 * Самая широкая колонка для экранов в широком окне. Строки длиннее ~640dp читать неудобно
 * (глаз теряет начало следующей строки), а задача на всю ширину планшета выглядит пустой полосой.
 */
val PageMaxWidth: Dp = 640.dp

/**
 * Экран колонкой не шире [PageMaxWidth] по центру окна — как страница книги на столе.
 * В узком окне ничего не меняется: колонка просто занимает всю ширину.
 *
 * Box — «коробка», в которой содержимое лежит одно поверх другого; здесь нужна для выравнивания:
 * внешняя на всё окно ставит внутреннюю по центру (TopCenter), внутренняя ограничивает ширину
 * (widthIn(max = …) — «не шире, чем…»), а по высоте занимает всё (fillMaxHeight).
 * Фон вокруг колонки — тот же «бумажный», что и у экранов (background), поэтому граница не видна.
 */
@Composable
fun PageWidth(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxHeight(),
        ) { content() }
    }
}
