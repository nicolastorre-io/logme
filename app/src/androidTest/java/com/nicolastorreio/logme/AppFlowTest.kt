package com.nicolastorreio.logme

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nicolastorreio.logme.data.ThemeMode
import com.nicolastorreio.logme.data.db.LogmeDatabase
import com.nicolastorreio.logme.security.SessionState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The app from the first screen after unlock to the dashboard, on the real encrypted database.
 * Only the passphrase + biometric step is skipped (no fingerprint can be enrolled on a test device):
 * the session is unlocked directly with a key.
 */
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val container get() = (instrumentation.targetContext.applicationContext as LogmeApp).container
    private val key = ByteArray(32) { (it + 1).toByte() }

    @Before
    fun startFromNothing() {
        lock()
        instrumentation.targetContext.deleteDatabase(LogmeDatabase.FILE_NAME)
        container.preferences.clear()
        container.preferences.setThemeMode(ThemeMode.LIGHT)
    }

    @After
    fun lock() = instrumentation.runOnMainSync { container.session.lock() }

    @After
    fun followThePhoneAgain() = container.preferences.setThemeMode(ThemeMode.SYSTEM)

    private fun unlock() = instrumentation.runOnMainSync { container.session.unlock(key.copyOf()) }

    private fun waitForText(text: String, substring: Boolean = false) = rule.waitUntil(10_000) {
        rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForNoText(text: String) = rule.waitUntil(10_000) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    private fun openTab(label: String) = rule.onNode(isSelectable() and hasText(label)).performClick()

    private fun save() = rule.onNodeWithText("Save").performScrollTo().performClick()

    /** The screen as it is, on the light page then on the dark one (`<name>.png` and `<name>-dark.png`). */
    private fun screenshot(name: String) {
        for ((suffix, mode) in listOf("" to ThemeMode.LIGHT, "-dark" to ThemeMode.DARK)) {
            container.preferences.setThemeMode(mode)
            capture(name + suffix)
        }
        container.preferences.setThemeMode(ThemeMode.LIGHT)
        rule.waitForIdle()
    }

    /**
     * The activity window drawn into a bitmap (the test emulator has no GPU, so a real screenshot is black;
     * dialogs, which are separate windows, are not in the picture). Saved where Gradle collects the extra
     * outputs of a test run, when it gives such a folder.
     */
    private fun capture(name: String) {
        rule.waitForIdle()
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(folder).mkdirs()
            File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun addVariable(name: String, configure: () -> Unit = {}) {
        rule.onNodeWithContentDescription("Add a variable").performClick()
        waitForText("New variable")
        rule.onNodeWithText("Name").performTextInput(name)
        configure()
        save()
        waitForNoText("New variable")
    }

    @Test
    fun fromAnEmptyAppToTheDashboard() {
        screenshot("01-lock")
        unlock()
        waitForText("Start by creating a notebook", substring = true)
        screenshot("02-log-empty")

        // Five variables of different types.
        openTab("Variables")
        waitForText("No variable yet", substring = true)
        addVariable("Weight") { rule.onNodeWithText("Unit (optional)").performTextInput("kg") }
        addVariable("Sport") { rule.onNodeWithText("Yes / No").performClick() }
        addVariable("Symptoms") {
            rule.onNodeWithText("Choice list").performClick()
            rule.onNodeWithText("Choice 1").performTextInput("Headache")
            rule.onNodeWithText("Choice 2").performTextInput("Nausea")
            rule.onNode(isToggleable()).performClick()
            screenshot("03-variable-edit")
        }
        addVariable("Word of the day") { rule.onNodeWithText("Short text").performClick() }
        addVariable("Writing") { rule.onNodeWithText("Page").performClick() }
        rule.onNodeWithText("Decimal number · kg").assertIsDisplayed()
        rule.onNodeWithText("Choice list · several choices").assertIsDisplayed()
        screenshot("04-variables")

        // A notebook following the five, Weight moved up one place.
        openTab("Log")
        rule.onNodeWithText("Create a notebook").performClick()
        waitForText("New notebook")
        rule.onNodeWithText("Name").performTextInput("Health")
        repeat(5) { index -> rule.onAllNodes(isToggleable())[index].performScrollTo().performClick() }
        rule.onAllNodesWithContentDescription("Move up")[2].performClick()
        screenshot("05-notebook-edit")
        save()
        waitForNoText("New notebook")

        // The form checks the input, then saves one notation per filled field.
        waitForText("Headache")
        rule.onNodeWithText("Weight").performTextInput("abc")
        save()
        waitForText("Enter a number.")
        rule.onNode(hasSetTextAction() and hasText("abc")).performTextReplacement("72,5")
        rule.onNodeWithText("Yes").performClick()
        rule.onNodeWithText("Headache").performClick()
        screenshot("06-log-form")
        save()
        waitForText("3 values saved")
        rule.onNodeWithText("Weight").performTextInput("73")
        save()
        waitForText("1 value saved")

        // A short text stops at 255 characters, a page takes any length.
        rule.onNodeWithText("Word of the day").performScrollTo().performTextInput("word ".repeat(60))
        waitForText("255 / 255")
        rule.onNodeWithText("Writing").performScrollTo().performTextInput("A first line.\n".repeat(40))
        rule.onNodeWithText("Word of the day").performScrollTo()
        screenshot("06b-log-texts")
        // The page pushes Save to the bottom of the screen, under the message of the previous save.
        waitForNoText("1 value saved")
        save()
        waitForText("2 values saved")

        openTab("Dashboard")
        waitForText("Min 72.5 · Avg 72.75 · Max 73 · 2 entries")
        rule.onNodeWithText("Yes 1 · No 0").assertIsDisplayed()
        screenshot("07-dashboard")

        // History of one variable: edit an entry, delete another.
        rule.onNodeWithText("Weight").performClick()
        waitForText("72.5 kg")
        rule.onNodeWithText("72.5 kg").performClick()
        waitForText("Edit entry")
        screenshot("08-history-edit")
        rule.onNode(hasSetTextAction() and hasText("72.5")).performTextReplacement("71")
        rule.onNodeWithText("Save").performClick()
        waitForText("71 kg")
        rule.onNodeWithText("73 kg").performClick()
        waitForText("Edit entry")
        rule.onNodeWithText("Delete").performClick()
        waitForNoText("73 kg")
        screenshot("09-history")
        rule.onNodeWithContentDescription("Back").performClick()
        waitForText("Min 71 · Avg 71 · Max 71 · 1 entry")

        // Lock closes the database; the data is there again after unlock.
        rule.onNodeWithContentDescription("Lock logme").performClick()
        waitForText("Unlock")
        screenshot("10-locked")
        unlock()
        waitForText("Headache")
        openTab("Dashboard")
        waitForText("Min 71 · Avg 71 · Max 71 · 1 entry")

        // A variable with notations is archived, not deleted, and can be restored.
        openTab("Variables")
        rule.onNodeWithText("Weight").performClick()
        waitForText("Edit variable")
        rule.onNodeWithContentDescription("Delete").performClick()
        waitForText("Archive this variable?")
        rule.onNodeWithText("Archive").performClick()
        waitForText("ARCHIVED")
        screenshot("11-variables-archived")
        rule.onNodeWithText("Restore").performClick()
        waitForNoText("ARCHIVED")
    }

    /** The way to the hidden notebooks. Only the biometric prompt itself is skipped (no fingerprint on a test device). */
    @Test
    fun hiddenNotebooks() {
        val context = instrumentation.targetContext
        val version = "logme " + context.packageManager.getPackageInfo(context.packageName, 0).versionName

        unlock()
        waitForText("Start by creating a notebook", substring = true)
        openTab("Variables")
        addVariable("Mood")
        openTab("Log")
        rule.onNodeWithText("Create a notebook").performClick()
        waitForText("New notebook")
        rule.onNodeWithText("Name").performTextInput("Diary")
        rule.onAllNodes(isToggleable())[0].performClick()
        // Nothing about hiding until the hidden notebooks are shown.
        waitForNoText("Hidden notebook")
        save()
        waitForNoText("New notebook")

        // Seven taps on the version ask for the passphrase and biometrics again.
        rule.onNodeWithText("Diary").performClick()
        rule.onNodeWithText("Manage notebooks").performClick()
        waitForText(version)
        repeat(6) { rule.onNodeWithText(version).performClick() }
        waitForNoText("Confirm it's you")
        rule.onNodeWithText(version).performClick()
        waitForText("Confirm it's you")
        rule.onNodeWithText("Cancel").performClick()
        waitForNoText("Confirm it's you")

        // What the check opens once passed: a notebook can be marked hidden.
        val data = (container.session.state.value as SessionState.Unlocked).data
        data.notebookRepository.revealHidden()
        waitForText("hidden notebooks shown", substring = true)
        rule.onNodeWithText("Diary").performClick()
        waitForText("Edit notebook")
        rule.onNodeWithText("Hidden notebook").performScrollTo().performClick()
        screenshot("12-notebook-hidden")
        save()
        waitForText("Hidden · 1 variable")
        screenshot("13-notebooks-hidden-shown")

        // Seven more taps hide them again, everywhere.
        repeat(7) { rule.onNodeWithText(version, substring = true).performClick() }
        waitForNoText("Diary")
        screenshot("14-notebooks-hidden")
        rule.onNodeWithContentDescription("Back").performClick()
        waitForText("Start by creating a notebook", substring = true)
        // The variable only the hidden notebook follows went with it.
        openTab("Variables")
        waitForText("No variable yet", substring = true)
    }
}
