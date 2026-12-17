package dev.vulcanlauncher.alloy.host

import java.io.File

internal fun prunePreviousFrames(dir: File, prefix: String, current: File) {
    val cutoff = current.lastModified() - 30_000L
    val previous = dir.listFiles { file -> file.name.startsWith(prefix) && file != current } ?: return
    // Bound disk usage even for fast animation or repeated widget resizes.
    previous.sortedByDescending { it.lastModified() }.forEachIndexed { index, file ->
        if (index >= 3 || file.lastModified() < cutoff) file.delete()
    }
}
