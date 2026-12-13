package com.xiaoxiong.browser.storage

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.serialization.Serializable

/**
 * 脚本主表。一条记录代表一个脚本的当前"活版本"。
 * 所有 JSON 字段都用 String 存储，避免 Room 对复杂嵌套对象的序列化限制。
 */
@Entity(tableName = "scripts")
data class ScriptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    /** ScriptAst.toJson() 结果。 */
    val astJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

/** 历史版本表，用于回滚、对比。 */
@Entity(tableName = "script_versions")
data class ScriptVersionEntity(
    @PrimaryKey(autoGenerate = true) val pid: Long = 0,
    val scriptId: String,
    val version: Int,
    val astJson: String,
    val createdAt: Long,
)

@Dao
interface ScriptDao {
    @Query("SELECT * FROM scripts WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun list(): List<ScriptEntity>

    @Query("SELECT * FROM scripts WHERE id = :id AND deletedAt IS NULL")
    suspend fun get(id: String): ScriptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(script: ScriptEntity)

    @Query("UPDATE scripts SET deletedAt = :ts WHERE id = :id")
    suspend fun softDelete(id: String, ts: Long = System.currentTimeMillis())

    @Delete
    suspend fun hardDelete(script: ScriptEntity)

    @Query("SELECT * FROM script_versions WHERE scriptId = :scriptId ORDER BY version DESC")
    suspend fun listVersions(scriptId: String): List<ScriptVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(v: ScriptVersionEntity)
}

/** 窗口状态，串行引擎用到。 */
@Entity(tableName = "windows")
data class WindowEntity(
    @PrimaryKey val id: String,
    val label: String,
    val currentUrl: String,
    val currentHtml: String,
    val cookieJarSnapshot: String,
    val scriptId: String?,
    val status: String,
    val lastRunAt: Long,
    val updatedAt: Long,
)

@Dao
interface WindowDao {
    @Query("SELECT * FROM windows ORDER BY updatedAt DESC")
    suspend fun list(): List<WindowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(w: WindowEntity)

    @Query("DELETE FROM windows WHERE id = :id")
    suspend fun delete(id: String)
}

/** 定时任务，给后台引擎复用。 */
@Entity(tableName = "scheduled_tasks")
data class ScheduledTaskEntity(
    @PrimaryKey val id: String,
    val scriptId: String,
    val windowId: String?,
    /** Cron 或 interval 表达式；interval 毫秒数放 firstRunAt。 */
    val intervalMs: Long,
    val enabled: Boolean,
    val nextRunAt: Long,
    val lastRunAt: Long?,
    val createdAt: Long,
)

@Dao
interface ScheduledTaskDao {
    @Query("SELECT * FROM scheduled_tasks WHERE enabled = 1 ORDER BY nextRunAt ASC")
    suspend fun listDue(now: Long): List<ScheduledTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(t: ScheduledTaskEntity)

    @Update
    suspend fun update(t: ScheduledTaskEntity)
}
