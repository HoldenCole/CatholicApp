package com.lampstandhq.introibo.ui.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import com.lampstandhq.introibo.data.search.DeepLinkTarget

/**
 * Opens an in-app link (a `<link>` in a text, a "See also" or "Referenced by"
 * row). Provided once by [IntroiboNavHost] with [DeepLinkRouter.open], so a
 * detail shown from inside a tab (a sheet or dialog that a screen hosts
 * itself, not a NavHost route) can follow its links too. A host that shows
 * the detail as an overlay dismisses it before calling this, or the new
 * destination would open underneath it. Mirrors iOS DeepLinkRouter.shared.
 */
val LocalLinkOpener = staticCompositionLocalOf<(DeepLinkTarget) -> Unit> { {} }
