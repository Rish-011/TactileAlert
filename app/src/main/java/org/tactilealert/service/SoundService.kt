package org.tactilealert.service
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import kotlinx.coroutines.*
import org.tactilealert.*
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
object SoundEvents {
 val labels=listOf(R.string.doorbell,R.string.knock,R.string.smoke_alarm,R.string.baby_cry,R.string.dog_bark,R.string.siren)
 val indexes=listOf(listOf(349),listOf(353),listOf(393,394),listOf(20),listOf(70),listOf(317,318,319,390,391))
}
class Yamnet(context:Context):AutoCloseable {
 private val bytes=context.assets.open("yamnet.tflite").use { it.readBytes() }
 private val buffer=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply { put(bytes);rewind() }
 private val model=Interpreter(buffer,Interpreter.Options().setNumThreads(2))
 init { require(model.getInputTensor(0).numElements()==15600);require(model.getOutputTensor(0).numElements()==521) }
 fun scores(samples:FloatArray):FloatArray {
  require(samples.size==15600)
  val output=Array(1) { FloatArray(521) };model.run(samples,output);return output[0]
 }
 override fun close() { model.close() }
}
class SoundService:Service() {
 private val app get()=(application as TactileApp).container
 private var job:Job?=null
 @Volatile private var recorder:AudioRecord?=null
 override fun onBind(intent:Intent?)=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) { app.soundError.value=R.string.mic_denied;stopSelf();return START_NOT_STICKY }
  val nm=getSystemService(NotificationManager::class.java)
  nm.createNotificationChannel(NotificationChannel("sound",getString(R.string.sound_alerts),NotificationManager.IMPORTANCE_LOW).apply { setSound(null,null);enableVibration(false) })
  val open=PendingIntent.getActivity(this,801,Intent(this,MainActivity::class.java).putExtra("route","sound"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  val n=Notification.Builder(this,"sound").setSmallIcon(R.drawable.ic_tactile).setContentTitle(getString(R.string.sound_active)).setContentText(getString(R.string.sound_disclaimer)).setContentIntent(open).setOngoing(true).build()
  try { if(Build.VERSION.SDK_INT>=34)startForeground(801,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(801,n) }
  catch(_:SecurityException) { app.soundError.value=R.string.sound_start_failed;stopSelf();return START_NOT_STICKY }
  if(job==null)job=app.scope.launch(Dispatchers.Default) {
   val wake=getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TactileAlert:sound").apply { setReferenceCounted(false) }
   try {
    Yamnet(this@SoundService).use { model ->
     val minimum=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
     require(minimum>0)
     val record=AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(AudioFormat.Builder().setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(maxOf(minimum,62400)).build()
     recorder=record;check(record.state==AudioRecord.STATE_INITIALIZED);record.startRecording();check(record.recordingState==AudioRecord.RECORDSTATE_RECORDING)
     app.soundRunning.value=true;app.soundError.value=0;app.put("soundWanted",true)
     val pcm=ShortArray(15600);val samples=FloatArray(15600);val last=LongArray(6) { Long.MIN_VALUE/2 };var offset=0
     while(isActive) {
      wake.acquire(60_000)
      val n=record.read(pcm,offset,pcm.size-offset,AudioRecord.READ_BLOCKING);check(n>0);offset+=n
      if(offset<pcm.size)continue
      for(i in pcm.indices)samples[i]=pcm[i]/32768f
      val scores=model.scores(samples);check(scores.all { it.isFinite() })
      val config=app.config.value;val thresholds=config.soundThresholds();val now=SystemClock.elapsedRealtime()
      for(event in SoundEvents.labels.indices) {
       val score=SoundEvents.indexes[event].maxOf { scores[it] }
       if(config.soundMask and (1 shl event)!=0 && score>=thresholds[event] && now-last[event]>=15_000) {
        last[event]=now
        withContext(Dispatchers.Main) { app.lastSound.value=SoundEvents.labels[event];app.player.submit(Signatures.get(event),if(event in listOf(2,5))Priority.URGENT else Priority.NORMAL,"sound-$event") }
       }
      }
      System.arraycopy(pcm,7680,pcm,0,pcm.size-7680);offset=pcm.size-7680
     }
    }
   } catch(e:CancellationException) { throw e }
   catch(_:Exception) { app.soundError.value=R.string.sound_runtime_failed }
   finally { runCatching { recorder?.stop();recorder?.release() };recorder=null;if(wake.isHeld)wake.release();app.soundRunning.value=false;stopSelf() }
  }
  return START_NOT_STICKY
 }
 override fun onDestroy() { job?.cancel();runCatching { recorder?.stop() };app.soundRunning.value=false;super.onDestroy() }
}
