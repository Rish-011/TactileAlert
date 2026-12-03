package org.tactilealert.data
val MIGRATIONS=arrayOf(object:androidx.room.migration.Migration(1,2) {
  override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
   db.execSQL("ALTER TABLE Identity ADD COLUMN customSignature TEXT NOT NULL DEFAULT ''")
   db.execSQL("CREATE TABLE IF NOT EXISTS Pattern (name TEXT NOT NULL PRIMARY KEY, entries TEXT NOT NULL)")
  }
 },object:androidx.room.migration.Migration(2,3) {
  override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) { db.execSQL("ALTER TABLE Identity ADD COLUMN autoSummary INTEGER NOT NULL DEFAULT 0") }
 })
