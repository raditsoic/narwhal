package xyz.narwhal.shell.ui.shell

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import xyz.narwhal.shell.data.model.OfflineSeed
import xyz.narwhal.shell.data.model.SduiAction
import xyz.narwhal.shell.data.model.SduiPayload
import xyz.narwhal.shell.data.model.TabConfig
import xyz.narwhal.shell.data.repository.NarwhalRepository
import xyz.narwhal.shell.ui.sdui.SduiNodeRenderer
import xyz.narwhal.shell.ui.theme.LocalNarwhalColors
import xyz.narwhal.shell.ui.theme.LocalNarwhalTypography
import xyz.narwhal.shell.ui.theme.NarwhalColors
import xyz.narwhal.shell.ui.theme.NarwhalTheme
import xyz.narwhal.shell.ui.theme.NarwhalThemePresets
import xyz.narwhal.shell.ui.theme.toNarwhalColors

sealed class TabUiState {
    data object Loading : TabUiState()
    data class Populated(val widgets: List<SduiPayload>) : TabUiState()
    data object Empty : TabUiState()
    data class Error(val message: String, val cachedWidgets: List<SduiPayload>) : TabUiState()
}

@Composable
fun NarwhalApp(repository: NarwhalRepository) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var availableThemes by remember { mutableStateOf(NarwhalThemePresets.All) }
    var activeTheme by remember { mutableStateOf(NarwhalThemePresets.PolarNight) }
    var tabs by remember { mutableStateOf(OfflineSeed.defaultTabs()) }
    var activeTabId by remember { mutableStateOf("today") }
    var isLoading by remember { mutableStateOf(true) }
    var syncError by remember { mutableStateOf<String?>(null) }

    val cachedWidgets by repository.observeCachedWidgets().collectAsState(initial = emptyList())
    val pendingOutbox by repository.observePendingOutboxCount().collectAsState(initial = 0)

    fun triggerSync() {
        scope.launch {
            isLoading = cachedWidgets.isEmpty()
            val result = repository.bootstrapAndSync()
            if (result.themes.isNotEmpty()) {
                availableThemes = result.themes.map { it.toNarwhalColors() }
            }
            if (result.activeTheme != null && activeTheme.id == NarwhalThemePresets.PolarNight.id) {
                activeTheme = result.activeTheme.toNarwhalColors()
            }
            tabs = result.tabs
            syncError = result.errorMessage
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        triggerSync()
    }

    NarwhalTheme(colors = activeTheme) {
        val colors = LocalNarwhalColors.current
        val typo = LocalNarwhalTypography.current

        val tabWidgets = remember(cachedWidgets, activeTabId) {
            cachedWidgets.filter { it.tabId == activeTabId }.sortedBy { it.order }
        }

        val uiState: TabUiState = when {
            isLoading && tabWidgets.isEmpty() -> TabUiState.Loading
            syncError != null && tabWidgets.isEmpty() -> TabUiState.Error(syncError!!, emptyList())
            syncError != null -> TabUiState.Error(syncError!!, tabWidgets)
            tabWidgets.isEmpty() -> TabUiState.Empty
            else -> TabUiState.Populated(tabWidgets)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .safeDrawingPadding(),
        ) {
            // Header: lowercase dotted-underlined `narwhal` + mascot + theme cycler
            NarwhalHeader(
                activeTheme = activeTheme,
                pendingOutbox = pendingOutbox,
                onCycleTheme = {
                    val idx = availableThemes.indexOfFirst { it.id == activeTheme.id }
                    val next = availableThemes[(idx + 1) % availableThemes.size]
                    activeTheme = next
                },
            )

            // Main scrollable vertical stream
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                when (uiState) {
                    is TabUiState.Loading -> {
                        StateNoticeCard(
                            title = "syncing // hub",
                            message = "Fetching latest SDUI widgets and theme tokens...",
                            tone = "accent",
                        )
                    }

                    is TabUiState.Empty -> {
                        StateNoticeCard(
                            title = "$activeTabId // empty",
                            message = "No widgets pinned to '$activeTabId' yet. Push a plugin manifest to the Rust Hub over MCP to populate this tab.",
                            tone = "muted",
                            actionLabel = "Retry sync",
                            onAction = { triggerSync() },
                        )
                    }

                    is TabUiState.Error -> {
                        StateNoticeCard(
                            title = "offline // sync paused",
                            message = uiState.message,
                            tone = "alert",
                            actionLabel = "Retry sync",
                            onAction = { triggerSync() },
                        )
                        uiState.cachedWidgets.forEach { widget ->
                            SduiNodeRenderer(
                                node = widget.root,
                                onAction = { action, input ->
                                    handleAction(
                                        action = action,
                                        inputText = input,
                                        openUrl = { url ->
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        },
                                        dispatchPluginOp = { act, txt ->
                                            scope.launch {
                                                val res = repository.dispatchPluginOp(act, txt)
                                                syncError = res.exceptionOrNull()?.message
                                            }
                                        },
                                    )
                                },
                            )
                        }
                    }

                    is TabUiState.Populated -> {
                        uiState.widgets.forEach { widget ->
                            SduiNodeRenderer(
                                node = widget.root,
                                onAction = { action, input ->
                                    handleAction(
                                        action = action,
                                        inputText = input,
                                        openUrl = { url ->
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        },
                                        dispatchPluginOp = { act, txt ->
                                            scope.launch {
                                                val res = repository.dispatchPluginOp(act, txt)
                                                syncError = res.exceptionOrNull()?.message
                                            }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // 4A Customizable Bottom Tab Bar
            NarwhalBottomTabBar(
                tabs = tabs,
                activeTabId = activeTabId,
                onSelectTab = { activeTabId = it },
            )
        }
    }
}

@Composable
private fun NarwhalHeader(
    activeTheme: NarwhalColors,
    pendingOutbox: Int,
    onCycleTheme: () -> Unit,
) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NarwhalMascotMark()
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "narwhal",
                        style = typo.wordmark,
                        color = colors.ink,
                    )
                    DottedDivider(modifier = Modifier.width(74.dp))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (pendingOutbox > 0) {
                    Text(
                        text = "outbox:$pendingOutbox",
                        style = typo.monoMeta,
                        color = colors.tuskText,
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(colors.radiusControl))
                        .background(colors.surface)
                        .border(BorderStroke(1.dp, colors.ctrl), RoundedCornerShape(colors.radiusControl))
                        .clickable(role = Role.Button, onClick = onCycleTheme)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = activeTheme.name.lowercase(),
                        style = typo.monoMeta,
                        color = colors.accentText,
                    )
                }
            }
        }
    }
}

private fun handleAction(
    action: SduiAction,
    inputText: String?,
    openUrl: (String) -> Unit,
    dispatchPluginOp: (SduiAction, String?) -> Unit,
) {
    when (action.kind) {
        "plugin_op" -> dispatchPluginOp(action, inputText)
        "open_url" -> action.url?.let(openUrl)
        else -> {
            // open_detail / prefill_capture reserved for Phase 2 navigation
        }
    }
}
