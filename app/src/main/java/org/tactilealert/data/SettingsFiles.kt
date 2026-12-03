package org.tactilealert.data
import org.json.JSONObject
import org.tactilealert.core.haptics.*
object SettingsFiles {
 fun export(c:Config):String = JSONObject().put("version",1).put("alertGap",c.alertGap).put("theme",c.theme).put("scale",c.scale.toDouble()).put("unit",c.unit).put("intensity",c.intensity).put("encoding",c.encoding.name).put("ratio",c.ratio).put("gap",c.gap).put("symbol",c.symbol).put("cell",c.cell).put("word",c.word).put("custom",c.custom).put("customName",c.customName).toString(2)
 fun parse(raw:String):Map<String,Any> {
  require(raw.length<=65536);val j=JSONObject(raw);require(j.getInt("version")==1)
  val alertGap=j.optLong("alertGap",250);require(alertGap in 150..1500)
  val theme=j.getString("theme");require(theme in listOf("dark","light","system"))
  val scale=j.getDouble("scale").toFloat();require(scale in 1f..2f)
  val timing=Timing(j.getLong("unit"),j.getInt("intensity"),j.getInt("ratio"),j.getInt("gap"),j.getInt("symbol"),j.getInt("cell"),j.getInt("word"))
  val kind=Encoding.valueOf(j.getString("encoding"));val custom=j.getString("custom");val name=j.getString("customName");require(name.length<=60)
  CustomEncoder(custom.split(';').map { val pair=it.split(',');require(pair.size==2);Segment(pair[0].trim().toLong(),pair[1].trim().toLong(),255) })
  return mapOf("alertGap" to alertGap,"theme" to theme,"scale" to scale,"unit" to timing.unit,"intensity" to timing.intensity,"encoding" to kind.name,"ratio" to timing.longRatio,"gap" to timing.intra,"symbol" to timing.symbol,"cell" to timing.cell,"word" to timing.word,"custom" to custom,"customName" to name)
 }
}
