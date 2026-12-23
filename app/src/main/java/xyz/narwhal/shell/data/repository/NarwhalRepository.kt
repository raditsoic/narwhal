package xyz.narwhal.shell.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import xyz.narwhal.shell.data.local.CachedRecordEntity
import xyz.narwhal.shell.data.local.CachedWidgetEntity
import xyz.narwhal.shell.data.local.NarwhalDao
import xyz.narwhal.shell.data.local.OutboxOpEntity
import xyz.narwhal.shell.data.model.NarwhalJson
import xyz.narwhal.shell.data.model.OfflineSeed
import xyz.narwhal.shell.data.model.SduiAction
import xyz.narwhal.shell.data.model.SduiBadge
import xyz.narwhal.shell.data.model.SduiNode
import xyz.narwhal.shell.data.model.SduiPayload
import xyz.narwhal.shell.data.model.SyncOpDto
import xyz.narwhal.shell.data.model.SyncRequest
import xyz.narwhal.shell.data.model.TabConfig
import xyz.narwhal.shell.data.model.ThemeConfig
import xyz.narwhal.shell.data.remote.HubApiClient
import java.time.Instant
import java.util.UUID

data class BootstrapSyncResult(
    val activeTheme: ThemeConfig? = null,
    val themes: List<ThemeConfig> = emptyList(),
    val tabs: List<TabConfig> = OfflineSeed.defaultTabs(),
    val widgets: List<SduiPayload> = emptyList(),
    val fromCache: Boolean = false,
    val errorMessage: String? = null,
)

class NarwhalRepository(
    private val dao: NarwhalDao,
    private val api: HubApiClient,
    private val clientId: String = "android_shell_primary",
) {
    fun observeCachedWidgets(): Flow<List<SduiPayload>> =
        dao.observeWidgets().map { entities ->
            entities.mapNotNull { entity ->
                runCatching { NarwhalJson.decodeFromString<SduiPayload>(entity.payloadJson) }.getOrNull()
            }
        }

    fun observePendingOutboxCount(): Flow<Int> = dao.observePendingOutboxCount()

    suspend fun ensureLocalSeed() {
        if (dao.getAllWidgets().isEmpty()) {
            cacheWidgets(OfflineSeed.defaultTodayWidgets())
        }
    }

    suspend fun bootstrapAndSync(): BootstrapSyncResult {
        ensureLocalSeed()
        return try {
            // Flush any pending offline mutations first
            flushOutbox()
            val bootstrap = api.fetchBootstrap()
            cacheWidgets(bootstrap.widgets)
            BootstrapSyncResult(
                activeTheme = bootstrap.activeTheme,
                themes = bootstrap.themes,
                tabs = bootstrap.tabs,
                widgets = bootstrap.widgets,
                fromCache = false,
                errorMessage = null,
            )
        } catch (ex: Exception) {
            val cached = dao.getAllWidgets().mapNotNull {
                runCatching { NarwhalJson.decodeFromString<SduiPayload>(it.payloadJson) }.getOrNull()
            }
            BootstrapSyncResult(
                tabs = OfflineSeed.defaultTabs(),
                widgets = cached.ifEmpty { OfflineSeed.defaultTodayWidgets() },
                fromCache = true,
                errorMessage = ex.message ?: "Hub unreachable (offline cache active)",
            )
        }
    }

    suspend fun dispatchPluginOp(action: SduiAction, extraText: String? = null): Result<Unit> {
        val pluginId = action.pluginId ?: return Result.failure(IllegalArgumentException("Missing plugin_id"))
        val opName = action.op ?: return Result.failure(IllegalArgumentException("Missing op"))
        val collection = action.params["collection"]?.jsonPrimitive?.content ?: "items"
        val itemId = action.params["item_id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString()
        val nowIso = Instant.now().toString()

        val payloadObj: JsonObject = buildJsonObject {
            action.params.forEach { (k, v) ->
                if (k != "collection" && k != "item_id") {
                    put(k, v)
                }
            }
            if (!extraText.isNullOrBlank()) {
                put("text", extraText)
            }
        }

        // 1. Optimistically update cached widget tree locally
        applyOptimisticToggle(pluginId, itemId, action.params["checked"]?.jsonPrimitive?.booleanOrNull)

        // 2. Persist mutation to Room outbox
        val outboxOp = OutboxOpEntity(
            opId = "op_${UUID.randomUUID()}",
            pluginId = pluginId,
            collection = collection,
            itemId = itemId,
            op = "plugin_op",
            action = opName,
            actor = "human",
            payloadJson = NarwhalJson.encodeToString(payloadObj),
            createdAt = nowIso,
        )
        dao.enqueueOutboxOp(outboxOp)

        // 3. Best-effort immediate sync to Hub
        return runCatching { flushOutbox() }
    }

    suspend fun flushOutbox() {
        val pending = dao.getPendingOutboxOps()
        val sinceVersion = dao.latestRecordVersion() ?: 0L
        if (pending.isEmpty()) return

        val request = SyncRequest(
            clientId = clientId,
            sinceVersion = sinceVersion,
            ops = pending.map { entity ->
                SyncOpDto(
                    opId = entity.opId,
                    pluginId = entity.pluginId,
                    collection = entity.collection,
                    itemId = entity.itemId,
                    op = entity.op,
                    action = entity.action,
                    actor = entity.actor,
                    payload = NarwhalJson.decodeFromString(entity.payloadJson),
                    createdAt = entity.createdAt,
                )
            },
        )

        val response = api.sync(request)
        if (response.appliedOpIds.isNotEmpty()) {
            dao.deleteOutboxOps(response.appliedOpIds)
        }
        if (response.records.isNotEmpty()) {
            dao.upsertRecords(
                response.records.map { rec ->
                    CachedRecordEntity(
                        pluginId = rec.pluginId,
                        collection = rec.collection,
                        itemId = rec.itemId,
                        payloadJson = NarwhalJson.encodeToString(rec.payload),
                        actor = rec.actor,
                        version = rec.version,
                        syncState = "synced",
                        updatedAt = rec.updatedAt,
                        deletedAt = rec.deletedAt,
                    )
                },
            )
        }
        if (response.widgets.isNotEmpty()) {
            cacheWidgets(response.widgets)
        }
    }

    private suspend fun cacheWidgets(widgets: List<SduiPayload>) {
        dao.upsertWidgets(
            widgets.map { w ->
                CachedWidgetEntity(
                    pluginId = w.pluginId,
                    widgetId = w.widgetId,
                    tabId = w.tabId,
                    sortOrder = w.order,
                    payloadJson = NarwhalJson.encodeToString(w),
                    generatedAt = w.generatedAt,
                )
            },
        )
    }

    private suspend fun applyOptimisticToggle(pluginId: String, itemId: String, nextChecked: Boolean?) {
        if (nextChecked == null) return
        val existing = dao.getAllWidgets().mapNotNull {
            runCatching { NarwhalJson.decodeFromString<SduiPayload>(it.payloadJson) }.getOrNull()
        }
        val updated = existing.map { widget ->
            if (widget.pluginId != pluginId) {
                widget
            } else {
                val toggledRoot = toggleChecklistInNode(widget.root, itemId, nextChecked)
                val updatedRoot = recomputeSectionBadge(widget.widgetId, toggledRoot)
                widget.copy(root = updatedRoot)
            }
        }
        cacheWidgets(updated)
    }

    private fun toggleChecklistInNode(node: SduiNode, itemId: String, nextChecked: Boolean): SduiNode =
        when (node) {
            is SduiNode.Section -> node.copy(children = node.children.map { toggleChecklistInNode(it, itemId, nextChecked) })
            is SduiNode.Card -> node.copy(children = node.children.map { toggleChecklistInNode(it, itemId, nextChecked) })
            is SduiNode.Column -> node.copy(children = node.children.map { toggleChecklistInNode(it, itemId, nextChecked) })
            is SduiNode.Row -> node.copy(children = node.children.map { toggleChecklistInNode(it, itemId, nextChecked) })
            is SduiNode.ListBlock -> node.copy(items = node.items.map { toggleChecklistInNode(it, itemId, nextChecked) })
            is SduiNode.ChecklistItem -> {
                if (node.id != itemId) {
                    node
                } else {
                    val updatedAction = node.action?.let { act ->
                        act.copy(
                            params = buildJsonObject {
                                act.params.forEach { (k, v) ->
                                    if (k == "checked") put("checked", !nextChecked) else put(k, v)
                                }
                            },
                        )
                    }
                    node.copy(checked = nextChecked, action = updatedAction)
                }
            }
            else -> node
        }

    private fun recomputeSectionBadge(widgetId: String, root: SduiNode): SduiNode {
        if (root !is SduiNode.Section) return root
        val allChecks = collectChecklistItems(root)
        return when (widgetId) {
            "habit_bar" -> {
                val done = allChecks.count { it.checked }
                val total = allChecks.size
                root.copy(
                    badge = SduiBadge(
                        label = "$done/$total done",
                        tone = if (done == total && total > 0) "success" else "muted",
                    ),
                )
            }
            "actionable_brief" -> {
                val open = allChecks.count { !it.checked }
                root.copy(
                    badge = SduiBadge(
                        label = "$open due",
                        tone = if (open > 0) "accent" else "success",
                    ),
                )
            }
            else -> root
        }
    }

    private fun collectChecklistItems(node: SduiNode): List<SduiNode.ChecklistItem> = when (node) {
        is SduiNode.ChecklistItem -> listOf(node)
        is SduiNode.Section -> node.children.flatMap { collectChecklistItems(it) }
        is SduiNode.Card -> node.children.flatMap { collectChecklistItems(it) }
        is SduiNode.Column -> node.children.flatMap { collectChecklistItems(it) }
        is SduiNode.Row -> node.children.flatMap { collectChecklistItems(it) }
        is SduiNode.ListBlock -> node.items.flatMap { collectChecklistItems(it) }
        else -> emptyList()
    }
}
