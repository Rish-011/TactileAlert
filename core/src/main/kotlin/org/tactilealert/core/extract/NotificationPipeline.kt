package org.tactilealert.core.extract
import org.tactilealert.core.haptics.Priority

data class Normalized(val source:String,val sender:String,val text:String,val category:String,val ongoing:Boolean=false,val summary:Boolean=false,val progress:Boolean=false,val postedAt:Long=0)
data class Extracted(val sender:String,val otp:String?,val amount:String?,val digits:String,val call:Boolean)
object ContentExtractor {
    private val codes=Regex("(?<![0-9])[0-9]{4,8}(?![0-9])")
    private val keyword=Regex("(?i)\\b(?:otp|code|verification|one[ -]time password|do not share)\\b")
    private val amounts=Regex("(?i)(?:Rs\\.?|₹|INR)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    fun extract(n:Normalized):Extracted {
        val text=n.text
        val keys=keyword.findAll(text).map { it.range }.toList()
        val matches=codes.findAll(text).filter { m->keys.any { r -> minOf(kotlin.math.abs(m.range.first-r.last),kotlin.math.abs(r.first-m.range.last))<=48 } }.toList()
        val otp=matches.minByOrNull { m->keys.minOf { r -> minOf(kotlin.math.abs(m.range.first-r.last),kotlin.math.abs(r.first-m.range.last)) } }?.value
        val amount=amounts.find(text)?.groupValues?.get(1)?.replace(",", "")
        val call=n.category=="call"
        val digits=otp ?: amount ?: Regex("[0-9]+").findAll(if(call) n.sender+" "+text else text).joinToString(" ") { it.value }
        return Extracted(n.sender,otp,amount,digits,call)
    }
}
enum class ContentMode { SIGNAL_ONLY, DIGITS_ONLY, SHORT_TEXT }
class RuleEngine {
    private val events=mutableMapOf<String,ArrayDeque<Long>>()
    fun accepts(n:Normalized,own:String,allowed:Boolean,listening:Boolean,quiet:Boolean,now:Long):Boolean {
        if(!allowed || !listening || quiet || n.source==own || n.summary || n.progress || n.ongoing && n.category!="call" && n.category!="alarm") return false
        if(n.category=="call" || n.category=="alarm") return true
        val times=events.getOrPut(n.source) { ArrayDeque() }
        while(times.isNotEmpty() && now-times.first()>=60_000)times.removeFirst()
        if(times.size>=6)return false
        times.addLast(now);return true
    }
}
object Prioritizer { fun priority(n:Normalized,configured:Priority) = if(n.category in listOf("call","alarm")) Priority.URGENT else configured }
fun content(e:Extracted,mode:ContentMode,text:String,limit:Int):String = when(mode) {
    ContentMode.SIGNAL_ONLY -> ""
    ContentMode.DIGITS_ONLY -> e.digits
    ContentMode.SHORT_TEXT -> e.sender.split(Regex("\\s+")).take(3).mapNotNull { it.firstOrNull() }.joinToString("") + " " + text.take(limit.coerceIn(0,40))
}
