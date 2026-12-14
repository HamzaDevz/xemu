package com.izzy2lost.x1box

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.util.Locale

object PerGameSettingsManager {
  private const val APP_PREFS_NAME = "x1box_prefs"
  private const val STORE_PREFS_NAME = "x1box_per_game_settings"
  private const val STORE_KEY_PREFIX = "game_override:"
  private const val RUNTIME_KEY_PREFIX = "runtime_override_"

  val overridablePreferenceKeys = listOf(
    HakuxLaunch.PREF_CORE,
    "setting_gpu_driver",
    "setting_renderer",
    "setting_filtering",
    "setting_vsync",
    "setting_surface_scale",
    "setting_display_mode",
    OrientationPreferences.PREF_GAME_ORIENTATION,
    "setting_system_memory_mib",
    "setting_tcg_thread",
    "setting_use_dsp",
    "setting_use_dsp_jit",
    "setting_hrtf",
    "setting_cache_shaders",
    "setting_hard_fpu",
    "setting_skip_boot_anim",
    "setting_audio_driver",
    "setting_network_enable",
    // System Link per game: XIII joins xemu's public relay while the rest keep the global mode.
    SystemLink.PREF_MODE,
    SystemLink.PREF_HOST,
    "draw_reorder",
    "draw_merge_v2",
    "async_compile",
  )

  fun hasOverrides(context: Context, relativePath: String): Boolean {
    val prefs = storePreferences(context)
    val gameId = gameId(relativePath)
    return overridablePreferenceKeys.any { key ->
      prefs.contains(storageKey(gameId, key))
    }
  }

  fun loadOverrides(context: Context, relativePath: String): Map<String, String> {
    val prefs = storePreferences(context)
    val gameId = gameId(relativePath)
    return buildMap {
      for (key in overridablePreferenceKeys) {
        prefs.getString(storageKey(gameId, key), null)
          ?.takeIf { value -> value.isNotEmpty() }
          ?.let { value -> put(key, value) }
      }
    }
  }

  fun saveOverrides(
    context: Context,
    relativePath: String,
    overrides: Map<String, String?>,
  ) {
    val prefs = storePreferences(context)
    val gameId = gameId(relativePath)
    val editor = prefs.edit()
    for (key in overridablePreferenceKeys) {
      // A key the caller doesn't hold (the per-game screen has no System Link field) is kept.
      if (key !in overrides) continue
      val value = overrides[key]
      if (value.isNullOrEmpty()) {
        editor.remove(storageKey(gameId, key))
      } else {
        editor.putString(storageKey(gameId, key), value)
      }
    }
    editor.apply()
  }

  fun clearOverrides(context: Context, relativePath: String) {
    val prefs = storePreferences(context)
    val gameId = gameId(relativePath)
    val editor = prefs.edit()
    for (key in overridablePreferenceKeys) {
      editor.remove(storageKey(gameId, key))
    }
    editor.apply()
  }

  fun applyRuntimeOverridesToEditor(
    context: Context,
    editor: SharedPreferences.Editor,
    relativePath: String?,
  ) {
    val overrides = relativePath
      ?.takeIf { path -> path.isNotBlank() }
      ?.let { path -> builtInOverrides(path) + loadOverrides(context, path) }
      .orEmpty()

    for (key in overridablePreferenceKeys) {
      val runtimeKey = runtimeKey(key)
      val value = overrides[key]
      if (value.isNullOrEmpty()) {
        editor.remove(runtimeKey)
      } else {
        editor.putString(runtimeKey, value)
      }
    }
  }

  fun getRuntimeOverride(context: Context, key: String): String? {
    return appPreferences(context).getString(runtimeKey(key), null)
      ?.takeIf { value -> value.isNotEmpty() }
  }

  fun runtimeKey(key: String): String = RUNTIME_KEY_PREFIX + key

  /** xemu's public System Link relay, the one the Windows installer of tools/odin3 sets for XIII too. */
  const val XIII_RELAY = "de-1.lan.xemu.app:9938"
  private val xiiiName = Regex("""(^|[^a-z])xiii([^a-z]|$)""", RegexOption.IGNORE_CASE)

  /** A disc of XIII, by its file name. */
  fun isXiii(path: String): Boolean = xiiiName.containsMatchIn(path.substringAfterLast('/'))

  /**
   * Settings a game gets without anyone setting them, under the player's own: XIII plays online with the
   * family's Windows PCs and Odin 3 through the relay from its first launch, the rest keep the global mode.
   */
  private fun builtInOverrides(relativePath: String): Map<String, String> {
    if (!isXiii(relativePath)) return emptyMap()
    return mapOf(SystemLink.PREF_MODE to SystemLink.MODE_JOIN, SystemLink.PREF_HOST to XIII_RELAY)
  }

  private fun gameId(relativePath: String): String {
    val normalized = relativePath.trim().lowercase(Locale.ROOT)
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest(normalized.toByteArray(Charsets.UTF_8))
    return bytes.joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }
  }

  private fun storageKey(gameId: String, key: String): String =
    STORE_KEY_PREFIX + gameId + ":" + key

  private fun appPreferences(context: Context): SharedPreferences {
    return context.applicationContext.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
  }

  private fun storePreferences(context: Context): SharedPreferences {
    return context.applicationContext.getSharedPreferences(STORE_PREFS_NAME, Context.MODE_PRIVATE)
  }
}
