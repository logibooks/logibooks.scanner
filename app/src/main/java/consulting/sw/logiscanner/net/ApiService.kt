// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.net

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.POST
import retrofit2.http.Query

interface ApiService {

    @POST("Auth/login")
    suspend fun login(@Body req: Credentials): UserViewItemWithJWT

    @GET("ScanJobs/ops")
    suspend fun getOps(
        @Header("Authorization") bearer: String
    ): ScanJobOps

    @GET("ScanJobs/in-progress")
    suspend fun getInProgressJobs(
        @Header("Authorization") bearer: String
    ): List<ScanJob>

    @GET("ScanJobs/{id}/monitor")
    suspend fun getScanJobMonitor(
        @Header("Authorization") bearer: String,
        @Path("id") id: Int,
        @Query("area") area: Int,
        @Query("boxId") boxId: Int? = null,
        @Query("bucketIndex") bucketIndex: Int? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
        @Query("followParcelId") followParcelId: Int? = null
    ): ScanJobMonitorSnapshot

    @GET("ScanJobs/{id}/monitor/resolve")
    suspend fun resolveScanJobMonitorTarget(
        @Header("Authorization") bearer: String,
        @Path("id") id: Int,
        @Query("number") number: String
    ): ScanJobMonitorTarget

    @GET("boxes/{id}/label")
    suspend fun getBoxLabel(
        @Header("Authorization") bearer: String,
        @Path("id") id: Int,
        @Query("template") template: String
    ): LabelPrintPayload

    @GET("ScanJobs/{id}/monitor/parcels/{parcelId}/label")
    suspend fun getMonitorParcelLabel(
        @Header("Authorization") bearer: String,
        @Path("id") id: Int,
        @Path("parcelId") parcelId: Int,
        @Query("template") template: String
    ): LabelPrintPayload

    @POST("ScanJobs/scan")
    suspend fun scan(
        @Header("Authorization") bearer: String,
        @Body req: ScanRequest
    ): ScanResultItem
}
