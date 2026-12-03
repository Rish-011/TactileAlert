package org.tactilealert
import android.app.Application
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.tactilealert.data.*
import org.tactilealert.core.extract.*
import org.tactilealert.service.*
import org.tactilealert.health.Health
import androidx.room.Room
import android.app.Notification
import android.os.SystemClock
import java.security.MessageDigest
import org.tactilealert.core.haptics.*
import org.tactilealert.core.summary.MessageSummary
import org.tactilealert.summary.LocalSummarizer
class TactileApp:Application() { lateinit var container:AppContainer; private set
 override fun onCreate() { super.onCreate();container=AppContainer(this) }
}
class AppContainer(val app:Application) {
 val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
 val preferences=Preferences(app)
 val config=preferences.flow.stateIn(scope,SharingStarted.Eagerly,Config())
 val player=HapticPlayer(app,scope)
 val database=Room.databaseBuilder(app,AppDatabase::class.java,"tactile.db").addMigrations(*MIGRATIONS).build()
 val dao=database.dao()
 val identities=dao.identities().stateIn(scope,SharingStarted.Eagerly,emptyList())
 val healthRevision=MutableStateFlow(0)
 val connected=MutableStateFlow(false)
 val lastAlert=MutableStateFlow("")
 val replies=MutableStateFlow<List<ReplyTarget>>(emptyList())
 val health=Health(this)
 val selfTest=SelfTest(this)
 val soundRunning=MutableStateFlow(false)
 val soundError=MutableStateFlow(0)
 val lastSound=MutableStateFlow(0)
 val sos=Sos(this)
 val vault=HistoryVault()
 val reminders=Reminders(this)
 val alarmActive=MutableStateFlow(false)
 val historyError=MutableStateFlow(false)
 fun replayOrAcknowledge() { if(alarmActive.value)reminders.acknowledge() else player.replayLast() }
 private val rules=RuleEngine()
 private val intakeReady=CompletableDeferred<Unit>()
 private var hotConfig=Config()
 private var hotRules=emptyList<Identity>()
 private val summarizer=LocalSummarizer(app)
 private var summaryBusy=false
 private var conversionId=0L
 val conversions=MutableStateFlow<List<Conversion>>(emptyList())
 var foreground=false;private set
 fun setForeground(value:Boolean) { foreground=value;if(!value)conversions.value=emptyList() }
 fun clearConversions() { conversions.value=emptyList() }
 private fun record(value:Conversion) { if(foreground)conversions.value=(conversions.value+value).takeLast(10) }
 private fun updateConversion(id:Long,change:(Conversion)->Conversion) { conversions.value=conversions.value.map { if(it.id==id)change(it) else it } }
 fun setAutoSummary(id:Long,enabled:Boolean) { scope.launch { dao.identities().first().find { it.id==id }?.let { dao.saveIdentity(it.copy(autoSummary=enabled,mode=if(enabled)"SHORT_TEXT" else it.mode,limit=if(enabled)40 else it.limit)) };conversions.value=conversions.value.map { if(it.ruleId==id)it.copy(autoSummary=enabled) else it } } }
 init {
  selfTest.schedule()
  scope.launch { combine(preferences.flow,dao.identities()) { c,r->c to r }.collect { (c,r)->hotConfig=c;hotRules=r;player.queue.resumeInterrupted=c.resume;player.queue.separationMs=c.alertGap;intakeReady.complete(Unit) } }
 }
 fun incoming(n:Normalized,key:String,notification:Notification) {
  val received=SystemClock.elapsedRealtime()
  val delivery=if(n.postedAt>0)(System.currentTimeMillis()-n.postedAt).coerceAtLeast(0) else null
  scope.launch {
   intakeReady.await()
   val rule=hotRules.filter { it.enabled && it.packageName==n.source && (it.sender.isBlank() || it.sender.equals(n.sender,true)) }.maxByOrNull { if(it.sender.isBlank())0 else 1 }
   val c=hotConfig
   if(!rules.accepts(n,app.packageName,rule!=null,c.listening,c.quiet,SystemClock.elapsedRealtime()) || rule==null)return@launch
   val extracted=ContentExtractor.extract(n)
   val kind=runCatching { Encoding.valueOf(rule.encoding) }.getOrDefault(c.encoding)
   val timing=c.timing().copy(unit=if(rule.unit==0L)c.unit else rule.unit,intensity=if(rule.intensity==0)c.intensity else rule.intensity)
   val body=if(rule.autoSummary && extracted.otp!=null)extracted.otp.orEmpty() else content(extracted,ContentMode.valueOf(rule.mode),n.text,rule.limit)
   val signature=if(rule.signature==8 && rule.customSignature.isNotBlank())runCatching { Config(custom=rule.customSignature).customSegments().map { it.copy(amplitude=timing.amplitude) } }.getOrDefault(Signatures.get(0,timing.amplitude)) else Signatures.get(rule.signature,timing.amplitude)
   val useSummary=rule.autoSummary && rule.limit>0 && rule.mode=="SHORT_TEXT" && kind !in listOf(Encoding.COUNT_CODE,Encoding.CUSTOM) && n.text.length>=MessageSummary.LONG_MESSAGE && extracted.otp==null && n.category !in listOf("call","alarm")
   val canSummarize=useSummary && MessageSummary.supported(n.text) && !summaryBusy
   val segments=signature+if(canSummarize)emptyList() else encoder(kind,c.customSegments()).encode(body,timing)
   val digest=MessageDigest.getInstance("SHA-256").digest((n.sender+"\u0000"+n.text).toByteArray()).joinToString("") { "%02x".format(it) }
   val priority=Prioritizer.priority(n,Priority.valueOf(rule.priority))
   val id=player.enqueue(segments,priority,n.source,digest) ?: return@launch
   val viewId=++conversionId
   record(Conversion(viewId,rule.id,rule.name,n.sender,n.text,if(canSummarize)"" else body,kind,timing,segments,signature.size,received,SystemClock.elapsedRealtime(),delivery,id,summaryState=if(canSummarize)SummaryState.RUNNING else if(useSummary)SummaryState.UNAVAILABLE else SummaryState.NONE,autoSummary=rule.autoSummary))
   lastAlert.value=rule.name
   val action=notification.actions?.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput }==true }
   replies.value=(replies.value.filter { it.key!=key }+ReplyTarget(key,rule.name,action)).takeLast(20)
   if(c.history)scope.launch { runCatching { val encrypted=withContext(Dispatchers.IO) { vault.encrypt(n.source,n.category,System.currentTimeMillis()) };dao.addHistory(HistoryEntry(encrypted=encrypted));dao.trimHistory() }.onFailure { historyError.value=true } }
   if(canSummarize) {
    summaryBusy=true;val generation=player.generation
    scope.launch {
     try {
      var summary=""
      try { summary=withTimeout(5000) { summarizer.summarize(n.text) } } catch(_:TimeoutCancellationException) { } catch(e:CancellationException) { throw e } catch(_:Exception) { } catch(_:LinkageError) { }
      if(player.generation!=generation || !hotConfig.listening || hotConfig.quiet || hotRules.none { it.id==rule.id && it.enabled && it.autoSummary }) { updateConversion(viewId) { it.copy(summaryState=SummaryState.UNAVAILABLE) };return@launch }
      val converted=if(summary.isBlank())body else content(extracted,ContentMode.SHORT_TEXT,MessageSummary.compact(summary,rule.limit.coerceIn(1,40)),rule.limit)
      val contentSegments=encoder(kind,c.customSegments()).encode(converted,timing)
      val contentId=player.enqueue(contentSegments,priority,n.source,digest+"-summary")
      updateConversion(viewId) { it.copy(body=converted,segments=signature+contentSegments,contentAlertId=contentId,summary=summary,summaryState=if(summary.isBlank())SummaryState.UNAVAILABLE else SummaryState.READY) }
     } finally { summaryBusy=false }
    }
   }
  }
 }

 fun put(key:String,value:Any) { scope.launch { preferences.put(key,value) } }
 fun feel(text:String,kind:Encoding=config.value.encoding) = player.submit(encoder(kind,config.value.customSegments()).encode(text.take(200),config.value.timing()))
}
