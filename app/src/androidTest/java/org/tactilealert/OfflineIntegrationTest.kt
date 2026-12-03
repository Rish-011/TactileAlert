package org.tactilealert
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.tactilealert.service.Yamnet
import org.tactilealert.data.HistoryVault
import org.tactilealert.data.SettingsFiles
import org.tactilealert.data.Config
class OfflineIntegrationTest {
 @Test fun bundledYamnetRunsRealInference() {
  val context=InstrumentationRegistry.getInstrumentation().targetContext
  Yamnet(context).use { model ->
   val quiet=model.scores(FloatArray(15600));val noise=model.scores(FloatArray(15600) { kotlin.math.sin(it*.13).toFloat()*.3f })
   assertEquals(521,quiet.size);assertTrue(quiet.all { it.isFinite() && it in 0f..1f });assertFalse(quiet.contentEquals(noise))
  }
 }
 @Test fun keystoreMetadataRoundTripRejectsTampering() {
  val vault=HistoryVault();val encrypted=vault.encrypt("test.package","msg",123456L)
  assertFalse(String(encrypted).contains("test.package"))
  assertEquals("test.package",vault.decrypt(encrypted).getString("source"))
  assertEquals(123456L,vault.decrypt(encrypted).getLong("time"))
  val changed=encrypted.copyOf();changed[changed.lastIndex]=(changed.last().toInt() xor 1).toByte()
  assertTrue(runCatching { vault.decrypt(changed) }.isFailure)
 }
 @Test fun upgradePreservesRulesAndLeavesSummariesOff() {
  val instrumentation=InstrumentationRegistry.getInstrumentation();val context=instrumentation.targetContext;val name="migration-check.db"
  context.deleteDatabase(name)
  val schema=org.json.JSONObject(instrumentation.context.assets.open("db-v2.json").bufferedReader().use { it.readText() }).getJSONObject("database")
  android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name),null).use { old ->
   val entities=schema.getJSONArray("entities")
   for(i in 0 until entities.length()) { val e=entities.getJSONObject(i);old.execSQL(e.getString("createSql").replace("${'$'}{TABLE_NAME}",e.getString("tableName"))) }
   old.execSQL("INSERT INTO Identity (id,packageName,name,sender,priority,mode,signature,encoding,intensity,unit,`limit`,enabled,customSignature) VALUES (1,'org.test.preserved','Preserved rule','','NORMAL','DIGITS_ONLY',0,'GLOBAL',0,0,12,1,'')")
   old.version=2
  }
  val upgraded=androidx.room.Room.databaseBuilder(context,org.tactilealert.data.AppDatabase::class.java,name).addMigrations(*org.tactilealert.data.MIGRATIONS).build()
  try { val rule=runBlocking { upgraded.dao().identities().first().single() };assertEquals("Preserved rule",rule.name);assertFalse(rule.autoSummary);assertEquals("DIGITS_ONLY",rule.mode) }
  finally { upgraded.close();context.deleteDatabase(name) }
 }
 @Test fun settingsRoundTripAndValidation() {
  val json=SettingsFiles.export(Config());val parsed=SettingsFiles.parse(json)
  assertEquals(250L,parsed["alertGap"]);assertEquals(90L,parsed["unit"]);assertFalse(parsed.containsKey("sosPhone"));assertFalse(parsed.containsKey("listening"))
  assertTrue(runCatching { SettingsFiles.parse(json.replace("90","10")) }.isFailure)
 }
}
