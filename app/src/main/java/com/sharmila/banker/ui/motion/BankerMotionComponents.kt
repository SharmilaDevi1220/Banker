package com.sharmila.banker.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharmila.banker.model.BankerTab
import com.sharmila.banker.model.DailyStreakPoint
import com.sharmila.banker.model.StreakPeriod
import com.sharmila.banker.ui.theme.LocalBankerColors
import kotlin.math.roundToInt

/**
 * Opal-inspired obsidian card with subtle luminous border glow (21ar/open-ui guides/apps/opal-13dc0b64).
 */
@Composable
fun OpalCard(
    modifier: Modifier = Modifier,
    glowAccent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalBankerColors.current
    val borderColor = if (glowAccent != null) {
        glowAccent.copy(alpha = if (colors.isDark) 0.45f else 0.35f)
    } else {
        colors.border
    }
    val containerBrush = if (colors.isDark && glowAccent != null) {
        Brush.verticalGradient(
            colors = listOf(
                glowAccent.copy(alpha = 0.10f),
                colors.surface
            )
        )
    } else {
        Brush.verticalGradient(listOf(colors.surface, colors.surface))
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (colors.isDark) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

/**
 * Opal "Streak Fire Focus Hourglass" (Shot 1552) + "1 Day to 0 Day" dimmed state (Shot 1553).
 */
@Composable
fun OpalStreakFlameBadge(
    streakCount: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    val active = streakCount > 0
    val infinite = rememberInfiniteTransition(label = "opal_flame")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "opal_flame_scale"
    )
    val bg = if (active) colors.gold.copy(alpha = if (colors.isDark) 0.22f else 0.16f) else colors.sunk
    val border = if (active) colors.gold.copy(alpha = 0.75f) else colors.border
    val textCol = if (active) colors.gold else colors.textSecondary

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, border),
        modifier = modifier.graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(text = if (active) "🔥 " else "🕯️ ", fontSize = 12.sp)
            FinmaRollingDigits(
                text = "$streakCount",
                color = textCol,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }
    }
}

/**
 * Opal-inspired Floating Pill Bottom Navigation Dock.
 */
@Composable
fun OpalFloatingNavBar(
    activeTab: BankerTab,
    onSelectTab: (BankerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.navBg,
            border = BorderStroke(1.dp, colors.border.copy(alpha = if (colors.isDark) 0.85f else 0.9f)),
            shadowElevation = if (colors.isDark) 10.dp else 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BankerTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.12f) else Color.Transparent,
                        animationSpec = tween(220),
                        label = "nav_pill_${tab.name}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) colors.accent else colors.textSecondary,
                        animationSpec = tween(200),
                        label = "nav_tint_${tab.name}"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.04f else 1f,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
                        label = "nav_scale_${tab.name}"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                            .clip(RoundedCornerShape(20.dp))
                            .background(pillColor)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = when (tab) {
                                BankerTab.DASHBOARD -> Icons.Default.Home
                                BankerTab.STUDY -> Icons.Default.MenuBook
                                BankerTab.TIMER -> Icons.Default.Timer
                                BankerTab.REVISION -> Icons.Default.Refresh
                                BankerTab.AI_HUB -> Icons.Default.Psychology
                            },
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Opal Glowing Focus Timer Ring wrapping FinmaRollingDigits countdown.
 */
@Composable
fun OpalFocusTimerRing(
    timeText: String,
    progressFraction: Float,
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 220f),
        label = "opal_timer_ring"
    )
    val infinite = rememberInfiniteTransition(label = "opal_ring_glow")
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.14f,
        targetValue = if (isRunning) 0.34f else 0.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "opal_ring_glow_alpha"
    )
    val ringColor = if (isRunning) colors.emerald else colors.accent

    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val strokeW = 14.dp.toPx()
            val inset = strokeW / 2f + 8.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)

            // Ambient radial glow behind ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = glowAlpha), Color.Transparent),
                    center = center,
                    radius = size.minDimension / 2f
                ),
                radius = size.minDimension / 2f,
                center = center
            )

            // Background track
            drawArc(
                color = colors.border.copy(alpha = 0.65f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active progress arc
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isRunning) "DEEP FOCUS" else "READY",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp,
                color = ringColor
            )
            Spacer(Modifier.height(4.dp))
            FinmaRollingDigits(
                text = timeText,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary
            )
        }
    }
}

/**
 * Inspired by Finma "Staggered Digit Roll Totals" (21ar/open-ui).
 */
@Composable
fun FinmaRollingDigits(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = LocalBankerColors.current.textPrimary
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { idx, ch ->
            key(idx) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = 420f
                            )
                        ) { height -> height } + fadeIn(tween(140)))
                            .togetherWith(
                                slideOutVertically(
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = 420f
                                    )
                                ) { height -> -height } + fadeOut(tween(110))
                            )
                    },
                    label = "finma_digit_$idx"
                ) { targetChar ->
                    Text(
                        text = targetChar.toString(),
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        color = color
                    )
                }
            }
        }
    }
}

/**
 * Inspired by Fold "Calendar Filter Year Month Tab Swipe" (21ar/open-ui).
 */
@Composable
fun FoldCalendarTabStrip(
    selectedPeriod: StreakPeriod,
    onSelectPeriod: (StreakPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.sunk)
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StreakPeriod.entries.forEach { period ->
            val selected = period == selectedPeriod
            val bgColor by animateColorAsState(
                targetValue = if (selected) colors.accent else Color.Transparent,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "fold_tab_bg_${period.name}"
            )
            val txtColor by animateColorAsState(
                targetValue = if (selected) {
                    if (colors.isDark) Color(0xFF030611) else Color.White
                } else {
                    colors.textSecondary
                },
                animationSpec = tween(160),
                label = "fold_tab_txt_${period.name}"
            )
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.02f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
                label = "fold_tab_scale_${period.name}"
            )
            Surface(
                color = bgColor,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .clickable { onSelectPeriod(period) }
            ) {
                Text(
                    text = period.label,
                    color = txtColor,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/**
 * Fold "Cash Flow Graph Interaction" (Shot 0888) + Duolingo Streak Checkpoints (21ar/open-ui).
 */
@Composable
fun FoldScrubbableStreakGraph(
    points: List<DailyStreakPoint>,
    streakCount: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    var selectedIndex by remember(points) {
        mutableIntStateOf(points.lastIndex.coerceAtLeast(0))
    }
    val safeIndex = selectedIndex.coerceIn(0, (points.lastIndex).coerceAtLeast(0))
    val selectedPt = points.getOrNull(safeIndex)
    val maxVal = (points.maxOfOrNull { it.completedQuests } ?: 5).coerceAtLeast(5)
    val totalQuests = points.sumOf { it.completedQuests }
    val activeDays = points.count { it.completedQuests > 0 }

    val targetNormX = if (points.size > 1) safeIndex.toFloat() / (points.size - 1).toFloat() else 0f
    val animatedNormX by animateFloatAsState(
        targetValue = targetNormX,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 360f),
        label = "fold_scrub_x"
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (selectedPt != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (safeIndex > 0) selectedIndex = safeIndex - 1 },
                    enabled = safeIndex > 0,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day", tint = colors.textPrimary)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedPt.fullDateLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FinmaRollingDigits(
                            text = "${selectedPt.completedQuests}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedPt.completedQuests > 0) colors.emerald else colors.textPrimary
                        )
                        Text(
                            text = if (selectedPt.completedQuests == 1) "quest done" else "quests done",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary
                        )
                    }
                }

                IconButton(
                    onClick = { if (safeIndex < points.lastIndex) selectedIndex = safeIndex + 1 },
                    enabled = safeIndex < points.lastIndex,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next day", tint = colors.textPrimary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FoldMetricBadge(
                    label = "Period Quests",
                    value = "$totalQuests",
                    accent = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                FoldMetricBadge(
                    label = "Active Days",
                    value = "$activeDays/${points.size}",
                    accent = colors.emerald,
                    modifier = Modifier.weight(1f)
                )
                FoldMetricBadge(
                    label = "Day Status",
                    value = if (selectedPt.completedQuests > 0) "Studied" else "Rest",
                    accent = if (selectedPt.completedQuests > 0) colors.gold else colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Surface(
            color = colors.sunk,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f))
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.size > 1 && size.width > 0) {
                                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    selectedIndex = (fraction * (points.size - 1)).roundToInt()
                                        .coerceIn(0, points.lastIndex)
                                }
                            }
                        }
                        .pointerInput(points) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                if (points.size > 1 && size.width > 0) {
                                    val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    selectedIndex = (fraction * (points.size - 1)).roundToInt()
                                        .coerceIn(0, points.lastIndex)
                                }
                            }
                        }
                ) {
                    if (points.size < 2) return@Canvas
                    val padX = 14f
                    val padTop = 18f
                    val padBottom = 14f
                    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val stepX = usableW / (points.size - 1).toFloat()

                    val coords = points.mapIndexed { idx, pt ->
                        val x = padX + idx * stepX
                        val ratio = (pt.completedQuests.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        val y = padTop + (1f - ratio) * usableH
                        Offset(x, y)
                    }

                    drawLine(
                        color = colors.border.copy(alpha = 0.6f),
                        start = Offset(padX, padTop + usableH),
                        end = Offset(padX + usableW, padTop + usableH),
                        strokeWidth = 2f
                    )

                    val fillPath = Path().apply {
                        moveTo(coords.first().x, padTop + usableH)
                        coords.forEach { pt -> lineTo(pt.x, pt.y) }
                        lineTo(coords.last().x, padTop + usableH)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                colors.emerald.copy(alpha = 0.32f),
                                colors.emerald.copy(alpha = 0.02f)
                            ),
                            startY = padTop,
                            endY = padTop + usableH
                        )
                    )

                    val linePath = Path().apply {
                        coords.forEachIndexed { idx, pt ->
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = colors.emerald,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )

                    val indicatorX = padX + animatedNormX * usableW
                    drawLine(
                        color = colors.gold.copy(alpha = 0.8f),
                        start = Offset(indicatorX, padTop - 6f),
                        end = Offset(indicatorX, padTop + usableH),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == safeIndex
                        if (isSelected) {
                            drawCircle(color = colors.gold.copy(alpha = 0.28f), radius = 22f, center = pt)
                            drawCircle(color = colors.surface, radius = 12f, center = pt)
                            drawCircle(color = colors.gold, radius = 8f, center = pt)
                        } else {
                            drawCircle(
                                color = if (points[idx].completedQuests > 0) colors.emerald else colors.textSecondary.copy(alpha = 0.45f),
                                radius = 6f,
                                center = pt
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    points.forEachIndexed { idx, pt ->
                        val isSelected = idx == safeIndex
                        Text(
                            text = pt.dayLabel,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (isSelected) colors.gold else colors.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) colors.gold.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { selectedIndex = idx }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Drag or tap across the graph to inspect each day",
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
        }

        val nextGoal = when {
            streakCount < 7 -> 7
            streakCount < 10 -> 10
            streakCount < 14 -> 14
            else -> ((streakCount / 10) + 1) * 10
        }
        val milestoneFraction by animateFloatAsState(
            targetValue = (streakCount.toFloat() / nextGoal.toFloat()).coerceIn(0f, 1f),
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
            label = "duolingo_milestone"
        )
        Surface(
            color = colors.gold.copy(alpha = if (colors.isDark) 0.12f else 0.10f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.35f))
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🔥 Streak Checkpoint: $streakCount / $nextGoal days",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${(milestoneFraction * 100).toInt()}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.gold
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.gold.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(milestoneFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.gold)
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldMetricBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    Surface(
        color = accent.copy(alpha = if (colors.isDark) 0.12f else 0.09f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 10.sp, color = colors.textSecondary)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
fun DuolingoMcqProgressBar(
    answeredCount: Int,
    totalCount: Int,
    justAnsweredCorrect: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    val targetProgress = (answeredCount.toFloat() / totalCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
        label = "duolingo_mcq_progress"
    )
    val barColor by animateColorAsState(
        targetValue = if (justAnsweredCorrect) colors.emerald else colors.accent,
        animationSpec = tween(250),
        label = "duolingo_mcq_bar_color"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.sunk)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(barColor)
        )
    }
}

@Composable
fun BrilliantSpringMcqOption(
    optionIndex: Int,
    optionText: String,
    chosenIndex: Int?,
    correctIndex: Int,
    onSelect: () -> Unit
) {
    val colors = LocalBankerColors.current
    val isLocked = chosenIndex != null
    val isChosen = chosenIndex == optionIndex
    val isCorrectOption = optionIndex == correctIndex

    val showCorrect = isLocked && isCorrectOption
    val showWrong = isLocked && isChosen && !isCorrectOption

    val scale by animateFloatAsState(
        targetValue = when {
            showCorrect && isChosen -> 1.02f
            showWrong -> 0.985f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "brilliant_opt_scale_$optionIndex"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            showCorrect -> colors.emerald.copy(alpha = if (colors.isDark) 0.22f else 0.16f)
            showWrong -> colors.danger.copy(alpha = if (colors.isDark) 0.20f else 0.14f)
            else -> colors.surfaceElevated
        },
        animationSpec = tween(180),
        label = "brilliant_opt_bg_$optionIndex"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            showCorrect -> colors.emerald
            showWrong -> colors.danger
            else -> colors.border
        },
        animationSpec = tween(180),
        label = "brilliant_opt_border_$optionIndex"
    )

    val letter = ('A' + optionIndex).toString()

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clickable(enabled = !isLocked) { onSelect() },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (showCorrect || showWrong) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            showCorrect -> colors.emerald
                            showWrong -> colors.danger
                            else -> colors.sunk
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    showCorrect -> Icon(Icons.Default.Check, contentDescription = "Correct", tint = Color.White, modifier = Modifier.size(16.dp))
                    showWrong -> Icon(Icons.Default.Close, contentDescription = "Wrong", tint = Color.White, modifier = Modifier.size(16.dp))
                    else -> Text(letter, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
            }
            Text(
                text = optionText,
                fontSize = 14.sp,
                fontWeight = if (showCorrect || showWrong) FontWeight.SemiBold else FontWeight.Normal,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun DuolingoSuccessPulseBanner(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalBankerColors.current
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, animationSpec = tween(durationMillis = 650))
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.58f, stiffness = 380f)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = (size.minDimension * 0.45f) + (size.maxDimension * 0.45f * pulse.value)
                val alpha = (1f - pulse.value).coerceIn(0f, 1f) * 0.42f
                if (alpha > 0.01f) {
                    drawCircle(
                        color = colors.emerald.copy(alpha = alpha),
                        radius = radius,
                        center = center
                    )
                }
            }
            Surface(
                color = colors.emerald.copy(alpha = if (colors.isDark) 0.20f else 0.15f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, colors.emerald)
            ) {
                Text(
                    text = "🎉🎊🥳 Spot On! Cracker Performance! 🏆✨",
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.emerald,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
