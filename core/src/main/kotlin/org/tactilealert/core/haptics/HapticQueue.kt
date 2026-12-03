package org.tactilealert.core.haptics

enum class Priority { URGENT, NORMAL, LOW }
data class Alert(val id: Long, val source: String, val fingerprint: String, val priority: Priority, val segments: List<Segment>, val createdAt: Long, val digest: Boolean = false)
data class Offer(val accepted: Boolean, val preempt: Boolean = false)
/** Clock supplied by caller (monotonic milliseconds); no Android or wall-clock dependencies. */
class HapticQueue(var resumeInterrupted: Boolean = false, var separationMs: Long = 1500) {
    private val pending = mutableListOf<Alert>()
    private val seen = mutableMapOf<String, Long>()
    private val lowTimes = ArrayDeque<Long>()
    var active: Alert? = null; private set
    private var availableAt = 0L
    private var digestUntil = 0L
    val size get() = pending.size
    fun offer(alert: Alert, now: Long): Offer {
        seen.entries.removeAll { now - it.value >= 20_000 }
        val key = alert.source + "\u0000" + alert.fingerprint
        if (seen[key]?.let { now - it < 20_000 } == true) return Offer(false)
        seen[key] = now
        var item = alert
        if (alert.priority == Priority.LOW) {
            while (lowTimes.isNotEmpty() && now - lowTimes.first() >= 30_000) lowTimes.removeFirst()
            lowTimes.addLast(now)
            if (lowTimes.size > 3) {
                if(now < digestUntil) return Offer(false)
                digestUntil = now + 30_000
                pending.removeAll { it.priority == Priority.LOW }
                item = alert.copy(source = "digest", segments = Signatures.get(2), digest = true)
            }
        }
        val preempt = item.priority == Priority.URGENT && active?.priority?.let { it != Priority.URGENT } == true
        if (preempt) {
            if (resumeInterrupted) pending.add(active!!)
            active = null
            availableAt = now + separationMs.coerceIn(150,1500) // separation also applies to an interrupted alert
        }
        pending.add(item)
        if (pending.size > 20) {
            val drop = pending.filter { it.priority == Priority.LOW }.minByOrNull { it.createdAt }
                ?: pending.filter { it.priority != Priority.URGENT }.minByOrNull { it.createdAt }
                ?: pending.minBy { it.createdAt }
            pending.remove(drop)
        }
        return Offer(item in pending, preempt)
    }
    fun waitMillis(now:Long):Long? = if(active!=null || pending.isEmpty()) null else (availableAt-now).coerceAtLeast(0)
    fun next(now: Long): Alert? {
        if (active != null || now < availableAt) return null
        val next = pending.minWithOrNull(compareBy<Alert> { it.priority.ordinal }.thenBy { it.createdAt }) ?: return null
        pending.remove(next); active = next; return next
    }
    fun complete(now: Long) { active = null; availableAt = now + separationMs.coerceIn(150,1500) }
    fun clear(now: Long) { pending.clear(); active = null; availableAt = now + separationMs.coerceIn(150,1500) }
}
