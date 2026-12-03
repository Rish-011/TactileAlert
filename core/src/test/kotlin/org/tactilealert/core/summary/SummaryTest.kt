package org.tactilealert.core.summary
import org.junit.Assert.*
import org.junit.Test
class SummaryTest {
 @Test fun tokenizationKeepsBoundariesAndWordPieces() {
  val t=WordPiece(listOf("[PAD]","[UNK]","[CLS]","[SEP]","hello","world","##s","!","cafe"))
  assertArrayEquals(longArrayOf(2,4,5,6,7,8,3),t.encode("HELLO worlds! Café"))
  assertArrayEquals(longArrayOf(2,1,3),t.encode("unknown"))
  val long=t.encode("hello ".repeat(400));assertEquals(256,long.size);assertEquals(3L,long.last())
 }
 @Test fun extractionNeverInventsWordingAndIsBounded() {
  val s=listOf("The meeting is at 5 pm.","We will meet in room 12.","Nice weather today.")
  val result=MessageSummary.select(s,listOf(floatArrayOf(1f,0f),floatArrayOf(.9f,.1f),floatArrayOf(0f,1f)))
  assertTrue(result in s.take(2));assertTrue(s.any { it.contains(result) })
  val parts=MessageSummary.sentences("Please read this carefully.\n"+"Word ".repeat(1500));assertTrue(parts.size<=32);assertTrue(parts.all { it.length<=240 })
  assertEquals("Meet at",MessageSummary.compact("Meet at 5pm tomorrow",8))
 }
 @Test fun unsupportedLanguagesAreNotSilentlySummarized() {
  assertTrue(MessageSummary.supported("Payment of ₹400 received."));assertFalse(MessageSummary.supported("नमस्ते hello"))
 }
}
