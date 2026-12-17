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

    /**
     * [photo]'s subject as a mask, [SUBJECT_SIDE] square, row by row; null where the model could not
     * run. [onStep] is told before and after each native call, so a process that dies inside one
     * leaves the step it reached behind it.
     */
    fun mask(
        assets: android.content.res.AssetManager,
        photo: Bitmap,
        onStep: (String) -> Unit = {},
    ): FloatArray? = runCatching {
        // the session first, on its own: a runtime that cannot start is said plainly, not reported
        // as a photo with no subject in it
        onStep("before the session")
        val ort = try {
            session(assets)
        } catch (e: Throwable) {
            startError = e.toString()
            return@runCatching null
        }
        startError = null
        onStep("after the session")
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
        onStep("before the run")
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
                onStep("after the run")
                mask
            }
        }
    }.getOrNull()
}

/**
 * [photo]'s subject cut out: its pixels with the mask's alpha, at the photo's own size. [soft] keeps
 * the refined edge as it is (about a pixel of feather); not [soft] is a clean cut, half and a pixel
 * of anti-alias, with no halo. The work itself is in [SubjectCut], off Android so it can be run and
 * measured on its own.
 */
fun cutSubject(photo: Bitmap, mask: FloatArray, side: Int, soft: Boolean): Bitmap {
    val w = photo.width
    val h = photo.height
    val pixels = IntArray(w * h)
    photo.getPixels(pixels, 0, w, 0, 0, w, h)
    val out = SubjectCut.cutPixels(pixels, w, h, mask, side, soft)
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

/**
 * The subject a photo gave, the mask it came from and the cut, while the sheet shows it. Both edges
 * are cut once, in the cutout process, so the Hard/Soft switch is a swap and never another run.
 */
class SubjectPreview(
    val photo: Bitmap,
    val mask: FloatArray,
    val side: Int,
    val cut: Bitmap,
    val soft: Boolean,
    val otherCut: Bitmap = cut,
)
