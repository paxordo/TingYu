package de.clio.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 进程级封面取色缓存（LRU 上限 64 条），确保「在听 / 悬浮条」预热后打开播放页第 1 帧直接命中，无闪烁无延迟。
 */
object CoverAtmosphereCache {
  private const val MAX_ENTRIES = 64
  private val map = object : LinkedHashMap<String, List<Color>>(MAX_ENTRIES, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Color>>?): Boolean {
      return size > MAX_ENTRIES
    }
  }

  @Synchronized
  fun get(coverUrl: String?): List<Color>? {
    if (coverUrl.isNullOrBlank()) return null
    return map[coverUrl]
  }

  @Synchronized
  fun put(
    coverUrl: String,
    colors: List<Color>,
  ) {
    if (coverUrl.isBlank() || colors.isEmpty()) return
    map[coverUrl] = colors
  }
}

/**
 * 提取书籍封面主氛围色列表（优先同步读取内存缓存，未命中时复用 Coil 全局单例缓存并在后台线程算色）。
 */
@Composable
fun rememberCoverAtmosphereColors(
  coverUrl: String?,
  enabled: Boolean = true,
): List<Color> {
  val context = LocalContext.current
  var colors by remember(coverUrl, enabled) {
    mutableStateOf(if (enabled) CoverAtmosphereCache.get(coverUrl).orEmpty() else emptyList())
  }

  LaunchedEffect(coverUrl, enabled) {
    if (!enabled || coverUrl.isNullOrBlank()) {
      colors = emptyList()
      return@LaunchedEffect
    }
    CoverAtmosphereCache.get(coverUrl)?.let { cached ->
      colors = cached
      return@LaunchedEffect
    }
    try {
      val request = ImageRequest.Builder(context)
        .data(coverUrl)
        .size(144, 144)
        .allowHardware(false)
        .build()
      val result = context.imageLoader.execute(request)
      val bitmap = result.drawable?.toBitmap() ?: return@LaunchedEffect
      val extracted = withContext(Dispatchers.Default) {
        val palette = Palette.from(bitmap).generate()
        listOfNotNull(
          palette.mutedSwatch,
          palette.darkMutedSwatch,
          palette.vibrantSwatch,
          palette.lightMutedSwatch,
        )
          .sortedByDescending { it.population }
          .map { Color(it.rgb) }
          .distinct()
      }
      if (extracted.isNotEmpty()) {
        CoverAtmosphereCache.put(coverUrl, extracted)
        colors = extracted
      }
    } catch (_: Exception) {
      // Keep empty fallback quietly if cover fails to decode
    }
  }

  return colors
}

/**
 * 从书籍封面提取低饱和主氛围色，供「在听」氛围展台光晕与毛玻璃悬浮播放条微光复用。
 */
@Composable
fun rememberCoverAtmosphereColor(
  coverUrl: String?,
  fallback: Color,
): Color {
  val colors = rememberCoverAtmosphereColors(coverUrl = coverUrl, enabled = true)
  return colors.firstOrNull() ?: fallback
}
