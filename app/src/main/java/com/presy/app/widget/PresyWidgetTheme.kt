package com.presy.app.widget

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.presy.app.R
import com.presy.app.data.WidgetThemeStyle

object PresyWidgetColors {
    val SpiderRed = Color(0xFFE62429)
    val SpiderRedBright = Color(0xFFFF2E38)
    val SpiderBlue = Color(0xFF1D4ED8)
    val SpiderBlueBright = Color(0xFF3B82F6)
    val ComicGold = Color(0xFFFACC15)

    val DarkSurface = Color(0xFF182034)
    val DarkButton = Color(0xFF232D47)
    val LightButton = Color(0xFFE7DFD1)
    val MinimalButton = Color(0xFF23293A)

    val CreamPaper = Color(0xFFFBF7F0)
    val CreamElevated = Color(0xFFF2ECE0)
    val LightPaperBox = Color(0xFFFFFFFF)
    val MinimalPaperBox = Color(0xFF181E2E)
    val InkBlack = Color(0xFF111319)
    val MutedTextLight = Color(0xFF5A6272)
    val MutedTextDark = Color(0xFFA7B1C4)

    val WhiteText: GlanceColorProvider = ColorProvider(day = Color.White, night = Color.White)
    val DarkSuitText: GlanceColorProvider = ColorProvider(day = Color(0xFFF6F8FC), night = Color(0xFFF6F8FC))
    val DarkSuitMuted: GlanceColorProvider = ColorProvider(day = MutedTextDark, night = MutedTextDark)
    val LightInkText: GlanceColorProvider = ColorProvider(day = InkBlack, night = InkBlack)
    val LightMutedText: GlanceColorProvider = ColorProvider(day = MutedTextLight, night = MutedTextLight)
    val RedText: GlanceColorProvider = ColorProvider(day = SpiderRed, night = SpiderRedBright)
    val BlueText: GlanceColorProvider = ColorProvider(day = SpiderBlue, night = SpiderBlueBright)
    val GoldText: GlanceColorProvider = ColorProvider(day = Color(0xFFD97706), night = ComicGold)
    val GoldIconTint: GlanceColorProvider = ColorProvider(day = ComicGold, night = ComicGold)
    val DarkGoldIconTint: GlanceColorProvider = ColorProvider(day = Color(0xFFB45309), night = Color(0xFFB45309))
}

data class WidgetVisualSpec(
    val style: WidgetThemeStyle,
    @param:DrawableRes val capsuleBgRes: Int,
    @param:DrawableRes val readerBgRes: Int,
    @param:DrawableRes val spiderHeroWatermarkRes: Int,
    val primaryText: GlanceColorProvider,
    val secondaryText: GlanceColorProvider,
    val iconTint: GlanceColorProvider,
    val mutedIconTint: GlanceColorProvider,
    val buttonBg: Color,
    val artHolderBg: Color,
    val readerPaperBg: Color,
    val readerPaperText: GlanceColorProvider,
    val showSpiderWebs: Boolean,
    val showSpiderBadge: Boolean,
    val accentSubtitle: GlanceColorProvider
)

fun resolveWidgetVisualSpec(styleName: String?): WidgetVisualSpec {
    val style = styleName?.let { runCatching { WidgetThemeStyle.valueOf(it) }.getOrNull() }
        ?: WidgetThemeStyle.DARK_SPIDER
    return when (style) {
        WidgetThemeStyle.DARK_SPIDER -> WidgetVisualSpec(
            style = style,
            capsuleBgRes = R.drawable.bg_spider_widget_capsule,
            readerBgRes = R.drawable.bg_spider_widget_reader,
            spiderHeroWatermarkRes = R.drawable.spider_widget_mask_art,
            primaryText = PresyWidgetColors.DarkSuitText,
            secondaryText = PresyWidgetColors.DarkSuitMuted,
            iconTint = PresyWidgetColors.WhiteText,
            mutedIconTint = PresyWidgetColors.DarkSuitMuted,
            buttonBg = PresyWidgetColors.DarkButton,
            artHolderBg = PresyWidgetColors.DarkSurface,
            readerPaperBg = PresyWidgetColors.CreamPaper,
            readerPaperText = PresyWidgetColors.LightInkText,
            showSpiderWebs = true,
            showSpiderBadge = true,
            accentSubtitle = PresyWidgetColors.GoldText
        )
        WidgetThemeStyle.LIGHT_COMIC -> WidgetVisualSpec(
            style = style,
            capsuleBgRes = R.drawable.bg_light_widget_capsule,
            readerBgRes = R.drawable.bg_light_widget_reader,
            spiderHeroWatermarkRes = R.drawable.spider_widget_mask_light,
            primaryText = PresyWidgetColors.LightInkText,
            secondaryText = PresyWidgetColors.LightMutedText,
            iconTint = PresyWidgetColors.LightInkText,
            mutedIconTint = PresyWidgetColors.LightMutedText,
            buttonBg = PresyWidgetColors.LightButton,
            artHolderBg = PresyWidgetColors.CreamElevated,
            readerPaperBg = PresyWidgetColors.LightPaperBox,
            readerPaperText = PresyWidgetColors.LightInkText,
            showSpiderWebs = true,
            showSpiderBadge = true,
            accentSubtitle = PresyWidgetColors.BlueText
        )
        WidgetThemeStyle.MINIMAL -> WidgetVisualSpec(
            style = style,
            capsuleBgRes = R.drawable.bg_minimal_widget_capsule,
            readerBgRes = R.drawable.bg_minimal_widget_reader,
            spiderHeroWatermarkRes = 0,
            primaryText = PresyWidgetColors.DarkSuitText,
            secondaryText = PresyWidgetColors.DarkSuitMuted,
            iconTint = PresyWidgetColors.WhiteText,
            mutedIconTint = PresyWidgetColors.DarkSuitMuted,
            buttonBg = PresyWidgetColors.MinimalButton,
            artHolderBg = PresyWidgetColors.MinimalPaperBox,
            readerPaperBg = PresyWidgetColors.MinimalPaperBox,
            readerPaperText = PresyWidgetColors.DarkSuitText,
            showSpiderWebs = false,
            showSpiderBadge = false,
            accentSubtitle = PresyWidgetColors.BlueText
        )
    }
}

data class CapsuleWidgetLayoutMode(
    val isUltraCompact: Boolean,
    val isNarrow: Boolean,
    val isTall: Boolean
)

fun resolveCapsuleWidgetLayout(widthDp: Float, heightDp: Float): CapsuleWidgetLayoutMode {
    return CapsuleWidgetLayoutMode(
        isUltraCompact = heightDp < 78f,
        isNarrow = widthDp < 220f,
        isTall = heightDp >= 145f
    )
}

data class ReaderWidgetLayoutMode(
    val isCompact: Boolean,
    val isWide: Boolean,
    val isTall: Boolean
)

fun resolveReaderWidgetLayout(widthDp: Float, heightDp: Float): ReaderWidgetLayoutMode {
    return ReaderWidgetLayoutMode(
        isCompact = widthDp < 220f || heightDp < 150f,
        isWide = widthDp >= 290f,
        isTall = heightDp >= 210f
    )
}
