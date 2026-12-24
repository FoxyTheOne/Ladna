# Ладна

Спокойный планировщик для Android: дела на день и неделю, списки «когда-нибудь», цели маленькими
шагами, привычки, лекарства и дневник.

Автор — Алина Петрова (Alina Piatrova). Это личный проект: приложение, которым я сама хотела
пользоваться.

*[English version below](#english)*

<p>
  <img src="docs/screenshots/today.jpg" width="200" alt="Сегодня: план дня"/>
  <img src="docs/screenshots/week.jpg" width="200" alt="Неделя: раскладываем дела по дням"/>
  <img src="docs/screenshots/lists.jpg" width="200" alt="Списки «когда-нибудь»"/>
  <img src="docs/screenshots/goal.jpg" width="200" alt="Цель по шагам"/>
  <img src="docs/screenshots/habits-and-medications.jpg" width="200" alt="Привычки и лекарства"/>
  <img src="docs/screenshots/diary.jpg" width="200" alt="Дневник"/>
  <img src="docs/screenshots/weekly-review.jpg" width="200" alt="Итоги недели"/>
  <img src="docs/screenshots/widget.jpg" width="200" alt="Виджет «Сегодня»"/>
</p>

<!-- Ладна вышла в Google Play — добавить сюда и в английскую часть ссылку:
     https://play.google.com/store/apps/details?id=io.github.foxytheone.ladna -->

---

## Тон приложения

Название — от белорусского слова «лад»: согласие и порядок. Приложение напоминает, но не навязывает:

- нет красного «просрочено» — незавершённое тихо ждёт, а через несколько дней само возвращается в
  свой список;
- нет серий («7 дней подряд!») и счётчиков, которые стыдят за пропуск;
- сроки и планы сами не меняются — решает человек.

## Что умеет приложение

- **Сегодня.** План дня по частям — утро, день, вечер, «в любое время», — счётчик «2 из 5» и
  короткая строка «Завтра: …». Смахнуть задачу влево — на завтра, вправо — выбрать день.
- **Неделя.** Семь дней списком, у каждого дня — почасовая шкала. Режим планирования: лоток с
  задачами из списков и целей, которые можно разложить по дням. На планшете неделя — разворот
  ежедневника.
- **Списки «когда-нибудь».** Папки с цветами для дел без срока: Дом, Книги, Покупки. Порядок —
  перетаскиванием.
- **Цели.** «Зачем», срок, этапы и шаги, «следующий шаг», архив достигнутых. Шаги можно планировать
  на дни.
- **Повторения.** Каждый день, по дням недели, раз в N дней, раз в год с подготовкой заранее («День
  рождения мамы» — задача за 2 недели), цикл по неделям (полив) и «через N после выполнения» (УЗИ
  раз в год от того дня, когда его правда сделали). Пауза, перенос и пропуск одного дня.
- **Привычки.** «Таблетки» над планом дня и мягкая статистика: «за 30 дней — 18 раз», без серий.
- **Лекарства.** Доза, до / во время / после еды, несколько приёмов в день, курс и перерыв,
  напоминания с кнопками «Принято» и «Отложить».
- **Напоминания.** В точное время, с кнопками прямо в уведомлении. Страница «Надёжность напоминаний»
  проверяет настройки телефона, которые могут им помешать. Вечерняя сводка о завтрашних делах.
- **Дневник.** Одна страница на день: настроение, силы, слова-эмоции, вопрос дня и заметки. Лента
  записей с поиском, график настроения за месяц, «год назад». Дневник можно закрыть отпечатком или
  паролем телефона.
- **Еженедельный обзор.** Три шага: итоги недели без счётчиков, разбор незавершённого и план на
  следующую неделю.
- **Виджет «Сегодня».** План дня, привычки и лекарства с галочками — отметить, не открывая
  приложение.
- **Данные только на телефоне.** Приложению не нужен интернет. Копия — в файл и обратно, плюс
  резервная копия Android при переезде на новый телефон. Подробно — в
  [политике конфиденциальности](https://foxytheone.github.io/Ladna/privacy-policy.html).
- **Для всех.** Английский, русский и белорусский языки, светлая «бумажная» и три тёмные темы, цвета
  системы (Material You), крупный шрифт, TalkBack, планшеты и складные телефоны.

## Как устроен проект

Kotlin и Jetpack Compose, чистая архитектура. Четыре модуля:

| Модуль              | Что в нём                                                                     |
|---------------------|-------------------------------------------------------------------------------|
| `app`               | Экраны, навигация, напоминания, виджет                                        |
| `core:domain`       | Модели и правила приложения на чистом Kotlin, без Android, — с тестами        |
| `core:data`         | База Room, настройки, резервная копия; реализации хранилищ из `domain`        |
| `core:designsystem` | Тема «бумажный блокнот» и общие элементы (строка задачи, «таблетка» привычки) |

| Что                    | Чем сделано                                                                                        |
|------------------------|----------------------------------------------------------------------------------------------------|
| Экраны                 | Jetpack Compose, Material 3, Navigation Compose                                                    |
| Внедрение зависимостей | Hilt (+ KSP)                                                                                       |
| Асинхронность          | Coroutines, Flow                                                                                   |
| База данных            | Room — схема прошла 16 версий, каждый переход проверен тестом                                      |
| Настройки              | DataStore Preferences                                                                              |
| Резервная копия        | kotlinx.serialization (JSON со своей версией формата), Android Auto Backup                         |
| Напоминания            | AlarmManager, уведомления с кнопками, BroadcastReceiver (в том числе после перезагрузки)           |
| Виджет                 | Jetpack Glance                                                                                     |
| Блокировка дневника    | androidx.biometric                                                                                 |
| Возраст (Google Play)  | Play Age Signals API — только там, где его требует закон, и только в сборке `play`                 |
| Перетаскивание строк   | [Reorderable](https://github.com/Calvin-LL/Reorderable)                                            |
| Тесты                  | JUnit — правила `domain` и формат копии; инструментальные — миграции базы и копия «туда и обратно» |

Комментарии в коде — на русском: проект заодно служит мне конспектом, поэтому в классах написано не
только *что* они делают, но и *почему* сделано именно так.

Указатель «какая задача где решена» — в [REUSE.md](REUSE.md).

## Сборка

Ключи и секреты не нужны — достаточно Android Studio (JDK 17). Есть две сборки, они отличаются
только мелочами магазина:

- `play` — для Google Play (с запросом возраста там, где его требует закон, — `src/play`);
- `rustore` — для RuStore (с кнопкой «Поддержать проект»). В RuStore Ладна пока не публикуется: сборка оставлена на будущее.

```
./gradlew assemblePlayDebug
./gradlew :core:domain:test testPlayDebugUnitTest
./gradlew :core:data:connectedAndroidTest   # нужен эмулятор или телефон
```

## Условия использования

**© 2026 Алина Петрова (Alina Piatrova). Все права защищены.**

Исходный код открыт для чтения и изучения. Это **не** разрешение использовать его в своих проектах.

Без моего письменного разрешения нельзя:

- копировать код, целиком или частями, в другие проекты;
- публиковать приложение или его переделку в магазинах приложений;
- использовать оформление приложения — экраны, цвета, иконки, тексты, вопросы дневника и название
  «Ладна» / Ladna.

Что можно: читать код, учиться по нему, обсуждать его со мной, задавать вопросы в Issues.

Если хотите что-то из этого использовать — напишите мне, я почти наверняка не против, мне важно
знать, где и как.

Сторонние материалы: библиотеки с открытыми лицензиями (Android Jetpack, Kotlin, Hilt, Reorderable и
другие — Apache 2.0). Полный список с лицензиями — на
[странице лицензий](https://foxytheone.github.io/Ladna/licenses.html).

---

<a name="english"></a>

# Ladna (English)

A calm planner for Android: tasks for the day and the week, “someday” lists, goals in small steps,
habits, medications and a diary.

Made by Alina Piatrova. It is a personal project: the app I wanted to use myself.

<p>
  <img src="docs/screenshots/today.jpg" width="200" alt="Today: the day's plan"/>
  <img src="docs/screenshots/week.jpg" width="200" alt="Week: spreading tasks over the days"/>
  <img src="docs/screenshots/lists.jpg" width="200" alt="“Someday” lists"/>
  <img src="docs/screenshots/goal.jpg" width="200" alt="A goal in steps"/>
  <img src="docs/screenshots/habits-and-medications.jpg" width="200" alt="Habits and medications"/>
  <img src="docs/screenshots/diary.jpg" width="200" alt="Diary"/>
  <img src="docs/screenshots/weekly-review.jpg" width="200" alt="Weekly review"/>
  <img src="docs/screenshots/widget.jpg" width="200" alt="“Today” widget"/>
</p>

## The tone

The name comes from the Belarusian word *lad* — harmony: things are in order and at peace. The app
reminds, but never pushes:

- no red “overdue” — unfinished tasks wait quietly and, after a few days, go back to their list on
  their own;
- no streaks (“7 days in a row!”) and no counters that shame you for a missed day;
- deadlines and plans never change by themselves — you decide.

## Features

- **Today.** The day's plan in parts — morning, afternoon, evening, “any time” — a “2 of 5” counter
  and a short “Tomorrow: …” line. Swipe a task left to move it to tomorrow, right to pick a day.
- **Week.** Seven days in a list, each with an hourly timeline. Planning mode: a tray with tasks
  from lists and goals to spread over the days. On a tablet the week is a two-page diary spread.
- **“Someday” lists.** Colored folders for tasks without a date: Home, Books, Shopping. Reorder by
  dragging.
- **Goals.** “Why”, a deadline, stages and steps, the “next step”, an archive of achieved goals.
  Steps can be planned for specific days.
- **Repeats.** Daily, on weekdays, every N days, yearly with a reminder task in advance (“Mom's
  birthday” — a task 2 weeks before), weekly cycles (watering plants) and “N after done” (a yearly
  checkup counted from the day it was actually done). Pause, move or skip a single day.
- **Habits.** “Pills” above the day's plan and gentle stats: “18 times in 30 days”, no streaks.
- **Medications.** Dose, before / with / after food, several doses a day, course and break,
  reminders with “Taken” and “Snooze” buttons.
- **Reminders.** At the exact time, with buttons right in the notification. The “Reliable reminders”
  page checks the phone settings that may get in their way. An evening summary of tomorrow's tasks.
- **Diary.** One page per day: mood, energy, feeling words, a question of the day and notes. A feed
  with search, a monthly mood chart, “a year ago”. The diary can be locked with the phone's
  fingerprint or screen lock.
- **Weekly review.** Three steps: the week's results without counters, sorting out what's
  unfinished, and planning the next week.
- **“Today” widget.** The day's plan, habits and medications with checkboxes — tick them off without
  opening the app.
- **Your data stays on your phone.** The app needs no internet. Export to a file and back, plus
  Android backup when moving to a new phone. Details are in the
  [privacy policy](https://foxytheone.github.io/Ladna/privacy-policy.html).
- **For everyone.** English, Russian and Belarusian, a light “paper” theme and three dark ones,
  system colors (Material You), large fonts, TalkBack, tablets and foldables.

## Tech stack

Kotlin, Jetpack Compose and clean architecture in four modules: `app` (screens, navigation,
reminders, widget), `core:domain` (models and rules in plain Kotlin, with tests), `core:data` (Room,
settings, backup) and `core:designsystem` (theme and shared components).

Hilt (KSP), Coroutines and Flow, Room (16 schema versions, every migration covered by a test),
DataStore Preferences, kotlinx.serialization, AlarmManager and notifications, Jetpack Glance,
androidx.biometric, [Reorderable](https://github.com/Calvin-LL/Reorderable), Play Age Signals API
(Google Play build only, where the law requires it).

Code comments are in Russian: the project doubles as my own study notes, so classes explain not only
*what* they do but *why* it is done this way.

## Building

No keys or secrets are needed — just Android Studio (JDK 17). There are two flavors that differ only
in store details: `play` (Google Play, with the age signal request where the law requires it)
and `rustore` (RuStore, with a “Support the project” button). Ladna is not published in RuStore yet;
this flavor is kept for the future.

```
./gradlew assemblePlayDebug
./gradlew :core:domain:test testPlayDebugUnitTest
./gradlew :core:data:connectedAndroidTest   # needs an emulator or a phone
```

## Terms of use

**© 2026 Alina Piatrova. All rights reserved.**

The source code is open to read and to learn from. That is **not** a permission to use it in your
own projects.

Without my written permission you may not:

- copy the code, in whole or in part, into other projects;
- publish the app or a modified version of it in app stores;
- use the app's design — screens, colors, icons, texts, diary questions or the Ladna name.

You may read the code, learn from it, discuss it with me and ask questions in Issues.

If you would like to use any of it, please write to me — I am very likely fine with it, I just want
to know where and how.

Third-party material: open-source libraries (Android Jetpack, Kotlin, Hilt, Reorderable and others —
Apache 2.0). The full list with licenses is on the
[licenses page](https://foxytheone.github.io/Ladna/licenses.html).
