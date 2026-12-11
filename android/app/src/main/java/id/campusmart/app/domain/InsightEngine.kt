package id.campusmart.app.domain

import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class Insight(val priority: Int, val text: String)

data class InsightInput(
    val classes: List<ClassSession>,
    val plans: List<DayPlan>,
    val activities: List<Pair<RoutineActivity, Estimate>>,
    val commute: Pair<CommuteOption, Estimate>?,
    val commuteTrialCount: Int,
    val exactAlarmGranted: Boolean,
    val totalPrepMinutes: Int,
    val today: LocalDate,
)

object InsightEngine {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("id-ID"))
    private val dayNames = mapOf(
        DayOfWeek.MONDAY to "Senin",
        DayOfWeek.TUESDAY to "Selasa",
        DayOfWeek.WEDNESDAY to "Rabu",
        DayOfWeek.THURSDAY to "Kamis",
        DayOfWeek.FRIDAY to "Jumat",
        DayOfWeek.SATURDAY to "Sabtu",
        DayOfWeek.SUNDAY to "Minggu",
    )

    fun generate(input: InsightInput): List<Insight> {
        val insights = mutableListOf<Insight>()

        if (!input.exactAlarmGranted) {
            insights += Insight(1, "Alarm bisa telat karena izin belum diberikan. Ketuk untuk mengizinkan.")
        }

        input.plans.firstOrNull { it.tooEarly }?.let { plan ->
            insights += Insight(
                2,
                "${dayNames[plan.date.dayOfWeek] ?: ""} kamu harus bangun ${plan.wakeAt.toLocalTime().format(timeFormat)}. " +
                    "Cek lagi durasi rutinitas atau perjalananmu.",
            )
        }

        input.activities.firstOrNull { (activity, estimate) ->
            estimate.source == EstimateSource.TRIAL_ACCURATE && abs(estimate.minutes - activity.manualMinutes) >= 5
        }?.let { (activity, estimate) ->
            val diff = abs(estimate.minutes - activity.manualMinutes)
            val comparison = if (estimate.minutes > activity.manualMinutes) "lebih lama" else "lebih cepat"
            insights += Insight(
                3,
                "${activity.label} kamu rata-rata ${estimate.minutes} menit, $diff menit $comparison dari perkiraan awal. Sudah kami pakai.",
            )
        }

        input.commute?.let { (option, estimate) ->
            if (option.mode == Mode.MANUAL && input.commuteTrialCount == 0) {
                insights += Insight(
                    4,
                    "Perjalanan belum pernah diuji. Tekan 'Saya berangkat' besok pagi supaya lebih akurat.",
                )
            }
            if (option.mode == Mode.TRIAL && estimate.trialCount in 1..2) {
                insights += Insight(
                    5,
                    "Perjalanan: ${estimate.trialCount} dari 3 uji. ${3 - estimate.trialCount} lagi sampai akurat.",
                )
            }
        }

        input.activities.firstOrNull { (activity, estimate) ->
            activity.mode == Mode.TRIAL && estimate.trialCount in 1..2
        }?.let { (activity, estimate) ->
            insights += Insight(
                5,
                "${activity.label}: ${estimate.trialCount} dari 3 uji. ${3 - estimate.trialCount} lagi sampai akurat.",
            )
        }

        if (input.classes.isNotEmpty()) {
            input.plans.minByOrNull { it.wakeAt }?.let { plan ->
                insights += Insight(
                    6,
                    "Hari terberat: ${dayNames[plan.date.dayOfWeek]}, bangun ${plan.wakeAt.toLocalTime().format(timeFormat)} " +
                        "untuk kelas ${plan.firstClass.courseName} ${plan.classAt.toLocalTime().format(timeFormat)}.",
                )
            }
        }

        val freeDays = DayOfWeek.entries.filter { day ->
            day.value <= 5 && input.classes.none { it.day == day }
        }
        if (freeDays.isNotEmpty() && input.classes.isNotEmpty()) {
            insights += Insight(
                7,
                "${joinDayNames(freeDays)} tanpa kelas. Alarm tidak dipasang.",
            )
        }

        if (input.totalPrepMinutes > 90) {
            insights += Insight(
                8,
                "Persiapan pagimu ${input.totalPrepMinutes} menit. Ada yang bisa disiapkan malam sebelumnya?",
            )
        }

        return insights.sortedBy { it.priority }.take(3)
    }

    private fun joinDayNames(days: List<DayOfWeek>): String {
        val names = days.mapNotNull { dayNames[it] }
        return when (names.size) {
            0 -> ""
            1 -> names.first()
            else -> names.dropLast(1).joinToString(", ") + " dan " + names.last()
        }
    }
}
