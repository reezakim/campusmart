package id.campusmart.app.domain

import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.Trial
import kotlin.math.ceil

object Estimator {

    fun estimate(mode: Mode, manualMinutes: Int, trials: List<Trial>): Estimate {
        val kept = trials.filter { it.kept }
        if (mode == Mode.MANUAL) {
            return Estimate(manualMinutes, EstimateSource.MANUAL, kept.size)
        }

        val recent = kept.sortedByDescending { it.endedAt }.take(5)
        if (recent.isEmpty()) {
            return Estimate(manualMinutes, EstimateSource.NOT_TESTED, 0)
        }

        val sorted = recent.map { it.durationSeconds }.sorted()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2].toDouble()
        } else {
            val mid = sorted.size / 2
            (sorted[mid - 1] + sorted[mid]).toDouble() / 2.0
        }
        val minutes = ceil(median / 60.0).toInt()
        val source = if (kept.size < 3) EstimateSource.TRIAL_ROUGH else EstimateSource.TRIAL_ACCURATE

        return Estimate(minutes, source, kept.size)
    }

    fun isSuspicious(durationSeconds: Long, current: Estimate): Boolean =
        current.minutes > 0 && durationSeconds > current.minutes * 60L * 2

    fun autoDiscard(durationSeconds: Long): Boolean =
        durationSeconds < 60 || durationSeconds > 3L * 3600
}
