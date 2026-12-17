package app.planner.feature.onboarding

import androidx.compose.runtime.Composable
import app.planner.core.designsystem.preview.PlannerScreenPreviews
import app.planner.core.designsystem.theme.PlannerTheme

/*
 * Превью знакомства с приложением — по одному на экран. Откройте файл в Android Studio и включите вид «Split».
 */

/** Экран 1: приветствие и «У меня есть копия». */
@PlannerScreenPreviews
@Composable
private fun WelcomePreview() {
    PlannerTheme { OnboardingContent(onRestore = {}, onFinish = {}) }
}

/** Экран 2: вкладки, «+» и смахивание. */
@PlannerScreenPreviews
@Composable
private fun TourPreview() {
    PlannerTheme { OnboardingContent(onRestore = {}, onFinish = {}, initialPage = 1) }
}

/** Экран 3: «Добавить примеры?» и как их потом убрать. */
@PlannerScreenPreviews
@Composable
private fun SamplesPreview() {
    PlannerTheme { OnboardingContent(onRestore = {}, onFinish = {}, initialPage = 2) }
}
