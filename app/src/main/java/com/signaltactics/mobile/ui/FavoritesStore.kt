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
 */
object FavoritesStore {
    private const val PREFS = "signaltactics_favorites"
    private const val KEY = "addresses"

    private var prefs: SharedPreferences? = null
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs === p) return
        prefs = p
        _favorites.value = p.getStringSet(KEY, emptySet()).orEmpty().toSet()
    }

    fun toggle(address: String) {
        val next = _favorites.value.toMutableSet().also {
            if (!it.add(address)) it.remove(address)
        }
        _favorites.value = next
        prefs?.edit()?.putStringSet(KEY, next)?.apply()
    }

    fun isFavorite(address: String): Boolean = address in _favorites.value
}
