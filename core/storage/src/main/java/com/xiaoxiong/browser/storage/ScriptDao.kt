package com.xiaoxiong.browser.storage

import androidx.room.*

@Entity(tableName = "scripts")
data class ScriptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val astJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(tableName = "script_versions")
data class ScriptVersionEntity(@PrimaryKey(autoGenerate = true) val pid: Long = 0,
                               val scriptId: String, val version: Int, val astJson: String, val createdAt: Long)

@Entity(tableName = "windows")
data class WindowEntity(@PrimaryKey val id: String, val label: String,
                        val currentUrl: String, val currentHtml: String, val status: String,
                        val scriptId: String?, val lastRunAt: Long, val updatedAt: Long)

@Entity(tableName = "scheduled_tasks")
data class ScheduledTaskEntity(@PrimaryKey val id: String, val scriptId: String, val windowId: String?,
                               val intervalMs: Long, val enabled: Boolean, val nextRunAt: Long,
                               val lastRunAt: Long?, val createdAt: Long)

@Dao
interface ScriptDao {
    @Query("SELECT * FROM scripts WHERE deletedAt IS NULL ORDER BY updatedAt DESC") suspend fun list(): List<ScriptEntity>
    @Query("SELECT * FROM scripts WHERE id = :id AND deletedAt IS NULL") suspend fun get(id: String): ScriptEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(script: ScriptEntity)
    @Query("UPDATE scripts SET deletedAt = :ts WHERE id = :id") suspend fun softDelete(id: String, ts: Long = System.currentTimeMillis())
    @Query("SELECT * FROM script_versions WHERE scriptId = :scriptId ORDER BY version DESC") suspend fun listVersions(scriptId: String): List<ScriptVersionEntity>
    @Insert suspend fun insertVersion(v: ScriptVersionEntity)
}

@Dao
interface WindowDao {
    @Query("SELECT * FROM windows ORDER BY updatedAt DESC") suspend fun list(): List<WindowEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(w: WindowEntity)
    @Query("DELETE FROM windows WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface ScheduledTaskDao {
    @Query("SELECT * FROM scheduled_tasks WHERE enabled = 1 AND nextRunAt <= :now ORDER BY nextRunAt ASC") suspend fun listDue(now: Long): List<ScheduledTaskEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(t: ScheduledTaskEntity)
    @Update suspend fun update(t: ScheduledTaskEntity)
}
