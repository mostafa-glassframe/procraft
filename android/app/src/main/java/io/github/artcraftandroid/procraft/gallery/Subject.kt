package io.github.artcraftandroid.procraft.gallery

import android.graphics.Bitmap
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer

/** How wide the subject model reads a photo: it takes 320 x 320 and nothing else. */
const val SUBJECT_SIDE = 320

/** Where the model sits in the app's own assets: it ships inside the APK, nothing is downloaded. */
const val SUBJECT_MODEL = "models/u2netp.onnx"

/** The most pixels a photo is read at for its subject: past it, it is read smaller. */
const val SUBJECT_MOST = 1_500_000L

/**
 * How much smaller a [width] x [height] photo is read for its subject: the least power of two that
 * brings it within [SUBJECT_MOST] pixels, so a 48 megapixel photo does not fill the memory.
 */
fun subjectSampleSize(width: Int, height: Int): Int {
    var sample = 1
    while ((width / sample).toLong() * (height / sample) > SUBJECT_MOST) sample *= 2
    return sample
}

/**
 * The subject model, U^2-Net-p, run on the phone: a photo's subject as a mask, 0..1, [SUBJECT_SIDE]
 * square. It ships in the app's assets and runs offline: nothing is downloaded, nothing is called
 * out to. Apache License 2.0 (assets/models/LICENSE-u2net.txt).
 */
object SubjectModel {
    private val lock = Any()
    @Volatile private var kept: OrtSession? = null

    private fun session(assets: android.content.res.AssetManager): OrtSession {
        kept?.let { return it }
        synchronized(lock) {
            kept?.let { return it }
            val bytes = assets.open(SUBJECT_MODEL).use { it.readBytes() }
            val made = OrtEnvironment.getEnvironment().createSession(bytes, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) })
            kept = made
            return made
        }
    }

    /**
     * Why the model last failed to start, when it did: an old runtime on a new phone refuses its
     * own library, and that is a different thing to tell him from a photo whose subject was not
     * found. Null once it has started.
     */
    @Volatile
    var startError: String? = null
        private set

    /** [photo]'s subject as a mask, [SUBJECT_SIDE] square, row by row; null where the model could not run. */
    fun mask(assets: android.content.res.AssetManager, photo: Bitmap): FloatArray? = runCatching {
        // the session first, on its own: a runtime that cannot start is said plainly, not reported
        // as a photo with no subject in it
        val ort = try {
            session(assets)
        } catch (e: Throwable) {
            startError = e.toString()
            return@runCatching null
        }
        startError = null
        val small = Bitmap.createScaledBitmap(photo, SUBJECT_SIDE, SUBJECT_SIDE, true)
        val plane = SUBJECT_SIDE * SUBJECT_SIDE
        val pixels = IntArray(plane)
        small.getPixels(pixels, 0, SUBJECT_SIDE, 0, 0, SUBJECT_SIDE, SUBJECT_SIDE)
        if (small !== photo) small.recycle()
        // the three planes the model takes, each scaled as its training did
        val means = floatArrayOf(0.485f, 0.456f, 0.406f)
        val spreads = floatArrayOf(0.229f, 0.224f, 0.225f)
        val input = FloatBuffer.allocate(3 * plane)
        for (c in 0 until 3) {
            for (i in 0 until plane) {
                val v = ((pixels[i] shr (16 - 8 * c)) and 0xFF) / 255f
                input.put(c * plane + i, (v - means[c]) / spreads[c])
            }
        }
        val shape = longArrayOf(1, 3, SUBJECT_SIDE.toLong(), SUBJECT_SIDE.toLong())
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), input, shape).use { tensor ->
            ort.run(mapOf(ort.inputNames.first() to tensor)).use { out ->
                val first = out.get(0) as OnnxTensor
                val mask = FloatArray(plane)
                first.floatBuffer.get(mask)
                // the model's own stretch to 0..1, as its authors do
                var lo = Float.MAX_VALUE
                var hi = -Float.MAX_VALUE
                for (v in mask) {
                    if (v < lo) lo = v
                    if (v > hi) hi = v
                }
                val span = if (hi - lo > 1e-6f) hi - lo else 1f
                for (i in mask.indices) mask[i] = ((mask[i] - lo) / span).coerceIn(0f, 1f)
                mask
            }
        }
    }.getOrNull()
}

/** A box mean over [a], [r] to each side, the edges repeating: the only blur this uses. */
private fun boxAlpha(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
    val k = 2 * r + 1
    val rows = FloatArray(w * h)
    for (y in 0 until h) {
        var sum = 0f
        for (i in -r..r) sum += a[y * w + i.coerceIn(0, w - 1)]
        for (x in 0 until w) {
            rows[y * w + x] = sum / k
            sum += a[y * w + (x + r + 1).coerceIn(0, w - 1)] - a[y * w + (x - r).coerceIn(0, w - 1)]
        }
    }
    val out = FloatArray(w * h)
    for (x in 0 until w) {
        var sum = 0f
        for (i in -r..r) sum += rows[i.coerceIn(0, h - 1) * w + x]
        for (y in 0 until h) {
            out[y * w + x] = sum / k
            sum += rows[(y + r + 1).coerceIn(0, h - 1) * w + x] - rows[(y - r).coerceIn(0, h - 1) * w + x]
        }
    }
    return out
}

/** [p], refined as a guided filter of the guide [i] would refine it: box means only, no Gaussians. */
private fun guidedAlpha(i: FloatArray, p: FloatArray, w: Int, h: Int, r: Int, eps: Float): FloatArray {
    val mi = boxAlpha(i, w, h, r)
    val mp = boxAlpha(p, w, h, r)
    val mii = FloatArray(w * h).also { sq -> for (k in i.indices) sq[k] = i[k] * i[k] }.let { boxAlpha(it, w, h, r) }
    val mip = FloatArray(w * h).also { both -> for (k in i.indices) both[k] = i[k] * p[k] }.let { boxAlpha(it, w, h, r) }
    val a = FloatArray(w * h)
    val b = FloatArray(w * h)
    for (k in i.indices) {
        val variance = mii[k] - mi[k] * mi[k]
        val covariance = mip[k] - mi[k] * mp[k]
        a[k] = covariance / (variance + eps)
        b[k] = mp[k] - a[k] * mi[k]
    }
    val ma = boxAlpha(a, w, h, r)
    val mb = boxAlpha(b, w, h, r)
    val out = FloatArray(w * h)
    for (k in i.indices) out[k] = ma[k] * i[k] + mb[k]
    return out
}

/** [a] with only the largest connected part of what is in front kept: the subject, not its litter. */
private fun keepLargest(a: FloatArray, w: Int, h: Int): FloatArray {
    val label = IntArray(w * h)
    val stack = IntArray(w * h)
    var marks = 0
    var best = 0
    var bestSize = 0
    for (start in a.indices) {
        if (a[start] < 0.5f || label[start] != 0) continue
        marks++
        var top = 0
        stack[top++] = start
        label[start] = marks
        var size = 0
        while (top > 0) {
            val at = stack[--top]
            size++
            val y = at / w
            val x = at % w
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val ny = y + dy
                    val nx = x + dx
                    if (ny < 0 || nx < 0 || ny >= h || nx >= w) continue
                    val n = ny * w + nx
                    if (a[n] >= 0.5f && label[n] == 0) {
                        label[n] = marks
                        stack[top++] = n
                    }
                }
            }
        }
        if (size > bestSize) {
            bestSize = size
            best = marks
        }
    }
    if (best == 0) return FloatArray(w * h)
    val out = FloatArray(w * h)
    for (k in a.indices) if (label[k] == best) out[k] = a[k]
    return out
}

/**
 * [photo]'s subject cut out: its pixels with the mask's alpha, at the photo's own size. [soft] keeps
 * the refined edge as it is (about a pixel of feather); not [soft] is a clean cut, half and a pixel
 * of anti-alias, with no halo.
 */
fun cutSubject(photo: Bitmap, mask: FloatArray, side: Int, soft: Boolean): Bitmap {
    val w = photo.width
    val h = photo.height
    val pixels = IntArray(w * h)
    photo.getPixels(pixels, 0, w, 0, 0, w, h)
    // the mask at the photo's own size
    var alpha = FloatArray(w * h)
    for (y in 0 until h) {
        val my = (y.toLong() * side / h).toInt().coerceIn(0, side - 1)
        for (x in 0 until w) {
            val mx = (x.toLong() * side / w).toInt().coerceIn(0, side - 1)
            alpha[y * w + x] = mask[my * side + mx]
        }
    }
    // refined against the photo's own luma, so the edge lands on the real edge
    val luma = FloatArray(w * h)
    for (i in pixels.indices) {
        val p = pixels[i]
        luma[i] = (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
    }
    alpha = guidedAlpha(luma, alpha, w, h, 8, 1e-3f)
    alpha = keepLargest(alpha, w, h)
    if (!soft) {
        for (i in alpha.indices) alpha[i] = if (alpha[i] >= 0.5f) 1f else 0f
    }
    alpha = boxAlpha(alpha, w, h, 1)
    val out = IntArray(w * h)
    for (i in out.indices) {
        val a = (alpha[i].coerceIn(0f, 1f) * 255f).toInt()
        out[i] = if (a <= 0) 0 else (pixels[i] and 0x00FFFFFF) or (a shl 24)
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

/** The subject a photo gave, the mask it came from and the cut, while the sheet shows it. */
class SubjectPreview(val photo: Bitmap, val mask: FloatArray, val side: Int, val cut: Bitmap, val soft: Boolean)
