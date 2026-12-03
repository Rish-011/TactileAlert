package org.tactilealert.summary
import android.content.Context
import ai.onnxruntime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.tactilealert.core.summary.*
import java.io.File

class LocalSummarizer(private val context:Context) {
 private val mutex=Mutex()
 private var session:OrtSession?=null
 private var tokenizer:WordPiece?=null
 suspend fun summarize(text:String):String=withContext(Dispatchers.Default) {
  require(text.length>=MessageSummary.LONG_MESSAGE && MessageSummary.supported(text))
  mutex.withLock {
   currentCoroutineContext().ensureActive()
   val env=OrtEnvironment.getEnvironment()
   if(session==null) {
    val model=File(context.noBackupFilesDir,"minilm-1.onnx")
    if(!model.exists()) { val temp=File(context.noBackupFilesDir,"minilm.tmp");context.assets.open("minilm/model.onnx").use { input->temp.outputStream().use { input.copyTo(it) } };check(temp.renameTo(model)) }
    session=OrtSession.SessionOptions().use { options -> options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);env.createSession(model.absolutePath,options) }
    tokenizer=WordPiece(context.assets.open("minilm/vocab.txt").bufferedReader().use { it.readLines() })
   }
   val sentences=MessageSummary.sentences(text)
   val embeddings=sentences.map { sentence ->
    currentCoroutineContext().ensureActive()
    val ids=tokenizer!!.encode(sentence)
    OnnxTensor.createTensor(env,arrayOf(ids)).use { input ->
     OnnxTensor.createTensor(env,arrayOf(LongArray(ids.size){1})).use { mask ->
      OnnxTensor.createTensor(env,arrayOf(LongArray(ids.size))).use { types ->
       session!!.run(mapOf("input_ids" to input,"attention_mask" to mask,"token_type_ids" to types)).use { output ->
        @Suppress("UNCHECKED_CAST") val tensor=output[0].value as Array<Array<FloatArray>>
        val tokens=tensor[0];require(tokens.size==ids.size && tokens[0].size==384)
        FloatArray(384) { d->tokens.sumOf { it[d].toDouble() }.toFloat()/tokens.size }
       }
      }
     }
    }
   }
   MessageSummary.select(sentences,embeddings)
  }
 }
}
