package org.tactilealert.data
import androidx.room.*
import kotlinx.coroutines.flow.Flow
@Entity data class Identity(@PrimaryKey(autoGenerate=true) val id:Long=0,val packageName:String,val name:String,val sender:String="",val priority:String="NORMAL",val mode:String="DIGITS_ONLY",val signature:Int=0,val encoding:String="GLOBAL",val intensity:Int=0,val unit:Long=0,val limit:Int=12,val enabled:Boolean=true,@ColumnInfo(defaultValue="''") val customSignature:String="",@ColumnInfo(defaultValue="0") val autoSummary:Boolean=false)
@Entity data class Pattern(@PrimaryKey val name:String,val entries:String)
@Entity data class Accuracy(@PrimaryKey val item:String,val correct:Int=0,val attempts:Int=0)
@Entity data class HistoryEntry(@PrimaryKey(autoGenerate=true) val id:Long=0,val encrypted:ByteArray)
@Entity data class Reminder(@PrimaryKey(autoGenerate=true) val id:Long=0,val label:String,val hour:Int,val minute:Int,val enabled:Boolean=true)
@Dao interface AppDao {
 @Query("SELECT * FROM Pattern ORDER BY name") fun patterns():Flow<List<Pattern>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun savePattern(pattern:Pattern)
 @Query("SELECT * FROM Identity ORDER BY name") fun identities():Flow<List<Identity>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveIdentity(identity:Identity):Long
 @Query("DELETE FROM Identity WHERE id=:id") suspend fun deleteIdentity(id:Long)
 @Query("SELECT * FROM Accuracy ORDER BY item") fun accuracy():Flow<List<Accuracy>>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveAccuracy(item:Accuracy)
 @Query("SELECT * FROM Accuracy WHERE item=:item") suspend fun accuracyFor(item:String):Accuracy?
 @Query("SELECT * FROM HistoryEntry ORDER BY id DESC LIMIT 200") fun history():Flow<List<HistoryEntry>>
 @Insert suspend fun addHistory(entry:HistoryEntry)
 @Query("DELETE FROM HistoryEntry") suspend fun clearHistory()
 @Query("DELETE FROM HistoryEntry WHERE id NOT IN (SELECT id FROM HistoryEntry ORDER BY id DESC LIMIT 200)") suspend fun trimHistory()
 @Query("SELECT * FROM Reminder ORDER BY hour, minute") fun reminders():Flow<List<Reminder>>
 @Query("SELECT * FROM Reminder WHERE enabled=1") suspend fun enabledReminders():List<Reminder>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveReminder(reminder:Reminder):Long
 @Query("DELETE FROM Reminder WHERE id=:id") suspend fun deleteReminder(id:Long)
}
@Database(entities=[Identity::class,Accuracy::class,HistoryEntry::class,Reminder::class,Pattern::class],version=3,exportSchema=true)
abstract class AppDatabase:RoomDatabase() { abstract fun dao():AppDao }
