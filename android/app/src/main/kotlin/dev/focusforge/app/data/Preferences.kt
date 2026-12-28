package dev.focusforge.app.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

internal val Context.preferences by preferencesDataStore("focusforge")
