package org.tactilealert.core.extract
import org.junit.Assert.*
import org.junit.Test
class ExtractionTest {
 @Test fun indianSamples() {
  val samples=listOf(
   "Your SBI OTP is 4821. Do not share it." to "4821", "HDFC verification code: 918273" to "918273",
   "One time password 123456 for Aadhaar" to "123456", "Use 872345 as your OTP for ICICI" to "872345",
   "Uber ride OTP 4821" to "4821", "Ola code 1298 for your ride" to "1298",
   "Amazon delivery OTP: 654321" to "654321", "Flipkart code 112233" to "112233",
   "Your verification is 12345678" to "12345678", "Do not share 778899 with anyone" to "778899",
   "Rs. 2,450.50 credited to A/c XX1234" to "2450.50", "INR 500 debited for UPI" to "500",
   "₹1,999 received from RAVI" to "1999", "SBI Rs 10.00 received" to "10.00",
   "UPI payment INR 1,00,000 credited" to "100000", "₹ 5.75 debited to VPA" to "5.75",
   "PNR 1234567890 confirmed" to "1234567890", "Train 12627 platform 4" to "12627 4",
   "Delivery PIN 4321" to "4321", "Recharge Rs.299 successful" to "299",
   "Use code 9999, debit INR 250" to "9999", "No digits in this message" to ""
  )
  samples.forEach { (text,expected)->assertEquals(text,expected,ContentExtractor.extract(Normalized("sample","",text,"msg")).digits) }
  val call=ContentExtractor.extract(Normalized("phone","+91 9876543210","Incoming call","call"));assertTrue(call.call);assertEquals("91 9876543210",call.digits)
  assertNull(ContentExtractor.extract(Normalized("sample","","OTP 1234567890","msg")).otp)
 }
 @Test fun rulesDenyNoiseAndThrottle() {
  val r=RuleEngine();val n=Normalized("bank","SBI","code 4321","msg")
  assertFalse(r.accepts(n,"own",false,true,false,0));assertFalse(r.accepts(n.copy(summary=true),"own",true,true,false,0))
  assertFalse(r.accepts(n,"own",true,true,true,0));assertFalse(r.accepts(n,"bank",true,true,false,0))
  repeat(6) { assertTrue(r.accepts(n,"own",true,true,false,it.toLong())) };assertFalse(r.accepts(n,"own",true,true,false,7));assertTrue(r.accepts(n,"own",true,true,false,60_000))
  assertTrue(r.accepts(n.copy(category="call",ongoing=true),"own",true,true,false,60_001))
 }
}
