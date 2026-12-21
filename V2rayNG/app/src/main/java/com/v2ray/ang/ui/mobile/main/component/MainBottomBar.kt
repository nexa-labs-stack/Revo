package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.colorFabActive
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlinx.coroutines.launch

private val KNOB_SIZE = 68.dp
private val NOTCH_GAP = 7.dp
private val BAR_HEIGHT = 64.dp
private val BAR_CORNER = 28.dp
private val BAR_MAX_WIDTH = 520.dp

/**
 * PattNG: the bar docked to the bottom of the screen, with a curved cutout in its top edge that holds the round
 * connect button, and a button on each side: the server list on the left, the status page (the dashboard) on the
 * right; the one whose page is open is tinted.
 *
 * The three buttons keep their places in left-to-right and right-to-left languages alike, so the bar can be used with
 * one hand. The status message, the delay and the IP are on the status page. On wide screens the bar is capped at
 * [BAR_MAX_WIDTH] and centered.
 */
@Composable
fun MainBottomBar(
    isRunning: Boolean,
    isDarkTheme: Boolean,
    showDashboard: Boolean,
    onAction: (MainAction) -> Unit,
    onShowDashboard: () -> Unit,
    onShowList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val rotationAnim = remember { Animatable(0f) }
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current

    LaunchedEffect(isRunning) {
        if (!isRunning) {
            rotationAnim.snapTo(0f)
        }
    }

    val toggle: () -> Unit = {
        if (!isRunning) {
            scope.launch {
                rotationAnim.animateTo(
                    targetValue = 720f,
                    animationSpec = tween(durationMillis = 3000)
                )
            }
        }
        onAction(MainAction.ToggleService)
    }
    val ringColor = if (isRunning) colorFabActive else colors.primary
    val barShape = remember(density) {
        with(density) {
            NotchedBarShape(
                cornerPx = BAR_CORNER.toPx(),
                notchRadiusPx = (KNOB_SIZE / 2 + NOTCH_GAP).toPx()
            )
        }
    }

    Box(
        modifier = modifier
            .widthIn(max = BAR_MAX_WIDTH)
            .fillMaxWidth()
    ) {
        // The bar starts half a button below the top of this box, so the button's middle is on the bar's top edge.
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = KNOB_SIZE / 2),
            shape = barShape,
            color = colors.surfaceContainer,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            // Forced left-to-right so that the side buttons keep their sides in every language;
            // the message below gets the real layout direction back.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(BAR_HEIGHT)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BarSideButton(
                            iconRes = R.drawable.ic_description_24dp,
                            label = "کانفیگ‌ها",
                            selected = !showDashboard,
                            modifier = Modifier.weight(1f),
                            onClick = onShowList
                        )
                        Spacer(Modifier.width(KNOB_SIZE + 24.dp))
                        BarSideButton(
                            iconRes = R.drawable.ic_stopwatch_24dp,
                            label = "وضعیت",
                            selected = showDashboard,
                            modifier = Modifier.weight(1f),
                            onClick = onShowDashboard
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(KNOB_SIZE)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh)
                .background(ringColor.copy(alpha = 0.14f))
                .border(2.dp, ringColor, CircleShape)
                .clickable(role = Role.Button, onClick = toggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = if (isRunning) painterResource(R.drawable.ic_stop_24dp)
                else painterResource(R.drawable.ic_play_24dp),
                contentDescription = stringResource(
                    if (isRunning) R.string.acc_stop else R.string.acc_start
                ),
                tint = ringColor,
                modifier = Modifier
                    .size(30.dp)
                    .graphicsLayer { rotationZ = rotationAnim.value }
            )
        }
    }
}

@Composable
private fun BarSideButton(
    iconRes: Int,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A bar with rounded top corners and a round cutout, centered on its top edge, for the connect button. */
private class NotchedBarShape(
    private val cornerPx: Float,
    private val notchRadiusPx: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val bar = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    topLeftCornerRadius = CornerRadius(cornerPx, cornerPx),
                    topRightCornerRadius = CornerRadius(cornerPx, cornerPx),
                    bottomRightCornerRadius = CornerRadius.Zero,
                    bottomLeftCornerRadius = CornerRadius.Zero
                )
            )
        }
        val notch = Path().apply {
            addOval(Rect(center = Offset(size.width / 2f, 0f), radius = notchRadiusPx))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, bar, notch))
    }
}
