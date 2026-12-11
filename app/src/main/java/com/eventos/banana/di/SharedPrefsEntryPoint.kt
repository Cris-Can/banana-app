package com.eventos.banana.di

import android.content.SharedPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SharedPrefsEntryPoint {
    fun sharedPreferences(): SharedPreferences
}
