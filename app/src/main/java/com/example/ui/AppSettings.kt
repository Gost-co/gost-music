package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app-wide switches the glass surfaces and the tab bar read.
 *
 * BitChord keeps these on a global `AppSettings` object so a composable deep
 * in the tree can read them without a parameter threaded through every call.
 * Ghost Music keeps its settings in a DataStore-backed `AudioSettings`, so this
 * object holds the same values as plain state flows and the app's own settings
 * screen writes straight into them.
 *
 * The flows are deliberately mutable underneath and read-only on the way out:
 * a composable reads `AppSettings.liquidGlassEnabled`, but only
 * [AppSettings.update] — or the settings screen, which writes through it —
 * can change a value.
 */
object AppSettings {
    private val _liquidGlassEnabled = MutableStateFlow(true)
    private val _glassPerformance = MutableStateFlow(false)
    private val _reduceDynamicBlur = MutableStateFlow(false)
    private val _reduceAnimation = MutableStateFlow(false)

    /** The floating glass surfaces: nav bar, mini player, sheets. */
    val liquidGlassEnabled: StateFlow<Boolean> = _liquidGlassEnabled.asStateFlow()

    /** The travelling glass selection pill's lens refraction. */
    val glassPerformance: StateFlow<Boolean> = _glassPerformance.asStateFlow()

    /** Turns the sampled blur off and fills glass surfaces solid. */
    val reduceDynamicBlur: StateFlow<Boolean> = _reduceDynamicBlur.asStateFlow()

    /** Strips the springs out of the pill's travel and the screen transitions. */
    val reduceAnimation: StateFlow<Boolean> = _reduceAnimation.asStateFlow()

    /**
     * Copies the current values out of the app's settings into these flows.
     *
     * Called once per settings emission, so a change made on the settings
     * screen is visible to the glass surfaces on the very next frame.
     */
    fun update(
        liquidGlass: Boolean = _liquidGlassEnabled.value,
        glassPerformance: Boolean = _glassPerformance.value,
        reduceDynamicBlur: Boolean = _reduceDynamicBlur.value,
        reduceAnimation: Boolean = _reduceAnimation.value,
    ) {
        _liquidGlassEnabled.value = liquidGlass
        _glassPerformance.value = glassPerformance
        _reduceDynamicBlur.value = reduceDynamicBlur
        _reduceAnimation.value = reduceAnimation
    }
}

/**
 * The settings the current composition is running under.
 *
 * Read through [LocalAppSettings] rather than the global object directly, so a
 * preview or a test can put different values in scope.
 */
val LocalAppSettings = staticCompositionLocalOf { AppSettings }
