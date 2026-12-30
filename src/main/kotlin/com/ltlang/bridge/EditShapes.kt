package com.ltlang.bridge

import kotlin.math.*

/** Pure geometry and noise: no Bukkit calls. */
object EditShapes {

    class Box(val x1: Int, val y1: Int, val z1: Int, val x2: Int, val y2: Int, val z2: Int) {
        val w get() = x2 - x1 + 1
        val h get() = y2 - y1 + 1
        val d get() = z2 - z1 + 1
        val volume get() = w.toLong() * h * d

        fun positions(): Sequence<Pt> = sequence {
            for (y in y1..y2) for (x in x1..x2) for (z in z1..z2) yield(Pt(x, y, z))
        }

        companion object {
            fun of(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) =
                Box(min(a, d), min(b, e), min(c, f), max(a, d), max(b, e), max(c, f))
        }
    }

    /** True when (x,y,z) is within `t` blocks of the surface of a solid. */
    fun shell(inside: (Int, Int, Int) -> Boolean, x: Int, y: Int, z: Int, t: Int): Boolean =
        (1..t).any { k ->
            !inside(x + k, y, z) || !inside(x - k, y, z) || !inside(x, y + k, z) ||
                !inside(x, y - k, z) || !inside(x, y, z + k) || !inside(x, y, z - k)
        }

    fun pointInPolygon(x: Double, z: Double, poly: List<Pair<Double, Double>>): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val (xi, zi) = poly[i]
            val (xj, zj) = poly[j]
            if ((zi > z) != (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    fun triangle(a: Pt, b: Pt, c: Pt, out: MutableSet<Pt>) {
        fun len(p: Pt, q: Pt) = sqrt(((p.x - q.x).toDouble()).pow(2) + ((p.y - q.y).toDouble()).pow(2) + ((p.z - q.z).toDouble()).pow(2))
        val n = max(1, ceil(maxOf(len(a, b), len(b, c), len(a, c)) * 2).toInt())
        for (i in 0..n) for (j in 0..(n - i)) {
            val u = i.toDouble() / n
            val v = j.toDouble() / n
            out.add(Pt(
                (a.x + (b.x - a.x) * u + (c.x - a.x) * v).roundToInt(),
                (a.y + (b.y - a.y) * u + (c.y - a.y) * v).roundToInt(),
                (a.z + (b.z - a.z) * u + (c.z - a.z) * v).roundToInt()
            ))
        }
    }

    /** Deterministic value in [0,1) for a seed and position. */
    fun hash(seed: Long, x: Int, y: Int, z: Int): Double {
        var h = seed + x * -7046029254386353131L + y * -4658895280553007687L + z * -7723592293110705685L
        h = (h xor (h ushr 30)) * -4658895280553007687L
        h = (h xor (h ushr 27)) * -7723592293110705685L
        h = h xor (h ushr 31)
        return (h ushr 11).toDouble() / (1L shl 53).toDouble()
    }

    /** Gradient (Perlin) noise, roughly in [-1,1]. */
    fun perlin(x: Double, y: Double, z: Double, seed: Long): Double {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val zi = floor(z).toInt()
        val xf = x - xi
        val yf = y - yi
        val zf = z - zi
        fun fade(t: Double) = t * t * t * (t * (t * 6 - 15) + 10)
        fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t
        fun grad(dx: Int, dy: Int, dz: Int): Double {
            val h = (hash(seed, xi + dx, yi + dy, zi + dz) * 12).toInt()
            val px = xf - dx
            val py = yf - dy
            val pz = zf - dz
            val u = if (h < 8) px else py
            val v = if (h < 4) py else pz
            return (if (h and 1 == 0) u else -u) + (if (h and 2 == 0) v else -v)
        }
        val u = fade(xf)
        val v = fade(yf)
        val w = fade(zf)
        return lerp(
            lerp(lerp(grad(0, 0, 0), grad(1, 0, 0), u), lerp(grad(0, 1, 0), grad(1, 1, 0), u), v),
            lerp(lerp(grad(0, 0, 1), grad(1, 0, 1), u), lerp(grad(0, 1, 1), grad(1, 1, 1), u), v),
            w
        )
    }
}

object ExtraNoise {
    /** 3D simplex noise, roughly in [-1,1]. */
    fun simplex(x: Double, y: Double, z: Double, seed: Long): Double {
        val skew = (x + y + z) / 3.0
        val i = kotlin.math.floor(x + skew).toInt()
        val j = kotlin.math.floor(y + skew).toInt()
        val k = kotlin.math.floor(z + skew).toInt()
        val unskew = (i + j + k) / 6.0
        val p = doubleArrayOf(x - i + unskew, y - j + unskew, z - k + unskew)
        // Walk the simplex from the origin corner, largest coordinate first.
        val order = (0..2).sortedByDescending { p[it] }
        val corner = intArrayOf(0, 0, 0)
        var total = 0.0
        for (n in 0..3) {
            if (n > 0) corner[order[n - 1]] = 1
            val d = DoubleArray(3) { p[it] - corner[it] + n / 6.0 }
            var t = 0.6 - d[0] * d[0] - d[1] * d[1] - d[2] * d[2]
            if (t <= 0) continue
            val h = (EditShapes.hash(seed, i + corner[0], j + corner[1], k + corner[2]) * 12).toInt()
            val u = if (h < 8) d[0] else d[1]
            val v = if (h < 4) d[1] else d[2]
            t *= t
            total += t * t * ((if (h and 1 == 0) u else -u) + (if (h and 2 == 0) v else -v))
        }
        return 32.0 * total
    }

    /** Distance to the nearest jittered feature point (Worley F1). */
    fun cellular(x: Double, y: Double, z: Double, seed: Long): Double {
        val xi = kotlin.math.floor(x).toInt()
        val yi = kotlin.math.floor(y).toInt()
        val zi = kotlin.math.floor(z).toInt()
        var best = Double.MAX_VALUE
        for (cx in xi - 1..xi + 1) for (cy in yi - 1..yi + 1) for (cz in zi - 1..zi + 1) {
            val dx = cx + EditShapes.hash(seed, cx, cy, cz) - x
            val dy = cy + EditShapes.hash(seed + 1, cx, cy, cz) - y
            val dz = cz + EditShapes.hash(seed + 2, cx, cy, cz) - z
            best = minOf(best, dx * dx + dy * dy + dz * dz)
        }
        return kotlin.math.sqrt(best)
    }

    fun fractal(x: Double, y: Double, z: Double, octaves: Int, persistence: Double, lacunarity: Double, seed: Long): Double {
        var amplitude = 1.0
        var frequency = 1.0
        var sum = 0.0
        var max = 0.0
        repeat(octaves) {
            sum += EditShapes.perlin(x * frequency, y * frequency, z * frequency, seed + it) * amplitude
            max += amplitude
            amplitude *= persistence
            frequency *= lacunarity
        }
        return sum / max
    }
}
