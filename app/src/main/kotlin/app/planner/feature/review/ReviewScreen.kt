package app.planner.feature.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.planner.R
import app.planner.common.DateTexts
import app.planner.common.HabitRecentDays
import app.planner.common.OverdueTaskRow
import app.planner.common.ReminderOffer
import app.planner.core.designsystem.component.DashedRule
import app.planner.core.designsystem.component.PaperChip
import app.planner.core.designsystem.component.SectionLabel
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.model.Goal
import app.planner.core.domain.model.Task
import app.planner.core.domain.recurrence.HabitDay
import app.planner.core.domain.review.WeekSummary
import app.planner.feature.diary.DiaryChart
import app.planner.feature.diary.MoodChart
import app.planner.feature.diary.labelRes
import java.time.LocalDate

/**
 * Еженедельный обзор: шаг 1 «Итоги», шаг 2 «Разбор». Шаг 3 «План» — уже на «Неделе» ([onPlan]).
 *
 * @param onOpenDiaryDay открыть запись дневника за день (ссылки «Хорошие дни» и точки на графике).
 * @param onOpenGoal открыть цель — «Добавить шаг» у цели, которая ждёт шага.
 * @param onPlan перейти к планированию недели (приходит первый день следующей за подведённой).
 */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onOpenDiaryDay: (LocalDate) -> Unit,
    onOpenGoal: (Long) -> Unit,
    onPlan: (weekStart: LocalDate) -> Unit,
    contentPadding: PaddingValues,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // На «Разборе» жест «назад» возвращает к итогам, а не закрывает обзор. enabled — перехватываем
    // «назад» только на втором шаге; на первом он работает как обычно
    BackHandler(enabled = state.step == ReviewStep.CLEANUP) { viewModel.showStep(ReviewStep.SUMMARY) }
    ReviewContent(
        state = state,
        contentPadding = contentPadding,
        onBack = onBack,
        onStep = viewModel::showStep,
        onPlan = { onPlan(viewModel.finish()) },
        summaryActions = SummaryActions(
            onToggleHabit = viewModel::toggleHabit,
            onOpenDiaryDay = onOpenDiaryDay,
            onReminderOffer = viewModel::answerReminderOffer,
        ),
        cleanupActions = CleanupActions(
            onComplete = viewModel::complete,
            onReturnToList = viewModel::returnToList,
            onDelete = viewModel::delete,
            onOpenGoal = onOpenGoal,
            onGoalNotNow = viewModel::goalNotNow,
        ),
    )
}

/**
 * Что можно сделать на шаге «Итоги». Собрано в класс, чтобы не передавать по экрану много
 * отдельных лямбд (функций-параметров): одна строка вместо пяти в каждом вызове.
 */
class SummaryActions(
    val onToggleHabit: (HabitDay) -> Unit = {},
    val onOpenDiaryDay: (LocalDate) -> Unit = {},
    val onReminderOffer: (on: Boolean) -> Unit = {},
)

/** Что можно сделать на шаге «Разбор»: с задачами — «Сделано», «В список», «Удалить»; с целями — шаг или «Не сейчас». */
class CleanupActions(
    val onComplete: (Task) -> Unit = {},
    val onReturnToList: (Task) -> Unit = {},
    val onDelete: (Task) -> Unit = {},
    val onOpenGoal: (Long) -> Unit = {},
    val onGoalNotNow: (Goal) -> Unit = {},
)

/**
 * Рисующая часть обзора: только разметка, без ViewModel, — её можно показать в превью (ReviewPreviews.kt).
 *
 * Итоги — без счётчиков (см. WeekSummary): что сделано, названиями и кружками. Разделы, в которых
 * ничего нет, не показываем вовсе — пустой раздел выглядел бы упрёком.
 */
@Composable
fun ReviewContent(
    state: ReviewUiState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onStep: (ReviewStep) -> Unit,
    onPlan: () -> Unit,
    summaryActions: SummaryActions = SummaryActions(),
    cleanupActions: CleanupActions = CleanupActions(),
) {
    val paper = PlannerTheme.paper
    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, end = 20.dp)) {
            // Стрелка — как жест «назад»: с разбора к итогам, с итогов — закрыть обзор
            IconButton(onClick = { if (state.step == ReviewStep.CLEANUP) onStep(ReviewStep.SUMMARY) else onBack() }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back))
            }
            Column {
                Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleLarge)
                Text(DateTexts.weekRange(state.weekStart), color = paper.inkMuted)
            }
        }

        val summary = state.summary ?: return@Column // ещё читаем базу
        // key — у каждого шага своя прокрутка: перешли на разбор — он открывается с начала,
        // а не с того места, докуда прокрутили итоги
        key(state.step) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            ) {
                when (state.step) {
                    ReviewStep.SUMMARY -> {
                        StepLine(stringResource(R.string.review_step_summary))
                        if (summary.isEmpty) {
                            Text(
                                stringResource(R.string.review_empty),
                                color = paper.inkMuted,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }
                        SummarySections(summary, state, summaryActions)
                        // Один раз — тихое предложение включить уведомление (WeeklyReview.offerVisible)
                        state.reminderOffer?.let { time ->
                            ReminderOffer(stringResource(R.string.review_reminder_offer, DateTexts.time(time)), summaryActions.onReminderOffer)
                        }
                        // Разбирать нечего — шаг «Разбор» пропускаем сразу, о чём и говорит кнопка
                        NextButton(
                            text = stringResource(if (state.nothingToClean) R.string.review_to_planning else R.string.review_next),
                            onClick = { if (state.nothingToClean) onPlan() else onStep(ReviewStep.CLEANUP) },
                        )
                    }

                    ReviewStep.CLEANUP -> {
                        CleanupSections(state, onPlan, cleanupActions)
                        NextButton(stringResource(R.string.review_to_planning), onPlan)
                    }
                }
            }
        }
    }
}

/** Где мы: «Шаг 2 из 3 · дальше — планирование». Тихой строкой, чтобы обзор не казался длинным. */
@Composable
private fun StepLine(text: String) {
    Text(
        text,
        color = PlannerTheme.paper.inkMuted,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** Кнопка следующего шага — внизу справа, со стрелкой. */
@Composable
private fun ColumnScope.NextButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .align(Alignment.End)
            .padding(top = 24.dp),
    ) {
        Text(text)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.padding(start = 4.dp).size(18.dp))
    }
}

/**
 * Шаг «Разбор». Вверху — где мы и пояснение: разобрать можно не всё, нетронутое разложим
 * по дням на следующем шаге (без этого легко подумать, что «Сделано / В список / Удалить» —
 * единственные варианты). «Пропустить» — сразу к планированию.
 *
 * Разобранная задача исчезает из списка сама: она больше не незавершённая. Поэтому все, что видны, —
 * нетронутые, у каждой подпись «пойдёт в план».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.CleanupSections(state: ReviewUiState, onPlan: () -> Unit, actions: CleanupActions) {
    val paper = PlannerTheme.paper
    StepLine(stringResource(R.string.review_step_cleanup))
    if (state.nothingToClean) {
        // Всё разобрали прямо здесь — остаётся спокойная строка и кнопка «Дальше»
        Text(stringResource(R.string.review_cleanup_done), color = paper.inkMuted, modifier = Modifier.padding(top = 16.dp))
        return
    }
    Text(
        stringResource(R.string.review_cleanup_intro),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 12.dp),
    )
    TextButton(onClick = onPlan, modifier = Modifier.align(Alignment.End)) {
        Text(stringResource(R.string.review_skip))
    }

    if (state.overdue.isNotEmpty()) {
        SectionLabel(stringResource(R.string.review_section_unfinished))
        val goesToPlan = stringResource(R.string.review_goes_to_plan)
        state.overdue.forEach { task ->
            // key(task.id) — Compose узнаёт строку по задаче: убрали одну — остальные не перерисовываются
            // заново и не путают, какая кнопка чья
            key(task.id) {
                OverdueTaskRow(task, note = goesToPlan) {
                    PaperChip(stringResource(R.string.action_done), selected = false, onClick = { actions.onComplete(task) })
                    // Шаг цели возвращается не в список, а в свою цель — так и пишем
                    PaperChip(
                        stringResource(if (task.isGoalStep) R.string.action_to_goal else R.string.action_to_list),
                        selected = false,
                        onClick = { actions.onReturnToList(task) },
                    )
                    PaperChip(stringResource(R.string.action_delete), selected = false, onClick = { actions.onDelete(task) })
                }
            }
        }
    }

    if (state.staleGoals.isNotEmpty()) {
        SectionLabel(stringResource(R.string.review_section_quiet_goals))
        state.staleGoals.forEach { goal ->
            key(goal.id) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text(goal.title, style = MaterialTheme.typography.bodyLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        PaperChip(stringResource(R.string.step_add), selected = false, onClick = { actions.onOpenGoal(goal.id) })
                        PaperChip(stringResource(R.string.action_not_now), selected = false, onClick = { actions.onGoalNotNow(goal) })
                    }
                    DashedRule()
                }
            }
        }
    }
}

/** Разделы итогов: сделано, привычки, цели, настроение — только непустые. */
@Composable
private fun SummarySections(summary: WeekSummary, state: ReviewUiState, actions: SummaryActions) {
    if (summary.tasks.isNotEmpty()) {
        SectionLabel(stringResource(R.string.review_section_done))
        DoneList(summary.tasks)
    }

    if (summary.habits.isNotEmpty()) {
        SectionLabel(stringResource(R.string.review_section_habits))
        summary.habits.forEach { week ->
            Text(week.rule.title, modifier = Modifier.padding(top = 8.dp))
            // Дни после сегодняшнего (обзор открыли посреди недели) отметить нельзя — рисуем их точкой,
            // как дни, когда привычки не было
            val days = week.days.map { if (it.date > state.today) it.copy(habit = null) else it }
            HabitRecentDays(days, state.today, actions.onToggleHabit, Modifier.padding(top = 6.dp))
        }
    }

    if (summary.goals.isNotEmpty()) {
        SectionLabel(stringResource(R.string.review_section_goals))
        summary.goals.forEach { goal ->
            Text(goal.goal.title, modifier = Modifier.padding(top = 8.dp))
            DoneList(goal.steps, Modifier.padding(start = 8.dp))
        }
    }

    // Дневник: только график и даты хороших дней, текст записей — никогда (обзор могут видеть другие).
    // Дневник закрыт блокировкой — не показываем и этого: настроение тоже личное
    if (!state.diaryHidden && summary.diary.any { it.mood != null || it.energy != null }) {
        SectionLabel(stringResource(R.string.review_section_mood))
        WeekMood(summary, state.weekStart, actions.onOpenDiaryDay)
    }
}

/**
 * Список сделанного: галочка и название. Длинный — сначала первые [COLLAPSED_ROWS] строк и кнопка
 * «Показать все» (без числа «ещё 12»: итоги без счётчиков).
 */
@Composable
private fun DoneList(titles: List<String>, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) titles else titles.take(COLLAPSED_ROWS)
    Column(modifier) {
        shown.forEach { title ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Icon(Icons.Outlined.TaskAlt, null, tint = PlannerTheme.paper.inkMuted, modifier = Modifier.size(18.dp))
                Text(title, modifier = Modifier.padding(start = 10.dp))
            }
        }
        if (titles.size > shown.size) {
            TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.review_show_all)) }
        }
    }
}

/**
 * Настроение недели: маленький график (тот же, что в ленте дневника, — MoodChart) с днями недели
 * внизу и ссылки на хорошие дни. Нажатие на точку или на день открывает запись.
 * Для TalkBack график — сводка «14 — 20 декабря, настроение: хорошо — 2 дня».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekMood(summary: WeekSummary, weekStart: LocalDate, onOpenDiaryDay: (LocalDate) -> Unit) {
    val days = DiaryChart.days(summary.diary, (0L..6L).map { weekStart.plusDays(it) })
    val counts = DiaryChart.moodCounts(days).map { (mood, count) ->
        pluralStringResource(R.plurals.diary_chart_days, count, stringResource(mood.labelRes()), count)
    }
    val description = stringResource(R.string.diary_chart_summary, DateTexts.weekRange(weekStart), counts.joinToString(", "))
    MoodChart(
        days = days,
        label = { DateTexts.weekdayShort(it.dayOfWeek) },
        onOpenDay = onOpenDiaryDay,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height(120.dp)
            .clearAndSetSemantics { contentDescription = description },
    )
    if (summary.goodDays.isNotEmpty()) {
        // FlowRow — дни переносятся на новую строку, если не влезают (крупный шрифт, узкий экран)
        FlowRow(
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(stringResource(R.string.review_good_days), color = PlannerTheme.paper.inkMuted)
            summary.goodDays.forEach { date ->
                TextButton(onClick = { onOpenDiaryDay(date) }) { Text(DateTexts.weekday(date)) }
            }
        }
    }
}

/** Сколько строк сделанного видно сразу — остальное по «Показать все». */
private const val COLLAPSED_ROWS = 7
