package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Shader
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.config.AppConfig
import com.example.model.AnimeItem
import com.example.model.ContentSanitizer
import com.example.ui.theme.AmberStar
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MidnightBgElevated
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun AppLogoView(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp
) {
    val logoUrl = AppConfig.LOGO_URL
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MidnightBg)
            .border(1.5.dp, NeonPurple.copy(alpha = 0.85f), RoundedCornerShape(cornerRadius))
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(logoUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .size(256, 256)
                    .build(),
                placeholder = painterResource(R.drawable.app_logo),
                error = painterResource(R.drawable.app_logo),
                contentDescription = AppConfig.APP_NAME,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = AppConfig.APP_NAME,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Pre-cached RadialGradient neon purple/pink halo behind hero/logo elements.
 * Uses drawWithCache + compositor graphicsLayer so zero shaders are allocated per frame.
 */
@Composable
fun NeonLogoGlowAura(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    pulse: Boolean = true
) {
    val scaleState = if (pulse) {
        val transition = rememberInfiniteTransition(label = "neon_aura")
        transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aura_scale"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
                alpha = 0.85f + (s - 0.94f)
            }
            .drawWithCache {
                val brush = Brush.radialGradient(
                    colors = listOf(
                        NeonMagenta.copy(alpha = 0.42f),
                        NeonPurple.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    radius = this.size.minDimension * 0.5f
                )
                onDrawBehind {
                    drawCircle(brush = brush)
                }
            }
    )
}

private data class SakuraPetalSeed(
    val xFraction: Float,
    val yOffset: Float,
    val speed: Float,
    val sizeDp: Float,
    val swayAmp: Float,
    val phase: Float,
    val rotationSpeed: Float,
    val alpha: Float
)

private fun createSakuraPetalSprite(pxSize: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(pxSize, pxSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val cx = pxSize / 2f
    val cy = pxSize / 2f
    val r = pxSize * 0.42f
    val path = AndroidPath().apply {
        moveTo(cx, cy - r * 0.68f)
        cubicTo(cx + r * 0.42f, cy - r * 1.05f, cx + r * 0.95f, cy - r * 0.2f, cx, cy + r)
        cubicTo(cx - r * 0.95f, cy - r * 0.2f, cx - r * 0.42f, cy - r * 1.05f, cx, cy - r * 0.68f)
        close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LinearGradient(
            cx,
            cy - r,
            cx,
            cy + r,
            SakuraPink.toArgb(),
            NeonPink.toArgb(),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawPath(path, paint)
    return bitmap.asImageBitmap()
}

@Composable
fun SakuraPetalOverlay(
    modifier: Modifier = Modifier,
    petalCount: Int = 20,
    paused: Boolean = false
) {
    val seeds = remember(petalCount) {
        val rng = Random(42)
        List(petalCount) {
            SakuraPetalSeed(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.08f + rng.nextFloat() * 0.10f,
                sizeDp = 9f + rng.nextFloat() * 8f,
                swayAmp = 14f + rng.nextFloat() * 20f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                rotationSpeed = 40f + rng.nextFloat() * 80f,
                alpha = 0.40f + rng.nextFloat() * 0.45f
            )
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            isStarted = event.targetState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    if (!isStarted || paused) return

    val density = LocalDensity.current
    val spritePx = remember(density) { with(density) { 24.dp.roundToPx().coerceIn(24, 96) } }
    val petalBitmap = remember(spritePx) { createSakuraPetalSprite(spritePx) }

    val transition = rememberInfiniteTransition(label = "sakura")
    val progressState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sakura_progress"
    )

    // Reading progressState.value strictly inside Canvas draw lambda avoids per-frame recompositions
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val progress = progressState.value

        for (i in seeds.indices) {
            val seed = seeds[i]
            val yFrac = (seed.yOffset + progress * (1f + seed.speed * 4f)) % 1.15f - 0.08f
            val cy = yFrac * h
            val sway = sin((progress * 4f * PI.toFloat()) + seed.phase) * seed.swayAmp.dp.toPx()
            val cx = (seed.xFraction * w + sway).coerceIn(-24f, w + 24f)
            val angle = progress * seed.rotationSpeed * 3f + seed.phase * 57f
            val drawSize = (seed.sizeDp * 2f).dp.toPx().roundToInt().coerceAtLeast(8)
            val half = drawSize / 2

            withTransform({
                rotate(degrees = angle, pivot = Offset(cx, cy))
            }) {
                drawImage(
                    image = petalBitmap,
                    dstOffset = IntOffset((cx - half).roundToInt(), (cy - half).roundToInt()),
                    dstSize = IntSize(drawSize, drawSize),
                    alpha = seed.alpha
                )
            }
        }
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null
) {
    val baseModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = baseModifier.height(48.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (enabled) {
                        Modifier.background(brush = BrandGradientBrush, shape = RoundedCornerShape(16.dp))
                    } else {
                        Modifier.background(color = GalaxySurfaceVariant, shape = RoundedCornerShape(16.dp))
                    }
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) StarlightWhite else LavenderMuted,
                    maxLines = 1
                )
            }
        }
    }
}

private val DefaultGlassShape = RoundedCornerShape(20.dp)
private val GlassCardBg = MidnightBgElevated.copy(alpha = 0.88f)
private val GlassCardNeonBorder = BorderStroke(
    width = 1.dp,
    brush = Brush.linearGradient(
        colors = listOf(
            SakuraPink.copy(alpha = 0.30f),
            GalaxyBorder,
            NeonPurple.copy(alpha = 0.38f)
        )
    )
)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = remember(cornerRadius) {
        if (cornerRadius == 20.dp) DefaultGlassShape else RoundedCornerShape(cornerRadius)
    }
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = GlassCardBg,
        border = GlassCardNeonBorder
    ) {
        content()
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(GalaxySurfaceVariant)
    )
}

private val StaticPosterPlaceholder = ColorPainter(GalaxySurfaceVariant)
private val PosterCardShape = RoundedCornerShape(14.dp)
private val PosterBadgeShape = RoundedCornerShape(6.dp)
private val PosterBorderStroke = BorderStroke(
    width = 1.dp,
    brush = Brush.linearGradient(
        colors = listOf(
            NeonPurple.copy(alpha = 0.36f),
            GalaxyBorder.copy(alpha = 0.65f),
            NeonMagenta.copy(alpha = 0.28f)
        )
    )
)
private val RatingBadgeBg = MidnightBg.copy(alpha = 0.85f)

/**
 * Lightweight AsyncImage without subcomposition, downsampled cleanly to card size
 * so large images never cause frame drops while scrolling.
 */
@Composable
fun GalaxyAsyncImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetWidthPx: Int = 360,
    targetHeightPx: Int = 540
) {
    val context = LocalContext.current
    val request = remember(url, targetWidthPx, targetHeightPx) {
        ImageRequest.Builder(context)
            .data(url.ifBlank { null })
            .size(targetWidthPx, targetHeightPx)
            .precision(Precision.INEXACT)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        placeholder = StaticPosterPlaceholder,
        error = StaticPosterPlaceholder,
        fallback = StaticPosterPlaceholder,
        modifier = modifier
    )
}

@Composable
fun PosterCard(
    anime: AnimeItem,
    newBadgeText: String,
    onAnimeClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 122.dp
) {
    val isRecent = remember(anime.id, anime.updatedAt, anime.createdAt) {
        ContentSanitizer.isRecentlyUpdated(anime)
    }
    val ratingText = remember(anime.rating) {
        if (anime.rating > 0.0) String.format(Locale.US, "%.1f", anime.rating) else ""
    }
    val clickModifier = remember(anime.id, onAnimeClick) {
        Modifier.clickable { onAnimeClick(anime.id) }
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .clip(PosterCardShape)
            .then(clickModifier)
            .testTag("poster_card_${anime.id}")
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = PosterCardShape,
            color = GalaxySurface,
            border = PosterBorderStroke
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                GalaxyAsyncImage(
                    url = anime.posterUrl,
                    contentDescription = anime.title,
                    targetWidthPx = 240,
                    targetHeightPx = 360,
                    modifier = Modifier.fillMaxSize()
                )
                if (ratingText.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .background(RatingBadgeBg, PosterBadgeShape)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = AmberStar,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = ratingText,
                            style = MaterialTheme.typography.labelSmall,
                            color = StarlightWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (isRecent) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(NeonMagenta, PosterBadgeShape)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = newBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = StarlightWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = anime.title,
            style = MaterialTheme.typography.labelLarge,
            color = StarlightWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
fun AnimeSkeletonRow(modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(5, contentType = { "skeleton" }) {
            Column(modifier = Modifier.width(122.dp)) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
                    cornerRadius = 14.dp
                )
                Spacer(Modifier.height(6.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp),
                    cornerRadius = 6.dp
                )
            }
        }
    }
}

@Composable
fun OfflineBanner(
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = CrimsonError.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = null,
                tint = CrimsonError,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = StarlightWhite)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LavenderMuted)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = SakuraPink,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun EmptyStateIllustration(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(110.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(NeonPurple.copy(alpha = 0.35f), Color.Transparent)
                        ),
                        radius = size.minDimension * 0.65f
                    )
                }
        ) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.34f
            drawCircle(
                brush = Brush.linearGradient(listOf(NeonPurple, NeonMagenta)),
                radius = radius,
                center = c
            )
            drawCircle(
                color = MidnightBg,
                radius = radius * 0.78f,
                center = Offset(c.x + radius * 0.32f, c.y - radius * 0.16f)
            )
            val flowerCenter = Offset(c.x + radius * 0.55f, c.y + radius * 0.45f)
            val petalR = radius * 0.25f
            for (i in 0 until 5) {
                val angle = (i * 72f) * (PI.toFloat() / 180f)
                val px = flowerCenter.x + cos(angle) * petalR * 0.85f
                val py = flowerCenter.y + sin(angle) * petalR * 0.85f
                drawCircle(
                    color = SakuraPink,
                    radius = petalR * 0.52f,
                    center = Offset(px, py)
                )
            }
            drawCircle(color = AmberStar, radius = petalR * 0.28f, center = flowerCenter)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = StarlightWhite,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = LavenderMuted,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            GradientButton(text = actionLabel, onClick = onAction)
        }
    }
}
