package org.tactilealert
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
@OptIn(ExperimentalTestApi::class)
class AccessibilityTest {
 @get:Rule val rule=createAndroidComposeRule<MainActivity>()
 private fun finishSetup() {
  rule.waitUntil(15000) { rule.onAllNodesWithText("Next step").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithText("Listening").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithText("Listening: OFF").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithText("Listening: ON").fetchSemanticsNodes().isNotEmpty() }
  rule.waitForIdle()
  if(rule.onAllNodesWithText("Next step").fetchSemanticsNodes().isNotEmpty()) {
   repeat(6) { rule.onNodeWithText("Next step").performScrollTo().performClick() }
   rule.onNodeWithText("Finish setup").performScrollTo().performClick()
  }
 }
 @Test fun playgroundAndCalibrationHaveAccessibleActions() {
  finishSetup();rule.enableAccessibilityChecks()
  rule.onNodeWithText("Encoding playground").performScrollTo().performClick()
  androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withHint(R.string.text_digits))
   .perform(androidx.test.espresso.action.ViewActions.replaceText("4821"))
   .check { view, error ->
    if(error!=null)throw error
    val editor=view as android.widget.EditText
    assertEquals("4821",editor.text.toString());assertNull(editor.contentDescription)
    assertEquals(rule.activity.getString(R.string.text_digits),editor.createAccessibilityNodeInfo().hintText.toString())
    assertTrue(editor.height>=72*editor.resources.displayMetrics.density)
   }
  androidx.test.espresso.Espresso.closeSoftKeyboard()
  rule.onNodeWithText("Feel it").performScrollTo().assertHeightIsAtLeast(72.dp).performClick()
  rule.onNodeWithText("Calibration").performScrollTo().assertHeightIsAtLeast(72.dp).performClick()
  rule.onNodeWithText("Play trial").assertHeightIsAtLeast(72.dp).performClick()
  rule.onNodeWithText("I felt it").performScrollTo().performClick()
  rule.onNodeWithText("Back").performScrollTo().performClick()
  rule.onNodeWithText("Encoding playground").assertExists()
 }
 @Test fun realNotificationSelfTest() {
  finishSetup()
  val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
  fun shell(command:String) { automation.executeShellCommand(command).use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes() } }
  shell("pm grant org.tactilealert android.permission.POST_NOTIFICATIONS")
  shell("cmd notification allow_listener org.tactilealert/org.tactilealert.service.AlertListener")
  val app=(rule.activity.application as TactileApp).container
  rule.waitUntil(15000) { app.connected.value }
  var result=false
  runBlocking(kotlinx.coroutines.Dispatchers.Main) { result=app.selfTest.run() }
  assertTrue("Listener must receive real test notification and submit waveform",result)
 }
}
