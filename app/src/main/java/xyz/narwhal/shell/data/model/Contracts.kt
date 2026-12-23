package xyz.narwhal.shell.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

val NarwhalJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}

@Serializable
data class ThemeLayout(
    val mode: String = "stream",
    val columns: Int = 1,
    val density: String = "comfortable",
    @SerialName("dock_slots") val dockSlots: List<String> = listOf("today", "read", "spend"),
)

@Serializable
data class ThemeTokens(
    val bg: String,
    val surface: String,
    val divider: String,
    val ctrl: String,
    val ink: String,
    val muted: String,
    val accent: String,
    @SerialName("accent_text") val accentText: String,
    val tusk: String,
    @SerialName("tusk_text") val tuskText: String,
    @SerialName("radius_card_dp") val radiusCardDp: Int = 4,
    @SerialName("radius_control_dp") val radiusControlDp: Int = 4,
    @SerialName("font_mono") val fontMono: String = "IBM Plex Mono",
    @SerialName("font_sans") val fontSans: String = "IBM Plex Sans",
)

@Serializable
data class SemanticTokens(
    val success: String = "#34D399",
    val warning: String = "#FBBF24",
    val alert: String = "#F87171",
    @SerialName("on_light_tag_ink") val onLightTagInk: String = "#0F1B2D",
)

@Serializable
data class ThemeConfig(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    val id: String,
    val name: String,
    val mode: String, // "dark" | "light"
    val layout: ThemeLayout = ThemeLayout(),
    val tokens: ThemeTokens,
    val semantic: SemanticTokens = SemanticTokens(),
)

@Serializable
data class TabConfig(
    val id: String,
    val label: String,
    val icon: String,
    val order: Int,
    @SerialName("badge_count") val badgeCount: Int? = null,
)

@Serializable
data class SduiBadge(
    val label: String,
    val tone: String = "default",
)

@Serializable
data class SduiAction(
    val kind: String, // "plugin_op" | "open_url" | "open_detail" | "prefill_capture"
    @SerialName("plugin_id") val pluginId: String? = null,
    val op: String? = null,
    val params: JsonObject = buildJsonObject {},
    @SerialName("optimistic_hide") val optimisticHide: Boolean = false,
    val url: String? = null,
    @SerialName("widget_id") val widgetId: String? = null,
    val prefix: String? = null,
)

@Serializable
sealed class SduiNode {
    @Serializable
    @SerialName("card")
    data class Card(
        val variant: String? = null,
        val title: String? = null,
        val badge: SduiBadge? = null,
        val children: List<SduiNode> = emptyList(),
    ) : SduiNode()

    @Serializable
    @SerialName("section")
    data class Section(
        val title: String,
        val badge: SduiBadge? = null,
        val children: List<SduiNode> = emptyList(),
    ) : SduiNode()

    @Serializable
    @SerialName("column")
    data class Column(
        @SerialName("spacing_dp") val spacingDp: Int? = null,
        val children: List<SduiNode> = emptyList(),
    ) : SduiNode()

    @Serializable
    @SerialName("row")
    data class Row(
        @SerialName("spacing_dp") val spacingDp: Int? = null,
        val wrap: Boolean = false,
        val children: List<SduiNode> = emptyList(),
    ) : SduiNode()

    @Serializable
    @SerialName("text")
    data class Text(
        val value: String,
        val style: String? = null,
        val tone: String = "default",
    ) : SduiNode()

    @Serializable
    @SerialName("metric")
    data class Metric(
        val label: String,
        val value: String,
        val delta: String? = null,
        val tone: String = "default",
    ) : SduiNode()

    @Serializable
    @SerialName("badge")
    data class Badge(
        val label: String,
        val tone: String = "default",
    ) : SduiNode()

    @Serializable
    @SerialName("list")
    data class ListBlock(
        val density: String? = null,
        val items: List<SduiNode> = emptyList(),
    ) : SduiNode()

    @Serializable
    @SerialName("checklist_item")
    data class ChecklistItem(
        val id: String,
        val label: String,
        val meta: String? = null,
        val checked: Boolean = false,
        val variant: String? = null,
        val action: SduiAction? = null,
    ) : SduiNode()

    @Serializable
    @SerialName("button")
    data class Button(
        val label: String,
        val style: String? = null,
        val tone: String = "default",
        val action: SduiAction,
    ) : SduiNode()

    @Serializable
    @SerialName("input")
    data class Input(
        val id: String,
        val placeholder: String,
        @SerialName("submit_label") val submitLabel: String? = null,
        val action: SduiAction,
    ) : SduiNode()

    @Serializable
    @SerialName("ascii_block")
    data class AsciiBlock(
        val lines: List<String> = emptyList(),
        val tone: String = "accent",
    ) : SduiNode()

    @Serializable
    @SerialName("html_embed")
    data class HtmlEmbed(
        val html: String,
        @SerialName("height_dp") val heightDp: Int? = null,
    ) : SduiNode()
}

@Serializable
data class SduiPayload(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    @SerialName("plugin_id") val pluginId: String,
    @SerialName("widget_id") val widgetId: String,
    @SerialName("tab_id") val tabId: String = "today",
    val order: Int = 0,
    @SerialName("generated_at") val generatedAt: String,
    val root: SduiNode,
)

@Serializable
data class StorageRecordDto(
    @SerialName("plugin_id") val pluginId: String,
    val collection: String,
    @SerialName("item_id") val itemId: String,
    val payload: JsonObject,
    val actor: String,
    val version: Long,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null,
)

@Serializable
data class SyncOpDto(
    @SerialName("op_id") val opId: String,
    @SerialName("plugin_id") val pluginId: String,
    val collection: String,
    @SerialName("item_id") val itemId: String,
    val op: String, // "upsert" | "delete" | "plugin_op"
    val action: String? = null,
    val actor: String = "human",
    val payload: JsonObject,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class SyncRequest(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    @SerialName("client_id") val clientId: String,
    @SerialName("since_version") val sinceVersion: Long? = null,
    val ops: List<SyncOpDto> = emptyList(),
)

@Serializable
data class SyncResponse(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    @SerialName("server_time") val serverTime: String,
    @SerialName("applied_op_ids") val appliedOpIds: List<String> = emptyList(),
    @SerialName("latest_version") val latestVersion: Long = 0,
    val records: List<StorageRecordDto> = emptyList(),
    val widgets: List<SduiPayload> = emptyList(),
)

@Serializable
data class BootstrapResponse(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    @SerialName("server_time") val serverTime: String,
    @SerialName("active_theme") val activeTheme: ThemeConfig,
    val themes: List<ThemeConfig>,
    val tabs: List<TabConfig>,
    val widgets: List<SduiPayload>,
)

object OfflineSeed {
    fun defaultTabs(): List<TabConfig> = listOf(
        TabConfig(id = "today", label = "today", icon = "today", order = 0, badgeCount = 2),
        TabConfig(id = "read", label = "read", icon = "read", order = 1, badgeCount = 3),
        TabConfig(id = "spend", label = "spend", icon = "spend", order = 2, badgeCount = null),
    )

    fun defaultTodayWidgets(): List<SduiPayload> = listOf(
        SduiPayload(
            pluginId = "commute_checker",
            widgetId = "commute_card",
            tabId = "today",
            order = 0,
            generatedAt = "2026-12-23T07:15:00Z",
            root = SduiNode.Section(
                title = "01 // commute",
                badge = SduiBadge(label = "leave now / bring rain gear", tone = "warning"),
                children = listOf(
                    SduiNode.Row(
                        spacingDp = 16,
                        children = listOf(
                            SduiNode.AsciiBlock(
                                lines = listOf(
                                    "   .--.   ",
                                    " .-(  ).  ",
                                    "(___.__)  ",
                                    " ' ' ' '  ",
                                ),
                                tone = "accent",
                            ),
                            SduiNode.Column(
                                spacingDp = 4,
                                children = listOf(
                                    SduiNode.Metric(
                                        label = "eta // office",
                                        value = "28m",
                                        delta = "+6m rain",
                                        tone = "tusk",
                                    ),
                                    SduiNode.Text(
                                        value = "24°C light rain · 78% precip · Jl. Sudirman",
                                        style = "mono_meta",
                                        tone = "muted",
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ),
        SduiPayload(
            pluginId = "personal_ops",
            widgetId = "actionable_brief",
            tabId = "today",
            order = 1,
            generatedAt = "2026-12-23T07:15:00Z",
            root = SduiNode.Section(
                title = "02 // actionable brief",
                badge = SduiBadge(label = "2 due", tone = "accent"),
                children = listOf(
                    SduiNode.Row(
                        spacingDp = 8,
                        wrap = true,
                        children = listOf(
                            SduiNode.Badge(label = "09:30 design sync", tone = "tusk"),
                            SduiNode.Badge(label = "14:00 rust hub review", tone = "default"),
                            SduiNode.Badge(label = "invoice due 17:00", tone = "alert"),
                        ),
                    ),
                    SduiNode.ListBlock(
                        density = "compact",
                        items = listOf(
                            SduiNode.ChecklistItem(
                                id = "pri_1",
                                label = "Ship narwhal Phase 1 Rust hub + Android shell",
                                meta = "P1 · today",
                                checked = false,
                                action = SduiAction(
                                    kind = "plugin_op",
                                    pluginId = "personal_ops",
                                    op = "toggle_priority",
                                    params = buildJsonObject {
                                        put("collection", "priorities")
                                        put("item_id", "pri_1")
                                        put("checked", true)
                                    },
                                ),
                            ),
                            SduiNode.ChecklistItem(
                                id = "pri_2",
                                label = "Verify Polar Night & Iceberg contrast on OLED",
                                meta = "P2 · 15m",
                                checked = false,
                                action = SduiAction(
                                    kind = "plugin_op",
                                    pluginId = "personal_ops",
                                    op = "toggle_priority",
                                    params = buildJsonObject {
                                        put("collection", "priorities")
                                        put("item_id", "pri_2")
                                        put("checked", true)
                                    },
                                ),
                            ),
                            SduiNode.ChecklistItem(
                                id = "pri_3",
                                label = "Pay fiber internet invoice before 17:00",
                                meta = "due today",
                                checked = true,
                                action = SduiAction(
                                    kind = "plugin_op",
                                    pluginId = "personal_ops",
                                    op = "toggle_priority",
                                    params = buildJsonObject {
                                        put("collection", "priorities")
                                        put("item_id", "pri_3")
                                        put("checked", false)
                                    },
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ),
        SduiPayload(
            pluginId = "minimal_habits",
            widgetId = "habit_bar",
            tabId = "today",
            order = 2,
            generatedAt = "2026-12-23T07:15:00Z",
            root = SduiNode.Section(
                title = "03 // floor habits (2m)",
                badge = SduiBadge(label = "1/4 done", tone = "muted"),
                children = listOf(
                    SduiNode.Row(
                        spacingDp = 8,
                        wrap = true,
                        children = listOf(
                            habitChip("hab_water", "water", true),
                            habitChip("hab_stretch", "stretch", false),
                            habitChip("hab_read", "read 2p", false),
                            habitChip("hab_walk", "walk", false),
                        ),
                    ),
                ),
            ),
        ),
    )

    private fun habitChip(id: String, label: String, checked: Boolean): SduiNode.ChecklistItem =
        SduiNode.ChecklistItem(
            id = id,
            label = label,
            checked = checked,
            variant = "chip",
            action = SduiAction(
                kind = "plugin_op",
                pluginId = "minimal_habits",
                op = "toggle_habit",
                params = buildJsonObject {
                    put("collection", "habits")
                    put("item_id", id)
                    put("checked", !checked)
                },
            ),
        )
}
