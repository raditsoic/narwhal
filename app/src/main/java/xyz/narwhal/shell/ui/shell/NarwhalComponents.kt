package xyz.narwhal.shell.ui.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import xyz.narwhal.shell.R
import xyz.narwhal.shell.data.model.TabConfig
import xyz.narwhal.shell.ui.theme.LocalNarwhalColors
import xyz.narwhal.shell.ui.theme.LocalNarwhalTypography

@Composable
fun DottedDivider(modifier: Modifier = Modifier) {
    val colors = LocalNarwhalColors.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        drawLine(
            color = colors.divider,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f),
        )
    }
}

/**
 * Approved whale-silhouette narwhal pixel mark rendered with nearest-neighbor crispness.
 */
@Composable
fun NarwhalMascotMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    PixelSprite(
        resId = R.drawable.narwhal_mark,
        contentDescription = "narwhal",
        modifier = modifier.size(size),
    )
}

/**
 * Approved pixel weather-rain sprite helper for commute / weather widgets.
 */
@Composable
fun WeatherRainSprite(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    PixelSprite(
        resId = R.drawable.weather_rain,
        contentDescription = "rain",
        modifier = modifier.size(size),
    )
}

@Composable
fun PixelSprite(
    resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
) {
    val bitmap = ImageBitmap.imageResource(id = resId)
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
        colorFilter = colorFilter,
    )
}

/**
 * 4A Customizable Bottom Tab Bar with crisp 18dp pixel sprites and 54dp height.
 */
@Composable
fun NarwhalBottomTabBar(
    tabs: List<TabConfig>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.sortedBy { it.order }.forEach { tab ->
                val selected = tab.id == activeTabId
                val tint = if (selected) colors.accentText else colors.muted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Tab) { onSelectTab(tab.id) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    TabSpriteIcon(
                        icon = tab.icon,
                        selected = selected,
                        tint = tint,
                        isLightTheme = colors.isLight,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label.lowercase(),
                        style = typo.monoMeta,
                        color = tint,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabSpriteIcon(
    icon: String,
    selected: Boolean,
    tint: Color,
    isLightTheme: Boolean,
) {
    // Use full-color approved pixel sprites when selected on dark themes;
    // use theme-tinted monochrome pixel templates when unselected or on Iceberg light theme
    // so contrast remains WCAG AA across all three themes.
    val useFullColor = selected && !isLightTheme
    val resId = when (icon) {
        "today" -> if (useFullColor) R.drawable.tab_today else R.drawable.tab_today_mono
        "read" -> if (useFullColor) R.drawable.tab_read else R.drawable.tab_read_mono
        "spend" -> if (useFullColor) R.drawable.tab_spend else R.drawable.tab_spend_mono
        else -> if (useFullColor) R.drawable.tab_custom else R.drawable.tab_custom_mono
    }
    PixelSprite(
        resId = resId,
        contentDescription = icon,
        modifier = Modifier.size(18.dp),
        colorFilter = if (useFullColor) null else ColorFilter.tint(tint),
    )
}

@Composable
fun StateNoticeCard(
    title: String,
    message: String,
    tone: String = "muted",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNarwhalColors.current
    val typo = LocalNarwhalTypography.current
    val shape = RoundedCornerShape(colors.radiusCard)
    val borderColor = when (tone) {
        "alert" -> colors.semantic.alert
        "warning" -> colors.semantic.warning
        "accent" -> colors.accent
        else -> colors.divider
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, borderColor), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title.lowercase(),
            style = typo.sectionHeader,
            color = colors.toneInk(tone),
        )
        Text(
            text = message,
            style = typo.monoMeta,
            color = colors.muted,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(colors.radiusControl))
                    .background(colors.bg)
                    .border(BorderStroke(1.dp, colors.ctrl), RoundedCornerShape(colors.radiusControl))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = typo.chip,
                    color = colors.accentText,
                )
            }
        }
    }
}
