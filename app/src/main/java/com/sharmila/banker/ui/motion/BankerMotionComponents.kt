package com.sharmila.banker.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import com.sharmila.banker.model.DailyStreakPoint
import com.sharmila.banker.model.StreakPeriod
import com.sharmila.banker.ui.theme.BankerDanger
import com.sharmila.banker.ui.theme.BankerEmerald
import com.sharmila.banker.ui.theme.BankerGold
import com.sharmila.banker.ui.theme.BankerNavy
import kotlin.math.roundToInt

/**
 * Inspired by Finma "Staggered Digit Roll Totals" (21ar/open-ui).
 * Smoothly rolls each digit/character vertically on value change.
 */
@Composable
fun FinmaRollingDigits(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = BankerNavy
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
 * Recessed segmented pill tabs for instant 1-tap period switching.
 */
@Composable
fun FoldCalendarTabStrip(
    selectedPeriod: StreakPeriod,
    onSelectPeriod: (StreakPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BankerNavy.copy(alpha = 0.08f))
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StreakPeriod.entries.forEach { period ->
            val selected = period == selectedPeriod
            val bgColor by animateColorAsState(
                targetValue = if (selected) BankerNavy else Color.Transparent,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "fold_tab_bg_${period.name}"
            )
            val txtColor by animateColorAsState(
                targetValue = if (selected) Color.White else BankerNavy.copy(alpha = 0.75f),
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
 * Inspired by Fold "Cash Flow Graph Interaction" (Shot 0888) + Duolingo Streak Checkpoints (21ar/open-ui).
 * Scrub horizontally or tap any column to snap the vertical indicator, scale the active point,
 * and crossfade live metric badges. Includes < / > stepper buttons for non-drag accessibility.
 */
@Composable
fun FoldScrubbableStreakGraph(
    points: List<DailyStreakPoint>,
    streakCount: Int,
    modifier: Modifier = Modifier
) {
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
        // Fold-style live header with stepper controls & rolling digits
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
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day", tint = BankerNavy)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedPt.fullDateLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Gray
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FinmaRollingDigits(
                            text = "${selectedPt.completedQuests}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedPt.completedQuests > 0) BankerEmerald else BankerNavy
                        )
                        Text(
                            text = if (selectedPt.completedQuests == 1) "quest done" else "quests done",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = BankerNavy
                        )
                    }
                }

                IconButton(
                    onClick = { if (safeIndex < points.lastIndex) selectedIndex = safeIndex + 1 },
                    enabled = safeIndex < points.lastIndex,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next day", tint = BankerNavy)
                }
            }

            // Fold-style colored metric badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FoldMetricBadge(
                    label = "Period Quests",
                    value = "$totalQuests",
                    accent = BankerNavy,
                    modifier = Modifier.weight(1f)
                )
                FoldMetricBadge(
                    label = "Active Days",
                    value = "$activeDays/${points.size}",
                    accent = BankerEmerald,
                    modifier = Modifier.weight(1f)
                )
                FoldMetricBadge(
                    label = "Day Status",
                    value = if (selectedPt.completedQuests > 0) "Studied" else "Rest",
                    accent = if (selectedPt.completedQuests > 0) BankerGold else Color.Gray,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Interactive scrubbable & tappable Fold chart canvas
        Surface(
            color = BankerNavy.copy(alpha = 0.03f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BankerNavy.copy(alpha = 0.08f))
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

                    // Subtle horizontal grid baseline
                    drawLine(
                        color = BankerNavy.copy(alpha = 0.08f),
                        start = Offset(padX, padTop + usableH),
                        end = Offset(padX + usableW, padTop + usableH),
                        strokeWidth = 2f
                    )

                    // Gradient area fill under the curve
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
                                BankerEmerald.copy(alpha = 0.28f),
                                BankerEmerald.copy(alpha = 0.02f)
                            ),
                            startY = padTop,
                            endY = padTop + usableH
                        )
                    )

                    // Main crisp line
                    val linePath = Path().apply {
                        coords.forEachIndexed { idx, pt ->
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = BankerEmerald,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )

                    // Snapping vertical indicator line (Fold style)
                    val indicatorX = padX + animatedNormX * usableW
                    drawLine(
                        color = BankerGold.copy(alpha = 0.75f),
                        start = Offset(indicatorX, padTop - 6f),
                        end = Offset(indicatorX, padTop + usableH),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    // Data nodes with active scale & glow
                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == safeIndex
                        if (isSelected) {
                            drawCircle(
                                color = BankerGold.copy(alpha = 0.25f),
                                radius = 22f,
                                center = pt
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 12f,
                                center = pt
                            )
                            drawCircle(
                                color = BankerGold,
                                radius = 8f,
                                center = pt
                            )
                        } else {
                            drawCircle(
                                color = if (points[idx].completedQuests > 0) BankerEmerald else BankerNavy.copy(alpha = 0.35f),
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
                            color = if (isSelected) BankerNavy else Color.Gray,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) BankerGold.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { selectedIndex = idx }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Tip: Drag or tap across the graph to inspect each day",
                    fontSize = 10.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
        }

        // Duolingo-inspired Streak Checkpoint Milestone Bar (10-Day / 14-Day Goal)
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
            color = BankerGold.copy(alpha = 0.10f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BankerGold.copy(alpha = 0.35f))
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
                        color = BankerNavy
                    )
                    Text(
                        text = "${(milestoneFraction * 100).toInt()}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BankerGold
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(BankerGold.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(milestoneFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(BankerGold)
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
    Surface(
        color = accent.copy(alpha = 0.09f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 10.sp, color = Color.Gray)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

/**
 * Inspired by Brilliant (Shot 0224: springy scale & border highlight)
 * + Duolingo (Shot 0838: smooth animated top progress bar & green success pulse).
 */
@Composable
fun DuolingoMcqProgressBar(
    answeredCount: Int,
    totalCount: Int,
    justAnsweredCorrect: Boolean,
    modifier: Modifier = Modifier
) {
    val targetProgress = (answeredCount.toFloat() / totalCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
        label = "duolingo_mcq_progress"
    )
    val barColor by animateColorAsState(
        targetValue = if (justAnsweredCorrect) BankerEmerald else BankerNavy,
        animationSpec = tween(250),
        label = "duolingo_mcq_bar_color"
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(BankerNavy.copy(alpha = 0.10f))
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
}

@Composable
fun BrilliantSpringMcqOption(
    optionIndex: Int,
    optionText: String,
    chosenIndex: Int?,
    correctIndex: Int,
    onSelect: () -> Unit
) {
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
            showCorrect -> BankerEmerald.copy(alpha = 0.16f)
            showWrong -> BankerDanger.copy(alpha = 0.14f)
            else -> Color.White
        },
        animationSpec = tween(180),
        label = "brilliant_opt_bg_$optionIndex"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            showCorrect -> BankerEmerald
            showWrong -> BankerDanger
            else -> BankerNavy.copy(alpha = 0.18f)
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
                            showCorrect -> BankerEmerald
                            showWrong -> BankerDanger
                            else -> BankerNavy.copy(alpha = 0.09f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    showCorrect -> Icon(Icons.Default.Check, contentDescription = "Correct", tint = Color.White, modifier = Modifier.size(16.dp))
                    showWrong -> Icon(Icons.Default.Close, contentDescription = "Wrong", tint = Color.White, modifier = Modifier.size(16.dp))
                    else -> Text(letter, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BankerNavy)
                }
            }
            Text(
                text = optionText,
                fontSize = 14.sp,
                fontWeight = if (showCorrect || showWrong) FontWeight.SemiBold else FontWeight.Normal,
                color = BankerNavy,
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
            // Radiating green success pulse ring
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = (size.minDimension * 0.45f) + (size.maxDimension * 0.45f * pulse.value)
                val alpha = (1f - pulse.value).coerceIn(0f, 1f) * 0.4f
                if (alpha > 0.01f) {
                    drawCircle(
                        color = BankerEmerald.copy(alpha = alpha),
                        radius = radius,
                        center = center
                    )
                }
            }
            Surface(
                color = BankerEmerald.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, BankerEmerald)
            ) {
                Text(
                    text = "🎉🎊🥳 Spot On! Cracker Performance! 🏆✨",
                    fontWeight = FontWeight.ExtraBold,
                    color = BankerEmerald,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
