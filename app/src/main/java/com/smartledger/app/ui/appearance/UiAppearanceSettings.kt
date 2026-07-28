package com.smartledger.app.ui.appearance

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 流光玻璃外观的持久化配置。
 *
 * @author liujunjie
 */
data class UiAppearance(
    val backgroundImageUri: String? = null,
    val backgroundImageOpacity: Float = 0.42f
)

/** Stores visual preferences that must survive process restarts. */
@Singleton
class UiAppearanceSettings @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _appearance = MutableStateFlow(readAppearance())
    val appearance: StateFlow<UiAppearance> = _appearance.asStateFlow()

    fun setBackgroundImage(uri: String?) {
        if (uri == null) backgroundImageFile.delete()
        preferences.edit().putString(KEY_BACKGROUND_IMAGE_URI, uri).apply()
        _appearance.value = _appearance.value.copy(backgroundImageUri = uri)
    }

    /** Copies the selected photo into app storage so photo and file pickers survive app restarts. */
    fun importBackgroundImage(sourceUri: Uri) {
        val tempFile = File(context.filesDir, "background-image.tmp")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("无法读取所选图片")
        if (!tempFile.renameTo(backgroundImageFile)) {
            tempFile.copyTo(backgroundImageFile, overwrite = true)
            tempFile.delete()
        }
        val savedUri = Uri.fromFile(backgroundImageFile).toString()
        preferences.edit().putString(KEY_BACKGROUND_IMAGE_URI, savedUri).apply()
        _appearance.value = _appearance.value.copy(backgroundImageUri = savedUri)
    }

    fun setBackgroundImageOpacity(opacity: Float) {
        val normalized = opacity.coerceIn(MIN_IMAGE_OPACITY, MAX_IMAGE_OPACITY)
        preferences.edit().putFloat(KEY_BACKGROUND_IMAGE_OPACITY, normalized).apply()
        _appearance.value = _appearance.value.copy(backgroundImageOpacity = normalized)
    }

    private fun readAppearance(): UiAppearance = UiAppearance(
        backgroundImageUri = preferences.getString(KEY_BACKGROUND_IMAGE_URI, null),
        backgroundImageOpacity = preferences
            .getFloat(KEY_BACKGROUND_IMAGE_OPACITY, DEFAULT_IMAGE_OPACITY)
            .coerceIn(MIN_IMAGE_OPACITY, MAX_IMAGE_OPACITY)
    )

    private companion object {
        const val PREFERENCES_NAME = "ui_appearance"
        const val KEY_BACKGROUND_IMAGE_URI = "background_image_uri"
        const val KEY_BACKGROUND_IMAGE_OPACITY = "background_image_opacity"
        const val DEFAULT_IMAGE_OPACITY = 0.42f
        const val MIN_IMAGE_OPACITY = 0.12f
        const val MAX_IMAGE_OPACITY = 0.78f
    }

    private val backgroundImageFile: File
        get() = File(context.filesDir, "background-image")
}
