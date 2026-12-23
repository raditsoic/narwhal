package xyz.narwhal.shell.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_records",
    primaryKeys = ["plugin_id", "collection", "item_id"],
)
data class CachedRecordEntity(
    @ColumnInfo(name = "plugin_id") val pluginId: String,
    @ColumnInfo(name = "collection") val collection: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "actor") val actor: String,
    @ColumnInfo(name = "version") val version: Long,
    @ColumnInfo(name = "sync_state") val syncState: String, // "synced" | "pending" | "conflict"
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String? = null,
)

@Entity(tableName = "outbox_ops")
data class OutboxOpEntity(
    @PrimaryKey
    @ColumnInfo(name = "op_id") val opId: String,
    @ColumnInfo(name = "plugin_id") val pluginId: String,
    @ColumnInfo(name = "collection") val collection: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "op") val op: String, // "upsert" | "delete" | "plugin_op"
    @ColumnInfo(name = "action") val action: String? = null,
    @ColumnInfo(name = "actor") val actor: String = "human",
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
)

@Entity(
    tableName = "cached_widgets",
    primaryKeys = ["plugin_id", "widget_id"],
)
data class CachedWidgetEntity(
    @ColumnInfo(name = "plugin_id") val pluginId: String,
    @ColumnInfo(name = "widget_id") val widgetId: String,
    @ColumnInfo(name = "tab_id") val tabId: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "generated_at") val generatedAt: String,
)
