package id.campusmart.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CsColorScheme = lightColorScheme(
    primary = CsColors.Subuh,
    onPrimary = Color.White,
    primaryContainer = CsColors.Terang,
    onPrimaryContainer = CsColors.Tinta,
    secondary = CsColors.Fajar,
    onSecondary = Color.White,
    background = CsColors.Kertas,
    onBackground = CsColors.Tinta,
    surface = CsColors.Permukaan,
    onSurface = CsColors.Tinta,
    surfaceVariant = CsColors.Kertas,
    onSurfaceVariant = CsColors.Tinta2,
    outline = CsColors.Garis,
    error = CsColors.Telat,
    onError = Color.White,
    errorContainer = CsColors.TelatBg,
    onErrorContainer = CsColors.Telat,
)

@Composable
fun CsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CsColorScheme,
        typography = CsTypography,
        shapes = CsShapes,
        content = content,
    )
}
