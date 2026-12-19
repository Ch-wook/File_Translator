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
import androidx.core.view.WindowCompat

private fun activity(context: Context): Activity?=when(context){is Activity->context;is ContextWrapper->activity(context.baseContext);else->null}

/** The shared native chrome follows the OS; document paper and saved formatting are untouched. */
@Composable
fun StudioTheme(accent: Color=Color(0xFF007AFF),content: @Composable ()->Unit) {
    val dark=isSystemInDarkTheme()
    val view=LocalView.current
    val scheme=if(dark)darkColorScheme(
        primary=lerp(accent,Color.White,.42f),
        secondary=Color(0xFFAEAEB2),
        background=Color(0xFF0E1014),
        surface=Color(0xFF1C1C1E),
        surfaceContainerLowest=Color(0xFF141518),
        surfaceContainerLow=Color(0xFF1C1C1E),
        surfaceContainer=Color(0xFF242529),
        surfaceContainerHigh=Color(0xFF2C2C2E),
        surfaceContainerHighest=Color(0xFF3A3A3C),
        outlineVariant=Color(0xFF38383A)
    ) else lightColorScheme(
        primary=accent,
        secondary=Color(0xFF636366),
        background=Color(0xFFF2F2F7),
        surface=Color.White,
        surfaceContainerLowest=Color.White,
        surfaceContainerLow=Color(0xFFF7F7FA),
        surfaceContainer=Color(0xFFECECF1),
        surfaceContainerHigh=Color(0xFFE5E5EA),
        surfaceContainerHighest=Color(0xFFDCDCE2),
        outlineVariant=Color(0xFFD1D1D6)
    )
    SideEffect {activity(view.context)?.window?.let {window->
        WindowCompat.getInsetsController(window,view).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}
    }}
    MaterialTheme(colorScheme=scheme,content=content)
}
