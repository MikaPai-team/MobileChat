package com.mobilechat.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.mobilechat.app.data.reasoningEfforts
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val effortLabels = mapOf(
    "none" to "无",
    "minimal" to "极低",
    "low" to "低",
    "medium" to "中",
    "high" to "高",
    "xhigh" to "极高",
)

@Composable
internal fun ReasoningEffortPicker(
    model: String,
    effort: String?,
    defaultEffort: String?,
    expanded: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onChange: (String?) -> Unit,
    onChooseModel: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Box {
        Box(Modifier.heightIn(min = 48.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "选择推理等级", onClick = onOpen),
            contentAlignment = Alignment.Center) {
            Row(Modifier.background(colors.surfaceContainer, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(model, Modifier.widthIn(max = 112.dp), style = typography.labelMedium,
                    color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(effortLabels[effort ?: defaultEffort] ?: "默认", style = typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        if (expanded) {
            val inset = with(LocalDensity.current) { 8.dp.roundToPx() }
            val position = remember(inset) {
                object : PopupPositionProvider {
                    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                        val left = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right + inset - popupContentSize.width
                            else anchorBounds.left - inset
                        return IntOffset(left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                            (anchorBounds.top - popupContentSize.height).coerceAtLeast(0))
                    }
                }
            }
            Popup(position, onDismiss, PopupProperties(focusable = true)) {
                Surface(
                    modifier = Modifier.padding(8.dp).width(254.dp).semantics { paneTitle = "推理等级" },
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.10f)),
                    shadowElevation = 6.dp,
                ) {
                    EffortPanel(model, effort, defaultEffort, enabled, onChange, onChooseModel)
                }
            }
        }
    }
}

@Composable
private fun EffortPanel(
    model: String,
    effort: String?,
    defaultEffort: String?,
    enabled: Boolean,
    onChange: (String?) -> Unit,
    onChooseModel: () -> Unit,
) {
    var committedEffort by remember { mutableStateOf(effort) }
    var previewEffort by remember { mutableStateOf(effort) }
    val effectiveEffort = previewEffort ?: defaultEffort
    val label = effortLabels[effectiveEffort] ?: "默认"
    val lastIndex = reasoningEfforts.lastIndex
    val range = 0f..lastIndex.toFloat()
    val slider = rememberSliderState(
        value = reasoningEfforts.indexOf(effectiveEffort).coerceAtLeast(0).toFloat(),
        trackRange = range,
    )
    val scope = rememberCoroutineScope()
    var settling by remember { mutableStateOf<Job?>(null) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    fun selectEffort(index: Int) {
        val selection = reasoningEfforts[index]
        previewEffort = selection
        settling?.cancel()
        settling = scope.launch {
            animate(slider.value, index.toFloat(), animationSpec = tween(160, easing = FastOutSlowInEasing)) { value, _ ->
                slider.value = value
            }
        }
        if (committedEffort != selection) {
            committedEffort = selection
            onChange(selection)
        }
    }

    Column(Modifier.padding(horizontal = 12.dp, vertical = 3.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.padding(horizontal = 36.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = "切换站点和模型", onClick = onChooseModel),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary)
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(model, Modifier.weight(1f, fill = false), style = typography.labelSmall,
                        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                }
            }
            IconButton(
                onClick = {
                    settling?.cancel()
                    previewEffort = null
                    committedEffort = null
                    slider.value = reasoningEfforts.indexOf(defaultEffort).coerceAtLeast(0).toFloat()
                    onChange(null)
                },
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp),
                enabled = enabled && committedEffort != null,
            ) {
                Icon(Icons.Default.Restore, "恢复站点默认推理等级", Modifier.size(17.dp))
            }
        }
        Slider(
            state = slider,
            onValueChange = {
                settling?.cancel()
                slider.value = it
                previewEffort = reasoningEfforts[it.roundToInt()]
            },
            onValueChangeFinished = {
                selectEffort(slider.value.roundToInt())
            },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "推理等级"
                stateDescription = if (previewEffort == null && effectiveEffort != null) "跟随站点，$label" else label
                progressBarRangeInfo = ProgressBarRangeInfo(reasoningEfforts.indexOf(effectiveEffort).coerceAtLeast(0).toFloat(), range, lastIndex - 1)
                setProgress { target ->
                    val index = target.roundToInt().coerceIn(0, lastIndex)
                    if (!enabled || reasoningEfforts[index] == committedEffort) false
                    else {
                        selectEffort(index)
                        true
                    }
                }
            }.onPreviewKeyEvent { event ->
                if (!enabled) return@onPreviewKeyEvent false
                val direction = when (event.key) {
                    Key.DirectionLeft, Key.NumPadDirectionLeft -> if (rtl) 1 else -1
                    Key.DirectionRight, Key.NumPadDirectionRight -> if (rtl) -1 else 1
                    Key.PageUp, Key.NumPadPageUp -> 1
                    Key.PageDown, Key.NumPadPageDown -> -1
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    val current = reasoningEfforts.indexOf(previewEffort ?: defaultEffort).coerceAtLeast(0)
                    selectEffort((current + direction).coerceIn(0, lastIndex))
                }
                true
            }.drawBehind {
                val barHeight = 24.dp.toPx()
                val radius = barHeight / 2
                val y = size.height / 2
                val start = if (rtl) size.width - 15.dp.toPx() else 15.dp.toPx()
                val end = size.width - start
                val fraction = slider.coercedValueAsFraction
                drawRoundRect(colors.onSurface.copy(alpha = 0.11f), Offset(0f, y - radius),
                    Size(size.width, barHeight), CornerRadius(radius))
                if (effectiveEffort != null) {
                    val fillWidth = barHeight + (size.width - barHeight) * fraction
                    val fillLeft = if (rtl) size.width - fillWidth else 0f
                    drawRoundRect(colors.primary, Offset(fillLeft, y - radius), Size(fillWidth, barHeight), CornerRadius(radius))
                }
                for (index in reasoningEfforts.indices) {
                    val tick = index.toFloat() / lastIndex
                    val active = effectiveEffort != null && tick <= fraction
                    drawCircle(if (active) colors.surface.copy(alpha = 0.48f) else colors.onSurface.copy(alpha = 0.28f),
                        2.dp.toPx(), Offset(start + (end - start) * tick, y))
                }
            },
            thumb = {
                val thumb = Modifier.size(30.dp)
                if (effectiveEffort == null) Spacer(thumb)
                else Box(thumb.shadow(1.dp, CircleShape).background(colors.surface, CircleShape)
                    .border(1.dp, colors.onSurface.copy(alpha = 0.08f), CircleShape))
            },
            track = { Spacer(Modifier.fillMaxWidth().height(24.dp)) },
        )
    }
}
