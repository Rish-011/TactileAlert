package org.tactilealert.data
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import org.tactilealert.core.haptics.*
private val Context.store by preferencesDataStore("settings")
data class Config(val alertGap:Long=250,val unit:Long=90,val intensity:Int=8,val encoding:Encoding=Encoding.BRAILLE_SERIAL,val theme:String="dark",val scale:Float=1f,val ratio:Int=3,val gap:Int=1,val symbol:Int=3,val cell:Int=5,val word:Int=9,val calibrated:Boolean=false,val custom:String="90,180;270,450",val customName:String="",val listening:Boolean=false,val quiet:Boolean=false,val onboarded:Boolean=false,val history:Boolean=false,val resume:Boolean=false,val volumeReplay:Boolean=false,val sosPhone:String="",val sosText:String="",val sosLocation:Boolean=false,val soundWanted:Boolean=false,val thresholds:String="0.7,0.7,0.7,0.7,0.7,0.7",val soundMask:Int=63,val selfTestSaved:String="") {
    fun soundThresholds() = thresholds.split(',').map { it.toFloatOrNull()?.coerceIn(.1f,.99f)?:.7f }.let { if(it.size==6)it else List(6){.7f} }
    fun timing() = Timing(unit,intensity,ratio,gap,symbol,cell,word)
    fun customSegments() = runCatching { custom.split(';').map { val v=it.split(',');Segment(v[0].trim().toLong(),v[1].trim().toLong(),255) }.also { CustomEncoder(it) } }.getOrDefault(listOf(Segment(90,180,255)))
}
class Preferences(private val context:Context) {
    val flow=context.store.data.map { p -> Config(
        alertGap=(p[longPreferencesKey("alertGap")]?:250).coerceIn(150,1500),unit=p[longPreferencesKey("unit")]?:90, intensity=p[intPreferencesKey("intensity")]?:8,
        encoding=runCatching { Encoding.valueOf(p[stringPreferencesKey("encoding")]?:"BRAILLE_SERIAL") }.getOrDefault(Encoding.BRAILLE_SERIAL),
        theme=p[stringPreferencesKey("theme")]?:"dark",scale=p[floatPreferencesKey("scale")]?:1f,
        ratio=p[intPreferencesKey("ratio")]?:3,gap=p[intPreferencesKey("gap")]?:1,symbol=p[intPreferencesKey("symbol")]?:3,cell=p[intPreferencesKey("cell")]?:5,word=p[intPreferencesKey("word")]?:9,calibrated=p[booleanPreferencesKey("calibrated")]?:false,
        custom=p[stringPreferencesKey("custom")]?:"90,180;270,450",customName=p[stringPreferencesKey("customName")]?:"",
        listening=p[booleanPreferencesKey("listening")]?:false,quiet=p[booleanPreferencesKey("quiet")]?:false,
        onboarded=p[booleanPreferencesKey("onboarded")]?:false,history=p[booleanPreferencesKey("history")]?:false,
        resume=p[booleanPreferencesKey("resume")]?:false,volumeReplay=p[booleanPreferencesKey("volumeReplay")]?:false,
        sosPhone=p[stringPreferencesKey("sosPhone")]?:"",sosText=p[stringPreferencesKey("sosText")]?:"",sosLocation=p[booleanPreferencesKey("sosLocation")]?:false,soundWanted=p[booleanPreferencesKey("soundWanted")]?:false,thresholds=p[stringPreferencesKey("thresholds")]?:"0.7,0.7,0.7,0.7,0.7,0.7",soundMask=p[intPreferencesKey("soundMask")]?:63,selfTestSaved=p[stringPreferencesKey("selfTest")]?:"") }
    suspend fun put(key:String,value:Any) { context.store.edit { p -> when(value) {
        is Long -> p[longPreferencesKey(key)]=value; is Int -> p[intPreferencesKey(key)]=value;is Float -> p[floatPreferencesKey(key)]=value
        is Boolean -> p[booleanPreferencesKey(key)]=value;is String -> p[stringPreferencesKey(key)]=value
    } } }
}
