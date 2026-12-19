package app.planner.feature.week

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.planner.R
import app.planner.common.AddSheet
import app.planner.common.DateTexts
import app.planner.common.DayItem
import app.planner.common.DayItemRow
import app.planner.common.EditorTarget
import app.planner.common.EditorTargetSaver
import app.planner.common.SlotSaver
import app.planner.common.TaskEditorSheet
import app.planner.common.TaskSaver
import app.planner.common.WideWindowWidth
import app.planner.common.fitsOnOneLine
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.designsystem.theme.SerifFamily
import app.planner.core.domain.model.Slot
import app.planner.core.domain.model.Task
import app.planner.core.domain.recurrence.Occurrence
import java.time.LocalDate

/**
 * Экран «Неделя» (вид «А» из плана): семь дней списком сверху вниз.
 *
 * - Тап по названию дня — почасовая шкала этого дня ([DayScreen]).
 * - «+» у дня — шторка «Новая | Из списков»: выбранная задача сразу встаёт на этот день.
 * - Кнопка с календариком в шапке — режим планирования: внизу (на широком экране — справа) появляется лоток
 *   с незавершённым и задачами из списков, их можно перетащить на день
 *   (или нажать на задачу, а потом на день — для тех, кому неудобно тянуть).
 * - Улистали на другую неделю — под шапкой кнопка «К этой неделе». Вернуться можно и
 *   нажатием на даты в шапке, и повторным нажатием на вкладку «Неделя».
 * - После последнего дня текущей и прошлой недели — «Подвести неделю ›» ([onOpenReview] с первым днём недели).
 *
 * @param tabReselected вкладку «Неделя» нажали ещё раз, когда она уже открыта (см. Routes.TAB_RESELECTED);
 * [onTabReselectHandled] — «нажатие обработано», сбросить флаг.
 * @param planWeek пришли из обзора недели: показать эту неделю (первый день) сразу в режиме планирования;
 *   [onPlanWeekHandled] — просьба выполнена, сбросить.
 */
@Composable
fun WeekScreen(
    onOpenDay: (LocalDate) -> Unit,
    onOpenGoal: (Long) -> Unit,
    contentPadding: PaddingValues,
    onOpenReview: (weekStart: LocalDate) -> Unit = {},
    tabReselected: Boolean = false,
    onTabReselectHandled: () -> Unit = {},
    planWeek: LocalDate? = null,
    onPlanWeekHandled: () -> Unit = {},
    viewModel: WeekViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // LaunchedEffect(ключ) запускает код, когда ключ меняется: пришло true — к текущей неделе и сбросить
    LaunchedEffect(tabReselected) {
        if (tabReselected) {
            viewModel.thisWeek()
            onTabReselectHandled()
        }
    }
    var planning by rememberSaveable { mutableStateOf(false) }
    // Пришли из обзора — третий шаг «План»: нужная неделя, лоток с незавершённым и списками открыт
    LaunchedEffect(planWeek) {
        if (planWeek != null) {
            viewModel.showWeekOf(planWeek)
            planning = true
            onPlanWeekHandled()
        }
    }
    var pickSlot by rememberSaveable(stateSaver = SlotSaver) { mutableStateOf<Slot?>(null) }
    // Что открыто в редакторе: задача или правило повторения (с его повторением и паузой); null — закрыт
    var editing by rememberSaveable(stateSaver = EditorTargetSaver) {
        mutableStateOf<EditorTarget?>(
            null
        )
    }
    // Для тех, кому неудобно перетаскивать: тап по задаче в лотке, потом тап по дню
    var selectedFromTray by rememberSaveable(stateSaver = TaskSaver) { mutableStateOf<Task?>(null) }

    WeekContent(
        state = state,
        planning = planning,
        selectedFromTray = selectedFromTray,
        contentPadding = contentPadding,
        onPrev = viewModel::previousWeek,
        onNext = viewModel::nextWeek,
        onThisWeek = viewModel::thisWeek,
        onTogglePlanning = { planning = !planning; selectedFromTray = null },
        onOpenDay = onOpenDay,
        onAdd = { day -> pickSlot = Slot(day) },
        onToggle = viewModel::toggle,
        onCompleteOccurrence = viewModel::completeOccurrence,
        onEdit = { editing = EditorTarget(it) },
        onDrop = { taskId, day ->
            viewModel.dropOnDay(taskId, day)
            selectedFromTray = null
        },
        onSelectFromTray = { selectedFromTray = if (selectedFromTray?.id == it.id) null else it },
        onOpenReview = onOpenReview,
    )

    pickSlot?.let { slot ->
        // Окно «Добавить» (AddSheet): заранее выбран нажатый день — и часть дня или час, если нажали на них
        AddSheet(
            draft = Task(title = "", date = slot.date, partOfDay = slot.partOfDay, time = slot.time),
            lists = state.lists,
            today = state.today,
            onDismiss = { pickSlot = null },
            // На «Неделе» видны все семь дней — задача на другую неделю получит «Записано на … · Показать»
            isShown = { it.date in state.days },
            onOpenGoal = onOpenGoal,
            candidates = state.unscheduled,
            goalTitles = state.goalTitles,
            onPick = { viewModel.schedule(it, slot); pickSlot = null },
        )
    }
    editing?.let { target ->
        TaskEditorSheet(
            target = target,
            lists = state.lists,
            today = state.today,
            onDismiss = { editing = null },
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onPause = viewModel::pauseRule,
            onResume = viewModel::resumeRule,
            goals = state.goals,
            // День повторения: «Всё повторение» открывает его правило в этом же редакторе
            rules = state.rules,
            onOpenRule = { rule -> editing = EditorTarget.forRule(rule, state.today) },
        )
    }
}

/**
 * Рисующая часть «Недели»: только разметка, без ViewModel и шторок.
 * Режим планирования и выбранная в лотке задача приходят параметрами,
 * поэтому превью может показать и обычный вид, и режим планирования (см. `WeekPreviews.kt`).
 *
 * Раскладка зависит от ширины, которая досталась «Неделе»:
 * - узко (телефон прямо) — дни сверху вниз, лоток планирования внизу;
 * - широко (планшет, телефон боком) — разворот ежедневника: на левой странице первые четыре дня,
 *   на правой — остальные три ([WeekSpread]); лоток — колонкой справа от разворота.
 *   Если с лотком места на две страницы не хватает, дни встают одной колонкой.
 */
@Composable
fun WeekContent(
    state: WeekUiState,
    planning: Boolean,
    selectedFromTray: Task?,
    contentPadding: PaddingValues,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
    onTogglePlanning: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    onToggle: (Task) -> Unit,
    onCompleteOccurrence: (Occurrence) -> Unit,
    onEdit: (Task) -> Unit,
    onDrop: (taskId: Long, day: LocalDate) -> Unit,
    onSelectFromTray: (Task) -> Unit,
    onOpenReview: (weekStart: LocalDate) -> Unit = {},
) {
    // Один день — одна и та же функция и в столбике, и на развороте; меняется только то, куда её поставить.
    // Это «composable-лямбда»: кусок разметки, который можно передать дальше и нарисовать там
    val dayBlock: @Composable (LocalDate) -> Unit = { day ->
        DayBlock(
            day = day,
            isToday = day == state.today,
            items = state.itemsByDay[day].orEmpty(),
            state = state,
            planning = planning,
            onOpenDay = { onOpenDay(day) },
            onAdd = { onAdd(day) },
            onToggle = onToggle,
            onCompleteOccurrence = onCompleteOccurrence,
            onEdit = onEdit,
            onDrop = { taskId -> onDrop(taskId, day) },
            // Выбрали задачу в лотке — тап по дню ставит её туда
            onTapInPlanning = selectedFromTray?.let { task -> { onDrop(task.id, day) } },
        )
    }
    // «Подвести неделю ›» — после последнего дня, где неделя «заканчивается». Только у текущей и
    // прошлой недели (подводят показанную, планируют следующую за ней) и не в режиме планирования
    val thisWeekStart = DateTexts.startOfWeek(state.today)
    val showReview = !planning && (state.weekStart == thisWeekStart || state.weekStart == thisWeekStart.minusWeeks(1))
    val reviewButton: @Composable () -> Unit = {
        TextButton(onClick = { onOpenReview(state.weekStart) }) {
            Text(stringResource(R.string.review_open))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
        }
    }

    // Лоток планирования — справа от дней или под ними (atSide); остальное у него одно и то же
    val tray: @Composable (atSide: Boolean, modifier: Modifier) -> Unit = { atSide, modifier ->
        PlanningTray(
            overdue = state.overdue,
            unscheduled = state.unscheduled,
            selected = selectedFromTray,
            onSelect = onSelectFromTray,
            atSide = atSide,
            modifier = modifier,
        )
    }

    // BoxWithConstraints даёт ширину, которая досталась «Неделе» (maxWidth): без боковой панели вкладок
    // и системных отступов. По ней и решаем, как раскладывать
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        val trayAtSide = maxWidth >= WideWindowWidth
        val daysWidth = if (planning && trayAtSide) maxWidth - SideTrayWidth else maxWidth
        val spread = daysWidth >= SpreadMinWidth
        Column(Modifier.fillMaxSize()) {
            WeekHeader(
                weekStart = state.weekStart,
                today = state.today,
                planning = planning,
                onPrev = onPrev,
                onNext = onNext,
                onThisWeek = onThisWeek,
                onTogglePlanning = onTogglePlanning,
            )
            Row(Modifier.weight(1f)) {
                val daysModifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                if (spread) {
                    WeekSpread(state.weekStart, state.days, dayBlock, showReview, reviewButton, daysModifier)
                } else {
                    WeekColumn(state.weekStart, state.days, dayBlock, showReview, reviewButton, daysModifier)
                }
                if (planning && trayAtSide) {
                    tray(
                        true,
                        Modifier
                            .width(SideTrayWidth)
                            .fillMaxHeight(),
                    )
                }
            }
            if (planning && !trayAtSide) tray(false, Modifier)
        }
    }
}

/** Ширина лотка планирования, когда он стоит справа от дней. */
private val SideTrayWidth = 280.dp

/** С какой ширины дни встают разворотом: две страницы, каждая не уже 260dp — задачи ещё читаются целиком. */
private val SpreadMinWidth = 520.dp

/**
 * Дни сверху вниз — как на телефоне. LazyColumn рисует только видимые дни.
 *
 * Своя прокрутка у каждой недели: перелистнули (или пришли планировать из обзора) — новая неделя
 * открывается с первого дня, а не там, докуда прокрутили прошлую. key(неделя) — новая неделя,
 * новое состояние; после поворота экрана неделя та же, и прокрутка сохраняется.
 */
@Composable
private fun WeekColumn(
    weekStart: LocalDate,
    days: List<LocalDate>,
    dayBlock: @Composable (LocalDate) -> Unit,
    showReview: Boolean,
    reviewButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = key(weekStart) { rememberLazyListState() }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        items(days, key = { it.toEpochDay() }) { day -> dayBlock(day) }
        if (showReview) item(key = "review") { reviewButton() }
    }
}

/**
 * Разворот ежедневника: левая страница — первые четыре дня недели, правая — остальные три
 * и «Подвести неделю ›» под ними. Между страницами — тонкая линия, как сгиб тетради.
 *
 * Обе страницы прокручиваются вместе, как один лист: verticalScroll у общего ряда.
 * Дней всего семь, поэтому здесь не LazyColumn, а обычные Column — рисуются все сразу.
 * Прокрутка своя у каждой недели — так же, как в [WeekColumn].
 */
@Composable
private fun WeekSpread(
    weekStart: LocalDate,
    days: List<LocalDate>,
    dayBlock: @Composable (LocalDate) -> Unit,
    showReview: Boolean,
    reviewButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = key(weekStart) { rememberScrollState() }
    val spine = PlannerTheme.paper.rule
    Row(
        horizontalArrangement = Arrangement.spacedBy(SpreadGap),
        modifier = modifier
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            // drawBehind рисует под содержимым: вертикальная линия ровно посередине ряда — в промежутке между страницами
            .drawBehind {
                val x = size.width / 2
                drawLine(spine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            },
    ) {
        // take(4) — первые четыре дня, drop(4) — всё, что после них
        SpreadPage(days.take(4), dayBlock, Modifier.weight(1f))
        SpreadPage(days.drop(4), dayBlock, Modifier.weight(1f)) {
            if (showReview) reviewButton()
        }
    }
}

/** Промежуток между страницами разворота; посередине него — линия сгиба. */
private val SpreadGap = 32.dp

/** Одна страница разворота: дни друг под другом и, если нужно, что-то после них ([footer]). */
@Composable
private fun SpreadPage(
    days: List<LocalDate>,
    dayBlock: @Composable (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        // key(день) — Compose узнаёт каждый день при перерисовке и не путает их состояние (подсветку перетаскивания)
        days.forEach { day -> key(day.toEpochDay()) { dayBlock(day) } }
        footer()
    }
}

/**
 * Шапка: «21 — 27 сентября», кнопка режима планирования и стрелки между неделями.
 * Если показана не текущая неделя — под шапкой кнопка «К этой неделе» со стрелкой в её сторону.
 */
@Composable
private fun WeekHeader(
    weekStart: LocalDate,
    today: LocalDate,
    planning: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
    onTogglePlanning: () -> Unit,
) {
    // Понедельник (или воскресенье — зависит от языка) текущей недели
    val thisWeekStart = DateTexts.startOfWeek(today)
    val backToThisWeek = stringResource(R.string.week_back_to_this)
    val range = DateTexts.weekRange(weekStart)
    val titleStyle = MaterialTheme.typography.titleLarge
    // Кнопки справа: «Планировать» (в режиме планирования — «Готово») и стрелки
    val buttons: @Composable () -> Unit = {
        if (planning) {
            TextButton(onClick = onTogglePlanning) { Text(stringResource(R.string.action_done)) }
        } else {
            IconButton(onClick = onTogglePlanning) {
                Icon(Icons.Outlined.EditCalendar, stringResource(R.string.planning_title))
            }
        }
        IconButton(onClick = onPrev) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                stringResource(R.string.cd_prev_week)
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                stringResource(R.string.cd_next_week)
            )
        }
    }
    // Сколько места занимают кнопки: по 48dp у значков, у «Готово» — ширина слова и поля TextButton 12dp
    // с каждой стороны. rememberTextMeasurer — «линейка» для текста (см. FittingText.kt)
    val measurer = rememberTextMeasurer()
    val doneWidth = with(LocalDensity.current) {
        measurer.measure(stringResource(R.string.action_done), MaterialTheme.typography.labelLarge).size.width.toDp()
    }
    val buttonsWidth = 96.dp + if (planning) doneWidth + 24.dp else 48.dp
    // Даты — рядом с кнопками, если каждое слово («19», «December») помещается там в строку. С крупным
    // шрифтом на узком экране «December» иначе разрывался бы на «Decemb / er» — тогда даты на всю ширину,
    // а кнопки строкой ниже, справа. BoxWithConstraints даёт ширину шапки (maxWidth)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val besideButtons = fitsOnOneLine(range.split(' '), maxWidth - 28.dp - buttonsWidth, titleStyle)
        val title = @Composable { modifier: Modifier ->
            Text(
                range,
                style = titleStyle,
                modifier = modifier
                    // onClickLabel — что TalkBack скажет о нажатии: «Дважды нажмите, чтобы вернуться к этой неделе»
                    .clickable(onClickLabel = backToThisWeek, onClick = onThisWeek),
            )
        }
        if (besideButtons) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp),
            ) {
                title(Modifier.weight(1f))
                buttons()
            }
        } else {
            Column(Modifier.padding(top = 12.dp)) {
                title(Modifier.padding(horizontal = 20.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                ) { buttons() }
            }
        }
    }
    if (weekStart != thisWeekStart) {
        // Улистали в будущее — текущая неделя позади, стрелка «←» слева; в прошлое — «→» справа.
        // start = 8.dp: у TextButton свои поля 12dp, вместе 20dp — кнопка на одной линии с датами
        val later = weekStart > thisWeekStart
        TextButton(onClick = onThisWeek, modifier = Modifier.padding(start = 8.dp)) {
            if (later) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null)
            Text(backToThisWeek)
            if (!later) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
        }
    }
    if (planning) {
        Text(
            stringResource(R.string.planning_hint),
            color = PlannerTheme.paper.inkMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

/**
 * Один день недели: заголовок («Ср 23») и его задачи. Сегодняшний день подсвечен.
 *
 * В режиме планирования день становится «целью» перетаскивания (drag and drop):
 * [DragAndDropTarget] получает событие, когда над днём отпускают задачу из лотка.
 * В перетаскиваемом объекте лежит id задачи в виде текста (ClipData).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayBlock(
    day: LocalDate,
    isToday: Boolean,
    items: List<DayItem>,
    state: WeekUiState,
    planning: Boolean,
    onOpenDay: () -> Unit,
    onAdd: () -> Unit,
    onToggle: (Task) -> Unit,
    onCompleteOccurrence: (Occurrence) -> Unit,
    onEdit: (Task) -> Unit,
    onDrop: (Long) -> Unit,
    onTapInPlanning: (() -> Unit)?,
) {
    val paper = PlannerTheme.paper
    var dragOver by remember { mutableStateOf(false) }
    val dropTarget = remember(day) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                dragOver = false
                val id = event.toAndroidDragEvent().clipData?.getItemAt(0)?.text?.toString()
                    ?.toLongOrNull()
                    ?: return false
                onDrop(id)
                return true
            }

            override fun onEntered(event: DragAndDropEvent) {
                dragOver = true
            }

            override fun onExited(event: DragAndDropEvent) {
                dragOver = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                dragOver = false
            }
        }
    }
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                when {
                    dragOver -> Modifier
                        .border(1.5.dp, paper.timeAccent, shape)
                        .background(paper.highlight, shape)

                    isToday -> Modifier.background(paper.highlight, shape)
                    else -> Modifier
                },
            )
            .then(
                if (planning) {
                    Modifier.dragAndDropTarget(
                        shouldStartDragAndDrop = {
                            it.mimeTypes().contains(ClipDescription.MIMETYPE_TEXT_PLAIN)
                        },
                        target = dropTarget,
                    )
                } else Modifier,
            )
            .then(if (onTapInPlanning != null) Modifier.clickable(onClick = onTapInPlanning) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = DateTexts.shortDay(day) + if (isToday) " · " + stringResource(R.string.day_today_lower) else "",
                fontFamily = SerifFamily,
                color = if (isToday) paper.timeAccent else paper.inkMuted,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenDay)
                    .padding(vertical = 6.dp),
            )
            if (!planning) {
                IconButton(onClick = onAdd) {
                    Icon(
                        Icons.Outlined.Add,
                        stringResource(R.string.cd_add_to_day, DateTexts.shortDay(day)),
                        tint = paper.inkMuted
                    )
                }
            }
        }
        if (items.isEmpty() && planning) {
            Text(
                stringResource(R.string.week_free),
                color = paper.inkFaint,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        items.forEach { item ->
            DayItemRow(
                item,
                state.lists,
                state.goalTitles,
                onToggle,
                onCompleteOccurrence,
                onEdit,
            )
        }
    }
}

/**
 * Лоток режима планирования: «Незавершённое» и «Из списков».
 * Задачу можно зажать и перетащить на день (dragAndDropSource начинает перетаскивание
 * по долгому нажатию) или просто нажать, чтобы выбрать, а потом нажать на день.
 *
 * @param atSide лоток стоит справа от дней (широкий экран). Тогда он во всю высоту, и оба раздела
 *   идут друг под другом, без вкладок: в узкой колонке две вкладки не помещаются («Незавершённое»
 *   с крупным шрифтом рвалось посреди слова), а места по высоте хватает. Внизу (узкий экран) —
 *   вкладками и не выше 180dp, чтобы дни оставались видны.
 */
@Composable
private fun PlanningTray(
    overdue: List<Task>,
    unscheduled: List<Task>,
    selected: Task?,
    onSelect: (Task) -> Unit,
    atSide: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 2.dp, modifier = modifier) {
        if (atSide) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                TraySectionTitle(stringResource(R.string.planning_tray_overdue, overdue.size))
                TrayChips(overdue, selected, onSelect)
                TraySectionTitle(stringResource(R.string.pick_tab_lists))
                TrayChips(unscheduled, selected, onSelect)
            }
        } else {
            var tab by rememberSaveable { mutableIntStateOf(if (overdue.isNotEmpty()) 0 else 1) }
            Column {
                PrimaryTabRow(
                    selectedTabIndex = tab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Tab(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        text = { Text(stringResource(R.string.planning_tray_overdue, overdue.size)) })
                    Tab(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        text = { Text(stringResource(R.string.pick_tab_lists)) })
                }
                TrayChips(
                    tasks = if (tab == 0) overdue else unscheduled,
                    selected = selected,
                    onSelect = onSelect,
                    modifier = Modifier
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }
        }
    }
}

/** Заголовок раздела в лотке сбоку — вместо вкладки. */
@Composable
private fun TraySectionTitle(text: String) {
    Text(
        text,
        color = PlannerTheme.paper.inkMuted,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
    )
}

/**
 * Задачи лотка «фишками», которые переносятся на новую строку, когда не влезают (FlowRow).
 * Пусто — «Здесь пусто». Выбранная тапом задача ([selected]) подсвечена.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun TrayChips(
    tasks: List<Task>,
    selected: Task?,
    onSelect: (Task) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paper = PlannerTheme.paper
    if (tasks.isEmpty()) {
        Text(
            stringResource(R.string.planning_tray_empty),
            color = paper.inkMuted,
            modifier = modifier.padding(16.dp)
        )
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(12.dp),
    ) {
        tasks.forEach { task ->
            val isSelected = selected?.id == task.id
            val shape = RoundedCornerShape(16.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer else paper.paper,
                        shape
                    )
                    .border(
                        0.5.dp,
                        if (isSelected) paper.timeAccent else MaterialTheme.colorScheme.outline,
                        shape
                    )
                    // Долгое нажатие начинает перетаскивание, обычный тап — выбор
                    .dragAndDropSource { _ ->
                        DragAndDropTransferData(
                            ClipData.newPlainText(
                                "task",
                                task.id.toString()
                            )
                        )
                    }
                    .clickable { onSelect(task) }
                    .semantics { contentDescription = task.title }
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Icon(Icons.Outlined.DragIndicator, null, tint = paper.inkFaint)
                Text(
                    task.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    // Длинное название в узком лотке — с многоточием, а не обрезанное на полуслове
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
