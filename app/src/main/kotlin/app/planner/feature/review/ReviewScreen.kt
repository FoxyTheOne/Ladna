package app.planner.feature.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.planner.core.designsystem.component.SectionLabel
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.recurrence.HabitDay
import app.planner.core.domain.review.WeekSummary
import app.planner.feature.diary.DiaryChart
import app.planner.feature.diary.MoodChart
import app.planner.feature.diary.labelRes
import java.time.LocalDate

/**
 * Еженедельный обзор. Пока готов первый шаг — «Итоги»; «Разбор» и «План» добавятся следующими.
 *
 * @param onOpenDiaryDay открыть запись дневника за день (ссылки «Хорошие дни» и точки на графике).
 */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onOpenDiaryDay: (LocalDate) -> Unit,
    contentPadding: PaddingValues,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReviewContent(
        state = state,
        contentPadding = contentPadding,
        onBack = onBack,
        onToggleHabit = viewModel::toggleHabit,
        onOpenDiaryDay = onOpenDiaryDay,
    )
}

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
    onToggleHabit: (HabitDay) -> Unit,
    onOpenDiaryDay: (LocalDate) -> Unit,
) {
    val paper = PlannerTheme.paper
    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, end = 20.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back))
            }
            Column {
                Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleLarge)
                Text(DateTexts.weekRange(state.weekStart), color = paper.inkMuted)
            }
        }

        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            val summary = state.summary
            if (summary != null) {
                if (summary.isEmpty) {
                    Text(
                        stringResource(R.string.review_empty),
                        color = paper.inkMuted,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                SummarySections(summary, state, onToggleHabit, onOpenDiaryDay)
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 24.dp),
                ) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
}

/** Разделы итогов: сделано, привычки, цели, настроение — только непустые. */
@Composable
private fun SummarySections(
    summary: WeekSummary,
    state: ReviewUiState,
    onToggleHabit: (HabitDay) -> Unit,
    onOpenDiaryDay: (LocalDate) -> Unit,
) {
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
            HabitRecentDays(days, state.today, onToggleHabit, Modifier.padding(top = 6.dp))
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
        WeekMood(summary, state.weekStart, onOpenDiaryDay)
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
