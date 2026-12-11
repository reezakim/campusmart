package id.campusmart.app.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsPrimaryButton

private data class BrandGuide(val brand: String, val steps: String)

private val guides = listOf(
    BrandGuide(
        "Xiaomi / Redmi / POCO",
        "Buka Pengaturan → Aplikasi → CampuSmart → Autostart: aktifkan. Lalu Battery saver → No restrictions.",
    ),
    BrandGuide(
        "Oppo / Realme / Vivo",
        "Buka Pengaturan → Battery → App battery management → CampuSmart → izinkan aktivitas latar belakang dan auto-launch.",
    ),
    BrandGuide(
        "Samsung",
        "Buka Pengaturan → Battery → Background usage limits → Sleeping apps. Keluarkan CampuSmart dari daftar.",
    ),
    BrandGuide(
        "Huawei / Honor",
        "Buka Pengaturan → Battery → App launch → CampuSmart → kelola secara manual, aktifkan semuanya.",
    ),
)

@Composable
fun AlarmHelpScreen() {
    val context = LocalContext.current
    Scaffold(containerColor = CsColors.Kertas) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = CsSpacing.screen,
                end = CsSpacing.screen,
                top = CsSpacing.l,
                bottom = CsSpacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(CsSpacing.m),
        ) {
            item { Text("Alarm tidak bunyi?", style = CsType.title, color = CsColors.Tinta) }
            item {
                Text(
                    "Beberapa merek HP mematikan aktivitas latar belakang secara agresif. Ikuti panduan merek HP-mu supaya alarm tetap bunyi.",
                    style = CsType.body,
                    color = CsColors.Tinta2,
                )
            }
            guides.forEach { guide ->
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CsShape.card)
                            .background(Color.White)
                            .border(1.dp, CsColors.Garis, CsShape.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(guide.brand, style = CsType.bodyStrong, color = CsColors.Tinta)
                        Text(guide.steps, style = CsType.body, color = CsColors.Tinta2)
                    }
                }
            }
            item {
                CsPrimaryButton(
                    "Buka pengaturan baterai",
                    onClick = { openBatterySettings(context) },
                )
            }
            item {
                Text(
                    "Kalau tetap tidak bunyi, pastikan izin notifikasi dan alarm tepat sudah diberikan di pengaturan aplikasi.",
                    style = CsType.caption,
                    color = CsColors.Tinta2,
                )
            }
        }
    }
}

private fun openBatterySettings(context: Context) {
    runCatching {
        val intent = if (Build.VERSION.SDK_INT >= 23) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun AlarmHelpPreview() {
    CsTheme { AlarmHelpScreen() }
}
