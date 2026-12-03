package org.tactilealert.core.summary
import java.text.Normalizer
import java.util.Locale
import kotlin.math.sqrt

/** BERT uncased WordPiece, bounded to the model's 256-token sentence window. */
class WordPiece(vocabulary:List<String>) {
 private val vocab=vocabulary.withIndex().associate { it.value to it.index.toLong() }
 fun encode(text:String):LongArray {
  val clean=Normalizer.normalize(text.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
  val tokens=Regex("[\\p{L}\\p{N}]+|[^\\s\\p{L}\\p{N}]").findAll(clean).map { it.value }
  val ids=mutableListOf(vocab.getValue("[CLS]"))
  for(token in tokens) {
   if(ids.size>=255)break
   val parts=mutableListOf<Long>();var start=0
   if(token.length>100)parts.add(vocab.getValue("[UNK]"))
   else while(start<token.length) {
    var end=token.length;var found:Long?=null
    while(end>start) { found=vocab[(if(start==0)"" else "##")+token.substring(start,end)];if(found!=null)break;end-- }
    if(found==null) { parts.clear();parts.add(vocab.getValue("[UNK]"));break }
    parts.add(found);start=end
   }
   ids.addAll(parts.take(255-ids.size))
  }
  ids.add(vocab.getValue("[SEP]"));return ids.toLongArray()
 }
}
object MessageSummary {
 const val LONG_MESSAGE=280
 fun supported(text:String)=text.any { it in 'a'..'z' || it in 'A'..'Z' } && text.none { it.isLetter() && Character.UnicodeScript.of(it.code)!=Character.UnicodeScript.LATIN }
 fun compact(text:String,max:Int):String {
  if(text.length<=max)return text
  val end=text.lastIndexOf(' ',max).takeIf { it>0 } ?: max
  return text.take(end).trimEnd()
 }
 fun sentences(text:String):List<String> = buildList {
  text.take(4096).split(Regex("(?<=[.!?])\\s+|\\n+")).forEach { raw ->
   var rest=raw.trim()
   while(rest.isNotEmpty() && size<32) { val piece=compact(rest,240);add(piece);rest=rest.drop(piece.length).trimStart() }
  }
 }
 /** Sentence embeddings select original wording; this is extractive, not generative. */
 fun select(sentences:List<String>,embeddings:List<FloatArray>):String {
  require(sentences.isNotEmpty() && sentences.size==embeddings.size)
  val dim=embeddings.first().size;require(dim>0 && embeddings.all { it.size==dim && it.all(Float::isFinite) })
  fun norm(v:FloatArray):FloatArray { val n=sqrt(v.sumOf { (it*it).toDouble() }).coerceAtLeast(1e-9);return FloatArray(dim) { (v[it]/n).toFloat() } }
  val vectors=embeddings.map(::norm);val center=norm(FloatArray(dim) { i->vectors.sumOf { it[i].toDouble() }.toFloat() })
  val best=sentences.indices.maxBy { i->vectors[i].indices.sumOf { j->(vectors[i][j]*center[j]).toDouble() } + if(sentences[i].any(Char::isDigit)) .08 else 0.0 }
  return compact(sentences[best],180)
 }
}
