package dev.vulcanlauncher.alloy.host

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom

/**
 * Serves hi-DPI rendered widget PNGs to home-screen launchers via `content://dev.vulcanlauncher.alloy.render/...`,
 * completely eliminating Android's 1 MB Binder `TransactionTooLargeException` on large or multi-size widgets.
 */
class WidgetImageProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (mode != "r") return null
        val name = uri.lastPathSegment ?: return null
        if (!SAFE_NAME_RE.matches(name)) return null
        val ctx = context ?: return null
        val f = File(renderDir(ctx), name)
        if (!f.isFile) return null
        return runCatching { ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
    }

    override fun getType(uri: Uri): String = "image/png"

    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null

    override fun insert(u: Uri, v: ContentValues?): Uri? = null

    override fun delete(u: Uri, s: String?, a: Array<out String>?): Int = 0

    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "dev.vulcanlauncher.alloy.render"
        private val SAFE_NAME_RE = Regex("^w_\\d+_[a-z0-9x]+_[0-9a-f]{16,32}\\.png$")
        private val rng = SecureRandom()

        private fun nextNonceHex(): String {
            val bytes = ByteArray(16)
            rng.nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }

        private fun renderDir(context: Context): File =
            File(context.applicationContext.filesDir, "widget_renders").apply { mkdirs() }

        @Synchronized
        fun putRender(context: Context, appWidgetId: Int, sizeKey: String, bitmap: Bitmap): Uri {
            val dir = renderDir(context)
            val prefix = "w_${appWidgetId}_${sizeKey}_"
            val outFile = File(dir, "${prefix}${nextNonceHex()}.png")
            val ok =
                runCatching {
                    FileOutputStream(outFile).use { fos ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                            error("PNG compression failed")
                        }
                    }
                }.isSuccess
            if (!ok) {
                outFile.delete()
                throw java.io.IOException("Failed to write widget render ${outFile.name}")
            }
            // Hosts open RemoteViews URIs asynchronously. Configuration and resize can
            // publish several frames together. Keep recent frames until the host reads them.
            prunePreviousFrames(dir, prefix, outFile)
            // Also prune stale size variants for the same widget older than 60s so abandoned sizes don't accumulate.
            val widgetPrefix = "w_${appWidgetId}_"
            val staleCutoff = System.currentTimeMillis() - 60_000L
            dir.listFiles { f -> f.name.startsWith(widgetPrefix) && !f.name.startsWith(prefix) && f.lastModified() < staleCutoff }
                ?.forEach { it.delete() }
            return Uri.parse("content://$AUTHORITY/${outFile.name}")
        }

        @Synchronized
        fun deleteRendersForWidget(context: Context, appWidgetId: Int) {
            val prefix = "w_${appWidgetId}_"
            renderDir(context).listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
        }

        @Synchronized
        fun deleteRendersWithKeyPrefix(context: Context, appWidgetId: Int, keyPrefix: String, keepKeys: Set<String>) {
            val fullPrefix = "w_${appWidgetId}_${keyPrefix}"
            val dir = renderDir(context)
            dir.listFiles { f ->
                if (!f.name.startsWith(fullPrefix)) return@listFiles false
                keepKeys.none { k -> f.name.startsWith("w_${appWidgetId}_${k}_") }
            }?.forEach { it.delete() }
        }
    }
}
