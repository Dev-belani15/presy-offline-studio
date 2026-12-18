package com.presy.app.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presy.app.R
import com.presy.app.data.SongEntity
import com.presy.app.data.ThemeMode
import com.presy.app.data.VisualStyle
import com.presy.app.player.PlaybackUiState
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.ui.theme.PresyTheme
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private data class CachedDot(val center: Offset, val radius: Float)

private fun buildScallopedCornerWebPath(
    origin: Offset,
    startAngleDeg: Float,
    endAngleDeg: Float,
    spokeCount: Int,
    maxRadius: Float,
    rings: Int
): Pair<Path, Path> {
    val spokesPath = Path()
    val ringsPath = Path()
    val angles = DoubleArray(spokeCount) { idx ->
        val t = if (spokeCount <= 1) 0f else idx.toFloat() / (spokeCount - 1).toFloat()
        Math.toRadians((startAngleDeg + (endAngleDeg - startAngleDeg) * t).toDouble())
    }
    for (rad in angles) {
        spokesPath.moveTo(origin.x, origin.y)
        spokesPath.lineTo(
            origin.x + (cos(rad) * maxRadius).toFloat(),
            origin.y + (sin(rad) * maxRadius).toFloat()
        )
    }
    for (ringIdx in 1..rings) {
        val r = maxRadius * (ringIdx.toFloat() / (rings + 0.35f))
        for (i in 0 until angles.size - 1) {
            val a1 = angles[i]
            val a2 = angles[i + 1]
            val midA = (a1 + a2) / 2.0
            val p1x = origin.x + (cos(a1) * r).toFloat()
            val p1y = origin.y + (sin(a1) * r).toFloat()
            val p2x = origin.x + (cos(a2) * r).toFloat()
            val p2y = origin.y + (sin(a2) * r).toFloat()
            val sagR = r * 0.84f
            val cx = origin.x + (cos(midA) * sagR).toFloat()
            val cy = origin.y + (sin(midA) * sagR).toFloat()
            if (i == 0) ringsPath.moveTo(p1x, p1y)
            ringsPath.quadraticTo(cx, cy, p2x, p2y)
        }
    }
    return spokesPath to ringsPath
}

private fun DrawScope.drawSpiderEmblem(
    center: Offset,
    radius: Float,
    color: Color
) {
    val bodyW = radius * 0.24f
    val bodyH = radius * 0.36f
    // Abdomen & cephalothorax
    drawOval(
        color = color,
        topLeft = Offset(center.x - bodyW, center.y - bodyH * 0.2f),
        size = androidx.compose.ui.geometry.Size(bodyW * 2f, bodyH * 1.45f)
    )
    drawOval(
        color = color,
        topLeft = Offset(center.x - bodyW * 0.72f, center.y - bodyH * 0.95f),
        size = androidx.compose.ui.geometry.Size(bodyW * 1.44f, bodyH * 0.85f)
    )
    // 4 pairs of sharp Spider legs
    val legStroke = Stroke(width = (radius * 0.12f).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (side in listOf(-1f, 1f)) {
        // Upper 2 legs
        drawPath(
            Path().apply {
                moveTo(center.x + side * bodyW * 0.4f, center.y - bodyH * 0.4f)
                lineTo(center.x + side * radius * 0.65f, center.y - radius * 0.55f)
                lineTo(center.x + side * radius * 0.88f, center.y - radius * 0.92f)
            },
            color = color,
            style = legStroke
        )
        drawPath(
            Path().apply {
                moveTo(center.x + side * bodyW * 0.55f, center.y - bodyH * 0.12f)
                lineTo(center.x + side * radius * 0.85f, center.y - radius * 0.25f)
                lineTo(center.x + side * radius * 1.02f, center.y - radius * 0.52f)
            },
            color = color,
            style = legStroke
        )
        // Lower 2 legs
        drawPath(
            Path().apply {
                moveTo(center.x + side * bodyW * 0.55f, center.y + bodyH * 0.12f)
                lineTo(center.x + side * radius * 0.85f, center.y + radius * 0.32f)
                lineTo(center.x + side * radius * 0.96f, center.y + radius * 0.75f)
            },
            color = color,
            style = legStroke
        )
        drawPath(
            Path().apply {
                moveTo(center.x + side * bodyW * 0.4f, center.y + bodyH * 0.38f)
                lineTo(center.x + side * radius * 0.62f, center.y + radius * 0.65f)
                lineTo(center.x + side * radius * 0.74f, center.y + radius * 1.05f)
            },
            color = color,
            style = legStroke
        )
    }
}

@Composable
fun SpiderComicBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalPresyTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvas)
    ) {
        if (tokens.isBoldComic) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val splashAlpha = if (tokens.isDark) 0.24f else 0.16f
                        val dotAlpha = if (tokens.isDark) 0.30f else 0.22f

                        val blueSplash = Path().apply {
                            moveTo(w * 0.54f, 0f)
                            lineTo(w, 0f)
                            lineTo(w, h * 0.25f)
                            lineTo(w * 0.86f, h * 0.16f)
                            lineTo(w * 0.78f, h * 0.19f)
                            close()
                        }
                        val redSplash = Path().apply {
                            moveTo(0f, h * 0.72f)
                            lineTo(w * 0.18f, h * 0.86f)
                            lineTo(w * 0.24f, h * 0.83f)
                            lineTo(w * 0.44f, h)
                            lineTo(0f, h)
                            close()
                        }
                        val bottomBlue = Path().apply {
                            moveTo(w, h * 0.78f)
                            lineTo(w, h)
                            lineTo(w * 0.74f, h)
                            close()
                        }
                        val blueSplashColor = tokens.cyan.copy(alpha = splashAlpha)
                        val redSplashColor = tokens.coral.copy(alpha = splashAlpha)
                        val bottomBlueColor = tokens.cyan.copy(alpha = splashAlpha * 0.75f)
                        val redDotColor = tokens.coral.copy(alpha = dotAlpha)
                        val blueDotColor = tokens.cyan.copy(alpha = dotAlpha)
                        val dotStep = 10.dp.toPx()
                        val dotPad = 10.dp.toPx()
                        val webStrokeColor = if (tokens.isDark) {
                            Color.White.copy(alpha = 0.16f)
                        } else {
                            tokens.ink.copy(alpha = 0.12f)
                        }
                        val webStrokeWidth = 1.2.dp.toPx()
                        val webSpokesStroke = Stroke(width = webStrokeWidth, cap = StrokeCap.Round)
                        val webRingsStroke = Stroke(width = webStrokeWidth * 0.85f, cap = StrokeCap.Round)
                        val (webSpokesPath, webRingsPath) = buildScallopedCornerWebPath(
                            origin = Offset(w, 0f),
                            startAngleDeg = 94f,
                            endAngleDeg = 176f,
                            spokeCount = 6,
                            maxRadius = w * 0.46f,
                            rings = 4
                        )
                        val redDots = buildList {
                            for (row in 0..6) {
                                val rPx = ((6 - row) * 0.55f + 0.9f).dp.toPx()
                                for (col in 0..6 - row) {
                                    add(CachedDot(Offset(dotPad + col * dotStep, dotPad + row * dotStep), rPx))
                                }
                            }
                        }
                        val blueDots = buildList {
                            for (row in 0..5) {
                                val rPx = ((5 - row) * 0.55f + 0.9f).dp.toPx()
                                for (col in 0..5 - row) {
                                    add(CachedDot(Offset(w - dotPad - col * dotStep, h - dotPad - row * dotStep), rPx))
                                }
                            }
                        }
                        val speedColor = tokens.coral.copy(alpha = if (tokens.isDark) 0.28f else 0.18f)
                        val speedStrokeWidth = 1.5.dp.toPx()
                        val speedOffset = 14.dp.toPx()
                        val speedLines = Array(4) { i ->
                            val y0 = h * (0.48f + i * 0.025f)
                            Offset(0f, y0) to Offset(w * (0.14f - i * 0.022f), y0 - speedOffset)
                        }

                        onDrawBehind {
                            drawPath(blueSplash, color = blueSplashColor)
                            drawPath(redSplash, color = redSplashColor)
                            drawPath(bottomBlue, color = bottomBlueColor)

                            for (dot in redDots) {
                                drawCircle(color = redDotColor, radius = dot.radius, center = dot.center)
                            }
                            for (dot in blueDots) {
                                drawCircle(color = blueDotColor, radius = dot.radius, center = dot.center)
                            }

                            drawPath(webSpokesPath, color = webStrokeColor, style = webSpokesStroke)
                            drawPath(webRingsPath, color = webStrokeColor, style = webRingsStroke)

                            for ((start, end) in speedLines) {
                                drawLine(
                                    color = speedColor,
                                    start = start,
                                    end = end,
                                    strokeWidth = speedStrokeWidth,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
            )
        }
        content()
    }
}

@Composable
fun SpiderBrandWordmark(
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Sharp chromatic Spider-Man emblem without a clunky square box
        Box(
            modifier = Modifier.size(width = 25.dp, height = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_presy_spider_mark),
                contentDescription = null,
                colorFilter = ColorFilter.tint(tokens.cyan.copy(alpha = 0.85f)),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .offset(x = 1.6.dp, y = 1.1.dp)
            )
            Image(
                painter = painterResource(id = R.drawable.ic_presy_spider_mark),
                contentDescription = "Spider-Man emblem",
                colorFilter = ColorFilter.tint(tokens.coral),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Box {
                // Chromatic Spider-Verse cyan & red offset behind wordmark (hidden from semantics)
                Text(
                    text = "PRESY",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    fontSize = 26.sp,
                    letterSpacing = 0.8.sp,
                    color = tokens.cyan,
                    modifier = Modifier
                        .offset(x = 2.dp, y = 1.4.dp)
                        .clearAndSetSemantics {}
                )
                Text(
                    text = "PRESY",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    fontSize = 26.sp,
                    letterSpacing = 0.8.sp,
                    color = tokens.coral,
                    modifier = Modifier
                        .offset(x = (-1.4).dp, y = (-0.9).dp)
                        .clearAndSetSemantics {}
                )
                Text(
                    text = "PRESY",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    fontSize = 26.sp,
                    letterSpacing = 0.8.sp,
                    color = tokens.textPrimary
                )
            }
            // Kinetic red comic brush slash underline
            Spacer(
                modifier = Modifier
                    .width(98.dp)
                    .height(5.5.dp)
                    .drawWithCache {
                        val slash = Path().apply {
                            moveTo(0f, size.height * 0.82f)
                            quadraticTo(size.width * 0.45f, 0f, size.width, size.height * 0.20f)
                            lineTo(size.width * 0.88f, size.height)
                            quadraticTo(size.width * 0.40f, size.height * 0.56f, 0f, size.height)
                            close()
                        }
                        onDrawBehind {
                            drawPath(slash, color = tokens.coral)
                        }
                    }
            )
        }
    }
}

@Composable
fun SpiderHeroBanner(
    greeting: String,
    userName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summaryText: String = ""
) {
    val tokens = LocalPresyTokens.current
    BentoCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = Color(0xFF0B0D19),
        accentColor = tokens.coral,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            // Edited full-bleed Spider-Man cinematic profile artwork
            Image(
                painter = painterResource(id = R.drawable.spider_hero_banner),
                contentDescription = "Spider-Man",
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxSize()
            )

            // Smooth dark-crimson left scrim + subtle halftone comic texture for crisp text legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xF00B0D19),
                            0.48f to Color(0xCC120B18),
                            0.74f to Color(0x28120B18),
                            1.0f to Color.Transparent
                        )
                    )
            )

            Spacer(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(width = 160.dp, height = 74.dp)
                    .drawWithCache {
                        val dotStep = 8.dp.toPx()
                        val pad = 12.dp.toPx()
                        val minR = 0.8.dp.toPx()
                        val blueDot = Color(0xFF38BDF8).copy(alpha = 0.24f)
                        val redDot = Color(0xFFFF3B45).copy(alpha = 0.28f)
                        onDrawBehind {
                            for (row in 0..4) {
                                val r = (1.9f - row * 0.22f).dp.toPx().coerceAtLeast(minR)
                                for (col in 0..5 - row) {
                                    drawCircle(
                                        color = if ((row + col) % 2 == 0) blueDot else redDot,
                                        radius = r,
                                        center = Offset(pad + col * dotStep, pad + row * dotStep)
                                    )
                                }
                            }
                        }
                    }
            )

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .fillMaxWidth(0.66f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.coral,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.60f))
                ) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Keep going, $userName!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = summaryText.ifBlank { "100% Offline • Tap for Stats" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = tokens.yellow,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SpiderLaunchIntroOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    onSkip: () -> Unit = onFinished
) {
    val webProgress = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.36f) }
    val glitchOffset = remember { Animatable(1f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    // Precompute web geometry trigonometry & reusable path once so every frame at 60fps+ does minimal work
    val spokeCount = 12
    val spokeCos = remember {
        FloatArray(spokeCount) { i ->
            cos(Math.toRadians((i * (360f / spokeCount)).toDouble())).toFloat()
        }
    }
    val spokeSin = remember {
        FloatArray(spokeCount) { i ->
            sin(Math.toRadians((i * (360f / spokeCount)).toDouble())).toFloat()
        }
    }
    val midCos = remember {
        FloatArray(spokeCount) { i ->
            val a1 = Math.toRadians((i * (360f / spokeCount)).toDouble())
            val a2 = Math.toRadians(((i + 1) * (360f / spokeCount)).toDouble())
            cos((a1 + a2) / 2.0).toFloat()
        }
    }
    val midSin = remember {
        FloatArray(spokeCount) { i ->
            val a1 = Math.toRadians((i * (360f / spokeCount)).toDouble())
            val a2 = Math.toRadians(((i + 1) * (360f / spokeCount)).toDouble())
            sin((a1 + a2) / 2.0).toFloat()
        }
    }
    val ringPath = remember { Path() }
    val slashPath = remember { Path() }

    LaunchedEffect(Unit) {
        // Total duration ~890ms (within 800-1200ms target): fast, snappy, 60fps
        launch {
            webProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            glitchOffset.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
        delay(90L)
        wordmarkAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        )
        delay(380L)
        overlayAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A1026),
                        Color(0xFF0A0D18),
                        Color(0xFF05070E)
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onSkip() },
        contentAlignment = Alignment.Center
    ) {
        // Animated expanding Spider-Web burst behind emblem (zero allocations per frame)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val progress = webProgress.value
            val cx = size.width * 0.5f
            val cy = size.height * 0.45f
            val maxR = size.minDimension * 0.58f * progress

            if (maxR > 1f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE62429).copy(alpha = 0.28f * progress),
                            Color(0xFF38BDF8).copy(alpha = 0.14f * progress),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = maxR
                    ),
                    radius = maxR,
                    center = Offset(cx, cy)
                )
            }

            val strokeColor = Color.White.copy(alpha = 0.22f * (1f - progress * 0.25f))
            val cyanSpokeColor = Color(0xFF38BDF8).copy(alpha = 0.22f)
            val spokeWidth = 1.2.dp.toPx()
            for (i in 0 until spokeCount) {
                drawLine(
                    color = if (i % 2 == 0) cyanSpokeColor else strokeColor,
                    start = Offset(cx, cy),
                    end = Offset(cx + spokeCos[i] * maxR, cy + spokeSin[i] * maxR),
                    strokeWidth = spokeWidth,
                    cap = StrokeCap.Round
                )
            }

            val ringWidth = 1.1.dp.toPx()
            val ringStroke = Stroke(width = ringWidth)
            val rings = floatArrayOf(0.28f, 0.52f, 0.78f, 1.0f)
            for (ringIdx in rings.indices) {
                val r = maxR * rings[ringIdx]
                if (r > 4f) {
                    ringPath.reset()
                    for (i in 0 until spokeCount) {
                        val next = (i + 1) % spokeCount
                        val p1x = cx + spokeCos[i] * r
                        val p1y = cy + spokeSin[i] * r
                        val p2x = cx + spokeCos[next] * r
                        val p2y = cy + spokeSin[next] * r
                        val ctrlX = cx + midCos[i] * r * 0.84f
                        val ctrlY = cy + midSin[i] * r * 0.84f
                        if (i == 0) ringPath.moveTo(p1x, p1y)
                        ringPath.quadraticTo(ctrlX, ctrlY, p2x, p2y)
                    }
                    ringPath.close()
                    drawPath(ringPath, color = strokeColor, style = ringStroke)
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 86.dp, height = 112.dp)
                    .graphicsLayer {
                        val s = emblemScale.value
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_presy_spider_mark),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0xFF38BDF8).copy(alpha = 0.90f)),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = (2.6.dp + 8.dp * glitchOffset.value).toPx()
                            translationY = 2.dp.toPx()
                        }
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_presy_spider_mark),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0xFFFF2E38).copy(alpha = 0.72f)),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -(2.6.dp + 8.dp * glitchOffset.value).toPx()
                            translationY = (-1.6).dp.toPx()
                        }
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_presy_spider_mark),
                    contentDescription = "PRESY Spider Emblem",
                    colorFilter = ColorFilter.tint(Color(0xFFE62429)),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = (1f - wordmarkAlpha.value) * 22f
                }
            ) {
                Box {
                    Text(
                        text = "PRESY",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 36.sp,
                        letterSpacing = 1.6.sp,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.offset(x = 2.5.dp, y = 1.6.dp)
                    )
                    Text(
                        text = "PRESY",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 36.sp,
                        letterSpacing = 1.6.sp,
                        color = Color(0xFFE62429),
                        modifier = Modifier.offset(x = (-1.8).dp, y = (-1.1).dp)
                    )
                    Text(
                        text = "PRESY",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 36.sp,
                        letterSpacing = 1.6.sp,
                        color = Color.White
                    )
                }
                Canvas(
                    modifier = Modifier
                        .width(136.dp)
                        .height(6.dp)
                ) {
                    val w = size.width * wordmarkAlpha.value
                    if (w > 4f) {
                        slashPath.reset()
                        slashPath.moveTo(0f, size.height * 0.82f)
                        slashPath.quadraticTo(w * 0.45f, 0f, w, size.height * 0.20f)
                        slashPath.lineTo(w * 0.88f, size.height)
                        slashPath.quadraticTo(w * 0.40f, size.height * 0.56f, 0f, size.height)
                        slashPath.close()
                        drawPath(slashPath, color = Color(0xFFE62429))
                    }
                }
                Text(
                    text = "OFFLINE AUDIO • EBOOK READER",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
fun VinylArtworkCard(
    albumArtUri: String,
    contentUri: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    Box(
        modifier = modifier
            .fillMaxWidth(0.94f)
            .aspectRatio(1.08f),
        contentAlignment = Alignment.CenterStart
    ) {
        // Spider-Verse comic halftone burst peeking behind cover (density-scaled)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dotR = 2.2.dp.toPx()
            val step = 8.dp.toPx()
            val pad = 6.dp.toPx()
            for (r in 0..4) {
                for (c in 0..4 - r) {
                    drawCircle(
                        color = tokens.coral.copy(alpha = 0.36f),
                        radius = dotR,
                        center = Offset(pad + c * step, pad + r * step)
                    )
                    drawCircle(
                        color = tokens.cyan.copy(alpha = 0.36f),
                        radius = dotR,
                        center = Offset(size.width - pad - c * step, size.height - pad - r * step)
                    )
                }
            }
        }

        // Peeking vinyl disc on the right with grooves + Spider emblem center label
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(0.84f)
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF1A1F2E),
                            Color(0xFF0A0C12),
                            Color(0xFF22283A),
                            Color(0xFF090B10)
                        )
                    )
                )
                .border(BorderStroke(2.dp, tokens.borderColor), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                for (g in listOf(0.45f, 0.58f, 0.70f, 0.82f, 0.91f)) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = maxR * g,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(tokens.coral)
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(30.dp)) {
                    drawSpiderEmblem(
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.42f,
                        color = Color(0xFF090B10)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0B0D14))
                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            )
        }

        // Foreground Square Comic Framed Album Cover
        BentoCard(
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .aspectRatio(1f),
            backgroundColor = tokens.card,
            accentColor = tokens.coral,
            cornerRadius = 20.dp
        ) {
            AlbumArtworkBox(
                albumArtUri = albumArtUri,
                contentUri = contentUri,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 18.dp,
                useBrandFallback = albumArtUri.isBlank() && contentUri.isBlank()
            )
        }
    }
}

@Composable
fun SpiderCitySkylineOverlay(
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val buildings = listOf(
                0.00f to 0.55f, 0.08f to 0.35f, 0.14f to 0.68f, 0.22f to 0.42f,
                0.31f to 0.60f, 0.40f to 0.28f, 0.49f to 0.52f, 0.58f to 0.22f,
                0.67f to 0.58f, 0.76f to 0.36f, 0.85f to 0.64f, 0.92f to 0.38f, 1.00f to 0.50f
            )
            val skyline = Path().apply {
                moveTo(0f, h)
                buildings.forEachIndexed { idx, (xFrac, topFrac) ->
                    val x = w * xFrac
                    val y = h * topFrac
                    if (idx == 0) {
                        lineTo(x, y)
                    } else {
                        val prevY = h * buildings[idx - 1].second
                        lineTo(x, prevY)
                        lineTo(x, y)
                    }
                }
                lineTo(w, h)
                close()
            }
            val skylineBrush = Brush.verticalGradient(
                listOf(
                    tokens.coral.copy(alpha = if (tokens.isDark) 0.24f else 0.16f),
                    tokens.cyan.copy(alpha = if (tokens.isDark) 0.30f else 0.20f)
                )
            )
            val heroCenter = Offset(w * 0.68f, h * 0.24f)
            val webStart = Offset(w * 0.76f, 0f)
            val webColor = tokens.textPrimary.copy(alpha = 0.22f)
            val spiderColor = tokens.textPrimary.copy(alpha = 0.28f)
            val lineW = 1.2.dp.toPx()
            val spiderR = 7.dp.toPx()

            onDrawBehind {
                drawPath(skyline, brush = skylineBrush)
                drawLine(
                    color = webColor,
                    start = webStart,
                    end = heroCenter,
                    strokeWidth = lineW
                )
                drawSpiderEmblem(
                    center = heroCenter,
                    radius = spiderR,
                    color = spiderColor
                )
            }
        }
    )
}

@Composable
fun FloatingSpiderMiniPlayer(
    playback: PlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenBookPlayer: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
    activeEbookTitle: String? = null,
    activeEbookAuthor: String? = null,
    activeEbookCover: String = "",
    isEbookPlaying: Boolean = false,
    ebookProgress: Float = 0f,
    onPrevious: () -> Unit = {},
    onToggleEbookPlayPause: () -> Unit = {},
    onEbookBack15: () -> Unit = {},
    onEbookForward30: () -> Unit = {}
) {
    val song = playback.currentSong
    val showEbookAsPrimary = (song == null || isEbookPlaying) && !activeEbookTitle.isNullOrBlank()
    if (song == null && activeEbookTitle.isNullOrBlank()) return

    val tokens = LocalPresyTokens.current
    val progress = if (showEbookAsPrimary) {
        ebookProgress.coerceIn(0f, 1f)
    } else if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val shape = RoundedCornerShape(24.dp)
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0E1019), Color(0xFF151927), Color(0xFF1C1018))
                )
            )
            .border(
                BorderStroke(
                    1.8.dp,
                    Brush.horizontalGradient(listOf(tokens.coral, tokens.cyan, tokens.coral))
                ),
                shape
            )
            .pointerInput(showEbookAsPrimary, song?.id) {
                if (!showEbookAsPrimary) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum < -70f) onNext()
                            else if (dragAccum > 70f) onPrevious()
                        }
                    )
                }
            }
            .clickable {
                if (showEbookAsPrimary) onOpenBookPlayer() else onOpenNowPlaying()
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtworkBox(
                    albumArtUri = if (showEbookAsPrimary) activeEbookCover else song?.effectiveArtUri.orEmpty(),
                    contentUri = if (showEbookAsPrimary) "" else song?.contentUri.orEmpty(),
                    modifier = Modifier.size(40.dp),
                    cornerRadius = 11.dp,
                    useBrandFallback = if (showEbookAsPrimary) activeEbookCover.isBlank() else song?.effectiveArtUri.isNullOrBlank()
                )
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showEbookAsPrimary) activeEbookTitle else song?.title.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showEbookAsPrimary) {
                            activeEbookAuthor.orEmpty().ifBlank { "eBook Narrator" }
                        } else {
                            song?.artist.orEmpty().ifBlank { "Unknown Artist" }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))

                if (!showEbookAsPrimary && !activeEbookTitle.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.size(28.dp),
                        onClick = onOpenBookPlayer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = "Open eBook player",
                                tint = tokens.cyan,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                if (showEbookAsPrimary) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.09f),
                        modifier = Modifier.size(32.dp),
                        onClick = onEbookBack15
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_widget_replay_15),
                                contentDescription = "Back 15s",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.size(34.dp),
                        onClick = onToggleEbookPlayPause
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isEbookPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or Pause",
                                tint = Color(0xFF0E1019),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.09f),
                        modifier = Modifier.size(32.dp),
                        onClick = onEbookForward30
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Forward30,
                                contentDescription = "Forward 30s",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.09f),
                        modifier = Modifier.size(30.dp),
                        onClick = onPrevious
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous track",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = tokens.coral,
                        modifier = Modifier.size(34.dp),
                        onClick = onTogglePlayPause
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or Pause",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.09f),
                        modifier = Modifier.size(30.dp),
                        onClick = onNext
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = if (showEbookAsPrimary) tokens.cyan else tokens.coral,
                trackColor = Color.White.copy(alpha = 0.14f)
            )
        }
    }
}


object SpiderQuoteCardExporter {
    fun saveQuoteCard(context: Context, quote: String, bookTitle: String, author: String): String? {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)

        // Warm comic paper background
        canvas.drawColor(android.graphics.Color.parseColor("#FBF7F0"))

        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E62429")
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1D4ED8")
        }
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#111319")
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }

        // Halftone corner dots
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#33E62429")
        }
        for (r in 0..7) {
            for (c in 0..7 - r) {
                canvas.drawCircle(70f + c * 36f, 70f + r * 36f, (8 - r) * 1.6f, dotPaint)
            }
        }

        // Blue & Red corner slashes
        val slash = android.graphics.Path().apply {
            moveTo(width * 0.65f, 0f)
            lineTo(width.toFloat(), 0f)
            lineTo(width.toFloat(), 280f)
            close()
        }
        canvas.drawPath(slash, bluePaint)

        // Card container with offset ink shadow
        val cardRect = RectF(90f, 170f, width - 90f, height - 190f)
        val shadowRect = RectF(108f, 188f, width - 72f, height - 172f)
        canvas.drawRoundRect(shadowRect, 40f, 40f, redPaint)
        val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        canvas.drawRoundRect(cardRect, 40f, 40f, whiteFill)
        canvas.drawRoundRect(cardRect, 40f, 40f, inkPaint)

        // Brand badge
        val badgeRect = RectF(140f, 225f, 410f, 295f)
        canvas.drawRoundRect(badgeRect, 18f, 18f, redPaint)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("PRESY QUOTE", 168f, 273f, badgeText)

        // Quote text using StaticLayout
        val quoteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#111319")
            textSize = 54f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val cleanQuote = "\u201C${quote.trim().take(360)}\u201D"
        val layout = StaticLayout.Builder
            .obtain(cleanQuote, 0, cleanQuote.length, quoteTextPaint, width - 280)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(14f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(140f, 360f)
        layout.draw(canvas)
        canvas.restore()

        // Footer book & author
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1D4ED8")
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(bookTitle.take(36), 140f, height - 300f, metaPaint)
        metaPaint.color = android.graphics.Color.parseColor("#5A6272")
        metaPaint.textSize = 32f
        canvas.drawText("by ${author.take(36)}", 140f, height - 245f, metaPaint)

        return saveBitmapToPictures(context, bitmap, "PRESY_Quote_${System.currentTimeMillis()}.png")
    }

    private fun saveBitmapToPictures(context: Context, bitmap: Bitmap, filename: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PRESY")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                val savedOk = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    } == true
                }.getOrDefault(false)
                if (!savedOk) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                    null
                } else {
                    "Pictures/PRESY/$filename"
                }
            } else {
                val dir = File(context.filesDir, "quote_cards").apply { mkdirs() }
                val file = File(dir, filename)
                val savedOk = runCatching {
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                }.getOrDefault(false)
                if (!savedOk) {
                    runCatching { file.delete() }
                    null
                } else {
                    file.absolutePath
                }
            }
        } catch (_: Throwable) {
            null
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070911, widthDp = 380)
@Composable
private fun SpiderHomeHeaderAndBannerPreview() {
    PresyTheme(themeMode = ThemeMode.DARK, visualStyle = VisualStyle.BOLD_COMIC) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF070911))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SpiderBrandWordmark()
            SpiderHeroBanner(
                greeting = "Good Morning!",
                userName = "Dev",
                summaryText = "122 Tracks • 1 Book • Tap for Stats",
                onClick = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF7F0, widthDp = 380)
@Composable
private fun SpiderHomeHeaderAndBannerLightPreview() {
    PresyTheme(themeMode = ThemeMode.LIGHT, visualStyle = VisualStyle.BOLD_COMIC) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFFBF7F0))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SpiderBrandWordmark()
            SpiderHeroBanner(
                greeting = "Good Morning!",
                userName = "Dev",
                summaryText = "122 Tracks • 1 Book • Tap for Stats",
                onClick = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070911, widthDp = 380)
@Composable
private fun FloatingSpiderMiniPlayerPreview() {
    PresyTheme(themeMode = ThemeMode.DARK, visualStyle = VisualStyle.BOLD_COMIC) {
        val sampleSong = SongEntity(
            id = 1L,
            title = "Beggin'",
            artist = "Måneskin",
            album = "Chosen",
            albumId = 1L,
            albumArtist = "Måneskin",
            genre = "Rock",
            durationMs = 211_000L,
            trackNumber = 1,
            discNumber = 1,
            year = 2017,
            contentUri = "",
            albumArtUri = "",
            folderPath = "",
            filePath = "",
            fileSize = 0L,
            mimeType = "audio/mpeg",
            bitrate = 320,
            dateAddedSec = 0L,
            dateModifiedSec = 0L
        )
        FloatingSpiderMiniPlayer(
            playback = PlaybackUiState(
                currentSong = sampleSong,
                isPlaying = true,
                positionMs = 82_000L,
                durationMs = 211_000L
            ),
            activeEbookTitle = "Spider-Verse Notes",
            onTogglePlayPause = {},
            onPrevious = {},
            onNext = {},
            onOpenBookPlayer = {},
            onOpenNowPlaying = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF05070E, widthDp = 380, heightDp = 640)
@Composable
private fun SpiderLaunchIntroPreview() {
    PresyTheme(themeMode = ThemeMode.DARK, visualStyle = VisualStyle.BOLD_COMIC) {
        SpiderLaunchIntroOverlay(onFinished = {})
    }
}
