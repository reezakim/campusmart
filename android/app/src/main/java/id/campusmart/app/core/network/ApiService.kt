package id.campusmart.app.core.network

import id.campusmart.app.core.network.dto.BootstrapDto
import id.campusmart.app.core.network.dto.ClassSessionDto
import id.campusmart.app.core.network.dto.ClassSessionRequest
import id.campusmart.app.core.network.dto.ClassSessionResponse
import id.campusmart.app.core.network.dto.CommuteOptionDto
import id.campusmart.app.core.network.dto.CommuteOptionRequest
import id.campusmart.app.core.network.dto.CompleteRouteTripRequest
import id.campusmart.app.core.network.dto.CreateMorningHabitRequest
import id.campusmart.app.core.network.dto.DataResponse
import id.campusmart.app.core.network.dto.DeleteAccountRequest
import id.campusmart.app.core.network.dto.EmailLoginRequest
import id.campusmart.app.core.network.dto.EmailRegisterRequest
import id.campusmart.app.core.network.dto.GoogleLoginData
import id.campusmart.app.core.network.dto.GoogleLoginRequest
import id.campusmart.app.core.network.dto.MorningHabitDto
import id.campusmart.app.core.network.dto.MorningHabitsDashboardDto
import id.campusmart.app.core.network.dto.OnboardingRequest
import id.campusmart.app.core.network.dto.PlaceDto
import id.campusmart.app.core.network.dto.PlaceRequest
import id.campusmart.app.core.network.dto.RoutePlanDataDto
import id.campusmart.app.core.network.dto.RoutePlanRequest
import id.campusmart.app.core.network.dto.RouteTripDto
import id.campusmart.app.core.network.dto.RoutineActivityCreateRequest
import id.campusmart.app.core.network.dto.RoutineActivityDto
import id.campusmart.app.core.network.dto.RoutineActivityUpdateRequest
import id.campusmart.app.core.network.dto.SettingsDto
import id.campusmart.app.core.network.dto.SettingsUpdateRequest
import id.campusmart.app.core.network.dto.StartRouteTripRequest
import id.campusmart.app.core.network.dto.TrialBatchRequest
import id.campusmart.app.core.network.dto.TrialBatchResult
import id.campusmart.app.core.network.dto.TrialDto
import id.campusmart.app.core.network.dto.TrialStatusRequest
import id.campusmart.app.core.network.dto.UniversityCampusDto
import id.campusmart.app.core.network.dto.UniversityDetailDto
import id.campusmart.app.core.network.dto.UniversitySearchResponse
import id.campusmart.app.core.network.dto.UpdateProfileRequest
import id.campusmart.app.core.network.dto.UserDto
import id.campusmart.app.core.network.dto.WakeupFeedbackDto
import id.campusmart.app.core.network.dto.WakeupFeedbackRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("api/auth/google")
    suspend fun googleLogin(@Body body: GoogleLoginRequest): Response<DataResponse<GoogleLoginData>>

    @POST("api/auth/login")
    suspend fun emailLogin(@Body body: EmailLoginRequest): Response<DataResponse<GoogleLoginData>>

    @POST("api/auth/register")
    suspend fun emailRegister(@Body body: EmailRegisterRequest): Response<DataResponse<GoogleLoginData>>

    @POST("api/auth/logout")
    suspend fun logout(): Response<Unit>

    @GET("api/me")
    suspend fun me(): Response<DataResponse<UserDto>>

    @PATCH("api/me")
    suspend fun updateMe(@Body body: UpdateProfileRequest): Response<DataResponse<UserDto>>

    @PATCH("api/me/onboarding")
    suspend fun updateOnboarding(@Body body: OnboardingRequest): Response<DataResponse<UserDto>>

    @PATCH("api/me/settings")
    suspend fun updateSettings(@Body body: SettingsUpdateRequest): Response<DataResponse<SettingsDto>>

    @DELETE("api/me")
    suspend fun deleteAccount(@Body body: DeleteAccountRequest): Response<Unit>

    @GET("api/places")
    suspend fun places(): Response<DataResponse<List<PlaceDto>>>

    @PUT("api/places/{kind}")
    suspend fun putPlace(@Path("kind") kind: String, @Body body: PlaceRequest): Response<DataResponse<PlaceDto>>

    @GET("api/class-sessions")
    suspend fun classSessions(): Response<DataResponse<List<ClassSessionDto>>>

    @POST("api/class-sessions")
    suspend fun createClassSession(@Body body: ClassSessionRequest): Response<ClassSessionResponse>

    @PATCH("api/class-sessions/{id}")
    suspend fun updateClassSession(@Path("id") id: Long, @Body body: ClassSessionRequest): Response<ClassSessionResponse>

    @DELETE("api/class-sessions/{id}")
    suspend fun deleteClassSession(@Path("id") id: Long): Response<Unit>

    @GET("api/routine-activities")
    suspend fun routineActivities(): Response<DataResponse<List<RoutineActivityDto>>>

    @POST("api/routine-activities")
    suspend fun createRoutineActivity(@Body body: RoutineActivityCreateRequest): Response<DataResponse<RoutineActivityDto>>

    @PATCH("api/routine-activities/{key}")
    suspend fun updateRoutineActivity(@Path("key") key: String, @Body body: RoutineActivityUpdateRequest): Response<DataResponse<RoutineActivityDto>>

    @DELETE("api/routine-activities/{key}")
    suspend fun deleteRoutineActivity(@Path("key") key: String): Response<Unit>

    @GET("api/commute-options")
    suspend fun commuteOptions(): Response<DataResponse<List<CommuteOptionDto>>>

    @PUT("api/commute-options/{transport}")
    suspend fun putCommuteOption(@Path("transport") transport: String, @Body body: CommuteOptionRequest): Response<DataResponse<CommuteOptionDto>>

    @DELETE("api/commute-options/{transport}")
    suspend fun deleteCommuteOption(@Path("transport") transport: String): Response<Unit>

    @GET("api/trials")
    suspend fun trials(
        @Query("subject_type") subjectType: String? = null,
        @Query("subject_key") subjectKey: String? = null,
        @Query("limit") limit: Int = 20,
    ): Response<DataResponse<List<TrialDto>>>

    @POST("api/trials/batch")
    suspend fun postTrialBatch(@Body body: TrialBatchRequest): Response<DataResponse<TrialBatchResult>>

    @PATCH("api/trials/{clientUuid}")
    suspend fun updateTrial(@Path("clientUuid") clientUuid: String, @Body body: TrialStatusRequest): Response<DataResponse<TrialDto>>

    @DELETE("api/trials/{clientUuid}")
    suspend fun deleteTrial(@Path("clientUuid") clientUuid: String): Response<Unit>

    @GET("api/skip-dates")
    suspend fun skipDates(@Query("from") from: String? = null): Response<DataResponse<List<String>>>

    @PUT("api/skip-dates/{date}")
    suspend fun putSkipDate(@Path("date") date: String): Response<Unit>

    @DELETE("api/skip-dates/{date}")
    suspend fun deleteSkipDate(@Path("date") date: String): Response<Unit>

    @GET("api/universities")
    suspend fun searchUniversities(
        @Query("q") q: String? = null,
        @Query("province") province: String? = null,
        @Query("type") type: String? = null,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<UniversitySearchResponse>

    @GET("api/universities/{id}")
    suspend fun universityDetail(@Path("id") id: Long): Response<DataResponse<UniversityDetailDto>>

    @GET("api/universities/{id}/campuses")
    suspend fun universityCampuses(@Path("id") id: Long): Response<DataResponse<List<UniversityCampusDto>>>

    @GET("api/habits")
    suspend fun morningHabits(@Query("date") date: String? = null): Response<DataResponse<MorningHabitsDashboardDto>>

    @POST("api/habits")
    suspend fun createMorningHabit(@Body body: CreateMorningHabitRequest): Response<DataResponse<MorningHabitDto>>

    @DELETE("api/habits/{id}")
    suspend fun deleteMorningHabit(@Path("id") id: Long): Response<Unit>

    @PUT("api/habits/{id}/check/{date}")
    suspend fun checkMorningHabit(@Path("id") id: Long, @Path("date") date: String): Response<Unit>

    @DELETE("api/habits/{id}/check/{date}")
    suspend fun uncheckMorningHabit(@Path("id") id: Long, @Path("date") date: String): Response<Unit>

    @PUT("api/wakeup-feedbacks/{date}")
    suspend fun putWakeupFeedback(
        @Path("date") date: String,
        @Body body: WakeupFeedbackRequest,
    ): Response<DataResponse<WakeupFeedbackDto>>

    @POST("api/routes/plan")
    suspend fun planRoute(@Body body: RoutePlanRequest): Response<DataResponse<RoutePlanDataDto>>

    @GET("api/route-trips/history")
    suspend fun routeTripHistory(@Query("limit") limit: Int = 30): Response<DataResponse<List<RouteTripDto>>>

    @POST("api/route-trips")
    suspend fun startRouteTrip(@Body body: StartRouteTripRequest): Response<DataResponse<RouteTripDto>>

    @POST("api/route-trips/{id}/complete")
    suspend fun completeRouteTrip(
        @Path("id") id: Long,
        @Body body: CompleteRouteTripRequest,
    ): Response<DataResponse<RouteTripDto>>

    @DELETE("api/route-trips/{id}")
    suspend fun deleteRouteTrip(@Path("id") id: Long): Response<Unit>

    @DELETE("api/route-trips")
    suspend fun deleteAllRouteTrips(): Response<Unit>

    @GET("api/bootstrap")
    suspend fun bootstrap(): Response<DataResponse<BootstrapDto>>
}
