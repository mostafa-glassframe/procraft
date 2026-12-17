package io.github.artcraftandroid.procraft.gallery

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.IBinder
import java.io.File
import java.io.FileOutputStream

/**
 * The cutout, in a process of its own.
 *
 * The model runs on a native runtime, and a native death cannot be caught in Java: it ends whatever
 * process it happens in. That process is this one, never the editor's. The service reads a photo
 * file, writes the two cuts and the mask beside it, and says how it went in a status file - a file
 * rather than a message, because the only thing that has to survive is the news that it did not.
 */
class CutoutService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val photo = intent?.getStringExtra(EXTRA_PHOTO)
        val out = intent?.getStringExtra(EXTRA_OUT)
        if (photo == null || out == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        Thread {
            try {
                cut(File(photo), File(out))
            } catch (e: Throwable) {
                // said in the status file, which the editor reads: a photo with no subject in it and
                // a runtime that will not start are different things, and both are told apart
                status(File(out), "error: " + (e.message ?: e.toString()))
            } finally {
                stopSelf()
            }
        }.start()
        return START_NOT_STICKY
    }

    private fun cut(photoFile: File, dir: File) {
        step(dir, "opened")
        val photo = BitmapFactory.decodeFile(photoFile.path)
            ?: throw IllegalStateException("the photo could not be read")
        step(dir, "decoded " + photo.width + "x" + photo.height)
        // (the model's own steps are breadcrumbed from inside mask, either side of each native call)
        val mask = SubjectModel.mask(assets, photo) { what -> step(dir, what) }
            ?: throw IllegalStateException(SubjectModel.startError ?: "no subject was found in the photo")
        step(dir, "mask " + mask.size)
        val bytes = java.nio.ByteBuffer.allocate(mask.size * 4)
        for (v in mask) bytes.putFloat(v)
        File(dir, RESULT_MASK).writeBytes(bytes.array())
        val hard = cutSubject(photo, mask, SUBJECT_SIDE, soft = false)
        FileOutputStream(File(dir, RESULT_HARD)).use { hard.compress(Bitmap.CompressFormat.PNG, 100, it) }
        step(dir, "hard cut written")
        val soft = cutSubject(photo, mask, SUBJECT_SIDE, soft = true)
        FileOutputStream(File(dir, RESULT_SOFT)).use { soft.compress(Bitmap.CompressFormat.PNG, 100, it) }
        step(dir, "soft cut written")
        status(dir, "done")
    }

    companion object {
        const val EXTRA_PHOTO = "photo"
        const val EXTRA_OUT = "out"
        const val RESULT_HARD = "cut-hard.png"
        const val RESULT_SOFT = "cut-soft.png"
        const val RESULT_MASK = "cut-mask.bin"
        const val STATUS = "cut-status.txt"
        const val TRAIL = "cut-trail.txt"

        /** How it went: "done", or "error: ..." - and absent while it is still running. */
        fun status(dir: File) = runCatching { File(dir, STATUS).readText() }.getOrNull()

        /** The steps it reached, newest last: what the editor shows when the process never finished. */
        fun trail(dir: File): List<String> =
            runCatching { File(dir, TRAIL).readLines().filter { it.isNotBlank() } }.getOrDefault(emptyList())

        fun clear(dir: File) {
            for (name in listOf(STATUS, TRAIL, RESULT_HARD, RESULT_SOFT, RESULT_MASK)) {
                runCatching { File(dir, name).delete() }
            }
        }

        /** One step, on disk before the next line runs: a breadcrumb a dead process still leaves. */
        fun step(dir: File, what: String) {
            runCatching {
                FileOutputStream(File(dir, TRAIL), true).use { out ->
                    out.write((what + "\n").toByteArray())
                    out.flush()
                    out.fd.sync()
                }
            }
        }

        private fun status(dir: File, what: String) {
            runCatching { File(dir, STATUS).writeText(what) }
        }

        /** Starts the cutout for [photo] into [dir]; the caller waits for [status] to appear. */
        fun start(context: Context, photo: File, dir: File) {
            val intent = Intent(context, CutoutService::class.java)
                .putExtra(EXTRA_PHOTO, photo.path)
                .putExtra(EXTRA_OUT, dir.path)
            context.startService(intent)
        }
    }
}
