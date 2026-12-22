package com.patriziopezzilli.mypantry.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.core.ExpirationStatus

@Immutable
data class PantryColors(
    val primary: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val olive: Color,
    val mustard: Color,
    val background: Color,
    val secondaryBackground: Color,
    val cardBackground: Color,
    val expired: Color,
    val critical: Color,
    val warning: Color,
    val fresh: Color,
    val expiredText: Color,
    val criticalText: Color,
    val warningText: Color,
    val freshText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val destructive: Color,
    val chartSeries1: Color,
    val chartSeries2: Color,
    val chartSeries3: Color,
    val isDark: Boolean
) {
    val streak: Color get() = criticalText
    val accent: Color get() = primary
    val accentSoft: Color get() = primarySoft
    val bgPrimary: Color get() = background
    val bgSurface: Color get() = secondaryBackground
    val bgElevated: Color get() = cardBackground
    val border: Color get() = divider
    val textMuted: Color get() = textTertiary
    val expiring: Color get() = critical
    val expiringSoft: Color get() = critical.copy(alpha = 0.14f)
    val expiredSoft: Color get() = expired.copy(alpha = 0.14f)
    val freshSoft: Color get() = fresh.copy(alpha = 0.14f)

    fun colorFor(status: ExpirationStatus): Color = when (status) {
        ExpirationStatus.EXPIRED -> expired
        ExpirationStatus.CRITICAL -> critical
        ExpirationStatus.WARNING -> warning
        ExpirationStatus.FRESH -> fresh
    }

    fun textColorFor(status: ExpirationStatus): Color = when (status) {
        ExpirationStatus.EXPIRED -> expiredText
        ExpirationStatus.CRITICAL -> criticalText
        ExpirationStatus.WARNING -> warningText
        ExpirationStatus.FRESH -> freshText
    }
}

val LightPantryColors = PantryColors(
    primary = Color(0xFFB23A27),
    primarySoft = Color(0x1AB23A27),
    onPrimary = Color(0xFFFFF8EE),
    olive = Color(0xFF55602A),
    mustard = Color(0xFFB8860B),
    background = Color(0xFFF4EEE2),
    secondaryBackground = Color(0xFFEAE2D3),
    cardBackground = Color(0xFFFFFCF5),
    expired = Color(0xFFA3302A),
    critical = Color(0xFFDB6A2C),
    warning = Color(0xFFD9A521),
    fresh = Color(0xFF7D8C3E),
    expiredText = Color(0xFF8C231D),
    criticalText = Color(0xFF963C0F),
    warningText = Color(0xFF7A5600),
    freshText = Color(0xFF4A5521),
    textPrimary = Color(0xFF26211C),
    textSecondary = Color(0xFF5F564C),
    textTertiary = Color(0xFF73695D),
    divider = Color(0xFFD6CBB9),
    destructive = Color(0xFF9C2A22),
    chartSeries1 = Color(0xFF1F5FA8),
    chartSeries2 = Color(0xFFB23A27),
    chartSeries3 = Color(0xFFB8860B),
    isDark = false
)

val DarkPantryColors = PantryColors(
    primary = Color(0xFFE0634D),
    primarySoft = Color(0x2EE0634D),
    onPrimary = Color(0xFF1B1814),
    olive = Color(0xFFAEBE6A),
    mustard = Color(0xFFE3B53E),
    background = Color(0xFF1B1814),
    secondaryBackground = Color(0xFF2E2923),
    cardBackground = Color(0xFF26221D),
    expired = Color(0xFFDB675B),
    critical = Color(0xFFEA8550),
    warning = Color(0xFFDDB13F),
    fresh = Color(0xFF9DAE57),
    expiredText = Color(0xFFF29287),
    criticalText = Color(0xFFF5A878),
    warningText = Color(0xFFF0CC6B),
    freshText = Color(0xFFC2D07E),
    textPrimary = Color(0xFFF2EADC),
    textSecondary = Color(0xFFC9BEAE),
    textTertiary = Color(0xFFA69A88),
    divider = Color(0xFF423A31),
    destructive = Color(0xFFF29287),
    chartSeries1 = Color(0xFF4A86D6),
    chartSeries2 = Color(0xFFE0634D),
    chartSeries3 = Color(0xFFC99A2E),
    isDark = true
)

val LocalPantryColors = staticCompositionLocalOf { LightPantryColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object PantryTheme {
    val colors: PantryColors
        @Composable get() = LocalPantryColors.current

    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current

    object Typography {
        val largeTitle = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 40.sp
        )
        val title = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 28.sp
        )
        val title3 = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 25.sp
        )
        val headline = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = 22.sp
        )
        val body = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 22.sp
        )
        val subheadline = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        val caption = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
        val caption2 = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp
        )
        val label = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 1.4.sp
        )
        val stamp = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.8.sp
        )
        val aside = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Italic,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        val hero = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 40.sp
        )
        val heroScore = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 58.sp,
            lineHeight = 62.sp,
            fontFeatureSettings = "tnum"
        )
        val largeDisplay: TextStyle get() = largeTitle
        val heroDisplay: TextStyle get() = hero
        val sectionHeading: TextStyle get() = title
        val bodySemibold: TextStyle get() = body.copy(fontWeight = FontWeight.SemiBold)
        val labelCaps: TextStyle get() = label
        val kpiNumber: TextStyle get() = heroScore.copy(fontSize = 30.sp, lineHeight = 36.sp)
    }

    object Spacing {
        val xxs: Dp = 4.dp
        val xs: Dp = 8.dp
        val sm: Dp = 12.dp
        val md: Dp = 16.dp
        val lg: Dp = 24.dp
        val xl: Dp = 32.dp
        val xxl: Dp = 48.dp
    }

    object Radius {
        val small: Dp = 6.dp
        val medium: Dp = 10.dp
        val large: Dp = 14.dp
        val xl: Dp = 18.dp
        val full: Dp = 100.dp
        val card: Dp get() = large
        val chip: Dp get() = small
        val pill: Dp get() = full
    }

    object Animation {
        fun <T> quick() = tween<T>(durationMillis = 200)
        fun <T> standard() = tween<T>(durationMillis = 300)
        fun <T> smooth() = spring<T>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
        fun <T> bouncy() = spring<T>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
        fun <T> stamp() = spring<T>(dampingRatio = 0.55f, stiffness = 460f)
    }

    val minTapTarget: Dp = 44.dp
}

fun isReduceMotionEnabled(context: Context): Boolean {
    return try {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (_: Exception) {
        false
    }
}

@Composable
fun MyPantryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val pantryColors = if (darkTheme) DarkPantryColors else LightPantryColors
    val reduceMotion = isReduceMotionEnabled(context)

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = pantryColors.primary,
            onPrimary = pantryColors.onPrimary,
            secondary = pantryColors.olive,
            tertiary = pantryColors.mustard,
            background = pantryColors.background,
            surface = pantryColors.cardBackground,
            surfaceVariant = pantryColors.secondaryBackground,
            onBackground = pantryColors.textPrimary,
            onSurface = pantryColors.textPrimary,
            onSurfaceVariant = pantryColors.textSecondary,
            outline = pantryColors.divider,
            error = pantryColors.destructive
        )
    } else {
        lightColorScheme(
            primary = pantryColors.primary,
            onPrimary = pantryColors.onPrimary,
            secondary = pantryColors.olive,
            tertiary = pantryColors.mustard,
            background = pantryColors.background,
            surface = pantryColors.cardBackground,
            surfaceVariant = pantryColors.secondaryBackground,
            onBackground = pantryColors.textPrimary,
            onSurface = pantryColors.textPrimary,
            onSurfaceVariant = pantryColors.textSecondary,
            outline = pantryColors.divider,
            error = pantryColors.destructive
        )
    }

    val materialTypography = Typography(
        displayLarge = PantryTheme.Typography.largeTitle,
        headlineLarge = PantryTheme.Typography.largeTitle,
        headlineMedium = PantryTheme.Typography.title,
        headlineSmall = PantryTheme.Typography.title3,
        titleLarge = PantryTheme.Typography.title,
        titleMedium = PantryTheme.Typography.headline,
        bodyLarge = PantryTheme.Typography.body,
        bodyMedium = PantryTheme.Typography.subheadline,
        labelMedium = PantryTheme.Typography.caption,
        labelSmall = PantryTheme.Typography.caption2
    )

    CompositionLocalProvider(
        LocalPantryColors provides pantryColors,
        LocalReduceMotion provides reduceMotion
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = materialTypography,
            content = content
        )
    }
}
