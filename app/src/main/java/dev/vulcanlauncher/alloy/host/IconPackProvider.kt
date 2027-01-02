package dev.vulcanlauncher.alloy.host

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import dev.vulcanlauncher.alloy.data.ThemeStore
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.IconStyle
import dev.vulcanlauncher.alloy.render.ThemeRenderer
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Exposes Alloy's active icon style to launchers (such as Vulcan Launcher) via
 * `content://dev.vulcanlauncher.alloy.icons/...`:
 * - `query(/info)` → single row `(rev, name)` for cache invalidation and picker display
 * - `openFile(/mappings)` → `assets/icons/mappings.json` (component → glyph & calendar prefixes)
 * - `openFile(/icon/<glyph>?size=192)` → rendered PNG for `<glyph>` in the active icon style
 */
class IconPackProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val ctx = context ?: return null
        if (uri.pathSegments != listOf("info")) return null
        val theme = ThemeStore(ctx).current()
        return MatrixCursor(arrayOf("rev", "name")).apply {
            addRow(arrayOf(iconRevision(theme), packLabel(theme)))
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (mode != "r") return null
        val ctx = context ?: return null
        val segs = uri.pathSegments
        return when {
            segs == listOf("mappings") -> openMappings(ctx)
            segs.size == 2 && segs[0] == "icon" -> {
                val glyph = segs[1].takeIf { isValidGlyphId(it) } ?: return null
                val size = clampIconSize(uri.getQueryParameter("size")?.toIntOrNull())
                openRenderedIcon(ctx, glyph, size)
            }
            else -> null
        }
    }

    override fun getType(uri: Uri): String? =
        when (uri.pathSegments.firstOrNull()) {
            "icon" -> "image/png"
            "mappings" -> "application/json"
            "info" -> "vnd.android.cursor.item/vnd.dev.vulcanlauncher.alloy.iconpack"
            else -> null
        }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private fun openMappings(ctx: Context): ParcelFileDescriptor? {
        val ver = runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            "${info.lastUpdateTime}_$code"
        }.getOrDefault("0")
        val root = cacheRoot(ctx)
        val target = File(root, "mappings_$ver.json")
        if (!target.isFile) {
            synchronized(mappingsLock) {
                if (!target.isFile) {
                    val tmp = File(root, "mappings_${ver}_${System.nanoTime()}.tmp")
                    runCatching {
                        ctx.assets.open("icons/mappings.json").use { input ->
                            FileOutputStream(tmp).use { output -> input.copyTo(output) }
                        }
                        if (!tmp.renameTo(target)) tmp.delete()
                        root.listFiles { f -> f.isFile && f.name.startsWith("mappings_") && f.name != target.name }
                            ?.forEach { it.delete() }
                    }.onFailure { tmp.delete() }
                }
            }
        }
        return if (target.isFile) ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY) else null
    }

    private fun openRenderedIcon(ctx: Context, glyph: String, size: Int): ParcelFileDescriptor? {
        // Hold the render lock across check + render + open so pruneOldRevs (triggered by a
        // concurrent render for a newer rev) cannot delete the file between isFile and open.
        return synchronized(styleRenderLock) {
            val theme = ThemeStore(ctx).current()
            val rev = iconRevision(theme)
            val root = cacheRoot(ctx)
            val revDir = File(root, "rev_$rev").apply { mkdirs() }
            val file = File(revDir, "${glyph}_${size}.png")
            if (!file.isFile) {
                val bmp = ThemeRenderer.icon(ctx, theme, glyph, size) ?: return@synchronized null
                val tmp = File(revDir, "${glyph}_${size}_${System.nanoTime()}.tmp")
                val ok = runCatching {
                    FileOutputStream(tmp).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                    tmp.renameTo(file) || file.isFile
                }.getOrDefault(false)
                if (!ok) {
                    tmp.delete()
                    return@synchronized null
                }
                pruneOldRevs(root, revDir.name)
                pruneRevDir(revDir)
            }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }.getOrElse { null }
        }
    }

    companion object {
        const val AUTHORITY = "dev.vulcanlauncher.alloy.icons"
        const val DEFAULT_ICON_PX = 192
        private const val MIN_ICON_PX = 64
        private const val MAX_ICON_PX = 256
        private const val MAX_CACHED_ICONS = 512
        private val GLYPH_ID_RE = Regex("^[a-z0-9_]{1,128}$")
        private val mappingsLock = Any()
        private val styleRenderLock = Any()

        fun infoUri(): Uri = Uri.parse("content://$AUTHORITY/info")

        internal fun isValidGlyphId(id: String): Boolean = GLYPH_ID_RE.matches(id)

        internal fun clampIconSize(requested: Int?): Int = (requested ?: DEFAULT_ICON_PX).coerceIn(MIN_ICON_PX, MAX_ICON_PX)

        internal fun packLabel(t: AlloyTheme): String {
            val style = t.iconStyle?.let(IconStyle::parse)?.name
                ?: t.finish.replaceFirstChar { it.titlecase(Locale.ROOT) }
            return "Alloy · $style"
        }

        /** Deterministic short revision of all icon-affecting fields of [t] plus app version. */
        internal fun iconRevision(t: AlloyTheme): String {
            val overridesKey = t.overrides.entries.sortedBy { it.key }.joinToString(",") { (k, v) -> "$k=$v" }
            val raw = listOf(
                ThemeRenderer.RENDERER_REV,
                dev.vulcanlauncher.alloy.BuildConfig.VERSION_CODE,
                t.palette,
                t.iconsPalette,
                t.finish,
                t.iconsRadius,
                t.iconsWeight,
                t.variation,
                t.appColors,
                overridesKey,
                t.iconStyle,
            ).joinToString("|")
            return MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray(Charsets.UTF_8))
                .take(8)
                .joinToString("") { "%02x".format(it) }
        }

        fun notifyChanged(context: Context) {
            runCatching { context.applicationContext.contentResolver.notifyChange(infoUri(), null) }
        }

        private fun cacheRoot(context: Context): File =
            File(context.applicationContext.cacheDir, "icon_pack").apply { mkdirs() }

        private fun pruneOldRevs(root: File, keepName: String) {
            root.listFiles { f -> f.isDirectory && f.name.startsWith("rev_") && f.name != keepName }
                ?.forEach { it.deleteRecursively() }
        }

        private fun pruneRevDir(revDir: File) {
            val files =
                revDir.listFiles { f -> f.isFile && f.name.endsWith(".png") }
                    ?.sortedBy { it.lastModified() }
                    ?: return
            val excess = files.size - MAX_CACHED_ICONS
            if (excess <= 0) return
            for (i in 0 until excess) files[i].delete()
        }
    }
}
