package org.tactilealert
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.tactilealert.data.Identity
@OptIn(ExperimentalTestApi::class)
class AllScreensTest {
 @get:Rule val rule=createAndroidComposeRule<MainActivity>()
 private fun click(label:String) { android.util.Log.i("TactileA11yTest", "Opening: $label");val node=rule.onNodeWithText(label);if(node.isDisplayed())node.performClick() else node.performScrollTo().performClick();rule.waitForIdle() }
 private fun targets() {
  val nodes=rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
  assertTrue(nodes.isNotEmpty())
  nodes.forEachIndexed { i,node ->
   rule.onAllNodes(hasClickAction())[i].assertHeightIsAtLeast(72.dp)
   val text=node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString { it.text }
   val description=node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.joinToString()
   assertTrue("Every control needs text or a description",text.isNotBlank() || description.isNotBlank())
  }
 }
 private fun home() {
  rule.waitUntil(20000) { rule.onAllNodesWithText("Next step").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithText("Listening: OFF").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithText("Listening: ON").fetchSemanticsNodes().isNotEmpty() }
  if(rule.onAllNodesWithText("Next step").fetchSemanticsNodes().isNotEmpty()) { repeat(6) { click("Next step") };click("Finish setup") }
 }
 @Test fun allScreensAtDoubleTextInLightTheme() {
  home();val app=(rule.activity.application as TactileApp).container;val old=app.config.value
  var fixture=0L
  try {
   runBlocking { app.preferences.put("theme","light");app.preferences.put("scale",2f);fixture=app.dao.saveIdentity(Identity(packageName="org.test.fixture",name="Accessibility rule")) }
   rule.waitForIdle();rule.runOnIdle { assertTrue(androidx.core.view.WindowCompat.getInsetsController(rule.activity.window,rule.activity.window.decorView).isAppearanceLightStatusBars) };rule.enableAccessibilityChecks();targets()
   click("Settings")
   listOf("Sound alerts","SOS settings","Diagnostics","History","Quick replies","Reminders","Volume-key replay","About and licenses","Health and permissions").forEach { label -> click(label);targets();click("Back") }
   click("Helper setup");repeat(6) { targets();click("Next step") };targets();click("Finish setup")
   click("Alerts");targets();click("Accessibility rule");targets();click("Back");click("Add allowed app or sender");targets();click("Back");click("Back")
   click("Learn");targets();click("Start drill");targets();click("Back")
   click("Send SOS");targets();click("Cancel")
  } finally { runBlocking { if(fixture!=0L)app.dao.deleteIdentity(fixture);app.preferences.put("theme",old.theme);app.preferences.put("scale",old.scale) } }
 }
 @Test fun foregroundAudioStartsAndStopsWithPermission() {
  home();val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
  automation.executeShellCommand("pm grant org.tactilealert android.permission.RECORD_AUDIO").use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes() }
  click("Settings");click("Sound alerts")
  val app=(rule.activity.application as TactileApp).container
  val resume=rule.onAllNodesWithText("Resume sound listening").fetchSemanticsNodes().isNotEmpty()
  click(if(resume)"Resume sound listening" else "Start sound listening")
  rule.waitUntil(20000) { app.soundRunning.value || app.soundError.value!=0 }
  assertEquals(0,app.soundError.value);assertTrue(app.soundRunning.value)
  click("Stop sound listening");rule.waitUntil(10000) { !app.soundRunning.value }
 }
}
