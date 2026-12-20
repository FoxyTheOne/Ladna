package app.planner.feature.settings

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.planner.BuildConfig
import app.planner.R
import app.planner.common.DateTexts
import app.planner.common.PlannerTimePickerDialog
import app.planner.common.RestoreConfirmDialog
import app.planner.common.fitsOnOneLine
import app.planner.common.rememberRestorePicker
import app.planner.core.designsystem.component.DashedRule
import app.planner.core.designsystem.component.PaperChip
import app.planner.core.designsystem.component.SectionLabel
import app.planner.core.designsystem.theme.PlannerTheme
import app.planner.core.domain.model.DarkVariant
import app.planner.core.domain.model.OverdueMode
import app.planner.core.domain.model.PlannerSettings
import app.planner.core.domain.model.ThemeMode
import app.planner.core.domain.sample.SampleCleanup
import app.planner.reminders.ChannelState
import app.planner.reminders.ReminderHealth
import app.planner.reminders.ReminderNotifications
import app.planner.security.DiaryLock
import java.time.LocalDate
import java.time.LocalTime

/** Страница автора на Boosty — та же, что в RadioJourney. */
private const val DONATE_URL = "https://boosty.to/foxynest/donate"

/**
 * Политика конфиденциальности и лицензии — страницы в этом же репозитории (папка `docs`),
 * их показывает GitHub Pages. Не экраны в приложении: так их можно поправить без нового выпуска,
 * а приложению не нужен интернет — ссылку открывает браузер телефона
 */
private const val PRIVACY_URL = "https://foxytheone.github.io/Ladna/privacy-policy.html"
private const val LICENSES_URL = "https://foxytheone.github.io/Ladna/licenses.html"

/** Сайт автора — тот же, что в RadioJourney. Английская версия сайта лежит в папке `en/`. */
private const val SITE_URL = "https://foxytheone.github.io/"

/**
 * Экран настроек: планирование (что делать с несделанным), внешний вид (тема),
 * данные и приватность (блокировка дневника, экспорт и восстановление из файла)
 * и «О приложении» (политика, лицензии, сайт, версия; в сборке для RuStore — ещё «Поддержать проект»).
 *
 * Сами настройки хранятся в DataStore (см. `DataStoreSettingsRepository`), экран лишь
 * показывает текущие значения и отправляет изменения в [SettingsViewModel].
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenReliability: () -> Unit,
    contentPadding: PaddingValues,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val sampleCleanup by viewModel.sampleCleanup.collectAsStateWithLifecycle()
    // Открыто ли окно «Удалить все примеры?». rememberSaveable — окно переживёт поворот экрана
    var confirmingSamples by rememberSaveable { mutableStateOf(false) }
    // ContentResolver — системный «посредник», через который читаются и пишутся файлы,
    // выбранные пользователем (в том числе на Google Диске или флешке)
    val resolver = LocalContext.current.contentResolver
    // Открывает ссылку в браузере («Поддержать», страницы в «О приложении»). runCatching — на случай,
    // если на телефоне нет ни одного браузера: тогда openUri бросает исключение, а приложение не должно падать
    val uriHandler = LocalUriHandler.current
    val openLink: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    // Язык, на котором открыть страницы политики и лицензий: на них три раздела с якорями #ru, #en, #be.
    // Берём из ресурсов, а не из настроек телефона, — чтобы совпадал с языком самого приложения
    val pageLang = stringResource(R.string.about_page_lang)

    // Всё ли в порядке с напоминаниями — для подписи под «Надёжностью напоминаний».
    // Перепроверяем при каждом возвращении на экран: человек мог поменять настройки Android
    // Так же — разрешены ли уведомления приложению вообще и как приходят уведомления
    // каждого канала (со звуком, без, выключены)
    val context = LocalContext.current
    var remindersOk by remember { mutableStateOf(ReminderHealth.allGood(context)) }
    var appNotificationsOn by remember { mutableStateOf(ReminderHealth.appNotificationsOn(context)) }
    var channels by remember { mutableStateOf(readChannels(context)) }
    // И есть ли на телефоне блокировка экрана — без неё дневник закрыть нечем (её могли включить и вернуться)
    var diaryLockAvailable by remember { mutableStateOf(DiaryLock.available(context)) }
    LifecycleResumeEffect(Unit) {
        remindersOk = ReminderHealth.allGood(context)
        appNotificationsOn = ReminderHealth.appNotificationsOn(context)
        channels = readChannels(context)
        diaryLockAvailable = DiaryLock.available(context)
        onPauseOrDispose { }
    }

    // Окно «отпечаток или пароль» перед тем, как включить или выключить блокировку дневника
    val activity = LocalActivity.current as? FragmentActivity
    val lockTitle = stringResource(R.string.diary_lock_title)
    val lockConfirm = stringResource(R.string.diary_lock_confirm)
    val onDiaryLock: (Boolean) -> Unit = { on ->
        if (diaryLockAvailable && activity != null) {
            DiaryLock.authenticate(activity, lockTitle, lockConfirm) { viewModel.setDiaryLock(on) }
        } else if (!on) {
            // Блокировку экрана с телефона сняли — подтверждать нечем, просто выключаем (см. DiaryLockRow)
            viewModel.setDiaryLock(false)
        }
    }

    // Системные окна выбора файла (Storage Access Framework). Приложению не нужно разрешение
    // на доступ ко всей памяти: пользователь сам выбирает, куда сохранить копию и какую открыть
    // (окно открытия — общее со знакомством, см. rememberRestorePicker).
    // Результат (адрес файла — Uri) приходит в лямбду; null — если окно закрыли без выбора.
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.export(resolver, uri)
        }
    val pickRestoreFile = rememberRestorePicker(viewModel::readForRestore)

    // В копии весь дневник. Поэтому, если дневник закрыт, экспорт и восстановление сначала тоже
    // спрашивают отпечаток или пароль: иначе, взяв чужой телефон, дневник можно было бы выгрузить
    // в файл и прочитать там — или заменить своим. Блокировку экрана с телефона сняли (available = false) —
    // тогда и сам дневник открыт (см. DiaryLockGate), спрашивать нечем и незачем
    val backupConfirm = stringResource(R.string.diary_lock_backup)
    val exportTitle = stringResource(R.string.export_file)
    val importTitle = stringResource(R.string.import_file)
    val confirmIfDiaryLocked: (title: String, action: () -> Unit) -> Unit = { title, action ->
        if (settings.diaryLock && diaryLockAvailable && activity != null) {
            DiaryLock.authenticate(activity, title, backupConfirm, action)
        } else {
            action()
        }
    }

    SettingsContent(
        settings = settings,
        showDonate = BuildConfig.SHOW_DONATE,
        remindersOk = remindersOk,
        appNotificationsOn = appNotificationsOn,
        channels = channels,
        contentPadding = contentPadding,
        onBack = onBack,
        onUpdate = viewModel::update,
        onOpenReliability = onOpenReliability,
        onOpenNotifications = { context.startActivity(ReminderHealth.notificationSettings(context)) },
        onOpenChannel = { context.startActivity(ReminderHealth.channelSettings(context, it)) },
        onExport = {
            confirmIfDiaryLocked(exportTitle) { exportLauncher.launch("ladna-${LocalDate.now()}.json") }
        },
        onImport = { confirmIfDiaryLocked(importTitle, pickRestoreFile) },
        onDonate = { openLink(DONATE_URL) },
        appVersion = BuildConfig.VERSION_NAME,
        onOpenPrivacy = { openLink("$PRIVACY_URL#$pageLang") },
        onOpenLicenses = { openLink("$LICENSES_URL#$pageLang") },
        // У сайта две версии: русская (её же показываем по-белорусски) и английская
        onOpenSite = { openLink(if (pageLang == "en") "${SITE_URL}en/" else SITE_URL) },
        diaryLockAvailable = diaryLockAvailable,
        onDiaryLock = onDiaryLock,
        onOpenScreenLock = { context.startActivity(DiaryLock.screenLockSettings()) },
        hasSamples = sampleCleanup?.nothingToDelete == false,
        onDeleteSamples = { confirmingSamples = true },
    )

    pendingRestore?.let { snapshot ->
        RestoreConfirmDialog(snapshot, onConfirm = viewModel::confirmRestore, onDismiss = viewModel::cancelRestore)
    }

    // Удалять уже нечего (например, всё удалили, пока окно было открыто) — окно не показываем
    val cleanup = sampleCleanup
    if (confirmingSamples && cleanup != null && !cleanup.nothingToDelete) {
        SamplesDeleteDialog(
            cleanup,
            onConfirm = { viewModel.deleteSamples(); confirmingSamples = false },
            onDismiss = { confirmingSamples = false },
        )
    }
}

/**
 * Окно «Удалить все примеры?». Перечисляет по названиям всё, что удалится, — чтобы не удалить то,
 * что человек оставил себе и забыл, что это был пример. Если в списке-примере или цели-примере есть своё,
 * внизу сказано, что они останутся (см. Samples).
 *
 * Дела — только сами примеры (isSample): дни повторений-примеров удаляются вместе с повторением
 * и отдельно не перечисляются — иначе «Стакан воды утром» повторился бы в окне столько раз, сколько его отмечали.
 */
@Composable
private fun SamplesDeleteDialog(cleanup: SampleCleanup, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    // Строка «Что: названия через запятую» — только если там что-то есть
    @Composable
    fun line(@StringRes text: Int, names: List<String>): String? =
        names.takeIf { it.isNotEmpty() }?.let { stringResource(text, it.joinToString(", ")) }

    val lines = listOfNotNull(
        line(R.string.samples_delete_tasks, cleanup.tasks.filter { it.isSample }.map { it.title }),
        line(R.string.samples_delete_rules, cleanup.rules.map { it.title }),
        line(R.string.samples_delete_goals, cleanup.goals.map { it.title }),
        line(R.string.samples_delete_lists, cleanup.lists.map { it.name }),
        line(R.string.samples_delete_diary, cleanup.diary.map { DateTexts.dayMonth(it.date) }),
    )
    val kept = line(R.string.samples_delete_kept, cleanup.keptGoals.map { it.title } + cleanup.keptLists.map { it.name })

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.samples_delete_title)) },
        text = {
            // Прокрутка — на случай очень крупного шрифта: названий может быть много
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                lines.forEach { Text(it) }
                kept?.let { Text(it, color = PlannerTheme.paper.inkMuted, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Рисующая часть настроек: только разметка. Файлы, ссылки и ViewModel остаются в [SettingsScreen],
 * поэтому экран можно показать в превью (см. `SettingsPreviews.kt`).
 *
 * @param onUpdate изменить настройки: получает текущие, возвращает новые.
 * @param remindersOk всё ли в порядке с напоминаниями (ReminderHealth.allGood) — подпись под строкой «Надёжность».
 * @param appNotificationsOn разрешены ли уведомления приложению вообще. Если нет — вместо строк
 *   каналов одна строка «Уведомления приложения · Выключены», и тап ([onOpenNotifications])
 *   ведёт туда, где их включают: пока всё приложение молчит, звук отдельных каналов ни при чём.
 * @param channels как каналы напоминаний настроены в Android. Звук выбирают переключателями
 *   (это настройки приложения), а в системные настройки канала ([onOpenChannel]) ведём, только если
 *   телефон выключил канал или сам сделал его тихим.
 * @param diaryLockAvailable есть ли на телефоне блокировка экрана — без неё дневник закрыть нечем (DiaryLock.available).
 * @param onDiaryLock включить или выключить блокировку дневника — экран сначала спросит отпечаток или пароль.
 * @param onOpenScreenLock открыть настройки телефона, где включают блокировку экрана.
 * @param hasSamples есть ли примеры из знакомства, которые можно удалить, — тогда видна строка «Удалить все примеры».
 * @param onDeleteSamples нажали «Удалить все примеры» — экран покажет окно, что именно удалится ([SamplesDeleteDialog]).
 * @param appVersion версия приложения («0.1») — внизу раздела «О приложении».
 * @param onOpenPrivacy, onOpenLicenses, onOpenSite открыть в браузере политику, лицензии, сайт автора.
 * @param showDonate показывать ли «Поддержать проект». В приложении это BuildConfig.SHOW_DONATE:
 *   true в сборке для RuStore, false для Google Play — правила Play запрещают вести
 *   пользователя на сторонние способы оплаты, кроме пожертвований на благотворительность.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsContent(
    settings: PlannerSettings,
    showDonate: Boolean,
    remindersOk: Boolean,
    appNotificationsOn: Boolean,
    channels: ChannelStates,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onUpdate: ((PlannerSettings) -> PlannerSettings) -> Unit,
    onOpenReliability: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenChannel: (channelId: String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDonate: () -> Unit,
    appVersion: String,
    onOpenPrivacy: () -> Unit = {},
    onOpenLicenses: () -> Unit = {},
    onOpenSite: () -> Unit = {},
    diaryLockAvailable: Boolean = true,
    onDiaryLock: (on: Boolean) -> Unit = {},
    onOpenScreenLock: () -> Unit = {},
    hasSamples: Boolean = false,
    onDeleteSamples: () -> Unit = {},
) {
    val paper = PlannerTheme.paper
    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    stringResource(R.string.cd_back)
                )
            }
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge
            )
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionLabel(stringResource(R.string.settings_planning))
            SettingTitle(stringResource(R.string.settings_overdue))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaperChip(
                    stringResource(R.string.overdue_mode_banner),
                    settings.overdueMode == OverdueMode.BANNER,
                    { onUpdate { it.copy(overdueMode = OverdueMode.BANNER) } },
                )
                PaperChip(
                    stringResource(R.string.overdue_mode_auto),
                    settings.overdueMode == OverdueMode.AUTO_MOVE_TO_TODAY,
                    { onUpdate { it.copy(overdueMode = OverdueMode.AUTO_MOVE_TO_TODAY) } },
                )
            }
            SettingTitle(stringResource(R.string.settings_return_after))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 7, 14, 30).forEach { days ->
                    PaperChip(
                        stringResource(R.string.days_short, days),
                        settings.returnAfterDays == days,
                        { onUpdate { it.copy(returnAfterDays = days) } },
                    )
                }
            }

            SectionLabel(
                stringResource(R.string.settings_notifications),
                modifier = Modifier.padding(top = 16.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenReliability)
                    .padding(vertical = 12.dp),
            ) {
                Icon(Icons.Outlined.NotificationsActive, null, tint = paper.inkMuted)
                Column(
                    Modifier
                        .padding(start = 16.dp)
                        .weight(1f)
                ) {
                    Text(stringResource(R.string.reliability_title))
                    Text(
                        stringResource(if (remindersOk) R.string.reliability_ok else R.string.reliability_improve),
                        color = paper.inkMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            DashedRule()
            if (appNotificationsOn) {
                SoundRow(
                    title = R.string.channel_tasks,
                    sound = settings.tasksSound,
                    state = channels.tasks,
                    onToggle = { on -> onUpdate { it.copy(tasksSound = on) } },
                    onOpenSystem = { onOpenChannel(ReminderNotifications.CHANNEL_TASKS) },
                )
                DashedRule()
                SoundRow(
                    title = R.string.channel_habits,
                    sound = settings.habitsSound,
                    state = channels.habits,
                    onToggle = { on -> onUpdate { it.copy(habitsSound = on) } },
                    onOpenSystem = { onOpenChannel(ReminderNotifications.CHANNEL_HABITS) },
                )
                DashedRule()
                SoundRow(
                    title = R.string.channel_medications,
                    sound = settings.medicationsSound,
                    state = channels.medications,
                    onToggle = { on -> onUpdate { it.copy(medicationsSound = on) } },
                    onOpenSystem = { onOpenChannel(ReminderNotifications.CHANNEL_MEDICATIONS) },
                )
                DashedRule()
                DailyNotificationRows(
                    icon = Icons.Outlined.Bedtime,
                    title = R.string.channel_summary,
                    hint = R.string.summary_setting_hint,
                    on = settings.eveningSummary,
                    time = settings.eveningSummaryTime,
                    sound = settings.eveningSummarySound,
                    state = channels.summary,
                    onSwitch = { on -> onUpdate { it.copy(eveningSummary = on) } },
                    onTime = { time -> onUpdate { it.copy(eveningSummaryTime = time) } },
                    onSound = { sound -> onUpdate { it.copy(eveningSummarySound = sound) } },
                    onOpenSystem = { onOpenChannel(ReminderNotifications.CHANNEL_SUMMARY) },
                )
                DashedRule()
                DailyNotificationRows(
                    icon = Icons.Outlined.EditNote,
                    title = R.string.channel_diary,
                    hint = R.string.diary_reminder_setting_hint,
                    on = settings.diaryReminder,
                    time = settings.diaryReminderTime,
                    sound = settings.diaryReminderSound,
                    state = channels.diary,
                    onSwitch = { on -> onUpdate { it.copy(diaryReminder = on) } },
                    onTime = { time -> onUpdate { it.copy(diaryReminderTime = time) } },
                    onSound = { sound -> onUpdate { it.copy(diaryReminderSound = sound) } },
                    onOpenSystem = { onOpenChannel(ReminderNotifications.CHANNEL_DIARY) },
                )
                DashedRule()
                DailyNotificationRows(
                    icon = Icons.Outlined.DateRange,
                    title = R.string.review_title,
                    hint = R.string.review_reminder_setting_hint,
                    on = settings.reviewReminder,
                    time = settings.reviewReminderTime,
                    sound = settings.reviewReminderSound,
                    state = channels.review,
                    onSwitch = { on -> onUpdate { it.copy(reviewReminder = on) } },
                    onTime = { time -> onUpdate { it.copy(reviewReminderTime = time) } },
                    onSound = { sound -> onUpdate { it.copy(reviewReminderSound = sound) } },
                    onOpenSystem = { onOpenChannel(ReminderNotifications.CHANNEL_REVIEW) },
                )
            } else {
                NotificationRow(
                    icon = Icons.Outlined.NotificationsOff,
                    title = stringResource(R.string.settings_app_notifications),
                    subtitle = stringResource(R.string.settings_app_notifications_off),
                    onClick = onOpenNotifications,
                )
            }

            SectionLabel(
                stringResource(R.string.settings_appearance),
                modifier = Modifier.padding(top = 16.dp)
            )
            SettingTitle(stringResource(R.string.settings_theme))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.SYSTEM to R.string.theme_system,
                    ThemeMode.LIGHT to R.string.theme_light,
                    ThemeMode.DARK to R.string.theme_dark,
                ).forEach { (mode, label) ->
                    PaperChip(
                        stringResource(label),
                        settings.themeMode == mode,
                        { onUpdate { it.copy(themeMode = mode) } })
                }
            }
            SettingTitle(stringResource(R.string.settings_dark_variant))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    DarkVariant.GRAPHITE to R.string.dark_graphite,
                    DarkVariant.INK to R.string.dark_ink,
                    DarkVariant.BLACK to R.string.dark_black,
                ).forEach { (variant, label) ->
                    PaperChip(
                        stringResource(label),
                        settings.darkVariant == variant,
                        { onUpdate { it.copy(darkVariant = variant) } })
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdate { it.copy(systemColors = !it.systemColors) } }
                    .padding(vertical = 12.dp),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(stringResource(R.string.settings_system_colors))
                    Text(
                        stringResource(R.string.settings_system_colors_hint),
                        color = paper.inkMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = settings.systemColors,
                    onCheckedChange = { checked -> onUpdate { it.copy(systemColors = checked) } })
            }

            SectionLabel(
                stringResource(R.string.settings_data),
                modifier = Modifier.padding(top = 8.dp)
            )
            DiaryLockRow(
                on = settings.diaryLock,
                available = diaryLockAvailable,
                onToggle = onDiaryLock,
                onOpenScreenLock = onOpenScreenLock,
            )
            DashedRule()
            ActionRow(Icons.Outlined.FileUpload, stringResource(R.string.export_file), onExport)
            DashedRule()
            ActionRow(Icons.Outlined.FileDownload, stringResource(R.string.import_file), onImport)
            // Только пока есть что удалять: примеры удалили или все поправили под себя — строка исчезает
            if (hasSamples) {
                DashedRule(Modifier.padding(top = 8.dp))
                ActionRow(Icons.Outlined.DeleteSweep, stringResource(R.string.samples_delete), onDeleteSamples)
            }

            // --- О приложении: страницы на сайте, «Поддержать» (только RuStore) и версия. В самом низу:
            // это нужно редко. Потом сюда же — «Оценить» и «Поделиться» ---
            SectionLabel(
                stringResource(R.string.settings_about),
                modifier = Modifier.padding(top = 16.dp)
            )
            ActionRow(Icons.Outlined.PrivacyTip, stringResource(R.string.about_privacy), onOpenPrivacy)
            DashedRule()
            ActionRow(Icons.Outlined.Description, stringResource(R.string.about_licenses), onOpenLicenses)
            DashedRule()
            ActionRow(Icons.Outlined.Language, stringResource(R.string.about_site), onOpenSite)

            if (showDonate) {
                Text(
                    stringResource(R.string.support_text),
                    color = paper.inkMuted,
                    modifier = Modifier.padding(top = 24.dp),
                )
                ActionRow(Icons.Outlined.LocalCafe, stringResource(R.string.support_link), onDonate)
            }

            Text(
                stringResource(R.string.about_version, appVersion),
                color = paper.inkMuted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

/**
 * Как сейчас настроены каналы в Android (см. ReminderHealth.channelState) — чтобы заметить,
 * если телефон выключил канал или сам сделал его тихим.
 */
data class ChannelStates(
    val tasks: ChannelState,
    val habits: ChannelState,
    val medications: ChannelState,
    val summary: ChannelState,
    val diary: ChannelState,
    val review: ChannelState,
)

/**
 * Ежедневное уведомление в настройках — вечерняя сводка или напоминание о дневнике:
 * - «Вечерняя сводка · Если завтра есть дела со временем» и переключатель;
 * - если включено — «Время · 20:00» (тап — циферблат) и «Звук» (как у каналов напоминаний, см. [SoundRow]).
 *
 * Строки у обоих одинаковые, отличаются только тексты и какие поля настроек меняются —
 * поэтому одна функция, а что именно менять, передают лямбды [onSwitch], [onTime] и [onSound].
 *
 * @param on включено ли; [time] — во сколько; [sound] — со звуком ли.
 */
@Composable
private fun DailyNotificationRows(
    icon: ImageVector,
    @StringRes title: Int,
    @StringRes hint: Int,
    on: Boolean,
    time: LocalTime,
    sound: Boolean,
    state: ChannelState,
    onSwitch: (Boolean) -> Unit,
    onTime: (LocalTime) -> Unit,
    onSound: (Boolean) -> Unit,
    onOpenSystem: () -> Unit,
) {
    var pickTime by rememberSaveable { mutableStateOf(false) }
    NotificationRow(
        icon = icon,
        title = stringResource(title),
        subtitle = stringResource(hint),
        onClick = { onSwitch(!on) },
        checked = on,
        onCheckedChange = onSwitch,
    )
    if (on) {
        NotificationRow(
            icon = Icons.Outlined.Schedule,
            title = stringResource(R.string.summary_time),
            subtitle = DateTexts.time(time),
            onClick = { pickTime = true },
        )
        SoundRow(
            title = R.string.summary_sound,
            sound = sound,
            state = state,
            onToggle = onSound,
            onOpenSystem = onOpenSystem,
        )
    }
    if (pickTime) {
        PlannerTimePickerDialog(
            initial = time,
            onPick = { picked -> pickTime = false; onTime(picked) },
            onDismiss = { pickTime = false },
        )
    }
}

private fun readChannels(context: Context) = ChannelStates(
    tasks = ReminderHealth.channelState(context, ReminderNotifications.CHANNEL_TASKS),
    habits = ReminderHealth.channelState(context, ReminderNotifications.CHANNEL_HABITS),
    medications = ReminderHealth.channelState(context, ReminderNotifications.CHANNEL_MEDICATIONS),
    summary = ReminderHealth.channelState(context, ReminderNotifications.CHANNEL_SUMMARY),
    diary = ReminderHealth.channelState(context, ReminderNotifications.CHANNEL_DIARY),
    review = ReminderHealth.channelState(context, ReminderNotifications.CHANNEL_REVIEW),
)

/**
 * Строка «🔊 Напоминания о делах · Со звуком» с переключателем звука.
 *
 * Обычно тап просто переключает звук ([onToggle]) — это настройка приложения, она работает на любом
 * телефоне. Но если канал выключен в Android или телефон сам сделал его тихим, хотя выбран звук,
 * переключатель не поможет: тогда подпись говорит, что случилось, а тап ведёт в настройки Android
 * ([onOpenSystem]).
 *
 * @param sound выбран ли звук в приложении; [state] — как канал настроен в Android.
 */
@Composable
private fun SoundRow(
    @StringRes title: Int,
    sound: Boolean,
    state: ChannelState,
    onToggle: (Boolean) -> Unit,
    onOpenSystem: () -> Unit,
) {
    val mutedByPhone = sound && state == ChannelState.SILENT
    val (icon, label) = when {
        state == ChannelState.OFF -> Icons.Outlined.NotificationsOff to R.string.channel_off
        mutedByPhone -> Icons.AutoMirrored.Outlined.VolumeOff to R.string.channel_muted_by_phone
        sound -> Icons.AutoMirrored.Outlined.VolumeUp to R.string.channel_sound
        else -> Icons.AutoMirrored.Outlined.VolumeOff to R.string.channel_silent
    }
    NotificationRow(
        icon = icon,
        title = stringResource(title),
        subtitle = stringResource(label),
        onClick = if (state == ChannelState.OFF || mutedByPhone) onOpenSystem else ({ onToggle(!sound) }),
        // Выключенному каналу переключатель звука ни к чему — его сначала включают в Android
        checked = sound.takeIf { state != ChannelState.OFF },
        onCheckedChange = onToggle,
    )
}

/**
 * «🔒 Закрывать дневник · Отпечатком или паролем телефона» с переключателем.
 *
 * Переключатель не меняет настройку сразу: [onToggle] сперва спросит отпечаток или пароль — и выключить
 * блокировку, и включить её. Выключить — чтобы её не снял кто-то другой, взяв телефон;
 * включить — чтобы сразу было видно, что отпечаток работает.
 *
 * Нет блокировки экрана на телефоне ([available] = false) и дневник не закрыт — переключателя нет,
 * подпись «Сначала включите блокировку экрана в телефоне», тап ведёт в настройки телефона ([onOpenScreenLock]).
 *
 * Если же замок уже был включён, а блокировку экрана потом сняли, — дневник открыт без проверки
 * (проверять нечем, см. DiaryLockGate). Чтобы человек понял почему, подпись меняется на
 * «Не закрывается: в телефоне нет блокировки экрана. Нажмите, чтобы включить», и тап по строке ведёт
 * в настройки телефона. Переключатель остаётся: выключить замок можно без подтверждения
 * (подтверждать нечем), иначе настройка «застряла» бы включённой. Вернули блокировку экрана —
 * дневник снова закрывается, ничего перенастраивать не нужно.
 */
@Composable
private fun DiaryLockRow(
    on: Boolean,
    available: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpenScreenLock: () -> Unit,
) {
    if (!available) {
        NotificationRow(
            icon = Icons.Outlined.Lock,
            title = stringResource(R.string.diary_lock_title),
            subtitle = stringResource(if (on) R.string.diary_lock_no_screen_lock else R.string.diary_lock_unavailable),
            onClick = onOpenScreenLock,
            // Переключатель — только у включённого замка, чтобы его можно было выключить; null — без переключателя
            checked = if (on) true else null,
            onCheckedChange = onToggle,
        )
        return
    }
    NotificationRow(
        icon = Icons.Outlined.Lock,
        title = stringResource(R.string.diary_lock_title),
        subtitle = stringResource(R.string.diary_lock_hint),
        onClick = { onToggle(!on) },
        checked = on,
        onCheckedChange = onToggle,
    )
}

/**
 * Строка раздела «уведомления»: значок, название, подпись мельче и, если передать [checked], —
 * переключатель ([onCheckedChange]). null — переключателя нет.
 *
 * Обычно переключатель справа. Но с крупным шрифтом на узком экране длинное слово («Напоминания»)
 * не влезало рядом с ним и рвалось посередине («Напоминан / ия»). Поэтому сперва меряем: помещается ли
 * каждое слово названия и подписи в ширину рядом с переключателем (fitsOnOneLine). Нет — текст
 * на всю ширину, а переключатель строкой ниже, под ним. На обычном размере всё как прежде.
 * BoxWithConstraints даёт ширину строки (maxWidth).
 */
@Composable
private fun NotificationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    checked: Boolean? = null,
    onCheckedChange: (Boolean) -> Unit = {},
) {
    val subtitleStyle = MaterialTheme.typography.bodySmall
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Ширина текста рядом с переключателем: строка минус значок (24dp), отступ после него (16dp),
        // промежуток до переключателя (12dp) и сам переключатель (52dp — размер Switch в Material 3)
        val switchBeside = checked == null ||
            (fitsOnOneLine(title.split(' '), maxWidth - 104.dp, LocalTextStyle.current) &&
                fitsOnOneLine(subtitle.split(' '), maxWidth - 104.dp, subtitleStyle))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
        ) {
            Icon(icon, null, tint = PlannerTheme.paper.inkMuted)
            Column(
                Modifier
                    .padding(start = 16.dp, end = if (checked != null && switchBeside) 12.dp else 0.dp)
                    .weight(1f)
            ) {
                Text(title)
                Text(subtitle, color = PlannerTheme.paper.inkMuted, style = subtitleStyle)
                if (checked != null && !switchBeside) {
                    Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.padding(top = 8.dp))
                }
            }
            if (checked != null && switchBeside) Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

/** Заголовок одной настройки над её вариантами. */
@Composable
private fun SettingTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
    )
}

/** Строка-кнопка с иконкой: «Экспорт в файл», «Лицензии», «Поддержать проект». */
@Composable
private fun ActionRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
    ) {
        Icon(icon, null, tint = PlannerTheme.paper.inkMuted)
        Text(text, modifier = Modifier.padding(start = 16.dp))
    }
}
