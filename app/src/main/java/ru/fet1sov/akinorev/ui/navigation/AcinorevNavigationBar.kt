package ru.fet1sov.akinorev.ui.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.model.CreateDestination
import ru.fet1sov.akinorev.model.TopLevelDestination
import ru.fet1sov.akinorev.ui.icons.NavIconImage
import ru.fet1sov.akinorev.ui.icons.NavIconKind
import android.os.Build
import kotlin.math.roundToInt

val NavigationBarContentPadding = 96.dp

private val BarShape = RoundedCornerShape(percent = 50)
private val BarHeight = 64.dp
private val CreateSize = 70.dp
private val BarInnerPadding = 6.dp
// Как в вебе: стекло rgba(18,18,18,0.6) вместо плотной заливки
private const val BarGlassAlpha = 0.6f
private val BarBlurRadius = 18.dp
private val BadgeColor = Color(0xFFEF4444)
private val TabShape = RoundedCornerShape(percent = 50)

@Composable
fun AcinorevNavigationBar(
    items: List<TopLevelDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<TopLevelDestination, Int> = emptyMap(),
    backdrop: GraphicsLayer? = null,
    backdropOrigin: Offset = Offset.Zero,
) {
    val palette = navigationPalette()
    val createIndex = items.indexOfFirst { it is CreateDestination }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(CreateSize),
    ) {
        val slotWidth = (maxWidth - BarInnerPadding * 2) / items.size

        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(BarHeight),
            shape = BarShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, palette.barBorder),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (backdrop != null) {
                    BackdropBlur(
                        layer = backdrop,
                        layerOrigin = backdropOrigin,
                        tint = palette.bar.copy(alpha = BarGlassAlpha),
                        modifier = Modifier.matchParentSize(),
                    )
                }
                BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .padding(BarInnerPadding),
            ) {
                val slotWidth = maxWidth / items.size
                val pillOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                    label = "pillOffset",
                )
                val pillAlpha by animateFloatAsState(
                    targetValue = if (selectedIndex == createIndex) 0f else 1f,
                    animationSpec = tween(durationMillis = 160),
                    label = "pillAlpha",
                )

                Box(
                    modifier = Modifier
                        .offset(x = pillOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = pillAlpha }
                        .clip(TabShape)
                        .background(palette.activePill)
                        .border(1.dp, palette.activePillBorder, TabShape),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            if (index == createIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .selectable(
                                            selected = index == selectedIndex,
                                            role = Role.Tab,
                                            onClick = { onSelect(index) },
                                        ),
                                )
                            } else {
                                NavigationBarTab(
                                    item = item,
                                    index = index,
                                    selected = index == selectedIndex,
                                    badge = badges[item] ?: 0,
                                    palette = palette,
                                    onClick = { onSelect(index) },
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (createIndex >= 0) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .offset(
                        x = BarInnerPadding + slotWidth * createIndex + (slotWidth - CreateSize) / 2,
                    )
                    .size(CreateSize)
                    .clip(CircleShape)
                    .background(palette.textPrimary)
                    .selectable(
                        selected = createIndex == selectedIndex,
                        interactionSource = interactionSource,
                        indication = ripple(color = palette.bar),
                        role = Role.Tab,
                        onClick = { onSelect(createIndex) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                NavIconImage(
                    kind = items[createIndex].icon,
                    tint = palette.bar,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

@Composable
private fun NavigationBarTab(
    item: TopLevelDestination,
    index: Int,
    selected: Boolean,
    badge: Int,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    var appeared by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(index * 50L)
        appeared = true
    }

    val appear by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "appear",
    )

    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "selection",
    )

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "press",
    )

    val contentColor = lerp(palette.idleContent, palette.accent, selection)
    val iconScale = 1f + 0.12f * selection - 0.08f * press
    val iconRotation = when (item.icon) {
        NavIconKind.Gamepad -> -8f * selection
        NavIconKind.Logotype -> 10f * selection
        else -> 0f
    }
    val labelWeight = FontWeight((500f + 200f * selection).roundToInt())
    val density = LocalDensity.current
    val slideOffset = with(density) { ((1f - appear) * 12.dp.toPx()).roundToInt() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(-slideOffset, 0) }
            .alpha(appear)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            NavIconImage(
                kind = item.icon,
                tint = contentColor,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                        rotationZ = iconRotation
                    },
            )
            if (badge > 0) {
                CountBadge(
                    count = badge,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = stringResource(item.labelRes),
            color = contentColor,
            fontSize = 10.sp,
            lineHeight = 11.sp,
            fontWeight = labelWeight,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
private fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val label = if (count > 99) "99+" else count.toString()

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .clip(CircleShape)
            .background(BadgeColor)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun BackdropBlur(
    layer: GraphicsLayer,
    layerOrigin: Offset,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val blurRadius = with(LocalDensity.current) { BarBlurRadius.toPx() }

    Box(
        modifier = modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(BarShape)
            .graphicsLayer {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    renderEffect = BlurEffect(blurRadius, blurRadius, TileMode.Clamp)
                }
            }
            .drawWithContent {
                translate(layerOrigin.x - origin.x, layerOrigin.y - origin.y) {
                    drawLayer(layer)
                }
                drawRect(color = tint)
            },
    )
}
