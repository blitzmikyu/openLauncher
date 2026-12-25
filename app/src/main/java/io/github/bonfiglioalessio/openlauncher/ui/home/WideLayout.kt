package io.github.bonfiglioalessio.openlauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.math.min

@Immutable
internal data class WideLayoutInfo(
    val isLargeScreen: Boolean,
    val widthDp: Int,
    val heightDp: Int,
    val twoColumnActive: Boolean,
    val contentWidthDp: Int,
    val iconScale: Float,
    /** Scale for the edge alphabet rail's hit zone and letters on wide screens. */
    val railScale: Float,
    val wideSidePaddingDp: Int,
    val showsWideSettings: Boolean,
)

internal const val LARGE_SCREEN_SW_DP = 600
internal const val TWO_COLUMN_MIN_WIDTH_DP = 600
internal const val TWO_COLUMN_MAX_CONTENT_DP = 720
internal const val SINGLE_COLUMN_MAX_CONTENT_DP = 520
internal const val WIDE_SIDE_MARGIN_DP = 32
internal const val ICON_SCALE_MIN_HEIGHT_DP = 780f
internal const val ICON_SCALE_MAX = 1.3f

internal fun computeWideLayout(
    widthDp: Int,
    heightDp: Int,
    smallestWidthDp: Int,
    allowHomeRotation: Boolean,
    twoColumnLayout: Boolean,
): WideLayoutInfo {
    val isLarge = smallestWidthDp >= LARGE_SCREEN_SW_DP
    val twoCol = twoColumnLayout && widthDp >= TWO_COLUMN_MIN_WIDTH_DP && (isLarge || allowHomeRotation)
    val wide = isLarge || twoCol || (allowHomeRotation && widthDp >= TWO_COLUMN_MIN_WIDTH_DP)
    val contentWidth = when {
        twoCol -> min(widthDp - 2 * WIDE_SIDE_MARGIN_DP, TWO_COLUMN_MAX_CONTENT_DP)
        wide -> min(widthDp - 2 * WIDE_SIDE_MARGIN_DP, SINGLE_COLUMN_MAX_CONTENT_DP)
        else -> widthDp
    }.coerceAtLeast(0)
    val sidePad = if (wide) ((widthDp - contentWidth) / 2).coerceAtLeast(WIDE_SIDE_MARGIN_DP) else 0
    val iconScale = if (wide) (heightDp / ICON_SCALE_MIN_HEIGHT_DP).coerceIn(1f, ICON_SCALE_MAX) else 1f
    return WideLayoutInfo(
        isLargeScreen = isLarge,
        widthDp = widthDp,
        heightDp = heightDp,
        twoColumnActive = twoCol,
        contentWidthDp = contentWidth,
        iconScale = iconScale,
        railScale = if (wide) maxOf(1.3f, iconScale) else 1f,
        wideSidePaddingDp = sidePad,
        showsWideSettings = isLarge || widthDp >= LARGE_SCREEN_SW_DP,
    )
}

@Composable
internal fun rememberWideLayoutInfo(
    twoColumnLayout: Boolean,
    allowHomeRotation: Boolean,
): WideLayoutInfo {
    val config = LocalConfiguration.current
    return remember(
        config.screenWidthDp,
        config.screenHeightDp,
        config.smallestScreenWidthDp,
        twoColumnLayout,
        allowHomeRotation,
    ) {
        computeWideLayout(
            widthDp = config.screenWidthDp,
            heightDp = config.screenHeightDp,
            smallestWidthDp = config.smallestScreenWidthDp,
            allowHomeRotation = allowHomeRotation,
            twoColumnLayout = twoColumnLayout,
        )
    }
}
