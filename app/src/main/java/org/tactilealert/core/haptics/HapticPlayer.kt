package org.tactilealert.core.haptics
import android.content.Context
import android.os.*
import android.media.AudioAttributes
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
class HapticPlayer(context:Context,private val scope:CoroutineScope) {
    @Suppress("DEPRECATION")
    val vibrator:Vibrator = if(Build.VERSION.SDK_INT>=31) context.getSystemService(VibratorManager::class.java).defaultVibrator else context.getSystemService(Vibrator::class.java)
    private val wakeLock=context.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TactileAlert:playback").apply { setReferenceCounted(false) }
    val queue=HapticQueue(separationMs=250)
    val activeAlert=MutableStateFlow<Alert?>(null)
    val starts=MutableStateFlow<Map<Long,Long>>(emptyMap())
    val replay=MutableStateFlow<List<Alert>>(emptyList())
    val playing=MutableStateFlow(false)
    private var completion:Job?=null
    var generation=0L;private set
    private var id=0L
    private var dispatch:Job?=null
    private fun pump() {
        dispatch?.cancel();dispatch=null
        val now=SystemClock.elapsedRealtime()
        val wait=queue.waitMillis(now) ?: return
        if(wait==0L)queue.next(now)?.let(::playNow)
        else dispatch=scope.launch { delay(wait);dispatch=null;pump() }
    }
    fun submit(segments:List<Segment>,priority:Priority=Priority.NORMAL,source:String="manual",fingerprint:String="${++id}"):Boolean = enqueue(segments,priority,source,fingerprint)!=null
    fun enqueue(segments:List<Segment>,priority:Priority=Priority.NORMAL,source:String="manual",fingerprint:String="${++id}"):Long? {
        if(!vibrator.hasVibrator() || segments.none { it.onMs>0 && it.amplitude>0 }) return null
        val alert=Alert(++id,source,fingerprint,priority,segments,SystemClock.elapsedRealtime())
        val result=queue.offer(alert,SystemClock.elapsedRealtime())
        if(result.accepted) wakeLock.acquire(segments.sumOf { it.onMs+it.offMs }+3000)
        if(result.preempt) { completion?.cancel();vibrator.cancel();playing.value=false;activeAlert.value=null }
        if(result.accepted)pump()
        return if(result.accepted)alert.id else null
    }
    private fun playNow(alert:Alert) {
        wakeLock.acquire(alert.segments.sumOf { it.onMs+it.offMs }+3000)
        val w=waveform(alert.segments,vibrator.hasAmplitudeControl())
        val effect=VibrationEffect.createWaveform(w.timings,w.amplitudes,-1)
        val urgent=alert.priority==Priority.URGENT
        if(Build.VERSION.SDK_INT>=33) vibrator.vibrate(effect,VibrationAttributes.Builder().setUsage(if(urgent) VibrationAttributes.USAGE_ALARM else VibrationAttributes.USAGE_NOTIFICATION).build())
        else @Suppress("DEPRECATION") vibrator.vibrate(effect,AudioAttributes.Builder().setUsage(if(urgent) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION).build())
        starts.value=(starts.value+(alert.id to SystemClock.elapsedRealtime())).entries.toList().takeLast(40).associate { it.toPair() }
        activeAlert.value=alert;playing.value=true; replay.value=(replay.value+alert).takeLast(20)
        completion=scope.launch { delay(w.timings.sum());playing.value=false;activeAlert.value=null;queue.complete(SystemClock.elapsedRealtime());pump() }
    }
    fun tick(double:Boolean=false) {
        // Do not let navigation feedback cancel an alert waveform.
        if(playing.value) return
        if(vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
            val c=VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK,.3f)
            if(double)c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK,.3f,100)
            vibrator.vibrate(c.compose())
        } else vibrator.vibrate(VibrationEffect.createOneShot(18,VibrationEffect.DEFAULT_AMPLITUDE))
    }
    fun replayLast() { replay.value.lastOrNull()?.let { submit(it.segments,it.priority,"replay") } }
    fun replayById(id:Long) { replay.value.find { it.id==id }?.let { submit(it.segments,it.priority,"replay") } }
    fun stop() { generation++;dispatch?.cancel();completion?.cancel();activeAlert.value=null;queue.clear(SystemClock.elapsedRealtime());vibrator.cancel();playing.value=false;if(wakeLock.isHeld)wakeLock.release() }
}
