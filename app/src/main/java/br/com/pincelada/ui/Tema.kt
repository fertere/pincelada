package br.com.pincelada.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Cores {
    val Rose = Color(0xFFB05A6E)
    val RoseEscuro = Color(0xFF8E4457)
    val RoseClaro = Color(0xFFF6E6EA)
    val Nude = Color(0xFFE8D5CC)
    val NudeClaro = Color(0xFFF3E8E2)
    val Fundo = Color(0xFFFBF7F5)
    val Texto = Color(0xFF2E2A2B)
    val TextoSuave = Color(0xFF6E6567)
    val Verde = Color(0xFF3F7D52)
    val VerdeClaro = Color(0xFFE2F0E5)
    val Vermelho = Color(0xFFB0453A)
    val VermelhoClaro = Color(0xFFF7E0DC)
    val Cinza = Color(0xFF6F6869)
    val CinzaClaro = Color(0xFFEDE8E6)
    val Amarelo = Color(0xFF9A6B12)
    val AmareloClaro = Color(0xFFFFF3DC)
    val Branco = Color.White
}

private val esquema = lightColorScheme(
    primary = Cores.Rose,
    onPrimary = Cores.Branco,
    primaryContainer = Cores.RoseClaro,
    onPrimaryContainer = Cores.RoseEscuro,
    secondary = Cores.RoseEscuro,
    onSecondary = Cores.Branco,
    secondaryContainer = Cores.RoseClaro,
    onSecondaryContainer = Cores.RoseEscuro,
    background = Cores.Fundo,
    onBackground = Cores.Texto,
    surface = Cores.Fundo,
    onSurface = Cores.Texto,
    surfaceVariant = Cores.NudeClaro,
    onSurfaceVariant = Cores.TextoSuave,
    surfaceContainer = Cores.NudeClaro,
    surfaceContainerHigh = Cores.Branco,
    surfaceContainerHighest = Cores.Branco,
    surfaceContainerLow = Cores.Fundo,
    outline = Cores.Nude,
    error = Cores.Vermelho,
)

// Letras grandes para leitura fácil.
private val tipografia = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleSmall = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 19.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    labelMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    labelSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp),
)

@Composable
fun PinceladaTema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = esquema, typography = tipografia, content = content)
}
