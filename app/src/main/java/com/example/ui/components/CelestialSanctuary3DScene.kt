package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.PrayerSlot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
        return Vec3(x / len, y / len, z / len)
    }
}

private data class Face3D(
    val vertices: List<Vec3>,
    val baseColor: Color,
    val emissiveBoost: Float = 0f,
    val metallicRim: Float = 0.15f,
)

private data class ProjectedFace(
    val points: List<Offset>,
    val depth: Float,
    val shadedColor: Color,
)

private data class PrayerAtmosphere(
    val skyTop: Color,
    val skyHorizon: Color,
    val groundTint: Color,
    val keyLightColor: Color,
    val keyLightDir: Vec3,
    val ambientStrength: Float,
    val starAlpha: Float,
    val lanternGlow: Float,
    val isNightCelestial: Boolean,
    val celestialColor: Color,
)

private fun atmosphereFor(slot: PrayerSlot, progress: Float): PrayerAtmosphere = when (slot) {
    PrayerSlot.IMSAK -> PrayerAtmosphere(
        skyTop = Color(0xFF141828),
        skyHorizon = Color(0xFF3E3446),
        groundTint = Color(0xFF282321),
        keyLightColor = Color(0xFFE0B488),
        keyLightDir = Vec3(-0.7f, 0.35f, 0.6f).normalized(),
        ambientStrength = 0.42f,
        starAlpha = 0.65f,
        lanternGlow = 0.85f,
        isNightCelestial = true,
        celestialColor = Color(0xFFF6DFB0),
    )
    PrayerSlot.GUNES -> PrayerAtmosphere(
        skyTop = Color(0xFF2E3B4E),
        skyHorizon = Color(0xFFD9985A),
        groundTint = Color(0xFF473A2E),
        keyLightColor = Color(0xFFFFCF86),
        keyLightDir = Vec3(-0.85f + progress * 0.4f, 0.48f, 0.5f).normalized(),
        ambientStrength = 0.56f,
        starAlpha = 0.12f,
        lanternGlow = 0.25f,
        isNightCelestial = false,
        celestialColor = Color(0xFFFFD88A),
    )
    PrayerSlot.OGLE -> PrayerAtmosphere(
        skyTop = Color(0xFF3B5A78),
        skyHorizon = Color(0xFFE8D3B3),
        groundTint = Color(0xFF5A4E3F),
        keyLightColor = Color(0xFFFFF1D6),
        keyLightDir = Vec3(-0.15f + progress * 0.35f, 0.92f, 0.45f).normalized(),
        ambientStrength = 0.66f,
        starAlpha = 0f,
        lanternGlow = 0f,
        isNightCelestial = false,
        celestialColor = Color(0xFFFFF3CC),
    )
    PrayerSlot.IKINDI -> PrayerAtmosphere(
        skyTop = Color(0xFF3D4A5E),
        skyHorizon = Color(0xFFD8A05E),
        groundTint = Color(0xFF4F4133),
        keyLightColor = Color(0xFFFFCA78),
        keyLightDir = Vec3(0.55f + progress * 0.25f, 0.55f, 0.55f).normalized(),
        ambientStrength = 0.55f,
        starAlpha = 0.08f,
        lanternGlow = 0.2f,
        isNightCelestial = false,
        celestialColor = Color(0xFFFFC96E),
    )
    PrayerSlot.AKSAM -> PrayerAtmosphere(
        skyTop = Color(0xFF1F1D2E),
        skyHorizon = Color(0xFFB55D3A),
        groundTint = Color(0xFF332620),
        keyLightColor = Color(0xFFFF9B63),
        keyLightDir = Vec3(0.85f, 0.28f, 0.5f).normalized(),
        ambientStrength = 0.44f,
        starAlpha = 0.48f,
        lanternGlow = 0.92f,
        isNightCelestial = true,
        celestialColor = Color(0xFFF3CF92),
    )
    PrayerSlot.YATSI -> PrayerAtmosphere(
        skyTop = Color(0xFF10131F),
        skyHorizon = Color(0xFF282320),
        groundTint = Color(0xFF1D1A18),
        keyLightColor = Color(0xFFE6B672),
        keyLightDir = Vec3(0.35f, 0.65f, 0.65f).normalized(),
        ambientStrength = 0.38f,
        starAlpha = 0.95f,
        lanternGlow = 1.0f,
        isNightCelestial = true,
        celestialColor = Color(0xFFF8E5B8),
    )
}

/**
 * Procedural composite 3D Ottoman-inspired sanctuary geometry (courtyard plinth, octagonal drum,
 * arched lit windows, ribbed dome, amber finial, and twin minarets with balconies & conical spires).
 */
private object SanctuaryMeshBuilder {
    private val stoneLight = Color(0xFFE6DDD0)
    private val stoneMid = Color(0xFFCBBFA9)
    private val stoneDark = Color(0xFF9C8F7C)
    private val domeLead = Color(0xFF6B7078)
    private val amberBronze = Color(0xFFD8973C)
    private val windowGlow = Color(0xFFFFC768)

    fun buildMesh(): List<Face3D> {
        val faces = mutableListOf<Face3D>()

        // 1. Stepped Stone Plinth Base (flush with ground y = 0)
        addPrism(faces, cx = 0f, cz = 0f, yBottom = 0f, yTop = 0.22f, radius = 1.85f, sides = 8, color = stoneDark)
        addPrism(faces, cx = 0f, cz = 0f, yBottom = 0.22f, yTop = 0.36f, radius = 1.52f, sides = 8, color = stoneMid)

        // 2. Main Sanctuary Hall (octagonal drum) + glowing arched windows
        addPrism(faces, cx = 0f, cz = 0f, yBottom = 0.36f, yTop = 1.24f, radius = 1.02f, sides = 8, color = stoneLight)
        addWindowsOnOctagon(faces, yBottom = 0.56f, yTop = 0.96f, radius = 1.035f)

        // 3. Upper Dome Collar Ring
        addPrism(faces, cx = 0f, cz = 0f, yBottom = 1.24f, yTop = 1.40f, radius = 0.88f, sides = 10, color = stoneMid)

        // 4. Layered Faceted Main Dome (Lathe profile)
        addDome(faces, cx = 0f, cz = 0f, yBase = 1.40f, radius = 0.86f, height = 0.72f, rings = 5, segments = 12, color = domeLead)

        // 5. Amber Finial Spire (Alem) at Dome Apex
        addCone(faces, cx = 0f, cz = 0f, yBase = 2.11f, yTip = 2.48f, radius = 0.08f, segments = 6, color = amberBronze, rim = 0.65f)

        // 6. Twin Slender Minarets (Left & Right) with Shaft, Şerefe Balcony, Upper Shaft, and Conical Spire
        for (side in listOf(-1f, 1f)) {
            val mx = side * 1.44f
            val mz = -0.15f
            addPrism(faces, cx = mx, cz = mz, yBottom = 0.22f, yTop = 0.62f, radius = 0.17f, sides = 6, color = stoneMid)
            addPrism(faces, cx = mx, cz = mz, yBottom = 0.62f, yTop = 1.82f, radius = 0.12f, sides = 8, color = stoneLight)
            // Şerefe (balcony ring)
            addPrism(faces, cx = mx, cz = mz, yBottom = 1.78f, yTop = 1.92f, radius = 0.19f, sides = 8, color = amberBronze, rim = 0.45f)
            // Upper shaft
            addPrism(faces, cx = mx, cz = mz, yBottom = 1.92f, yTop = 2.34f, radius = 0.10f, sides = 8, color = stoneLight)
            // Conical lead & amber spire
            addCone(faces, cx = mx, cz = mz, yBase = 2.34f, yTip = 2.86f, radius = 0.11f, segments = 8, color = domeLead, rim = 0.35f)
        }

        return faces
    }

    private fun addPrism(
        out: MutableList<Face3D>,
        cx: Float,
        cz: Float,
        yBottom: Float,
        yTop: Float,
        radius: Float,
        sides: Int,
        color: Color,
        rim: Float = 0.15f,
    ) {
        val bottom = Array(sides) { i ->
            val a = (2.0 * PI * i / sides).toFloat()
            Vec3(cx + cos(a) * radius, yBottom, cz + sin(a) * radius)
        }
        val top = Array(sides) { i ->
            val a = (2.0 * PI * i / sides).toFloat()
            Vec3(cx + cos(a) * radius, yTop, cz + sin(a) * radius)
        }
        for (i in 0 until sides) {
            val next = (i + 1) % sides
            out += Face3D(
                vertices = listOf(bottom[i], bottom[next], top[next], top[i]),
                baseColor = color,
                metallicRim = rim,
            )
        }
        // Top cap
        out += Face3D(vertices = top.toList(), baseColor = color, metallicRim = rim)
    }

    private fun addDome(
        out: MutableList<Face3D>,
        cx: Float,
        cz: Float,
        yBase: Float,
        radius: Float,
        height: Float,
        rings: Int,
        segments: Int,
        color: Color,
    ) {
        val ringVerts = (0..rings).map { r ->
            val phi = (PI / 2.0 * r / rings).toFloat()
            val y = yBase + sin(phi) * height
            val rad = cos(phi) * radius
            List(segments) { s ->
                val theta = (2.0 * PI * s / segments).toFloat()
                Vec3(cx + cos(theta) * rad, y, cz + sin(theta) * rad)
            }
        }
        for (r in 0 until rings) {
            val low = ringVerts[r]
            val high = ringVerts[r + 1]
            for (s in 0 until segments) {
                val next = (s + 1) % segments
                out += Face3D(
                    vertices = listOf(low[s], low[next], high[next], high[s]),
                    baseColor = color,
                    metallicRim = 0.42f,
                )
            }
        }
    }

    private fun addCone(
        out: MutableList<Face3D>,
        cx: Float,
        cz: Float,
        yBase: Float,
        yTip: Float,
        radius: Float,
        segments: Int,
        color: Color,
        rim: Float,
    ) {
        val tip = Vec3(cx, yTip, cz)
        val ring = List(segments) { s ->
            val theta = (2.0 * PI * s / segments).toFloat()
            Vec3(cx + cos(theta) * radius, yBase, cz + sin(theta) * radius)
        }
        for (s in 0 until segments) {
            val next = (s + 1) % segments
            out += Face3D(
                vertices = listOf(ring[s], ring[next], tip),
                baseColor = color,
                metallicRim = rim,
            )
        }
    }

    private fun addWindowsOnOctagon(
        out: MutableList<Face3D>,
        yBottom: Float,
        yTop: Float,
        radius: Float,
    ) {
        val sides = 8
        for (i in 0 until sides) {
            val a1 = (2.0 * PI * (i + 0.30) / sides).toFloat()
            val a2 = (2.0 * PI * (i + 0.70) / sides).toFloat()
            val p1 = Vec3(cos(a1) * radius, yBottom, sin(a1) * radius)
            val p2 = Vec3(cos(a2) * radius, yBottom, sin(a2) * radius)
            val p3 = Vec3(cos(a2) * radius, yTop, sin(a2) * radius)
            val p4 = Vec3(cos(a1) * radius, yTop, sin(a1) * radius)
            out += Face3D(
                vertices = listOf(p1, p2, p3, p4),
                baseColor = windowGlow,
                emissiveBoost = 1.0f,
                metallicRim = 0.1f,
            )
        }
    }
}

private data class StarSeed(val azimuth: Float, val elevation: Float, val size: Float, val phase: Float)

@Composable
fun CelestialSanctuaryHeroCard(
    currentSlot: PrayerSlot,
    progressFraction: Float,
    modifier: Modifier = Modifier,
) {
    var expanded3D by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(22.dp))
            .testTag("celestial_3d_hero"),
    ) {
        CelestialSanctuaryCanvas(
            slot = currentSlot,
            progressFraction = progressFraction,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle interactive hint pill (top-left)
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.34f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewInAr,
                    contentDescription = null,
                    tint = Color(0xFFF6E3C2),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "3B · Döndür",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFF6E3C2),
                )
            }
        }

        // Expand full-screen 3D viewport button (top-right, 48dp accessible touch target)
        IconButton(
            onClick = { expanded3D = true },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(48.dp)
                .testTag("expand_3d_scene_button"),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.34f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "3B sahneyi tam ekran aç",
                        tint = Color(0xFFF6E3C2),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (expanded3D) {
        FullScreen3DSanctuaryDialog(
            initialSlot = currentSlot,
            progressFraction = progressFraction,
            onDismiss = { expanded3D = false },
        )
    }
}

@Composable
private fun FullScreen3DSanctuaryDialog(
    initialSlot: PrayerSlot,
    progressFraction: Float,
    onDismiss: () -> Unit,
) {
    var previewSlot by rememberSaveable { mutableStateOf(initialSlot) }
    var resetCounter by remember { mutableStateOf(0) }
    val colorScheme = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF12100E))
                .testTag("fullscreen_3d_dialog"),
        ) {
            CelestialSanctuaryCanvas(
                slot = previewSlot,
                progressFraction = progressFraction,
                resetSignal = resetCounter,
                modifier = Modifier.fillMaxSize(),
            )

            // Top bar overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                ) {
                    Text(
                        text = "${previewSlot.displayNameTr} Vakti Atmosferi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF6E7CE),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                        IconButton(onClick = { resetCounter += 1 }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Kamerayı sıfırla",
                                tint = Color(0xFFF6E7CE),
                            )
                        }
                    }
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Kapat",
                                tint = Color(0xFFF6E7CE),
                            )
                        }
                    }
                }
            }

            // Compact floating bottom dock to preview all 6 prayer-time lighting moods
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrayerSlot.entries.take(3).forEach { slot ->
                            FilterChip(
                                selected = previewSlot == slot,
                                onClick = { previewSlot = slot },
                                label = { Text(slot.displayNameTr) },
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrayerSlot.entries.drop(3).forEach { slot ->
                            FilterChip(
                                selected = previewSlot == slot,
                                onClick = { previewSlot = slot },
                                label = { Text(slot.displayNameTr) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CelestialSanctuaryCanvas(
    slot: PrayerSlot,
    progressFraction: Float,
    modifier: Modifier = Modifier,
    resetSignal: Int = 0,
) {
    val mesh = remember { SanctuaryMeshBuilder.buildMesh() }
    val stars = remember {
        List(38) { idx ->
            val seed = (idx * 73 + 17) % 1000
            StarSeed(
                azimuth = (seed / 1000f) * (2f * PI.toFloat()),
                elevation = 0.14f + ((idx * 37) % 62) / 100f,
                size = 1.4f + (idx % 3) * 0.9f,
                phase = idx * 0.85f,
            )
        }
    }

    var targetYaw by remember { mutableFloatStateOf(0.35f) }
    var targetPitch by remember { mutableFloatStateOf(0.24f) }
    var currentYaw by remember { mutableFloatStateOf(0.35f) }
    var currentPitch by remember { mutableFloatStateOf(0.24f) }
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            targetYaw = 0.35f
            targetPitch = 0.24f
        }
    }

    // Smooth 60fps exponentially-damped animation loop (1 - exp(-k * dt))
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos == 0L) {
                    lastNanos = nowNanos
                } else {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastNanos = nowNanos
                    elapsedSeconds += dt

                    if (!isDragging) {
                        // Gentle autonomous orbital drift for living motion
                        targetYaw += dt * 0.16f
                    }
                    val damping = 1f - exp(-7.5f * dt)
                    currentYaw += (targetYaw - currentYaw) * damping
                    currentPitch += (targetPitch - currentPitch) * damping
                }
            }
        }
    }

    val atmosphere = remember(slot, progressFraction) {
        atmosphereFor(slot, progressFraction)
    }

    Canvas(
        modifier = modifier
            .semantics {
                contentDescription =
                    "${slot.displayNameTr} vakti için etkileşimli 3B gökyüzü ve cami sahnesi. Döndürmek için sürükleyin."
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        targetYaw += dragAmount.x * 0.0085f
                        targetPitch = (targetPitch + dragAmount.y * 0.005f).coerceIn(0.06f, 0.68f)
                    },
                )
            },
    ) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.68f

        // 1. Atmospheric Sky & Horizon Gradient
        drawRect(
            brush = Brush.verticalGradient(
                0f to atmosphere.skyTop,
                0.68f to atmosphere.skyHorizon,
                1f to atmosphere.groundTint,
            ),
        )

        // 2. Parallax Twinkling Starfield
        if (atmosphere.starAlpha > 0.02f) {
            for (star in stars) {
                val screenX = ((star.azimuth - currentYaw * 0.55f) % (2f * PI.toFloat()) + 2f * PI.toFloat()) % (2f * PI.toFloat())
                val normX = screenX / (2f * PI.toFloat())
                val sx = normX * w
                val sy = (1f - star.elevation) * horizonY * 0.92f
                val twinkle = 0.55f + 0.45f * sin(elapsedSeconds * 2.2f + star.phase)
                drawCircle(
                    color = Color(0xFFFFF4DC).copy(alpha = (atmosphere.starAlpha * twinkle).coerceIn(0f, 1f)),
                    radius = star.size,
                    center = Offset(sx, sy),
                )
            }
        }

        // 3. Celestial Arc & Live Orbiting Sun / Crescent Moon
        drawCelestialArc(
            width = w,
            horizonY = horizonY,
            progress = progressFraction,
            atmosphere = atmosphere,
            elapsed = elapsedSeconds,
        )

        // 4. Soft Radial Contact Shadow on Ground Plane
        val shadowCenter = Offset(w * 0.5f, horizonY + h * 0.06f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                center = shadowCenter,
                radius = (w.coerceAtMost(h * 1.8f)) * 0.34f,
            ),
            topLeft = Offset(shadowCenter.x - w * 0.28f, shadowCenter.y - h * 0.08f),
            size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.16f),
        )

        // 5. Perspective 3D Projection + Painter's Algorithm + PBR-inspired Directional Shading
        val camDist = 6.2f
        val focal = minOf(w, h) * 1.48f
        val centerX = w * 0.5f
        val centerY = horizonY + h * 0.04f
        val cosY = cos(currentYaw)
        val sinY = sin(currentYaw)
        val cosP = cos(currentPitch)
        val sinP = sin(currentPitch)

        fun toCamera(v: Vec3): Vec3 {
            // Pivot flush at ground y = 0, shift vertical focus slightly upward to sanctuary center
            val wy = v.y - 0.85f
            val rx = v.x * cosY - v.z * sinY
            val rz = v.x * sinY + v.z * cosY
            val ry = wy * cosP - rz * sinP
            val fz = wy * sinP + rz * cosP + camDist
            return Vec3(rx, ry, fz)
        }

        val projectedFaces = ArrayList<ProjectedFace>(mesh.size)
        for (face in mesh) {
            val camVerts = face.vertices.map { toCamera(it) }
            if (camVerts.any { it.z <= 0.35f }) continue

            // World-space face normal for directional key + hemisphere fill lighting
            val e1 = face.vertices[1] - face.vertices[0]
            val e2 = face.vertices[2] - face.vertices[0]
            val normal = e1.cross(e2).normalized()

            val diffuse = abs(normal.dot(atmosphere.keyLightDir)).coerceIn(0f, 1f)
            val hemiFill = ((normal.y + 1f) * 0.5f).coerceIn(0f, 1f) * 0.25f
            val lightIntensity = (atmosphere.ambientStrength + diffuse * 0.68f + hemiFill).coerceIn(0.22f, 1.25f)

            val shaded = if (face.emissiveBoost > 0f) {
                val glow = (0.35f + atmosphere.lanternGlow * 0.65f) *
                    (0.92f + 0.08f * sin(elapsedSeconds * 3.0f))
                lerp(Color(0xFF3E352A), face.baseColor, glow.coerceIn(0f, 1f))
            } else {
                val lit = Color(
                    red = (face.baseColor.red * lightIntensity).coerceIn(0f, 1f),
                    green = (face.baseColor.green * lightIntensity).coerceIn(0f, 1f),
                    blue = (face.baseColor.blue * lightIntensity).coerceIn(0f, 1f),
                    alpha = 1f,
                )
                lerp(lit, atmosphere.keyLightColor, (diffuse * face.metallicRim * 0.55f).coerceIn(0f, 0.5f))
            }

            val pts = camVerts.map { cv ->
                val invZ = focal / cv.z
                Offset(centerX + cv.x * invZ, centerY - cv.y * invZ)
            }
            val avgDepth = camVerts.sumOf { it.z.toDouble() }.toFloat() / camVerts.size
            projectedFaces += ProjectedFace(pts, avgDepth, shaded)
        }

        // Painter's algorithm: far -> near
        projectedFaces.sortByDescending { it.depth }

        val path = Path()
        for (pf in projectedFaces) {
            path.reset()
            pf.points.forEachIndexed { idx, pt ->
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()
            drawPath(path = path, color = pf.shadedColor)
            drawPath(
                path = path,
                color = Color.Black.copy(alpha = 0.09f),
                style = Stroke(width = 0.8f),
            )
        }

        // 6. Floating Ambient Golden Motes (gentle upward breathing motion)
        for (i in 0 until 12) {
            val phase = (elapsedSeconds * 0.22f + i * 0.19f) % 1f
            val mx = w * (0.14f + ((i * 71) % 72) / 100f) + sin(elapsedSeconds * 1.4f + i) * 8f
            val my = horizonY - phase * h * 0.42f
            val alpha = sin(phase * PI.toFloat()) * (0.35f + atmosphere.lanternGlow * 0.45f)
            drawCircle(
                color = atmosphere.celestialColor.copy(alpha = alpha.coerceIn(0f, 0.85f)),
                radius = 1.8f + (i % 3) * 0.7f,
                center = Offset(mx, my),
            )
        }
    }
}

private fun DrawScope.drawCelestialArc(
    width: Float,
    horizonY: Float,
    progress: Float,
    atmosphere: PrayerAtmosphere,
    elapsed: Float,
) {
    val arcRadiusX = width * 0.38f
    val arcRadiusY = horizonY * 0.62f
    val centerX = width * 0.5f

    // Subtle dotted arc showing prayer window celestial trajectory
    val arcPath = Path()
    for (step in 0..32) {
        val t = step / 32f
        val angle = PI.toFloat() * (1f - t)
        val x = centerX + cos(angle) * arcRadiusX
        val y = horizonY - sin(angle) * arcRadiusY
        if (step == 0) arcPath.moveTo(x, y) else arcPath.lineTo(x, y)
    }
    drawPath(
        path = arcPath,
        color = atmosphere.celestialColor.copy(alpha = 0.22f),
        style = Stroke(width = 1.5f, cap = StrokeCap.Round),
    )

    // Orb position along arc synced to live prayer progress
    val clamped = progress.coerceIn(0.06f, 0.94f)
    val orbAngle = PI.toFloat() * (1f - clamped)
    val orbPos = Offset(
        centerX + cos(orbAngle) * arcRadiusX,
        horizonY - sin(orbAngle) * arcRadiusY,
    )
    val pulse = 1f + 0.08f * sin(elapsed * 2.4f)

    // Outer halo glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(atmosphere.celestialColor.copy(alpha = 0.48f), Color.Transparent),
            center = orbPos,
            radius = 28f * pulse,
        ),
        radius = 28f * pulse,
        center = orbPos,
    )

    // Main Sun or Crescent Moon disc
    drawCircle(color = atmosphere.celestialColor, radius = 9.5f, center = orbPos)
    if (atmosphere.isNightCelestial) {
        drawCircle(
            color = atmosphere.skyTop,
            radius = 8.2f,
            center = Offset(orbPos.x + 4.2f, orbPos.y - 2.2f),
        )
    }
}
