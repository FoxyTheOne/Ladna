package app.planner.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.planner.R
import app.planner.common.NextButton
import app.planner.common.PageWidth
import app.planner.common.RestoreConfirmDialog
import app.planner.common.SnackbarMessages
import app.planner.common.rememberRestorePicker
import app.planner.core.designsystem.component.DashedRule
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.navigation.Tab
import kotlinx.coroutines.launch

/** Сколько экранов в знакомстве и номер последнего — вопроса о примерах. */
private const val PAGES = 3
private const val LAST_PAGE = PAGES - 1

/**
 * Знакомство с приложением — три экрана при первом запуске (решили 2026-12-17):
 * 1. Приветствие: что это за приложение и «У меня есть копия» — для тех, кто переезжает с другого телефона.
 * 2. «Как здесь всё устроено»: пять вкладок, «+» и смахивание. Больше нигде подсказки не всплывают.
 * 3. «Добавить примеры?» — и сразу сказано, как их потом убрать (кнопка в настройках).
 *
 * Разрешений (уведомления, точное время) здесь не спрашиваем: их спросят, когда впервые понадобятся.
 * Настроек тоже нет: всё работает и так, а на старте лучше поменьше решений.
 */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val pickRestoreFile = rememberRestorePicker(viewModel::readForRestore)
    // Выбрали не тот файл — «Не удалось прочитать файл» внизу. Отменять и показывать здесь нечего
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessages(viewModel.messages, snackbar, onUndo = {}, onShow = {})

    // На планшете — колонкой по центру, а не строками во всю ширину (см. PageWidth)
    PageWidth {
        OnboardingContent(onRestore = pickRestoreFile, onFinish = viewModel::finish, snackbar = snackbar)
    }

    pendingRestore?.let { copy ->
        RestoreConfirmDialog(copy, onConfirm = viewModel::confirmRestore, onDismiss = viewModel::cancelRestore)
    }
}

/**
 * Рисующая часть знакомства: только разметка, без ViewModel, — её можно показать в превью (OnboardingPreviews.kt).
 *
 * Экраны листаются пальцем (HorizontalPager) и кнопкой «Дальше». «Пропустить» на первых двух — сразу
 * к вопросу о примерах: так он не теряется. Системное «назад» листает на экран назад, а с первого —
 * закрывает приложение, как обычно.
 *
 * @param onRestore открыть окно выбора файла копии.
 * @param onFinish закончить знакомство: true — с примерами, false — с чистого листа.
 * @param initialPage с какого экрана начать (для превью).
 * @param snackbar состояние сообщения внизу экрана (что сейчас показано).
 */
@Composable
fun OnboardingContent(
    onRestore: () -> Unit,
    onFinish: (withSamples: Boolean) -> Unit,
    initialPage: Int = 0,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    // Состояние листалки: какой экран сейчас. «{ PAGES }» — сколько экранов всего
    val pager = rememberPagerState(initialPage) { PAGES }
    // animateScrollToPage — suspend-функция (плавная прокрутка идёт какое-то время), поэтому её запускают в корутине
    val scope = rememberCoroutineScope()
    val goTo: (Int) -> Unit = { page -> scope.launch { pager.animateScrollToPage(page) } }

    BackHandler(enabled = pager.currentPage > 0) { goTo(pager.currentPage - 1) }

    // Scaffold даёт отступы от строки состояния и нижней системной панели (окно рисуется под ними)
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Вверху справа — «Пропустить». На последнем экране его нет, но место остаётся: текст не прыгает
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                if (pager.currentPage < LAST_PAGE) {
                    TextButton(
                        onClick = { goTo(LAST_PAGE) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp),
                    ) { Text(stringResource(R.string.action_skip)) }
                }
            }

            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                // Своя прокрутка у каждого экрана: с очень крупным шрифтом текст может не поместиться
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    when (page) {
                        0 -> WelcomePage(onRestore)
                        1 -> TourPage()
                        else -> SamplesPage(onFinish)
                    }
                }
            }

            // Внизу — точки «где мы» и «Дальше» (на последнем экране вместо него — кнопки ответа на вопрос)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                PageDots(current = pager.currentPage)
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < LAST_PAGE) {
                    NextButton(stringResource(R.string.action_next), onClick = { goTo(pager.currentPage + 1) })
                }
            }
        }
    }
}

/** Экран 1: приветствие. Внизу — «У меня есть копия» для тех, кто переезжает с другого телефона. */
@Composable
private fun WelcomePage(onRestore: () -> Unit) {
    val paper = PlannerTheme.paper
    Title(stringResource(R.string.onboarding_welcome_title, stringResource(R.string.app_name)))
    Text(stringResource(R.string.onboarding_welcome_text), style = MaterialTheme.typography.bodyLarge)
    Text(
        stringResource(R.string.onboarding_welcome_private),
        color = paper.inkMuted,
        modifier = Modifier.padding(top = 16.dp),
    )
    // «Копия» — ниже и тише: это не главный путь, а запасной
    Text(
        stringResource(R.string.onboarding_restore_hint),
        color = paper.inkMuted,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 40.dp),
    )
    OutlinedButton(onClick = onRestore, modifier = Modifier.padding(top = 8.dp)) {
        Text(stringResource(R.string.onboarding_restore))
    }
}

/**
 * Экран 2: «Как здесь всё устроено». Вкладки берём прямо из нижней панели (Tab) — с теми же значками и названиями,
 * чтобы потом узнать их внизу экрана. Добавится вкладка — компилятор попросит дописать для неё строчку ([tabHint]).
 */
@Composable
private fun TourPage() {
    Title(stringResource(R.string.onboarding_tour_title))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Tab.entries.forEach { tab ->
            TourRow(tab.icon, stringResource(tab.label), stringResource(tab.tabHint()))
        }
    }
    DashedRule(Modifier.padding(vertical = 18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TourRow(Icons.Outlined.Add, title = null, text = stringResource(R.string.onboarding_add))
        TourRow(Icons.AutoMirrored.Outlined.ArrowBack, title = null, text = stringResource(R.string.onboarding_swipe_left))
        TourRow(Icons.AutoMirrored.Outlined.ArrowForward, title = null, text = stringResource(R.string.onboarding_swipe_right))
    }
}

/** Что написать про вкладку на экране «Как здесь всё устроено». */
@StringRes
private fun Tab.tabHint(): Int = when (this) {
    Tab.TODAY -> R.string.onboarding_tab_today
    Tab.WEEK -> R.string.onboarding_tab_week
    Tab.LISTS -> R.string.onboarding_tab_lists
    Tab.GOALS -> R.string.onboarding_tab_goals
    Tab.DIARY -> R.string.onboarding_tab_diary
}

/** Строка «значок — название — пояснение». Без названия ([title] = null) — значок и пояснение. */
@Composable
private fun TourRow(icon: ImageVector, title: String?, text: String) {
    val paper = PlannerTheme.paper
    Row {
        // Значок только для красоты: всё сказано словами, поэтому TalkBack его не читает (null)
        Icon(icon, null, tint = paper.inkMuted, modifier = Modifier.padding(top = 2.dp, end = 14.dp).size(22.dp))
        Column {
            title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            Text(text, color = if (title != null) paper.inkMuted else paper.ink, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Экран 3: «Добавить примеры?». Под вопросом сразу сказано, как их убрать и что поправленные примеры останутся:
 * человек может оставить примеры себе — и не должен потерять их, нажав кнопку через месяц (см. Samples).
 */
@Composable
private fun SamplesPage(onFinish: (Boolean) -> Unit) {
    val paper = PlannerTheme.paper
    Title(stringResource(R.string.onboarding_samples_title))
    Text(stringResource(R.string.onboarding_samples_text), style = MaterialTheme.typography.bodyLarge)
    Text(
        stringResource(R.string.onboarding_samples_remove, stringResource(R.string.samples_delete)),
        color = paper.inkMuted,
        modifier = Modifier.padding(top = 16.dp),
    )
    Button(
        onClick = { onFinish(true) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
    ) { Text(stringResource(R.string.onboarding_samples_add)) }
    OutlinedButton(
        onClick = { onFinish(false) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) { Text(stringResource(R.string.onboarding_samples_no)) }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
}

/**
 * Точки внизу: закрашена та, на каком экране мы. Для TalkBack — одной фразой «Страница 2 из 3»,
 * а не тремя безымянными кружками (clearAndSetSemantics заменяет всё, что внутри, этой фразой).
 */
@Composable
private fun PageDots(current: Int) {
    val paper = PlannerTheme.paper
    val description = stringResource(R.string.cd_onboarding_page, current + 1, PAGES)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        repeat(PAGES) { page ->
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (page == current) paper.ink else paper.inkFaint),
            )
        }
    }
}
