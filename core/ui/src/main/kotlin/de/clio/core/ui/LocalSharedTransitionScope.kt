@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package de.clio.core.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.clio.core.data.BookId

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalAppReady = staticCompositionLocalOf<() -> Unit> { {} }

fun sharedCoverKey(bookId: BookId): String = "book-cover-${bookId.value}"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCoverElementModifier(
  @Suppress("UNUSED_PARAMETER")
  bookId: BookId,
  @Suppress("UNUSED_PARAMETER")
  cornerRadius: Dp = 20.dp,
): Modifier = this
