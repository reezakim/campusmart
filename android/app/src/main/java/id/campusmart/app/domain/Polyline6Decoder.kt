package id.campusmart.app.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lng: Double)

object Polyline6Decoder {
    private const val PRECISION_FACTOR = 1e6
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /**
     * Decodes a Valhalla precision-6 encoded polyline string into GeoPoints.
     */
    fun decode(encoded: String): List<GeoPoint> {
        if (encoded.isBlank()) return emptyList()
        val points = ArrayList<GeoPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0L
        var lng = 0L

        while (index < len) {
            var shift = 0
            var result = 0L
            var byte: Int
            do {
                if (index >= len) return points
                byte = encoded[index++].code - 63
                result = result or ((byte and 0x1f).toLong() shl shift)
                shift += 5
            } while (byte >= 0x20)
            val dLat = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
            lat += dLat

            shift = 0
            result = 0L
            do {
                if (index >= len) return points
                byte = encoded[index++].code - 63
                result = result or ((byte and 0x1f).toLong() shl shift)
                shift += 5
            } while (byte >= 0x20)
            val dLng = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
            lng += dLng

            points.add(GeoPoint(lat / PRECISION_FACTOR, lng / PRECISION_FACTOR))
        }

        return points
    }

    /**
     * Encodes GeoPoints using precision-6 (useful for unit tests and GeoJSON round-trips).
     */
    fun encode(points: List<GeoPoint>): String {
        val sb = StringBuilder()
        var lastLat = 0L
        var lastLng = 0L
        for (p in points) {
            val lat = Math.round(p.lat * PRECISION_FACTOR)
            val lng = Math.round(p.lng * PRECISION_FACTOR)
            encodeDelta(lat - lastLat, sb)
            encodeDelta(lng - lastLng, sb)
            lastLat = lat
            lastLng = lng
        }
        return sb.toString()
    }

    private fun encodeDelta(delta: Long, out: StringBuilder) {
        var v = if (delta < 0) (delta shl 1).inv() else (delta shl 1)
        while (v >= 0x20) {
            out.append((((0x20L or (v and 0x1fL)) + 63L).toInt()).toChar())
            v = v shr 5
        }
        out.append(((v + 63L).toInt()).toChar())
    }

    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val h = sinLat.pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sinLng.pow(2)
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    data class PolylineProjection(
        val nearestIndex: Int,
        val distanceMeters: Double,
        val remainingMeters: Double,
    )

    fun projectOntoPolyline(point: GeoPoint, polyline: List<GeoPoint>): PolylineProjection {
        if (polyline.isEmpty()) return PolylineProjection(0, Double.MAX_VALUE, 0.0)
        if (polyline.size == 1) {
            val d = haversineMeters(point, polyline[0])
            return PolylineProjection(0, d, d)
        }

        var bestDist = Double.MAX_VALUE
        var bestIdx = 0
        for (i in 0 until polyline.size - 1) {
            val segDist = pointToSegmentMeters(point, polyline[i], polyline[i + 1])
            if (segDist < bestDist) {
                bestDist = segDist
                bestIdx = i
            }
        }

        var remaining = haversineMeters(point, polyline[(bestIdx + 1).coerceAtMost(polyline.lastIndex)])
        for (i in (bestIdx + 1) until polyline.size - 1) {
            remaining += haversineMeters(polyline[i], polyline[i + 1])
        }

        return PolylineProjection(bestIdx, bestDist, remaining)
    }

    private fun pointToSegmentMeters(p: GeoPoint, a: GeoPoint, b: GeoPoint): Double {
        val latScale = 111_320.0
        val lngScale = 111_320.0 * cos(Math.toRadians(p.lat))
        val px = (p.lng - a.lng) * lngScale
        val py = (p.lat - a.lat) * latScale
        val bx = (b.lng - a.lng) * lngScale
        val by = (b.lat - a.lat) * latScale
        val lenSq = bx * bx + by * by
        if (lenSq <= 1e-6) return sqrt(px * px + py * py)
        val t = ((px * bx + py * by) / lenSq).coerceIn(0.0, 1.0)
        val dx = px - t * bx
        val dy = py - t * by
        return sqrt(dx * dx + dy * dy)
    }
}
