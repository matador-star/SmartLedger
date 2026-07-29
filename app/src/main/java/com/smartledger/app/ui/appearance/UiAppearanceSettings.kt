package com.smartledger.app.ui.appearance

import android.content.Context
import android.net.Uri
import com.smartledger.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 可随应用打包并离线使用的背景主题。
 *
 * @author liujunjie
 */
enum class BuiltInBackground(
    val id: String,
    val displayName: String,
    val drawableResId: Int
) {
    AURORA_MIST("aurora_mist", "极光薄雾", R.drawable.bg_aurora_mist),
    OCEAN_GLASS("ocean_glass", "海盐玻璃", R.drawable.bg_ocean_glass),
    SUNSET_DUNE("sunset_dune", "落日沙丘", R.drawable.bg_sunset_dune),
    NOCTURNE_BLOOM("nocturne_bloom", "夜幕花影", R.drawable.bg_nocturne_bloom);

    companion object {
        val default: BuiltInBackground = AURORA_MIST

        fun fromId(id: String?): BuiltInBackground? = entries.firstOrNull { it.id == id }
    }
}

/**
 * 流光玻璃外观的持久化配置。
 *
 * @author liujunjie
 */
data class UiAppearance(
    val backgroundImageUri: String? = null,
    val builtInBackgroundId: String? = BuiltInBackground.default.id,
    val backgroundImageOpacity: Float = 0.42f
)

/**
 * Stores visual preferences that must survive process restarts.
 *
 * @author liujunjie
 */
@Singleton
class UiAppearanceSettings @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _appearance = MutableStateFlow(readAppearance())
    val appearance: StateFlow<UiAppearance> = _appearance.asStateFlow()

    fun setBackgroundImage(uri: String?) {
        if (uri == null) backgroundImageFile.delete()
        preferences.edit()
            .putString(KEY_BACKGROUND_IMAGE_URI, uri)
            .putString(KEY_BUILT_IN_BACKGROUND, NO_BUILT_IN_BACKGROUND)
            .apply()
        _appearance.value = _appearance.value.copy(
            backgroundImageUri = uri,
            builtInBackgroundId = null
        )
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
        preferences.edit()
            .putString(KEY_BACKGROUND_IMAGE_URI, savedUri)
            .putString(KEY_BUILT_IN_BACKGROUND, NO_BUILT_IN_BACKGROUND)
            .apply()
        _appearance.value = _appearance.value.copy(
            backgroundImageUri = savedUri,
            builtInBackgroundId = null
        )
    }

    /** Switches to one of the offline backgrounds while keeping custom-image import available. */
    fun setBuiltInBackground(backgroundId: String?) {
        val background = backgroundId?.let(BuiltInBackground::fromId)
        require(backgroundId == null || background != null) { "未知内置背景：$backgroundId" }
        preferences.edit()
            .remove(KEY_BACKGROUND_IMAGE_URI)
            .putString(KEY_BUILT_IN_BACKGROUND, background?.id ?: NO_BUILT_IN_BACKGROUND)
            .apply()
        _appearance.value = _appearance.value.copy(
            backgroundImageUri = null,
            builtInBackgroundId = background?.id
        )
    }

    fun setBackgroundImageOpacity(opacity: Float) {
        val normalized = opacity.coerceIn(MIN_IMAGE_OPACITY, MAX_IMAGE_OPACITY)
        preferences.edit().putFloat(KEY_BACKGROUND_IMAGE_OPACITY, normalized).apply()
        _appearance.value = _appearance.value.copy(backgroundImageOpacity = normalized)
    }

    private fun readAppearance(): UiAppearance {
        val imageUri = preferences.getString(KEY_BACKGROUND_IMAGE_URI, null)
        val storedBuiltIn = if (preferences.contains(KEY_BUILT_IN_BACKGROUND)) {
            preferences.getString(KEY_BUILT_IN_BACKGROUND, NO_BUILT_IN_BACKGROUND)
        } else {
            BuiltInBackground.default.id
        }
        val builtInId = storedBuiltIn
            ?.takeUnless { it == NO_BUILT_IN_BACKGROUND }
            ?.let(BuiltInBackground::fromId)
            ?.id
        return UiAppearance(
            backgroundImageUri = imageUri,
            builtInBackgroundId = if (imageUri == null) builtInId else null,
            backgroundImageOpacity = preferences
                .getFloat(KEY_BACKGROUND_IMAGE_OPACITY, DEFAULT_IMAGE_OPACITY)
                .coerceIn(MIN_IMAGE_OPACITY, MAX_IMAGE_OPACITY)
        )
    }

    private companion object {
        const val PREFERENCES_NAME = "ui_appearance"
        const val KEY_BACKGROUND_IMAGE_URI = "background_image_uri"
        const val KEY_BUILT_IN_BACKGROUND = "built_in_background"
        const val KEY_BACKGROUND_IMAGE_OPACITY = "background_image_opacity"
        const val NO_BUILT_IN_BACKGROUND = "none"
        const val DEFAULT_IMAGE_OPACITY = 0.42f
        const val MIN_IMAGE_OPACITY = 0.12f
        const val MAX_IMAGE_OPACITY = 0.78f
    }

    private val backgroundImageFile: File
        get() = File(context.filesDir, "background-image")
}
