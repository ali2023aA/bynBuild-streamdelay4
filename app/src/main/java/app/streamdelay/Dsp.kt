package app.streamdelay

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val ENV_HZ = 100

/** Accumulates a mono signal as a loudness envelope at ENV_HZ values per second. */
class EnvBuilder(sampleRate: Int) {
    private val blockSize = sampleRate / ENV_HZ.toDouble()
    private var pos = 0.0
    private var acc = 0.0
    private var count = 0
    private var data = DoubleArray(4096)
    private var n = 0
    private var totalSq = 0.0
    private var totalN = 0L

    var startNs = 0L
        private set

    @Synchronized
    fun markStart(ns: Long) {
        if (startNs == 0L) startNs = ns
    }

    @Synchronized
    fun feedMono(buf: FloatArray, len: Int) {
        for (i in 0 until len) {
            val s = buf[i].toDouble() * buf[i].toDouble()
            acc += s
            totalSq += s
            totalN++
            count++
            pos += 1.0
            if (pos >= blockSize) {
                pos -= blockSize
                push((acc / count).pow(0.25))
                acc = 0.0
                count = 0
            }
        }
    }

    private fun push(v: Double) {
        if (n == data.size) data = data.copyOf(n * 2)
        data[n++] = v
    }

    @Synchronized
    fun overallRms(): Double = if (totalN == 0L) 0.0 else sqrt(totalSq / totalN)

    /** Removes the slow trend (1 s window) and scales to unit variance. */
    @Synchronized
    fun finish(): DoubleArray {
        val e = data.copyOf(n)
        val prefix = DoubleArray(n + 1)
        for (i in 0 until n) prefix[i + 1] = prefix[i] + e[i]
        val w = ENV_HZ / 2
        val d = DoubleArray(n)
        var sq = 0.0
        for (i in 0 until n) {
            val lo = max(0, i - w)
            val hi = min(n, i + w + 1)
            d[i] = e[i] - (prefix[hi] - prefix[lo]) / (hi - lo)
            sq += d[i] * d[i]
        }
        var sd = sqrt(sq / max(1, n))
        if (sd == 0.0) sd = 1.0
        for (i in 0 until n) d[i] /= sd
        return d
    }
}

fun fft(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
    val n = re.size
    var j = 0
    for (i in 1 until n) {
        var bit = n shr 1
        while ((j and bit) != 0) {
            j = j xor bit
            bit = bit shr 1
        }
        j = j xor bit
        if (i < j) {
            var t = re[i]; re[i] = re[j]; re[j] = t
            t = im[i]; im[i] = im[j]; im[j] = t
        }
    }
    var len = 2
    while (len <= n) {
        val ang = 2 * PI / len * (if (inverse) 1 else -1)
        val wr = cos(ang)
        val wi = sin(ang)
        var i = 0
        while (i < n) {
            var cr = 1.0
            var ci = 0.0
            for (k in 0 until len / 2) {
                val a = i + k
                val b = i + k + len / 2
                val xr = re[b] * cr - im[b] * ci
                val xi = re[b] * ci + im[b] * cr
                re[b] = re[a] - xr
                im[b] = im[a] - xi
                re[a] += xr
                im[a] += xi
                val nr = cr * wr - ci * wi
                ci = cr * wi + ci * wr
                cr = nr
            }
            i += len
        }
        len = len shl 1
    }
}

class DelayResult(val lag: Double, val rho: Double, val ratio: Double)

/**
 * a = stream envelope, b = microphone envelope (both ENV_HZ, aligned at start).
 * lag > 0 means the microphone (TV) is later than the stream, so the stream is ahead.
 */
fun estimateDelay(a: DoubleArray, b: DoubleArray, maxLagSec: Double): DelayResult? {
    val n = min(a.size, b.size)
    if (n < 10 * ENV_HZ) return null
    var size = 1
    while (size < 2 * n) size = size shl 1
    val ar = DoubleArray(size)
    val ai = DoubleArray(size)
    val br = DoubleArray(size)
    val bi = DoubleArray(size)
    for (i in 0 until n) {
        ar[i] = a[i]
        br[i] = b[i]
    }
    fft(ar, ai, false)
    fft(br, bi, false)
    val rr = DoubleArray(size)
    val ri = DoubleArray(size)
    for (k in 0 until size) {
        rr[k] = br[k] * ar[k] + bi[k] * ai[k]
        ri[k] = bi[k] * ar[k] - br[k] * ai[k]
    }
    fft(rr, ri, true)
    val maxL = (maxLagSec * ENV_HZ).toInt()
    val limit = max(1, min(maxL, n - 5 * ENV_HZ))
    val vals = DoubleArray(2 * limit + 1)
    for (k in -limit..limit) {
        val idx = if (k >= 0) k else size + k
        vals[k + limit] = rr[idx] / size / (n - abs(k))
    }
    var best = 0
    for (i in 1 until vals.size) if (vals[i] > vals[best]) best = i
    var second = Double.NEGATIVE_INFINITY
    val guard = (0.5 * ENV_HZ).toInt()
    for (i in vals.indices) {
        if (abs(i - best) > guard && vals[i] > second) second = vals[i]
    }
    var delta = 0.0
    if (best > 0 && best < vals.size - 1) {
        val y0 = vals[best - 1]
        val y1 = vals[best]
        val y2 = vals[best + 1]
        val den = y0 - 2 * y1 + y2
        if (den != 0.0) delta = 0.5 * (y0 - y2) / den
    }
    val rho = vals[best]
    val ratio = if (second > 0) rho / second else 99.0
    return DelayResult((best - limit + delta) / ENV_HZ, rho, ratio)
}
