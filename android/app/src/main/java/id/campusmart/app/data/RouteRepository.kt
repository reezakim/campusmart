package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.RouteEstimateEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.CompleteRouteTripRequest
import id.campusmart.app.core.network.dto.RouteCoordDto
import id.campusmart.app.core.network.dto.RoutePlanDataDto
import id.campusmart.app.core.network.dto.RoutePlanRequest
import id.campusmart.app.core.network.dto.RouteTripDto
import id.campusmart.app.core.network.dto.StartRouteTripRequest
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.flow.Flow
import java.time.Instant

class RouteRepository(
    private val api: ApiService,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    fun observeRouteEstimates(): Flow<List<RouteEstimateEntity>> = dao.observeRouteEstimates()

    suspend fun planRoute(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        transportMode: String,
        departAtIso: String? = null,
        alternatives: Int = 2,
        cacheForAlarmPlanning: Boolean = true,
    ): ApiResult<RoutePlanDataDto> {
        val body = RoutePlanRequest(
            origin = RouteCoordDto(originLat, originLng),
            destination = RouteCoordDto(destLat, destLng),
            transportMode = transportMode,
            departAt = departAtIso,
            alternatives = alternatives.coerceIn(0, 2),
        )
        return when (val result = safeApiCall { api.planRoute(body) }) {
            is ApiResult.Success -> {
                val data = result.data.data
                val primary = data.routes.firstOrNull()
                if (cacheForAlarmPlanning && primary != null) {
                    val computedAtMs = runCatching { Instant.parse(data.computedAt).toEpochMilli() }
                        .getOrDefault(System.currentTimeMillis())
                    val expiresAtMs = runCatching { Instant.parse(data.expiresAt).toEpochMilli() }
                        .getOrDefault(computedAtMs + 3 * 3600 * 1000L)

                    val previous = dao.routeEstimateForMode(primary.transportMode)
                    val updated = RouteEstimateEntity(
                        transportMode = primary.transportMode,
                        costingProfile = primary.costingProfile,
                        routeFingerprint = primary.routeFingerprint,
                        originLat = originLat,
                        originLng = originLng,
                        destLat = destLat,
                        destLng = destLng,
                        distanceMeters = primary.distanceMeters,
                        durationSeconds = primary.durationSeconds,
                        baselineDurationSeconds = primary.baselineDurationSeconds,
                        historicalMedianSeconds = primary.historicalMedianSeconds,
                        historicalP80Seconds = primary.historicalP80Seconds,
                        estimateSource = primary.estimateSource,
                        sampleCount = primary.sampleCount,
                        computedAtMs = computedAtMs,
                        expiresAtMs = expiresAtMs,
                    )
                    dao.upsertRouteEstimate(updated)

                    val effectiveChanged = previous == null ||
                        previous.durationSeconds != updated.durationSeconds ||
                        previous.historicalP80Seconds != updated.historicalP80Seconds ||
                        previous.estimateSource != updated.estimateSource
                    if (effectiveChanged) {
                        alarmScheduler.rescheduleAll()
                    }
                }
                ApiResult.Success(data)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun startTrip(request: StartRouteTripRequest): ApiResult<RouteTripDto> =
        when (val res = safeApiCall { api.startRouteTrip(request) }) {
            is ApiResult.Success -> ApiResult.Success(res.data.data)
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }

    suspend fun completeTrip(
        id: Long,
        status: String,
        actualDurationSeconds: Int?,
        consentForEta: Boolean?,
    ): ApiResult<RouteTripDto> =
        when (val res = safeApiCall {
            api.completeRouteTrip(id, CompleteRouteTripRequest(status, actualDurationSeconds, consentForEta))
        }) {
            is ApiResult.Success -> ApiResult.Success(res.data.data)
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }

    suspend fun fetchHistory(limit: Int = 30): ApiResult<List<RouteTripDto>> =
        when (val res = safeApiCall { api.routeTripHistory(limit) }) {
            is ApiResult.Success -> ApiResult.Success(res.data.data)
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }

    suspend fun deleteTrip(id: Long): ApiResult<Unit> =
        when (val res = safeApiCall { api.deleteRouteTrip(id) }) {
            is ApiResult.Success -> {
                dao.clearRouteEstimates()
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }

    suspend fun deleteAllTrips(): ApiResult<Unit> =
        when (val res = safeApiCall { api.deleteAllRouteTrips() }) {
            is ApiResult.Success -> {
                dao.clearRouteEstimates()
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
}
