package id.campusmart.app

import android.os.Bundle
import androidx.activity.ComponentActivity

/**
 * Layar ringan yang dibuka dari notifikasi uji berjalan. Tampilan utama tetap
 * MorningTrialScreen; activity ini hanya memastikan aplikasi terbuka di layar uji.
 */
class TrialTimerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            android.content.Intent(this, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
        finish()
    }
}
