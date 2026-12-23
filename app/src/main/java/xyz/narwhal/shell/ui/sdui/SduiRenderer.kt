package xyz.narwhal.shell.ui.sdui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import xyz.narwhal.shell.data.model.SduiAction
import xyz.narwhal.shell.data.model.SduiBadge
import xyz.narwhal.shell.data.model.SduiNode
import xyz.narwhal.shell.ui.shell.DottedDivider
import xyz.narwhal.shell.ui.theme.LocalNarwhalColors
import xyz.narwhal.shell.ui.theme.LocalNarwhalTypography

typealias SduiActionHandler = (action: SduiAction, inputText: String?) -> Unit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SduiNodeRenderer(
    node: SduiNode,
    onAction: SduiActionHandler,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current

    when (node) {
        is SduiNode.Section -> {
            Column(modifier = modifier.fillMaxWidth()) {
                SectionHeader(title = node.title, badge = node.badge)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    node.children.forEach { child ->
                        SduiNodeRenderer(node = child, onAction = onAction)
                    }
                }
            }
        }

        is SduiNode.Card -> {
            // Borderless by default unless variant == "outlined"
            val isOutlined = node.variant == "outlined"
            val cardModifier = if (isOutlined) {
                modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(colors.radiusCard))
                    .background(colors.surface)
                    .border(BorderStroke(1.dp, colors.divider), RoundedCornerShape(colors.radiusCard))
                    .padding(12.dp)
            } else {
                modifier.fillMaxWidth()
            }
            Column(modifier = cardModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!node.title.isNullOrBlank() || node.badge != null) {
                    SectionHeader(title = node.title.orEmpty(), badge = node.badge)
                }
                node.children.forEach { child ->
                    SduiNodeRenderer(node = child, onAction = onAction)
                }
            }
        }

        is SduiNode.Column -> {
            val spacing = (node.spacingDp ?: 8).dp
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
                node.children.forEach { child ->
                    SduiNodeRenderer(node = child, onAction = onAction)
                }
            }
        }

        is SduiNode.Row -> {
            val spacing = (node.spacingDp ?: 8).dp
            if (node.wrap) {
                FlowRow(
                    modifier = modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    node.children.forEach { child ->
                        SduiNodeRenderer(node = child, onAction = onAction)
                    }
                }
            } else {
                Row(
                    modifier = modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    node.children.forEach { child ->
                        SduiNodeRenderer(node = child, onAction = onAction)
                    }
                }
            }
        }

        is SduiNode.Text -> {
            val textStyle = when (node.style) {
                "mono_meta" -> typo.monoMeta
                "section" -> typo.sectionHeader
                else -> typo.body
            }
            Text(
                text = node.value,
                style = textStyle,
                color = colors.toneInk(node.tone),
                modifier = modifier,
            )
        }

        is SduiNode.Metric -> {
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = node.label.lowercase(),
                    style = typo.monoMeta,
                    color = colors.muted,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = node.value,
                        style = typo.metricValue,
                        color = colors.ink,
                    )
                    if (!node.delta.isNullOrBlank()) {
                        Text(
                            text = node.delta,
                            style = typo.monoMeta,
                            color = colors.toneInk(node.tone),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }

        is SduiNode.Badge -> {
            SemanticBadgeChip(badge = SduiBadge(label = node.label, tone = node.tone), modifier = modifier)
        }

        is SduiNode.ListBlock -> {
            val gap = if (node.density == "compact") 4.dp else 8.dp
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                node.items.forEachIndexed { idx, item ->
                    SduiNodeRenderer(node = item, onAction = onAction)
                    if (idx < node.items.lastIndex) {
                        DottedDivider()
                    }
                }
            }
        }

        is SduiNode.ChecklistItem -> {
            if (node.variant == "chip") {
                HabitChip(node = node, onAction = onAction, modifier = modifier)
            } else {
                ChecklistRow(node = node, onAction = onAction, modifier = modifier)
            }
        }

        is SduiNode.Button -> {
            val shape = RoundedCornerShape(colors.radiusControl)
            val borderColor = if (node.style == "ghost") colors.divider else colors.ctrl
            Box(
                modifier = modifier
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (node.style == "ghost") colors.bg else colors.surface)
                    .border(BorderStroke(1.dp, borderColor), shape)
                    .clickable(role = Role.Button) { onAction(node.action, null) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = node.label,
                    style = typo.chip,
                    color = colors.toneInk(node.tone),
                )
            }
        }

        is SduiNode.Input -> {
            var text by remember(node.id) { mutableStateOf("") }
            val shape = RoundedCornerShape(colors.radiusControl)
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(colors.surface)
                        .border(BorderStroke(1.dp, colors.ctrl), shape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (text.isEmpty()) {
                        Text(text = node.placeholder, style = typo.monoMeta, color = colors.muted)
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        textStyle = typo.monoMeta.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(colors.surface)
                        .border(BorderStroke(1.dp, colors.accent), shape)
                        .clickable(role = Role.Button) {
                            if (text.isNotBlank()) {
                                onAction(node.action, text.trim())
                                text = ""
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = node.submitLabel ?: "add",
                        style = typo.chip,
                        color = colors.accentText,
                    )
                }
            }
        }

        is SduiNode.AsciiBlock -> {
            Text(
                text = node.lines.joinToString("\n"),
                style = typo.ascii,
                color = colors.toneInk(node.tone),
                modifier = modifier,
            )
        }

        is SduiNode.HtmlEmbed -> {
            Text(
                text = "[html_embed sandbox placeholder]",
                style = typo.monoMeta,
                color = colors.muted,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, badge: SduiBadge?) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title.lowercase(),
                style = typo.sectionHeader,
                color = colors.muted,
            )
            if (badge != null) {
                SemanticBadgeChip(badge = badge)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        DottedDivider()
    }
}

@Composable
fun SemanticBadgeChip(badge: SduiBadge, modifier: Modifier = Modifier) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current
    val (bg, fg) = colors.badgeColors(badge.tone)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(colors.radiusControl))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = badge.label,
            style = typo.monoMeta,
            color = fg,
        )
    }
}

@Composable
private fun ChecklistRow(
    node: SduiNode.ChecklistItem,
    onAction: SduiActionHandler,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(enabled = node.action != null, role = Role.Checkbox) {
                node.action?.let { onAction(it, null) }
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (node.checked) "[x]" else "[ ]",
            style = typo.chip,
            color = if (node.checked) colors.semantic.success else colors.ctrl,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = node.label,
                style = typo.body.copy(
                    textDecoration = if (node.checked) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (node.checked) colors.muted else colors.ink,
            )
            if (!node.meta.isNullOrBlank()) {
                Text(
                    text = node.meta,
                    style = typo.monoMeta,
                    color = colors.muted,
                )
            }
        }
    }
}

@Composable
private fun HabitChip(
    node: SduiNode.ChecklistItem,
    onAction: SduiActionHandler,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current
    val shape = RoundedCornerShape(colors.radiusCard)
    val borderColor = if (node.checked) colors.semantic.success else colors.ctrl
    val bgColor = if (node.checked && colors.isLight) {
        colors.semantic.success
    } else if (node.checked) {
        colors.semantic.success.copy(alpha = 0.14f)
    } else {
        colors.surface
    }
    val textColor = when {
        node.checked && colors.isLight -> colors.semantic.onLightTagInk
        node.checked -> colors.semantic.success
        else -> colors.ink
    }

    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(enabled = node.action != null, role = Role.Checkbox) {
                node.action?.let { onAction(it, null) }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = if (node.checked) "[x]" else "[ ]",
            style = typo.chip,
            color = textColor,
        )
        Text(
            text = node.label,
            style = typo.chip,
            color = textColor,
        )
    }
}
