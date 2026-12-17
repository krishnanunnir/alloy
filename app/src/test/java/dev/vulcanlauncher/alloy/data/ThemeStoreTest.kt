package dev.vulcanlauncher.alloy.data

import dev.vulcanlauncher.alloy.model.AlloyTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeStoreTest {
    @Test
    fun savingASetReplacesTheSameNameAndMovesItFirst() {
        val a = AlloyTheme(name = "A")
        val b = AlloyTheme(name = "B")
        val list = ThemeStore.upsert(ThemeStore.upsert(listOf(a), b), a.copy(palette = "Coast"))
        assertEquals(listOf("A", "B"), list.map { it.name })
        assertEquals("Coast", list.first().palette)
    }

    @Test
    fun savedSetsAreCapped() {
        val list = (1..60).fold(emptyList<AlloyTheme>()) { acc, i -> ThemeStore.upsert(acc, AlloyTheme(name = "S$i")) }
        assertEquals(ThemeStore.MAX_SAVED, list.size)
        assertEquals("S60", list.first().name)
    }
}
