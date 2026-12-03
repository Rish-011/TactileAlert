package org.tactilealert.core.haptics
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow
class HapticsTest {
    private val t = Timing(90,10)
    @Test fun unicodeTable() {
        val expected = listOf(1,3,9,25,17,11,27,19,10,26,5,7,13,29,21,15,31,23,14,30,37,39,58,45,61,53)
        EnglishBraille.letters.values.zip(expected).forEach { (c,n) -> assertEquals(0x2800+n,c.unicode.code); assertEquals(c.unicode.code,0x2800+c.dots.sumOf { 1 shl(it-1) }) }
        assertEquals(0x283c,EnglishBraille.number.unicode.code)
        "1234567890".forEachIndexed { i,d -> assertEquals(EnglishBraille.letters.getValue('a'+i), EnglishBraille.digits[d]) }
        assertEquals(5,EnglishBraille.translate("4821").size)
        assertEquals(1,EnglishBraille.translate("4821").count { it==EnglishBraille.number })
        assertTrue(EnglishBraille.translate("🙂").isEmpty())
    }
    @Test fun serialGoldenA() {
        assertEquals(listOf(Segment(270,90,255),Segment(90,90,255),Segment(0,180,0),Segment(0,180,0),Segment(0,180,0),Segment(0,180,0),Segment(0,540,0)), BrailleEncoder().encode("a",t))
        assertEquals(35, BrailleEncoder().encode("4821",t).size)
        assertNotEquals(BrailleEncoder().encode("o",t),BrailleEncoder().encode("k",t))
        assertEquals(BrailleEncoder().encode("sos",t),BrailleEncoder().encode("SOS",t))
    }
    @Test fun columnsGolden() {
        assertEquals(listOf(Segment(90,270,255),Segment(0,360,0),Segment(0,540,0)),BrailleEncoder(true).encode("a",t))
        assertEquals(listOf(Segment(90,90,255),Segment(90,270,255),Segment(0,360,0),Segment(0,540,0)),BrailleEncoder(true).encode("c",t))
    }
    @Test fun morseGolden() {
        assertEquals(listOf(Segment(90,90,255),Segment(270,270,255)),MorseEncoder.encode("a",t))
        assertEquals(listOf(270L,270,270,270,90,270),MorseEncoder.encode("ok",t).map { it.onMs })
        assertEquals(listOf(90L,90,90,270,270,270,90,90,90),MorseEncoder.encode("SOS",t).map { it.onMs })
        assertEquals(20,MorseEncoder.encode("4821",t).size)
        assertEquals(630L,MorseEncoder.encode("e e",t).first().offMs)
    }
    @Test fun countAndCustomGolden() {
        assertEquals(15,CountEncoder.encode("4821",t).size)
        assertEquals(listOf(Segment(270,1200,255),Segment(90,600,255)),CountEncoder.encode("0 1",t))
        assertTrue(CountEncoder.encode("ok",t).isEmpty())
        val custom=listOf(Segment(100,200,20));assertEquals(listOf(Segment(100,200,255)),CustomEncoder(custom).encode("4821",t))
    }
    @Test fun waveformHasLeadingDelayAndSilentSlots() {
        val w=waveform(listOf(Segment(90,90,255),Segment(0,180,0),Segment(90,90,255)),true)
        assertArrayEquals(longArrayOf(0,90,90,180,90,90),w.timings)
        assertArrayEquals(intArrayOf(0,255,0,0,255,0),w.amplitudes)
    }
    private fun alert(id:Long,p:Priority=Priority.NORMAL) = Alert(id,"app","$id",p,Signatures.get(0),id)
    @Test fun queuePreemptionAndSpacing() {
        val q=HapticQueue(true);q.offer(alert(1),0);assertEquals(1L,q.next(0)?.id)
        assertTrue(q.offer(alert(2,Priority.URGENT),100).preempt);assertNull(q.next(1599));assertEquals(2L,q.next(1600)?.id)
        q.complete(2000);assertNull(q.next(3499));assertEquals(1L,q.next(3500)?.id)
    }
    @Test fun fastQueueHasNoInitialDelayAndOnlyConfiguredSeparation() {
        val q=HapticQueue(separationMs=250)
        q.offer(alert(1),100);assertEquals(0L,q.waitMillis(100));assertEquals(1L,q.next(100)?.id)
        q.offer(alert(2),110);assertNull(q.waitMillis(110));q.complete(200)
        assertEquals(250L,q.waitMillis(200));assertNull(q.next(449));assertEquals(2L,q.next(450)?.id)
        assertTrue(q.offer(alert(3,Priority.URGENT),500).preempt);assertNull(q.next(749));assertEquals(3L,q.next(750)?.id)
    }
    @Test fun queueDedupeDigestOverflow() {
        val q=HapticQueue();assertTrue(q.offer(alert(1),0).accepted);assertFalse(q.offer(alert(1),19999).accepted);assertTrue(q.offer(alert(1),20000).accepted)
        val low=HapticQueue();(1L..4L).forEach { low.offer(alert(it,Priority.LOW),it) };assertEquals(1,low.size);assertTrue(low.next(5)!!.digest)
        val full=HapticQueue();full.offer(alert(0,Priority.LOW),0);(1L..20L).forEach { full.offer(alert(it),it) };assertEquals(20,full.size);assertEquals(1L,full.next(21)?.id)
    }
    @Test fun lowBurstProducesOneDigestEvenAfterPlayback() {
        val q=HapticQueue();(1L..4L).forEach { q.offer(alert(it,Priority.LOW),it) }
        assertTrue(q.next(5)!!.digest);q.complete(100)
        assertFalse(q.offer(alert(5,Priority.LOW),2000).accepted);assertNull(q.next(2000))
        assertTrue(q.offer(alert(6,Priority.LOW),31_000).accepted)
    }
    @Test fun signaturesDistinctAndShort() { assertEquals(8,Signatures.names.indices.map { Signatures.get(it) }.toSet().size);Signatures.names.indices.forEach { assertTrue(Signatures.get(it).sumOf { s->s.onMs+s.offMs } < 1500) } }
    @Test fun contrastAtLeastSeven() {
        fun luminance(c:Long):Double = listOf(16,8,0).map { ((c shr it) and 255)/255.0 }.map { if(it <= .04045) it/12.92 else ((it+.055)/1.055).pow(2.4) }.let { it[0]*.2126+it[1]*.7152+it[2]*.0722 }
        ThemeTokens.pairs.forEach { (a,b)->val x=luminance(a);val y=luminance(b);assertTrue((maxOf(x,y)+.05)/(minOf(x,y)+.05)>=7) }
    }
    @Test fun calibrationCompletesWithThreeTrialsPerRatio() {
        val c=Calibration(kotlin.random.Random(42));var count=0
        while(c.stage!=Calibration.Stage.DONE && count++<60) { c.stimulus();c.respond(if(c.stage==Calibration.Stage.DETECT) 1 else c.answer) }
        assertEquals(Calibration.Stage.DONE,c.stage);assertTrue(c.recommendation().unit>=40)
    }
}
