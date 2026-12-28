package com.eventos.banana.di

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

private const val BANANA_PREFS_NAME = "banana_prefs"

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SharedPrefsEntryPoint {
    fun sharedPreferences(): SharedPreferences
}

fun resolveBananaPrefs(context: Context): SharedPreferences {
    val appContext = context.applicationContext ?: context
    return try {
        EntryPointAccessors.fromApplication(
            appContext,
            SharedPrefsEntryPoint::class.java
        ).sharedPreferences()
    } catch (_: IllegalStateException) {
        appContext.getSharedPreferences(BANANA_PREFS_NAME, Context.MODE_PRIVATE)
    } catch (_: ClassCastException) {
        appContext.getSharedPreferences(BANANA_PREFS_NAME, Context.MODE_PRIVATE)
    }
}

@Composable
fun rememberBananaPrefs(): SharedPreferences {
    val context = LocalContext.current
    return remember(context) { resolveBananaPrefs(context) }
}
