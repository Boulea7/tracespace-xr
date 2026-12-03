package dev.spacepro.measure

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** A tracking-space position in meters, or the three components of a direction. */
data class V3(val x: Float, val y: Float, val z: Float)

/** One ordered, simple boundary in tracking space. Replace the patch when its anchor moves. */
data class PlanePatch(val id: String, val vertices: List<V3>) {
    private val polygon = polygonFrom(vertices)

    internal fun intersection(origin: D3, unitDirection: D3, limit: Double): Double? =
        polygon?.intersection(origin, unitDirection, limit)
}

data class SurfaceHit(val id: String, val point: V3, val distanceM: Float)

fun distanceMeters(a: V3, b: V3): Float {
    if (!a.valid() || !b.valid()) return Float.NaN
    return (a.precise() - b.precise()).length().toFloat()
}

/** Returns the nearest forward hit on either face of a bounded plane. The distance limit is inclusive. */
fun nearestSurfaceHit(
    origin: V3,
    direction: V3,
    planes: Collection<PlanePatch>,
    maxDistanceM: Float = Float.POSITIVE_INFINITY,
): SurfaceHit? {
    if (!origin.valid() || !direction.valid() || maxDistanceM.isNaN() || maxDistanceM <= 0f) return null
    val start = origin.precise()
    val vector = direction.precise()
    val length = vector.length()
    if (length == 0.0) return null
    val unitDirection = vector * (1.0 / length)

    var nearestId: String? = null
    var nearest = minOf(maxDistanceM, Float.MAX_VALUE).toDouble()
    for (plane in planes) {
        if (plane.id.isBlank()) continue
        val distance = plane.intersection(start, unitDirection, nearest) ?: continue
        if (nearestId == null || distance < nearest) {
            nearest = distance
            nearestId = plane.id
        }
    }

    if (nearestId == null) return null
    val point = start + unitDirection * nearest
    return SurfaceHit(nearestId, V3(point.x.toFloat(), point.y.toFloat(), point.z.toFloat()), nearest.toFloat())
}

internal data class D3(val x: Double, val y: Double, val z: Double) {
    operator fun minus(b: D3) = D3(x - b.x, y - b.y, z - b.z)
    operator fun plus(b: D3) = D3(x + b.x, y + b.y, z + b.z)
    operator fun times(s: Double) = D3(x * s, y * s, z * s)
    fun dot(b: D3): Double = x * b.x + y * b.y + z * b.z
    fun cross(b: D3) = D3(y * b.z - z * b.y, z * b.x - x * b.z, x * b.y - y * b.x)
    fun length(): Double = sqrt(dot(this))
}

private fun V3.precise() = D3(x.toDouble(), y.toDouble(), z.toDouble())
private fun V3.valid() = x.isFinite() && y.isFinite() && z.isFinite()

private data class P2(val x: Double, val y: Double)

private fun D3.project(drop: Int): P2 = when (drop) {
    0 -> P2(y, z)
    1 -> P2(x, z)
    else -> P2(x, y)
}

private fun side(a: P2, b: P2, p: P2) = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)

private fun onSegment(a: P2, b: P2, p: P2, epsilon: Double): Boolean {
    if (p.x < minOf(a.x, b.x) - epsilon || p.x > maxOf(a.x, b.x) + epsilon ||
        p.y < minOf(a.y, b.y) - epsilon || p.y > maxOf(a.y, b.y) + epsilon
    ) return false
    return abs(side(a, b, p)) <= epsilon * (abs(b.x - a.x) + abs(b.y - a.y))
}

private fun intersects(a: P2, b: P2, c: P2, d: P2, epsilon: Double): Boolean {
    if (onSegment(a, b, c, epsilon) || onSegment(a, b, d, epsilon) ||
        onSegment(c, d, a, epsilon) || onSegment(c, d, b, epsilon)
    ) return true
    return side(a, b, c) * side(a, b, d) < 0.0 && side(c, d, a) * side(c, d, b) < 0.0
}

private data class Polygon(
    val anchor: D3,
    val normal: D3,
    val drop: Int,
    val boundary: List<P2>,
    val epsilon: Double,
) {
    fun intersection(origin: D3, direction: D3, limit: Double): Double? {
        val denominator = normal.dot(direction)
        if (abs(denominator) <= 1e-12) return null
        val relativeOrigin = origin - anchor
        val t = -normal.dot(relativeOrigin) / denominator
        if (t <= 0.0 || t > limit) return null

        val p = (relativeOrigin + direction * t).project(drop)
        var a = boundary.last()
        var inside = false
        for (b in boundary) {
            if (onSegment(a, b, p, epsilon)) return t
            // The half-open crossing includes one endpoint only, even at a notch or horizontal edge.
            if ((a.y > p.y) != (b.y > p.y)) {
                val crossingX = a.x + (p.y - a.y) * (b.x - a.x) / (b.y - a.y)
                if (p.x < crossingX) inside = !inside
            }
            a = b
        }
        return if (inside) t else null
    }
}

private fun polygonFrom(vertices: List<V3>): Polygon? {
    if (vertices.size < 3 || vertices.any { !it.valid() }) return null
    val anchor = vertices.first().precise()
    val offsets = ArrayList<D3>(vertices.size)
    for (vertex in vertices) {
        val offset = vertex.precise() - anchor
        if (offsets.lastOrNull() != offset) offsets.add(offset)
    }
    if (offsets.first() == offsets.last()) offsets.removeAt(offsets.lastIndex)
    if (offsets.size < 3) return null

    // Accumulate the polygon's signed area about a local origin. Collinear opening edges are valid.
    var area = D3(0.0, 0.0, 0.0)
    for (i in 1 until offsets.lastIndex) area += offsets[i].cross(offsets[i + 1])
    val span = offsets.maxOf { maxOf(abs(it.x), abs(it.y), abs(it.z)) }
    val length = area.length()
    if (length <= span * span * 1e-12) return null
    val normal = area * (1.0 / length)
    // Plane vertices from the tracking runtime have already undergone a single-precision world transform.
    val coordUlp = vertices.maxOf { Math.ulp(maxOf(abs(it.x), abs(it.y), abs(it.z))).toDouble() }
    val planeTolerance = max(span * 1e-6, coordUlp * 4.0)
    if (offsets.any { abs(normal.dot(it)) > planeTolerance }) return null

    val drop = when {
        abs(normal.x) >= abs(normal.y) && abs(normal.x) >= abs(normal.z) -> 0
        abs(normal.y) >= abs(normal.z) -> 1
        else -> 2
    }
    val boundary = offsets.map { it.project(drop) }
    val epsilon = Math.ulp(span) * 16.0
    // Validate once at anchor update time; intersecting edges do not describe a physical surface.
    for (i in boundary.indices) {
        val nextI = (i + 1) % boundary.size
        for (j in i + 2 until boundary.size) {
            val nextJ = (j + 1) % boundary.size
            if (nextJ != i && intersects(boundary[i], boundary[nextI], boundary[j], boundary[nextJ], epsilon)) {
                return null
            }
        }
    }
    return Polygon(anchor, normal, drop, boundary, epsilon)
}
