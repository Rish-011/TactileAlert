package org.tactilealert.ui
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.*
import org.tactilealert.core.haptics.ThemeTokens
import org.tactilealert.data.Config
@Composable fun TactileTheme(config:Config,content:@Composable ()->Unit) {
 val dark=config.theme=="dark" || config.theme=="system" && isSystemInDarkTheme()
 val bg=Color(if(dark) ThemeTokens.BLACK else ThemeTokens.WHITE);val fg=Color(if(dark) ThemeTokens.WHITE else ThemeTokens.BLACK);val accent=Color(if(dark) ThemeTokens.YELLOW else ThemeTokens.BLACK)
 val scheme=lightColorScheme(primary=accent,onPrimary=bg,primaryContainer=bg,onPrimaryContainer=fg,secondary=accent,onSecondary=bg,secondaryContainer=bg,onSecondaryContainer=fg,tertiary=accent,onTertiary=bg,background=bg,onBackground=fg,surface=bg,onSurface=fg,surfaceVariant=bg,onSurfaceVariant=fg,outline=fg,error=accent,onError=bg,errorContainer=bg,onErrorContainer=fg,inverseSurface=fg,inverseOnSurface=bg,surfaceTint=bg)
 val view=LocalView.current
 SideEffect {
  (view.context as? android.app.Activity)?.window?.let { window ->
   WindowCompat.getInsetsController(window,view).apply {
    isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark
   }
   if(android.os.Build.VERSION.SDK_INT<35) {
    @Suppress("DEPRECATION")
    window.statusBarColor=bg.toArgb()
    @Suppress("DEPRECATION")
    window.navigationBarColor=bg.toArgb()
   }
  }
 }
 val density=LocalDensity.current
 CompositionLocalProvider(LocalDensity provides Density(density.density,density.fontScale*config.scale)) {
 MaterialTheme(colorScheme=scheme,typography=Typography(
 bodyLarge=androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp),
 bodyMedium=androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp),
 bodySmall=androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp),
 labelLarge=androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp),
 labelMedium=androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp),
 labelSmall=androidx.compose.ui.text.TextStyle(fontSize=20.sp,lineHeight=28.sp),
 titleSmall=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=36.sp),
 titleMedium=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=36.sp),
 titleLarge=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=36.sp),
 headlineSmall=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=36.sp),
 headlineMedium=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=36.sp),
 headlineLarge=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=36.sp)),content=content)
 }
}
