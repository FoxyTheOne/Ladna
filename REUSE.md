# Указатель по коду: какая задача где решена

Слева задача, справа файл, где она решена. У каждого класса есть комментарий (KDoc) с пояснением,
зачем он нужен и на что стоит обратить внимание. Этот файл — и мой собственный конспект,
и подсказка тому, кто пришёл посмотреть, как сделана та или иная вещь.

Копировать код в свои проекты без моего разрешения нельзя, см. «Условия использования»
в [README](README.md).
Разобраться, как что устроено, и сделать у себя по-своему — пожалуйста.

Где искать файлы:

- без пометки — модуль `app`, путь от `app/src/main/kotlin/app/planner/`;
- `domain/…` — от `core/domain/src/main/kotlin/app/planner/core/domain/`;
- `data/…` — от `core/data/src/main/kotlin/app/planner/core/data/`;
- `designsystem/…` — от `core/designsystem/src/main/kotlin/app/planner/core/designsystem/`.

## Настройка проекта

| Задача                                                                                             | Где смотреть                                                                                        |
|----------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------|
| Модули: `app`, `core:domain` (чистый Kotlin), `core:data`, `core:designsystem`                     | `settings.gradle.kts`, `build.gradle.kts` каждого модуля                                            |
| Версии библиотек в одном месте (version catalog)                                                   | `gradle/libs.versions.toml`                                                                         |
| Две сборки для двух магазинов (product flavors) и флаг в BuildConfig                               | `app/build.gradle.kts` (`productFlavors`, `SHOW_DONATE`)                                            |
| Код только для одной сборки: одноимённые файлы в `src/play` и `src/rustore` (во второй — пустышка) | `agesignals/AgeSignalsChecker.kt` (в обеих папках), `app/build.gradle.kts` (`"playImplementation"`) |
| Запрос возраста у Google Play там, где его требует закон (Play Age Signals API)                    | `src/play/.../agesignals/AgeSignalsChecker.kt`, `MainActivity.kt`                                   |
| Языки приложения — один список на всё: какие переводы попадут в APK и `BuildConfig.LOCALES`        | `app/build.gradle.kts` (`appLocales`)                                                               |
| Иконка приложения и заставки (узор из клеток; наброски — в `design/icon-sketches/`)                 | `res/drawable/ic_launcher_foreground.xml`, `res/drawable/ic_splash.xml`, `res/mipmap-anydpi/ic_launcher.xml` |
| Релиз с R8: сохранить конструкторы классов, которые библиотека создаёт по имени                   | `app/proguard-rules.pro`, `gradle/libs.versions.toml` (`work`)                                   |
| Набранное в шторке не теряется после выгрузки из памяти (устойчивый ключ для `key`)                | `common/EditorTarget.kt` (`editorKey`), `common/TaskEditorSheet.kt`                               |
| Язык отдельно для приложения (Android 13+)                                                         | `app/build.gradle.kts` (`generateLocaleConfig`)                                                     |
| App Bundle без деления по языкам: все переводы на любом телефоне                                   | `app/build.gradle.kts` (`bundle { language { enableSplit = false } }`)                              |
| Hilt: точка входа приложения и что запускается вместе с процессом                                  | `PlannerApplication.kt`                                                                             |
| Hilt-модуль хранилищ: база, настройки, привязка интерфейсов к реализациям (`@Binds`)               | `data/di/DataModule.kt`                                                                             |
| Заставка при запуске (SplashScreen API)                                                            | `MainActivity.kt` (`installSplashScreen`), `app/src/main/res/values/themes.xml`                     |

## Чистая архитектура

| Задача                                                                                      | Где смотреть                                                                                               |
|---------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------|
| Интерфейс хранилища в `domain`, реализация в `data`                                         | `domain/repository/ITaskRepository.kt` + `data/repository/RoomTaskRepository.kt` (и так для всех хранилищ) |
| Use case — только там, где есть настоящая логика из нескольких шагов                        | `domain/usecase/CreateListUseCase.kt`, `domain/usecase/DeleteListUseCase.kt`                               |
| `domain` не знает про Android: перевод названия «Без списка» на все языки — через интерфейс | `domain/list/IInboxNames.kt` + `common/ResourceInboxNames.kt`                                              |
| Правила приложения — чистые функции в `object`, которые легко проверить тестами             | `domain/recurrence/Recurrence.kt`, `domain/overdue/Overdue.kt`, `domain/reminder/Reminders.kt`             |
| «Сегодня» как зависимость: новый день наступает сам, в тестах время можно подменить         | `common/TodayClock.kt`                                                                                     |
| Действия, общие для всех экранов (сохранить, отметить, перенести, удалить) — вне ViewModel  | `common/TaskCommands.kt`, `common/GoalCommands.kt`, `common/MedicationCommands.kt`                         |
| Тексты из ViewModel без Context: «описание строки» вместо строки                            | `common/Messages.kt` (`UiText`, `MessageBus`)                                                              |

## Данные

| Задача                                                                              | Где смотреть                                                               |
|-------------------------------------------------------------------------------------|----------------------------------------------------------------------------|
| Room: база, таблицы, DAO, конвертеры дат и времени                                  | `data/db/`                                                                 |
| Room: 15 переходов схемы (1 → 16) вручную через `Migration`                         | `data/db/PlannerDatabase.kt`                                               |
| Room: подписка на таблицы через Flow                                                | `data/db/Daos.kt`                                                          |
| Сложное поле (расписание повторения) в одной колонке как JSON                       | `data/db/RecurrenceEntities.kt`                                            |
| DataStore вместо SharedPreferences: все настройки одним объектом                    | `data/settings/DataStoreSettingsRepository.kt`, `domain/model/Settings.kt` |
| Резервная копия в JSON со своей версией формата, независимой от схемы базы          | `data/backup/BackupManager.kt`                                             |
| Восстановление из копии одной транзакцией — всё или ничего                          | `BackupManager.restore` (`withTransaction`)                                |
| Экспорт и импорт через системное окно выбора файла (без разрешений на память)       | `feature/settings/SettingsScreen.kt`, `common/RestoreFromFile.kt`          |
| Резервная копия Android (Auto Backup): база и настройки переезжают на новый телефон | `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml`       |
| Порядок, который задаёт сам человек, и когда его сбрасывать                         | `domain/order/TaskOrder.kt`                                                |
| Повседневная «уборка» раз в день: хвосты в списки, подготовки, «следующий раз»      | `common/DailyMaintenance.kt`                                               |

## Логика приложения (`core:domain`)

| Задача                                                                                | Где смотреть                                                           |
|---------------------------------------------------------------------------------------|------------------------------------------------------------------------|
| Повторения: каждый день, дни недели, раз в N дней, раз в год, цикл по неделям         | `domain/recurrence/Recurrence.kt` (`occurrence`, `occurrencesBetween`) |
| Повторение «через N после выполнения»: отсчёт от дня, когда сделали на самом деле     | `Recurrence.afterDoneTaskDue`, `common/AfterDoneTasks.kt`              |
| Подготовка заранее к дню «раз в год»                                                  | `Recurrence.prepTasksDue`, `common/PrepTasks.kt`                       |
| Пауза у повторения: на неделю, до даты, пока не продолжу                              | `Recurrence.pause` / `resume` / `activePause`                          |
| Привычки и мягкая статистика без серий                                                | `domain/recurrence/Habits.kt`                                          |
| Незавершённое: «вчера / на этой неделе / давно» и тихое возвращение в список          | `domain/overdue/Overdue.kt`                                            |
| Цели: прогресс, следующий шаг, мягкий статус срока                                    | `domain/goal/Goals.kt`                                                 |
| Лекарства: приёмы на день, курс и перерыв                                             | `domain/medication/Medications.kt`                                     |
| Когда сработает напоминание — для задачи, повторения, лекарства; «Отложить»           | `domain/reminder/Reminders.kt`, `MedicationReminders.kt`, `Snooze.kt`  |
| Вопрос дня в дневнике: без повторов две недели, трудные — реже и только по просьбе    | `domain/diary/DiaryQuestions.kt`                                       |
| Какой день открывает дневник (до 5 утра — вчерашний)                                  | `domain/diary/DiaryDay.kt`                                             |
| Еженедельный обзор: какая неделя, когда показывать карточку, когда напомнить          | `domain/review/WeeklyReview.kt`                                        |
| Примеры из знакомства: что удалит кнопка «Удалить все примеры», а что уже стало своим | `domain/sample/Samples.kt`                                             |

## Напоминания и уведомления

| Задача                                                                              | Где смотреть                                                            |
|-------------------------------------------------------------------------------------|-------------------------------------------------------------------------|
| Будильники AlarmManager: точное время, если разрешено, иначе — примерное            | `reminders/ReminderScheduler.kt`                                        |
| Будильники «подписаны» на базу: изменилось напоминание — будильник переставился сам | `reminders/ReminderSync.kt`                                             |
| Один BroadcastReceiver на все кнопки уведомлений, `goAsync` для работы с базой      | `reminders/ReminderReceiver.kt`                                         |
| Вернуть будильники после перезагрузки, смены времени, часового пояса, обновления    | `reminders/RescheduleReceiver.kt`, `AndroidManifest.xml`                |
| Каналы уведомлений, кнопки «Готово» / «Отложить», открыть нужный экран по нажатию   | `reminders/ReminderNotifications.kt`, `MainActivity.kt` (`onNewIntent`) |
| Звук или тишина по выбору в приложении — одинаково на любом телефоне                | `ReminderNotifications.kt` (`setSilent`), `domain/model/Settings.kt`    |
| Разрешение на уведомления (Android 13+): спросить, а если отказали — как включить   | `common/NotificationAccess.kt`                                          |
| «Осмотр» телефона: уведомления, точное время, работа в фоне, подсказка для Xiaomi   | `reminders/ReminderHealth.kt`, `feature/settings/ReliabilityScreen.kt`  |
| Предложить «Точное время» один раз, в подходящий момент                             | `reminders/ExactAlarmOfferDialog.kt`                                    |
| Задачу перенесли — спросить, что делать с её напоминанием                           | `reminders/ReminderQuestions.kt`, `ReminderQuestionDialog.kt`           |

## Виджет (Jetpack Glance)

| Задача                                                           | Где смотреть                                                        |
|------------------------------------------------------------------|---------------------------------------------------------------------|
| Виджет на Compose-подобном Glance, цвета и тема как в приложении | `widget/PlannerWidget.kt`                                           |
| Галочки на виджете без открытия приложения (`ActionCallback`)    | `widget/WidgetActions.kt`                                           |
| Hilt в виджете через `@EntryPoint`                               | `widget/WidgetData.kt`                                              |
| Виджет обновляется сам, когда меняются данные                    | `widget/WidgetUpdater.kt`                                           |
| Окно настройки виджета при добавлении и потом — долгим нажатием  | `widget/WidgetConfigActivity.kt`, `res/xml/planner_widget_info.xml` |

## Экраны (Compose)

| Задача                                                                                 | Где смотреть                                                              |
|----------------------------------------------------------------------------------------|---------------------------------------------------------------------------|
| Экран = `XxxScreen` (ViewModel, шторки) + `XxxContent` (чистый UI для превью)          | `feature/today/TodayScreen.kt` (и все экраны в `feature/`)                |
| Состояние экрана одним `UiState` из нескольких Flow                                    | `feature/today/TodayViewModel.kt`, `TodayUiState.kt`                      |
| Навигация: вкладки, вложенные экраны, повторное нажатие на вкладку                     | `navigation/PlannerApp.kt`, `navigation/Routes.kt`                        |
| Общий Snackbar с «Отменить» для всех экранов                                           | `navigation/PlannerApp.kt`, `common/Messages.kt`                          |
| Смахивание строки влево и вправо — разные действия                                     | `feature/today/TodayScreen.kt` (`SwipeToDismissBox`)                      |
| Перетаскивание строк в LazyColumn, в том числе между группами                          | `common/DragOrder.kt` (библиотека Reorderable)                            |
| Одна шторка «Добавить» с вкладками на всех экранах                                     | `common/AddSheet.kt`                                                      |
| Шторка снизу, которая открывается сразу целиком, без «полуоткрытого» положения         | `common/SheetState.kt`                                                    |
| Редакторы на одних и тех же строках-кирпичиках                                         | `common/TaskEditorSheet.kt`, `common/DayTimeRows.kt`, `common/RuleRow.kt` |
| Сохранить черновик шторки при повороте экрана (`rememberSaveable` со своим `Saver`)    | `common/Savers.kt`                                                        |
| Знакомство с приложением: страницы, которые листаются пальцем                          | `feature/onboarding/OnboardingScreen.kt` (`HorizontalPager`)              |
| График на Canvas: точки, линии с разрывом в пропущенные дни, столбики                  | `feature/diary/DiaryChartView.kt`                                         |
| Поиск без учёта регистра и «ё» с подсветкой найденного                                 | `feature/diary/DiaryFeed.kt`, `DiaryFeedScreen.kt`                        |
| Автосохранение текста после паузы в наборе                                             | `feature/diary/DiaryDayViewModel.kt`                                      |
| Превью в Android Studio: светлая и тёмная тема одной аннотацией, правдоподобные данные | `designsystem/preview/PlannerPreviews.kt`, `preview/SampleData.kt`        |

## Тема и оформление

| Задача                                                             | Где смотреть                              |
|--------------------------------------------------------------------|-------------------------------------------|
| Своя «бумажная» палитра поверх Material 3 через `CompositionLocal` | `designsystem/theme/Theme.kt`, `Color.kt` |
| Цвета системы (Material You) и три тёмные темы                     | `designsystem/theme/Theme.kt`             |
| Строка задачи в стиле блокнота с линовкой                          | `designsystem/component/TaskRow.kt`       |

## Доступность и разные экраны

| Задача                                                                                         | Где смотреть                                         |
|------------------------------------------------------------------------------------------------|------------------------------------------------------|
| Перетаскивание для TalkBack: действия «Выше» / «Ниже»                                          | `common/DragOrder.kt`, `feature/goals/GoalScreen.kt` |
| График для TalkBack — словами                                                                  | `feature/diary/DiaryChartView.kt`                    |
| Крупный шрифт: влезает ли текст в одну строку, и если нет — чуть мельче, но не мельче обычного | `common/FittingText.kt`                              |
| Широкое окно (планшет, телефон боком): боковая панель вместо нижней                            | `common/WindowWidth.kt`, `navigation/PlannerApp.kt`  |
| Экраны не растягиваются на планшете: колонка до 640dp по центру                                | `common/WindowWidth.kt` (`PageWidth`)                |
| «Неделя» на планшете — разворот ежедневника и лоток сбоку                                      | `feature/week/WeekScreen.kt`                         |
| Время «18:30» или «6:30 PM» — по настройке телефона 12/24                                     | `common/DateTexts.kt` (`is24Hour`, `is24HourFor`), `PlannerApplication.kt` |
| Даты на языке приложения, даже если язык сменили, пока приложение было в фоне                  | `LocaleSync.kt`                                                            |

## Приватность

| Задача                                                                     | Где смотреть                                                                 |
|----------------------------------------------------------------------------|------------------------------------------------------------------------------|
| Блокировка дневника отпечатком или паролем телефона (BiometricPrompt)      | `security/DiaryLock.kt`, `feature/diary/DiaryLockGate.kt`, `MainActivity.kt` |
| Когда дневник закрывается снова (свернули дольше минуты, погас экран)      | `domain/diary/DiaryLockRules.kt`                                             |
| Пустая карточка в списке недавних приложений, пока открыт закрытый дневник | `navigation/PlannerApp.kt` (`setRecentsScreenshotEnabled`)                   |
| Экспорт копии при закрытом дневнике — только после отпечатка               | `feature/settings/SettingsScreen.kt` (`confirmIfDiaryLocked`)                |
| Политика и лицензии — страницы на сайте, без интернета в приложении       | `docs/privacy-policy.html`, `docs/licenses.html`, `feature/settings/SettingsScreen.kt` (`openLink`) |
| Открыть страницу сразу на языке приложения (якорь `#ru` / `#en` / `#be`)   | `feature/settings/SettingsScreen.kt`, строка `about_page_lang`                 |

## Тесты

| Что проверяется                                                                       | Где смотреть                                         |
|---------------------------------------------------------------------------------------|------------------------------------------------------|
| Правила `domain`: повторения, паузы, напоминания, незавершённое, цели, дневник, обзор | `core/domain/src/test/`                              |
| Формат копии и JSON-поля таблиц                                                       | `core/data/src/test/`                                |
| Все переходы базы 1 → 16 на настоящей SQLite (`MigrationTestHelper`)                  | `core/data/src/androidTest/…/MigrationTest.kt`       |
| Копия «туда и обратно»: всё, что выгрузили, загружается без потерь                    | `core/data/src/androidTest/…/BackupRoundTripTest.kt` |
| Логика экранов без Android: лента и график дневника, строки цели, `Saver`             | `app/src/test/`                                      |
