import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Языки приложения — ЕДИНСТВЕННОЕ место, где они перечислены. Отсюда их берут:
// - localeFilters ниже (какие переводы попадут в APK);
// - BuildConfig.LOCALES (код, которому нужны тексты на всех языках, например названия «Без списка»).
// Новый язык: добавить сюда + создать папку values-xx со strings.xml.
val appLocales = listOf("en", "ru", "be")

// Тот же список, записанный как массив Java для BuildConfig: {"en", "ru", "be"}.
// Собираем здесь, а не внутри defaultConfig { }: внутри этого блока Android Studio ждёт только
// настройки defaultConfig и подчёркивает обычные функции списка (joinToString) как «подозрительные»
val appLocalesJavaArray = appLocales.joinToString(prefix = "{", postfix = "}") { "\"$it\"" }

// Данные ключа подписи для релиза берутся из файла keystore.properties в корне проекта — как в RadioJourney.
// Сам файл и ключ в репозиторий не попадают (см. .gitignore): тот, у кого есть ключ, может выпускать
// обновления приложения от имени автора. Если файла нет (например, проект скачал кто-то другой),
// релиз просто соберётся без подписи, а отладочная сборка работает как обычно.
// В файле четыре строки: storeFile (путь к ключу), storePassword, keyAlias, keyPassword
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}

android {
    namespace = "app.planner"
    // compileSdk — с какой версией Android собирается код: какие функции системы видны компилятору.
    // 37.1 — «младшее» обновление Android 17 (SDK 37). Его требует Compose 1.13 (BOM 2026.12),
    // а androidx.core 1.20 — хотя бы 37. Во всех модулях одна и та же версия — так проще не запутаться.
    // minorApiLevel — номер «младшего» обновления: release(37) { minorApiLevel = 1 } — это 37.1
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        // applicationId — «паспорт» приложения для Android и магазинов. После публикации его менять НЕЛЬЗЯ:
        // с другим id это будет другое приложение, и обновления до людей не дойдут.
        // Построен от сайта foxytheone.github.io (наоборот) — так он гарантированно ничей больше.
        // Последнее слово — название «Ладна» латиницей (решено 2026-12-21, до первой загрузки в Google Play;
        // раньше было «planner»). Так id совпадает с репозиторием и адресом страниц foxytheone.github.io/Ladna.
        // Название в магазине можно менять сколько угодно, id — нет.
        //
        // Не путать с namespace выше: namespace — пакет для кода (класс R, BuildConfig),
        // пользователь его не видит, и он может отличаться от applicationId. Поэтому код остаётся в app.planner.
        applicationId = "io.github.foxytheone.ladna"
        minSdk = 26
        // targetSdk — под какую версию Android приложение проверено: система включает для него новые правила
        // этой версии. Google Play требует не старше примерно года от последней версии Android.
        // 37 — Android 17. Проверено на эмуляторе Pixel_9 (2026-12-19): напоминания с кнопками, виджет, шторки, поворот
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Превращается в Kotlin: BuildConfig.LOCALES = arrayOf("en", "ru", "be")
        buildConfigField(
            "String[]",
            "LOCALES",
            appLocalesJavaArray,
        )
    }

    // Google Play и RuStore отличаются только магазинными мелочами (кнопка «Поддержать»)
    flavorDimensions += "store"
    productFlavors {
        create("play") {
            dimension = "store"
            buildConfigField("boolean", "SHOW_DONATE", "false")
        }
        create("rustore") {
            dimension = "store"
            buildConfigField("boolean", "SHOW_DONATE", "true")
        }
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                // Путь в файле — от корня проекта или полный, например C:/keys/ladna-upload.jks
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Подписываем, только если ключ есть: без keystore.properties релиз соберётся неподписанным
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Google Play раздаёт приложение из App Bundle «по кусочкам» и по умолчанию кладёт на телефон
    // только переводы на языки самого телефона. Нам нужны все: ResourceInboxNames узнаёт «Без списка»
    // на любом языке, а в настройках Android (13+) язык приложения можно выбрать отдельно от телефона.
    // Переводов три, вес почти не меняется — поэтому по языкам не делим
    bundle {
        language {
            enableSplit = false
        }
    }

    androidResources {
        // Языки первого релиза: английский (по умолчанию), русский, белорусский (официальная орфография)
        localeFilters += appLocales
        // Android 13+: язык можно выбрать отдельно для приложения (Настройки → Приложения → Язык).
        // Список языков для этого меню AGP собирает сам из папок values-*
        generateLocaleConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.reorderable)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    // Не для нашего кода, а для Glance: поднимаем версию WorkManager, которую он тянет (см. libs.versions.toml)
    implementation(libs.androidx.work.runtime)

    // Запрос возраста у Google Play — только в сборке для Google Play: в RuStore-сборке Google Play может не быть.
    // Кавычки — потому что «playImplementation» появляется из productFlavors выше, и готового
    // имени-функции для него Gradle не создаёт
    "playImplementation"(libs.play.age.signals)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.viewmodel.compose)

    testImplementation(libs.junit)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}
