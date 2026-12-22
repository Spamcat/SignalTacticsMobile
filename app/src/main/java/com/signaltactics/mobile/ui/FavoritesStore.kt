package com.signaltactics.mobile.ui

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Favorite device addresses, persisted in SharedPreferences so they survive
 * restarts. A favorite stands out in the list (star, tint, sorted first
 * within its group). Keyed by address only — no other identity.
 *
 * State machine: uninitialised -> initialised. `init()` is idempotent
 * (second calls are no-ops); `toggle()` before `init()` is a no-op.
 */
object FavoritesStore {
    private const val PREFS = "signaltactics_favorites"
    private const val KEY = "addresses"

    private var prefs: SharedPreferences? = null
    private var initialized = false
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    fun init(context: Context) {
        initWith(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))
    }

    internal fun initWith(p: SharedPreferences) {
        if (initialized) return
        prefs = p
        initialized = true
        _favorites.value = p.getStringSet(KEY, emptySet()).orEmpty().toSet()
    }

    fun toggle(address: String) {
        if (!initialized) return
        val next = _favorites.value.toMutableSet().also {
            if (!it.add(address)) it.remove(address)
        }
        _favorites.value = next
        prefs?.edit()?.putStringSet(KEY, next)?.apply()
    }

    fun isFavorite(address: String): Boolean = address in _favorites.value

    /** Test-only reset to the uninitialised state. */
    internal fun resetForTest() {
        prefs = null
        initialized = false
        _favorites.value = emptySet()
    }
}
