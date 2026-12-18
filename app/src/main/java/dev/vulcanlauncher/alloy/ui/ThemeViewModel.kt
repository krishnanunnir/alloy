package dev.vulcanlauncher.alloy.ui

import android.app.Application
import android.app.WallpaperManager
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.DisplayMetrics
import android.util.LruCache
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.vulcanlauncher.alloy.data.ThemeStore
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.render.ThemeRenderer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An installed app Alloy has a glyph for. */
data class ThemedApp(val label: String, val pkg: String, val activity: String, val glyph: String)

/** Theme sets: the one being edited, saved sets, installed apps' glyphs, and the real setup actions. */
class ThemeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val store = ThemeStore(application)

    private val _theme = MutableStateFlow(store.current())
    val theme: StateFlow<AlloyTheme> = _theme.asStateFlow()
    private val _saved = MutableStateFlow(store.saved())
    val saved: StateFlow<List<AlloyTheme>> = _saved.asStateFlow()
    private val _apps = MutableStateFlow<List<ThemedApp>>(emptyList())
    val apps: StateFlow<List<ThemedApp>> = _apps.asStateFlow()

    private val _wallRecord = MutableStateFlow(store.wallpaperRecord())
    /** See [ThemeStore.wallpaperRecord]; compared with the live system id to say whether it is still on Home. */
    val wallRecord: StateFlow<Pair<Int, String>?> = _wallRecord.asStateFlow()

    private val _shortcuts = MutableStateFlow(0)
    /** Themed shortcuts Alloy pinned that are still on Home: the one icon state Android lets Alloy check. */
    val shortcutsOnHome: StateFlow<Int> = _shortcuts.asStateFlow()

    fun refreshShortcutCount() {
        viewModelScope.launch(Dispatchers.IO) {
            _shortcuts.value = runCatching { app.getSystemService(ShortcutManager::class.java).pinnedShortcuts.count { it.id.startsWith("themed_") } }.getOrDefault(0)
        }
    }

    private val icons = LruCache<String, Bitmap>(160)
    private val walls = LruCache<String, Bitmap>(12)

    init {
        viewModelScope.launch(Dispatchers.IO) { _apps.value = loadApps() }
    }

    fun update(t: AlloyTheme) {
        _theme.value = t
        store.saveCurrent(t)
    }

    /** True when the current set matches a starter or a saved set, so switching away loses nothing. */
    fun isKept(t: AlloyTheme = _theme.value): Boolean = t in ThemeCodec.starters || t in _saved.value

    fun saveSet(t: AlloyTheme = _theme.value) {
        _saved.value = store.save(t)
    }

    fun deleteSet(name: String) {
        _saved.value = store.delete(name)
    }

    /** The starter (or default) a set was made from, for each editor's Reset. */
    fun baseOf(t: AlloyTheme): AlloyTheme = ThemeCodec.starters.firstOrNull { it.name == t.name } ?: _saved.value.firstOrNull { it.name == t.name } ?: AlloyTheme()

    // Only icon fields: wallpaper and widget edits keep cached icons.
    private fun iconKey(t: AlloyTheme, id: String, px: Int) =
        "$id|$px|${t.palette}|${t.iconsPalette}|${t.finish}|${t.iconsRadius}|${t.iconsWeight}|${t.variation}|${t.appColors}|${t.overrides[id]}"

    suspend fun icon(t: AlloyTheme, id: String, px: Int): Bitmap? =
        withContext(Dispatchers.Default) {
            val key = iconKey(t, id, px)
            icons.get(key) ?: ThemeRenderer.icon(app, t, id, px)?.also { icons.put(key, it) }
        }

    suspend fun wallpaper(t: AlloyTheme, w: Int, h: Int): Bitmap =
        withContext(Dispatchers.Default) {
            val key = "${t.wall}|${t.seed}|${t.horizon}|${t.palette}|${t.wallPalette}|$w|$h"
            walls.get(key) ?: ThemeRenderer.wallpaper(t, w, h).also { walls.put(key, it) }
        }

    private fun loadApps(): List<ThemedApp> {
        val pm = app.packageManager
        val launchables = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        return launchables
            .filter { it.activityInfo.packageName != app.packageName }
            .mapNotNull { ri ->
                val a = ri.activityInfo
                val glyph = runCatching { ThemeRenderer.matches(app, a.packageName, a.name).firstOrNull() }.getOrNull() ?: return@mapNotNull null
                ThemedApp(ri.loadLabel(pm).toString(), a.packageName, a.name, glyph)
            }
            .distinctBy { it.pkg to it.activity }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun screenSize(): Pair<Int, Int> {
        val wm = app.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) {
            wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    /** Sets the Home screen wallpaper (not the lock screen). The UI confirms first. */
    fun setHomeWallpaper(t: AlloyTheme, onSet: () -> Unit = {}, report: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg =
                runCatching {
                    val wm = WallpaperManager.getInstance(app)
                    if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) return@runCatching "This phone doesn't let apps change the wallpaper"
                    val (w, h) = screenSize()
                    val bmp = ThemeRenderer.wallpaper(t, w, h)
                    wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM)
                    wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM).takeIf { it >= 0 }?.let { id ->
                        store.recordWallpaper(id, stillScene(t))
                        _wallRecord.value = id to stillScene(t)
                    }
                    "Home screen wallpaper set"
                }.getOrElse { "Couldn't set the wallpaper" }
            withContext(Dispatchers.Main) {
                if (msg == "Home screen wallpaper set") onSet()
                report(msg)
            }
        }
    }

    /** True when an icon pack built for [t] (scripts/build-icon-pack.mjs) is installed, so a launcher can offer it. */
    suspend fun packInstalled(t: AlloyTheme): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                app.packageManager.queryIntentActivities(Intent("org.adw.launcher.THEMES"), 0).any { it.activityInfo.packageName == packPackage(t.name) }
            }.getOrDefault(false)
        }

    /** Writes one PNG per installed app (named by package) plus the glyph licence into a new folder under [tree]. */
    fun exportIcons(t: AlloyTheme, tree: Uri, report: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg =
                runCatching {
                    val cr = app.contentResolver
                    val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                    val folder = DocumentsContract.createDocument(cr, root, DocumentsContract.Document.MIME_TYPE_DIR, "Alloy icons - ${t.name}") ?: error("folder")
                    for (file in listOf("LICENSE", "SOURCE.txt")) {
                        val doc = DocumentsContract.createDocument(cr, folder, "text/plain", if (file == "LICENSE") "LICENSE.txt" else file) ?: error("notice")
                        cr.openOutputStream(doc)?.use { out -> app.assets.open("icons/$file").use { it.copyTo(out) } } ?: error("notice")
                    }
                    val recipe = DocumentsContract.createDocument(cr, folder, "application/json", "theme.json") ?: error("recipe")
                    cr.openOutputStream(recipe)?.use { it.write(ThemeCodec.encode(t).toByteArray()) } ?: error("recipe")
                    var n = 0
                    for (a in _apps.value.distinctBy { it.pkg }) {
                        val bmp = ThemeRenderer.icon(app, t, a.glyph, EXPORT_PX) ?: continue
                        val doc = DocumentsContract.createDocument(cr, folder, "image/png", "${a.pkg}.png") ?: continue
                        cr.openOutputStream(doc)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: continue
                        n++
                    }
                    if (n == 0) "No icons to export for your apps" else "Exported $n icons to “Alloy icons - ${t.name}”"
                }.getOrElse { "Couldn't write to that folder" }
            withContext(Dispatchers.Main) { report(msg) }
        }
    }

    private fun shortcutInfo(t: AlloyTheme, a: ThemedApp): ShortcutInfo? {
        val bmp = ThemeRenderer.icon(app, t, a.glyph, SHORTCUT_PX) ?: return null
        val launch =
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(a.pkg, a.activity)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return ShortcutInfo.Builder(app, "themed_${a.pkg}/${a.activity}").setShortLabel(a.label).setIcon(Icon.createWithBitmap(bmp)).setIntent(launch).build()
    }

    /** Asks the launcher to pin a themed shortcut for [a]; if one is already pinned, restyles it instead. */
    fun pinShortcut(t: AlloyTheme, a: ThemedApp, report: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val sm = app.getSystemService(ShortcutManager::class.java)
            val info = shortcutInfo(t, a)
            val msg =
                when {
                    info == null -> "No icon for ${a.label}"
                    sm.pinnedShortcuts.any { it.id == info.id } -> if (runCatching { sm.updateShortcuts(listOf(info)) }.getOrDefault(false)) "Updated the ${a.label} shortcut" else "Couldn't update that shortcut"
                    !sm.isRequestPinShortcutSupported -> "Your launcher doesn't accept shortcuts from apps"
                    runCatching { sm.requestPinShortcut(info, null) }.getOrDefault(false) -> null
                    else -> "Your launcher didn't add the shortcut"
                }
            if (msg != null) withContext(Dispatchers.Main) { report(msg) }
        }
    }

    /** Restyles every themed shortcut already on Home with [t]. */
    fun refreshShortcuts(t: AlloyTheme, report: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val sm = app.getSystemService(ShortcutManager::class.java)
            val pinned = sm.pinnedShortcuts.map { it.id }.toSet()
            val infos = _apps.value.mapNotNull { a -> if ("themed_${a.pkg}/${a.activity}" in pinned) shortcutInfo(t, a) else null }
            val ok = infos.isNotEmpty() && runCatching { sm.updateShortcuts(infos) }.getOrDefault(false)
            withContext(Dispatchers.Main) { report(if (infos.isEmpty()) "No themed shortcuts on Home yet" else if (ok) "Restyled ${infos.size} shortcuts" else "Couldn't restyle shortcuts right now") }
        }
    }

    companion object {
        const val EXPORT_PX = 432
        const val SHORTCUT_PX = 192
    }
}
