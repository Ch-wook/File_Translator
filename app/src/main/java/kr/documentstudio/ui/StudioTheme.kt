package kr.documentstudio.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private fun activity(context: Context): Activity?=when(context){is Activity->context;is ContextWrapper->activity(context.baseContext);else->null}

private val StudioTypography=Typography(
    headlineSmall=TextStyle(fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.Bold,letterSpacing=(-0.4).sp),
    titleLarge=TextStyle(fontSize=22.sp,lineHeight=28.sp,fontWeight=FontWeight.Bold,letterSpacing=(-0.35).sp),
    titleMedium=TextStyle(fontSize=17.sp,lineHeight=22.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-0.25).sp),
    titleSmall=TextStyle(fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-0.15).sp),
    bodyLarge=TextStyle(fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight.Normal,letterSpacing=(-0.1).sp),
    bodyMedium=TextStyle(fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Normal,letterSpacing=(-0.05).sp),
    bodySmall=TextStyle(fontSize=12.5.sp,lineHeight=17.sp,fontWeight=FontWeight.Normal,letterSpacing=0.sp),
    labelLarge=TextStyle(fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-0.1).sp),
    labelMedium=TextStyle(fontSize=12.5.sp,lineHeight=16.sp,fontWeight=FontWeight.Medium,letterSpacing=0.sp),
    labelSmall=TextStyle(fontSize=11.sp,lineHeight=14.sp,fontWeight=FontWeight.Medium,letterSpacing=0.1.sp)
)

/** The shared native chrome follows the OS; document paper and saved formatting are untouched. */
@Composable
fun StudioTheme(accent: Color=Color(0xFF007AFF),content: @Composable ()->Unit) {
    val dark=isSystemInDarkTheme()
    val view=LocalView.current
    val primaryDark=lerp(accent,Color.White,.24f)
    val scheme=if(dark)darkColorScheme(
        primary=primaryDark,
        onPrimary=Color.White,
        primaryContainer=accent.copy(alpha=.24f),
        onPrimaryContainer=lerp(accent,Color.White,.58f),
        secondary=Color(0xFFAEAEB2),
        onSecondary=Color(0xFF1C1C1E),
        secondaryContainer=Color(0xFF2C2C2E),
        onSecondaryContainer=Color(0xFFF2F2F7),
        background=Color(0xFF0E1014),
        onBackground=Color(0xFFF2F2F7),
        surface=Color(0xFF1C1C1E),
        onSurface=Color(0xFFF2F2F7),
        surfaceVariant=Color(0xFF2C2C2E),
        onSurfaceVariant=Color(0xFF98989D),
        surfaceContainerLowest=Color(0xFF141518),
        surfaceContainerLow=Color(0xFF1C1C1E),
        surfaceContainer=Color(0xFF242529),
        surfaceContainerHigh=Color(0xFF2C2C2E),
        surfaceContainerHighest=Color(0xFF3A3A3C),
        outline=Color(0xFF48484A),
        outlineVariant=Color(0xFF38383A),
        error=Color(0xFFFF453A),
        onError=Color.White
    ) else lightColorScheme(
        primary=accent,
        onPrimary=Color.White,
        primaryContainer=accent.copy(alpha=.12f),
        onPrimaryContainer=accent,
        secondary=Color(0xFF636366),
        onSecondary=Color.White,
        secondaryContainer=Color(0xFFE5E5EA),
        onSecondaryContainer=Color(0xFF1C1C1E),
        background=Color(0xFFF2F2F7),
        onBackground=Color(0xFF1C1C1E),
        surface=Color.White,
        onSurface=Color(0xFF1C1C1E),
        surfaceVariant=Color(0xFFEFEFF4),
        onSurfaceVariant=Color(0xFF6C6C70),
        surfaceContainerLowest=Color.White,
        surfaceContainerLow=Color(0xFFF7F7FA),
        surfaceContainer=Color(0xFFECECF1),
        surfaceContainerHigh=Color(0xFFE5E5EA),
        surfaceContainerHighest=Color(0xFFDCDCE2),
        outline=Color(0xFFC7C7CC),
        outlineVariant=Color(0xFFD8D8DE),
        error=Color(0xFFFF3B30),
        onError=Color.White
    )
    SideEffect {activity(view.context)?.window?.let {window->
        WindowCompat.getInsetsController(window,view).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}
    }}
    MaterialTheme(colorScheme=scheme,typography=StudioTypography,content=content)
}
