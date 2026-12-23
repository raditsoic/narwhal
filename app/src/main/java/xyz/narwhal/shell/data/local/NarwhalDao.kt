package xyz.narwhal.shell.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NarwhalDao {
    // Cached Widgets
    @Query("SELECT * FROM cached_widgets ORDER BY sort_order ASC, widget_id ASC")
    fun observeWidgets(): Flow<List<CachedWidgetEntity>>

    @Query("SELECT * FROM cached_widgets ORDER BY sort_order ASC, widget_id ASC")
    suspend fun getAllWidgets(): List<CachedWidgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidgets(widgets: List<CachedWidgetEntity>)

    // Cached Records
    @Query("SELECT * FROM cached_records WHERE plugin_id = :pluginId AND collection = :collection")
    suspend fun getRecords(pluginId: String, collection: String): List<CachedRecordEntity>

    @Query("SELECT MAX(version) FROM cached_records")
    suspend fun latestRecordVersion(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<CachedRecordEntity>)

    // Outbox Ops
    @Query("SELECT * FROM outbox_ops ORDER BY created_at ASC")
    suspend fun getPendingOutboxOps(): List<OutboxOpEntity>

    @Query("SELECT COUNT(*) FROM outbox_ops")
    fun observePendingOutboxCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOutboxOp(op: OutboxOpEntity)

    @Query("DELETE FROM outbox_ops WHERE op_id IN (:opIds)")
    suspend fun deleteOutboxOps(opIds: List<String>)
}
