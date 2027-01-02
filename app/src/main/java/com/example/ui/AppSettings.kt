package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app-wide switches the glass surfaces and the tab bar read.
 *
 * BitChord keeps these on a global `AppSettings` object so a composable deep
 * in the tree can read them without a parameter threaded through every call.
 * Ghost Music keeps its settings in a DataStore-backed [AudioSettings], so this
 * object holds the same values as plain state flows and the app's own settings
 * screen writes straight into them.
 */
object AppSettings {
    /** The floating glass surfaces: nav bar, mini player, sheets. */
    val liquidGlassEnabled: StateFlow<Boolean> = MutableStateFlow(true)

    /** The travelling glass selection pill's lens refraction. */
    val glassPerformance: StateFlow<Boolean> = MutableStateFlow(false)

    /** Turns the sampled blur off and fills glass surfaces solid. */
    val reduceDynamicBlur: StateFlow<Boolean> = MutableStateFlow(false)

    /** Strips the springs out of the pill's travel and the screen transitions. */
    val reduceAnimation: StateFlow<Boolean> = MutableStateFlow(false)

    /** Copies the current values out of the app's settings into these flows. */
    fun update(
        liquidGlass: Boolean = liquidGlassEnabled.value,
        glassPerformance: Boolean = this.glassPerformance.value,
        reduceDynamicBlur: Boolean = this.reduceDynamicBlur.value,
        reduceAnimation: Boolean = this.reduceAnimation.value,
    ) {
        liquidGlassEnabled.value = liquidGlass
        this.glassPerformance.value = glassPerformance
        this.reduceDynamicBlur.value = reduceDynamicBlur
        this.reduceAnimation.value = reduceAnimation
    }
}

/**
 * The settings the current composition is running under.
 *
 * Read through [LocalAppSettings] rather than the global object directly, so a
 * preview or a test can put different values in scope.
 */
val LocalAppSettings = staticCompositionLocalOf { AppSettings }
