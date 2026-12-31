package de.clio.features.widget

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WidgetPlayButtonRenderTest {

  @Test
  fun `renderWidgetPlayButtonBitmap draws distinct pause bars when playing and triangle when paused`() {
    val size = 96
    val iconSize = 48
    val bgColor = Color.rgb(33, 48, 38)
    val fgColor = Color.rgb(245, 250, 246)

    val pausedBitmap = renderWidgetPlayButtonBitmap(
      buttonSizePx = size,
      iconSizePx = iconSize,
      isPlaying = false,
      bgColor = bgColor,
      fgColor = fgColor,
      opticalOffsetX = 2f,
    )
    val playingBitmap = renderWidgetPlayButtonBitmap(
      buttonSizePx = size,
      iconSizePx = iconSize,
      isPlaying = true,
      bgColor = bgColor,
      fgColor = fgColor,
      opticalOffsetX = 0f,
    )

    val center = size / 2
    // Play triangle fills the exact center; pause bars leave a clear center gap filled with bgColor.
    assertEquals(fgColor, pausedBitmap.getPixel(center, center))
    assertEquals(bgColor, playingBitmap.getPixel(center, center))
    // Both left and right pause bars are painted with fgColor.
    assertEquals(fgColor, playingBitmap.getPixel(center - 7, center))
    assertEquals(fgColor, playingBitmap.getPixel(center + 7, center))
    assertNotEquals(pausedBitmap.getPixel(center, center), playingBitmap.getPixel(center, center))
  }
}
