package ru.fet1sov.akinorev.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.system.LocalHolidayDecorationsEnabled
import ru.fet1sov.akinorev.ui.system.LocalHolidaySnowflakesSuppression
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled
import ru.fet1sov.akinorev.ui.system.rememberHolidaySeason
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class HolidaySnowflakesPointerState {
    var x: Float = 0f
    var y: Float = 0f
    var active: Boolean = false
    var pressX: Float = 0f
        private set
    var pressY: Float = 0f
        private set
    var pressCount: Long = 0L
        private set

    fun press(x: Float, y: Float) {
        pressX = x
        pressY = y
        pressCount += 1L
    }
}

private class SnowflakeOffsets(count: Int) {
    val x = FloatArray(count)
    val y = FloatArray(count)
}

private class SnowflakeShatterState(count: Int) {
    val respawnAt = FloatArray(count)
    val particles = mutableListOf<Particle>()
}

private class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var ageSeconds: Float,
    val lifetimeSeconds: Float,
    val radiusPx: Float,
    val alpha: Float,
)

private data class Snowflake(
    val xFraction: Float,
    val radiusDp: Float,
    val durationSeconds: Float,
    val phaseOffset: Float,
    val driftDp: Float,
    val swayPeriodSeconds: Float,
    val opacity: Float,
)

@Composable
fun HolidaySnowflakes(
    modifier: Modifier = Modifier,
    pointer: HolidaySnowflakesPointerState = remember { HolidaySnowflakesPointerState() },
) {
    val holidayDecorationsEnabled = LocalHolidayDecorationsEnabled.current
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val suppression = LocalHolidaySnowflakesSuppression.current
    if (!holidayDecorationsEnabled || !animationsEnabled || suppression.suppressed) return

    val seasonActive = rememberHolidaySeason()
    if (!seasonActive) return

    val palette = navigationPalette()
    val isDark = palette.screen.luminance() < 0.5f
    val flakeColor = if (isDark) Color.White else Color(0xFF7DA6E8)
    val glowColor = if (isDark) Color(0xFFD6E8FF) else Color(0xFF7DA6E8)
    val flakes = remember { createSnowflakes() }
    val snowflakePath = remember { buildSnowflakePath() }
    val offsets = remember(flakes) { SnowflakeOffsets(flakes.size) }
    val shatterState = remember(flakes) { SnowflakeShatterState(flakes.size) }
    val particleRandom = remember { Random(20261227) }
    val viewportWidth = remember { floatArrayOf(0f) }
    val viewportHeight = remember { floatArrayOf(0f) }
    val elapsedNanos = remember { mutableLongStateOf(0L) }
    val density = LocalDensity.current

    LaunchedEffect(flakes, offsets, shatterState, pointer, density) {
        val start = withFrameNanos { it }
        var lastFrame = start
        var lastPressCount = pointer.pressCount
        while (true) {
            val frame = withFrameNanos { it }
            val dt = ((frame - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrame = frame
            val elapsedSeconds = (frame - start) / 1_000_000_000f
            val viewportW = viewportWidth[0]
            val viewportH = viewportHeight[0]
            updateOffsets(
                flakes = flakes,
                offsets = offsets,
                elapsedSeconds = elapsedSeconds,
                viewportWidth = viewportW,
                viewportHeight = viewportH,
                density = density.density,
                pointer = pointer,
                dt = dt,
            )
            if (pointer.pressCount != lastPressCount) {
                lastPressCount = pointer.pressCount
                shatterFlakes(
                    flakes = flakes,
                    offsets = offsets,
                    shatterState = shatterState,
                    elapsedSeconds = elapsedSeconds,
                    pressX = pointer.pressX,
                    pressY = pointer.pressY,
                    viewportWidth = viewportW,
                    viewportHeight = viewportH,
                    density = density.density,
                    random = particleRandom,
                )
            }
            updateParticles(
                particles = shatterState.particles,
                dt = dt,
                density = density.density,
            )
            elapsedNanos.longValue = frame - start
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size ->
                viewportWidth[0] = size.width.toFloat()
                viewportHeight[0] = size.height.toFloat()
            },
    ) {
        val elapsedSeconds = elapsedNanos.longValue / 1_000_000_000f
        flakes.forEachIndexed { index, flake ->
            if (elapsedSeconds >= shatterState.respawnAt[index]) {
                drawSnowflake(
                    flake = flake,
                    elapsedSeconds = elapsedSeconds,
                    offsetX = offsets.x[index],
                    offsetY = offsets.y[index],
                    path = snowflakePath,
                    color = flakeColor,
                    glowColor = glowColor,
                )
            }
        }
        drawParticles(
            particles = shatterState.particles,
            color = flakeColor,
            glowColor = glowColor,
        )
    }
}

private fun updateOffsets(
    flakes: List<Snowflake>,
    offsets: SnowflakeOffsets,
    elapsedSeconds: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    density: Float,
    pointer: HolidaySnowflakesPointerState,
    dt: Float,
) {
    val responsiveness = if (dt <= 0f) 0f else 1f - exp(-dt * OffsetEasingRate)
    val cursorRadiusPx = CursorRadiusDp * density
    val cursorPushPx = CursorPushDp * density
    val hasViewport = viewportWidth > 0f && viewportHeight > 0f

    for (index in flakes.indices) {
        val flake = flakes[index]
        var targetX = 0f
        var targetY = 0f

        if (pointer.active && hasViewport) {
            val target = snowflakePushTarget(
                centerX = flakeCenterX(flake, elapsedSeconds, viewportWidth, density),
                centerY = flakeCenterY(flake, elapsedSeconds, viewportHeight),
                pointerX = pointer.x,
                pointerY = pointer.y,
                fallbackAngle = flake.phaseOffset * 2f * PI.toFloat(),
                radiusPx = cursorRadiusPx,
                maxPushPx = cursorPushPx,
            )
            targetX = target.x
            targetY = target.y
        }

        val nextX = offsets.x[index] + (targetX - offsets.x[index]) * responsiveness
        val nextY = offsets.y[index] + (targetY - offsets.y[index]) * responsiveness
        offsets.x[index] = if (targetX == 0f && abs(nextX) < OffsetSnapPx) 0f else nextX
        offsets.y[index] = if (targetY == 0f && abs(nextY) < OffsetSnapPx) 0f else nextY
    }
}

internal fun snowflakePushTarget(
    centerX: Float,
    centerY: Float,
    pointerX: Float,
    pointerY: Float,
    fallbackAngle: Float,
    radiusPx: Float,
    maxPushPx: Float,
): Offset {
    val dx = centerX - pointerX
    val dy = centerY - pointerY
    val distance = sqrt(dx * dx + dy * dy)
    if (distance >= radiusPx) return Offset.Zero

    val directionX = if (distance > 0.001f) dx / distance else cos(fallbackAngle)
    val directionY = if (distance > 0.001f) dy / distance else sin(fallbackAngle)
    val influence = 1f - distance / radiusPx
    val push = influence * influence * maxPushPx
    return Offset(directionX * push, directionY * push)
}

private fun flakeCenterX(
    flake: Snowflake,
    elapsedSeconds: Float,
    viewportWidth: Float,
    density: Float,
): Float {
    val fallFraction = ((elapsedSeconds / flake.durationSeconds) + flake.phaseOffset) % 1f
    val driftPx = flake.driftDp * density
    val swayPhase = (elapsedSeconds / flake.swayPeriodSeconds + flake.phaseOffset * 2f) *
        (2f * PI.toFloat())
    return flake.xFraction * viewportWidth +
        driftPx * (fallFraction - 0.5f) +
        sin(swayPhase) * driftPx * 0.5f
}

private fun flakeCenterY(
    flake: Snowflake,
    elapsedSeconds: Float,
    viewportHeight: Float,
): Float {
    val fallFraction = ((elapsedSeconds / flake.durationSeconds) + flake.phaseOffset) % 1f
    return (-0.1f + 1.2f * fallFraction) * viewportHeight
}

private fun shatterFlakes(
    flakes: List<Snowflake>,
    offsets: SnowflakeOffsets,
    shatterState: SnowflakeShatterState,
    elapsedSeconds: Float,
    pressX: Float,
    pressY: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    density: Float,
    random: Random,
) {
    if (viewportWidth <= 0f || viewportHeight <= 0f) return
    val shatterRadiusPx = ShatterRadiusDp * density
    val shatterRadiusSquared = shatterRadiusPx * shatterRadiusPx
    val fullCircle = 2f * PI.toFloat()

    for (index in flakes.indices) {
        if (elapsedSeconds < shatterState.respawnAt[index]) continue
        val flake = flakes[index]
        val centerX = flakeCenterX(flake, elapsedSeconds, viewportWidth, density) + offsets.x[index]
        val centerY = flakeCenterY(flake, elapsedSeconds, viewportHeight) + offsets.y[index]
        val dx = centerX - pressX
        val dy = centerY - pressY
        if (dx * dx + dy * dy > shatterRadiusSquared) continue

        shatterState.respawnAt[index] = elapsedSeconds + ShatterRespawnSeconds
        val flakeRadiusPx = flake.radiusDp * density
        val baseAngle = random.nextFloat() * fullCircle
        val angleStep = fullCircle / ParticleCount

        for (particleIndex in 0 until ParticleCount) {
            val angle = baseAngle + particleIndex * angleStep +
                (random.nextFloat() - 0.5f) * ParticleAngleJitter
            val speed = (ParticleMinSpeedDp + random.nextFloat() * ParticleSpeedSpreadDp) * density
            val lifetime = ParticleMinLifetimeSeconds +
                random.nextFloat() * ParticleLifetimeSpreadSeconds
            val radius = (ParticleMinRadiusDp + random.nextFloat() * ParticleRadiusSpreadDp) * density
            shatterState.particles += Particle(
                x = centerX + cos(angle) * flakeRadiusPx * 0.4f,
                y = centerY + sin(angle) * flakeRadiusPx * 0.4f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                ageSeconds = 0f,
                lifetimeSeconds = lifetime,
                radiusPx = radius,
                alpha = flake.opacity,
            )
        }
    }
}

private fun updateParticles(
    particles: MutableList<Particle>,
    dt: Float,
    density: Float,
) {
    if (particles.isEmpty()) return
    val drag = exp(-dt * ParticleDragRate)
    val gravity = ParticleGravityDp * density
    var writeIndex = 0
    for (readIndex in particles.indices) {
        val particle = particles[readIndex]
        particle.ageSeconds += dt
        if (particle.ageSeconds >= particle.lifetimeSeconds) continue
        particle.x += particle.vx * dt
        particle.y += particle.vy * dt
        particle.vx *= drag
        particle.vy = particle.vy * drag + gravity * dt
        particles[writeIndex] = particle
        writeIndex += 1
    }
    while (particles.size > writeIndex) {
        particles.removeAt(particles.size - 1)
    }
}

private fun DrawScope.drawParticles(
    particles: List<Particle>,
    color: Color,
    glowColor: Color,
) {
    particles.forEach { particle ->
        val progress = (particle.ageSeconds / particle.lifetimeSeconds).coerceIn(0f, 1f)
        val alpha = particle.alpha * (1f - progress) * (1f - progress)
        if (alpha <= 0.001f) return@forEach
        val radius = particle.radiusPx * (1f - 0.35f * progress)
        val center = Offset(particle.x, particle.y)
        drawCircle(
            color = glowColor,
            alpha = alpha * GlowAlphaFactor,
            radius = radius * 2.2f,
            center = center,
        )
        drawCircle(
            color = color,
            alpha = alpha,
            radius = radius,
            center = center,
        )
    }
}

private fun createSnowflakes(): List<Snowflake> {
    val random = Random(20261226)
    return List(SnowflakeCount) {
        val duration = SnowflakeMinDurationSeconds + random.nextFloat() * SnowflakeDurationSpreadSeconds
        Snowflake(
            xFraction = 0.02f + random.nextFloat() * 0.96f,
            radiusDp = SnowflakeMinRadiusDp + random.nextFloat() * SnowflakeRadiusSpreadDp,
            durationSeconds = duration,
            phaseOffset = random.nextFloat(),
            driftDp = (random.nextFloat() - 0.5f) * SnowflakeDriftDp,
            swayPeriodSeconds = 4f + random.nextFloat() * 5f,
            opacity = 0.55f + random.nextFloat() * 0.35f,
        )
    }
}

private fun buildSnowflakePath(): Path {
    val path = Path()
    val armAngles = floatArrayOf(0f, 60f, 120f)
    armAngles.forEach { angle ->
        val radians = Math.toRadians(angle.toDouble())
        val axisX = cos(radians).toFloat()
        val axisY = sin(radians).toFloat()

        fun point(along: Float, across: Float): Offset = Offset(
            along * axisX - across * axisY,
            along * axisY + across * axisX,
        )

        fun segment(alongStart: Float, acrossStart: Float, alongEnd: Float, acrossEnd: Float) {
            val start = point(alongStart, acrossStart)
            val end = point(alongEnd, acrossEnd)
            path.moveTo(start.x, start.y)
            path.lineTo(end.x, end.y)
        }

        segment(-1f, 0f, 1f, 0f)
        for (sign in floatArrayOf(1f, -1f)) {
            segment(sign * 0.55f, 0f, sign * 0.8f, 0.24f)
            segment(sign * 0.55f, 0f, sign * 0.8f, -0.24f)
            segment(sign * 0.78f, 0f, sign * 0.95f, 0.14f)
            segment(sign * 0.78f, 0f, sign * 0.95f, -0.14f)
        }
    }
    return path
}

private fun DrawScope.drawSnowflake(
    flake: Snowflake,
    elapsedSeconds: Float,
    offsetX: Float,
    offsetY: Float,
    path: Path,
    color: Color,
    glowColor: Color,
) {
    val fallFraction = ((elapsedSeconds / flake.durationSeconds) + flake.phaseOffset) % 1f
    val fadeIn = (fallFraction / 0.1f).coerceIn(0f, 1f)
    val fadeOut = ((1f - fallFraction) / 0.2f).coerceIn(0f, 1f)
    val alpha = flake.opacity * min(fadeIn, fadeOut)
    if (alpha <= 0.001f) return

    val driftPx = flake.driftDp * density
    val swayPhase = (elapsedSeconds / flake.swayPeriodSeconds + flake.phaseOffset * 2f) *
        (2f * PI.toFloat())
    val x = flake.xFraction * size.width +
        driftPx * (fallFraction - 0.5f) +
        sin(swayPhase) * driftPx * 0.5f +
        offsetX
    val y = (-0.1f + 1.2f * fallFraction) * size.height + offsetY
    val angle = sin(swayPhase) * 12f
    val radiusPx = flake.radiusDp.dp.toPx()

    withTransform({
        translate(left = x, top = y)
        rotate(degrees = angle, pivot = Offset.Zero)
        scale(scaleX = radiusPx, scaleY = radiusPx, pivot = Offset.Zero)
    }) {
        drawPath(
            path = path,
            color = glowColor,
            alpha = alpha * GlowAlphaFactor,
            style = Stroke(
                width = GlowStrokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawPath(
            path = path,
            color = color,
            alpha = alpha,
            style = Stroke(
                width = CoreStrokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private const val SnowflakeCount = 14
private const val SnowflakeMinRadiusDp = 4.5f
private const val SnowflakeRadiusSpreadDp = 5.5f
private const val SnowflakeMinDurationSeconds = 18f
private const val SnowflakeDurationSpreadSeconds = 16f
private const val SnowflakeDriftDp = 90f
private const val GlowStrokeWidth = 0.8f
private const val CoreStrokeWidth = 0.14f
private const val GlowAlphaFactor = 0.2f
private const val CursorRadiusDp = 110f
private const val CursorPushDp = 48f
private const val OffsetEasingRate = 12f
private const val OffsetSnapPx = 0.05f
private const val ShatterRadiusDp = 64f
private const val ShatterRespawnSeconds = 4f
private const val ParticleCount = 8
private const val ParticleAngleJitter = 0.3f
private const val ParticleMinSpeedDp = 55f
private const val ParticleSpeedSpreadDp = 65f
private const val ParticleMinLifetimeSeconds = 0.5f
private const val ParticleLifetimeSpreadSeconds = 0.45f
private const val ParticleMinRadiusDp = 1.4f
private const val ParticleRadiusSpreadDp = 1.4f
private const val ParticleDragRate = 2.4f
private const val ParticleGravityDp = 28f
