package org.tactilealert.data
import org.tactilealert.core.haptics.*
enum class SummaryState { NONE, RUNNING, READY, UNAVAILABLE }
/** Foreground-only transient view; never written to Room, logs or saved state. */
data class Conversion(val id:Long,val ruleId:Long,val source:String,val sender:String,val original:String,val body:String,val encoding:Encoding,val timing:Timing,val segments:List<Segment>,val signatureCount:Int,val receivedAt:Long,val preparedAt:Long,val deliveryMs:Long?,val alertId:Long,val contentAlertId:Long?=null,val summary:String="",val summaryState:SummaryState=SummaryState.NONE,val autoSummary:Boolean=false)
