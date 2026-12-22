package com.signaltactics.mobile.ui

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

class FavoritesStoreTest {

    private val stored = mutableMapOf<String, Set<String>>()

    @Before fun reset() {
        stored.clear()
        FavoritesStore.resetForTest()
    }

    private fun fakePrefs(): SharedPreferences {
        val handler = object : java.lang.reflect.InvocationHandler {
            override fun invoke(proxy: Any, method: java.lang.reflect.Method, args: Array<out Any?>?): Any? {
                return when (method.name) {
                    "getStringSet" -> stored[args?.get(0) as String] ?: args?.get(1)
                    "edit" -> Proxy.newProxyInstance(
                        SharedPreferences.Editor::class.java.classLoader,
                        arrayOf(SharedPreferences.Editor::class.java),
                        object : java.lang.reflect.InvocationHandler {
                            override fun invoke(p: Any, m: java.lang.reflect.Method, a: Array<out Any?>?): Any? {
                                if (m.name == "putStringSet") {
                                    stored[a?.get(0) as String] = a?.get(1) as Set<String>
                                }
                                return if (m.returnType == Boolean::class.java) false else p
                            }
                        },
                    )
                    else -> if (m_returnDefault(method)) defaultValue(method.returnType) else null
                }
            }
            private fun m_returnDefault(m: java.lang.reflect.Method) = true
            private fun defaultValue(t: Class<*>) = when (t) {
                Boolean::class.java -> false
                Int::class.java -> 0
                Long::class.java -> 0L
                Float::class.java -> 0f
                Double::class.java -> 0.0
                else -> null
            }
        }
        return Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java), handler,
        ) as SharedPreferences
    }

    @Test fun `toggle before init is a no-op`() {
        FavoritesStore.toggle("AA:BB")
        assertEquals(emptySet<String>(), FavoritesStore.favorites.value)
        assertFalse(FavoritesStore.isFavorite("AA:BB"))
        assertTrue(stored.isEmpty())
    }

    @Test fun `toggle after init adds then removes and persists`() {
        FavoritesStore.initWith(fakePrefs())
        FavoritesStore.toggle("AA:BB")
        assertEquals(setOf("AA:BB"), FavoritesStore.favorites.value)
        assertEquals(setOf("AA:BB"), stored["addresses"])
        FavoritesStore.toggle("AA:BB")
        assertEquals(emptySet<String>(), FavoritesStore.favorites.value)
        assertEquals(emptySet<String>(), stored["addresses"])
    }

    @Test fun `init is idempotent and does not reload after toggle`() {
        val prefs = fakePrefs()
        FavoritesStore.initWith(prefs)
        FavoritesStore.toggle("AA:BB")
        // Second init must not wipe the toggled value.
        FavoritesStore.initWith(prefs)
        assertEquals(setOf("AA:BB"), FavoritesStore.favorites.value)
    }

    @Test fun `init loads persisted favorites`() {
        stored["addresses"] = setOf("AA:BB", "CC:DD")
        FavoritesStore.initWith(fakePrefs())
        assertEquals(setOf("AA:BB", "CC:DD"), FavoritesStore.favorites.value)
    }
}
