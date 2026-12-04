// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.repo

import android.util.Log
import com.microsoft.signalr.HubConnection
import com.microsoft.signalr.HubConnectionBuilder
import com.microsoft.signalr.HubConnectionState
import com.squareup.moshi.Moshi
import consulting.sw.logiscanner.net.ErrMessage
import consulting.sw.logiscanner.net.LabelPrintPayload
import consulting.sw.logiscanner.net.NetworkModule
import consulting.sw.logiscanner.net.ScanJobMonitorAreas
import consulting.sw.logiscanner.net.ScanJobMonitorObserveRequest
import consulting.sw.logiscanner.net.ScanJobMonitorSnapshot
import consulting.sw.logiscanner.net.ScanJobMonitorTarget
import consulting.sw.logiscanner.net.StickerTemplates
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ScanJobMonitorScope(
    val area: Int,
    val boxId: Int? = null,
    val bucketIndex: Int? = null
)

internal const val LOOKUP_MONITOR_PAGE_SIZE = 50

class ScanJobMonitorRepository(
    baseUrl: String,
    private val token: String,
    onUnauthorized: (() -> Unit)? = null
) {
    private val api = NetworkModule.createApi(baseUrl, onUnauthorized)
    private val hubUrl = buildScanJobMonitorHubUrl(baseUrl)
    private val hubMutex = Mutex()
    private val scanJobsHubMutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var hubConnection: HubConnection? = null
    private var scanJobsHubConnection: HubConnection? = null
    private data class MonitorHandlers(
        val snapshot: (ScanJobMonitorSnapshot) -> Unit,
        val closed: (Int, Int) -> Unit,
        val connectionClosed: (Throwable?) -> Unit
    )

    @Volatile
    private var monitorHandlers: MonitorHandlers? = null
    private var scanJobsChangedHandler: (() -> Unit)? = null
    private var scanJobsConnectionClosedHandler: ((Throwable?) -> Unit)? = null
    @Volatile
    private var stopping = false
    @Volatile
    private var scanJobsStopping = false
    private val closeStarted = AtomicBoolean(false)

    suspend fun loadSnapshot(scanJobId: Int, scope: ScanJobMonitorScope): ScanJobMonitorSnapshot {
        return api.getScanJobMonitor(
            bearer = "Bearer $token",
            id = scanJobId,
            area = scope.area,
            boxId = scope.boxId,
            bucketIndex = scope.bucketIndex
        )
    }

    internal suspend fun loadLookupPage(
        scanJobId: Int,
        page: Int,
        followParcelId: Int? = null
    ): ScanJobMonitorSnapshot =
        api.getScanJobMonitor(
            bearer = "Bearer $token",
            id = scanJobId,
            area = ScanJobMonitorAreas.LOOKUP,
            page = page,
            pageSize = LOOKUP_MONITOR_PAGE_SIZE,
            followParcelId = followParcelId
        )

    suspend fun loadBoxLabel(boxId: Int, template: String): LabelPrintPayload = loadLabel {
        api.getBoxLabel("Bearer $token", boxId, template)
    }

    suspend fun loadParcelLabel(scanJobId: Int, parcelId: Int, template: String): LabelPrintPayload = loadLabel {
        api.getMonitorParcelLabel("Bearer $token", scanJobId, parcelId, template)
    }

    suspend fun loadTajikistanInvoice(scanJobId: Int, parcelId: Int): ByteArray {
        val template = StickerTemplates.TAJIKISTAN_EXPORT
        return loadParcelLabel(scanJobId, parcelId, template).decodeTspl(template)
    }

    private suspend fun loadLabel(request: suspend () -> LabelPrintPayload): LabelPrintPayload {
        try {
            return request()
        } catch (exception: HttpException) {
            val body = exception.response()?.errorBody()?.string()
            val message = body?.let {
                runCatching { Moshi.Builder().build().adapter(ErrMessage::class.java).fromJson(it)?.msg }.getOrNull()
            }
            throw IOException(message?.takeIf { it.isNotBlank() } ?: exception.message, exception)
        }
    }

    suspend fun resolveTarget(scanJobId: Int, number: String): ScanJobMonitorTarget {
        return api.resolveScanJobMonitorTarget(
            bearer = "Bearer $token",
            id = scanJobId,
            number = number
        )
    }

    suspend fun observe(
        scanJobId: Int,
        scope: ScanJobMonitorScope,
        onSnapshot: (ScanJobMonitorSnapshot) -> Unit,
        onClosed: (Int, Int) -> Unit,
        onConnectionClosed: (Throwable?) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            hubMutex.withLock {
                val connection = ensureConnection()
                monitorHandlers = MonitorHandlers(onSnapshot, onClosed, onConnectionClosed)
                if (connection.connectionState != HubConnectionState.CONNECTED) {
                    connection.start().timeout(HUB_OBSERVE_TIMEOUT_SECONDS, TimeUnit.SECONDS).blockingAwait()
                }
                // Core switches area groups and keeps the current job's close group attached.
                connection.invoke(
                    "ObserveScanJob",
                    ScanJobMonitorObserveRequest(
                        scanJobId = scanJobId,
                        area = scope.area,
                        boxId = scope.boxId,
                        bucketIndex = scope.bucketIndex
                    )
                ).timeout(HUB_OBSERVE_TIMEOUT_SECONDS, TimeUnit.SECONDS).blockingAwait()
            }
        }
    }

    suspend fun clearMonitor(): Boolean {
        return withContext(Dispatchers.IO) {
            hubMutex.withLock {
                val connection = hubConnection ?: return@withLock false
                if (connection.connectionState != HubConnectionState.CONNECTED) {
                    return@withLock false
                }

                connection.invoke("ClearScanJobMonitor").blockingAwait()
                true
            }
        }
    }

    suspend fun observeScanJobs(
        onChanged: () -> Unit,
        onConnectionClosed: (Throwable?) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            val connection = scanJobsHubMutex.withLock {
                scanJobsChangedHandler = onChanged
                scanJobsConnectionClosedHandler = onConnectionClosed

                ensureScanJobsConnection()
            }

            if (connection.connectionState != HubConnectionState.CONNECTED) {
                connection.start().awaitHubStart()
            }

            connection.invoke("ObserveScanJobs").blockingAwait()
        }
    }

    suspend fun stopScanJobs() {
        withContext(Dispatchers.IO) {
            scanJobsHubMutex.withLock {
                scanJobsChangedHandler = null
                scanJobsConnectionClosedHandler = null

                val connection = scanJobsHubConnection ?: return@withLock
                scanJobsStopping = true
                try {
                    if (connection.connectionState == HubConnectionState.CONNECTED) {
                        runCatching {
                            connection.invoke("ClearScanJobs")
                                .timeout(HUB_STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                                .blockingAwait()
                        }.onFailure { exception ->
                            Log.w(TAG, "Failed to clear scan jobs subscription before stopping", exception)
                        }
                    }
                    runCatching {
                        connection.stop()
                            .timeout(HUB_STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .blockingAwait()
                    }.onFailure { exception ->
                        Log.w(TAG, "Failed to stop scan jobs hub", exception)
                    }
                    runCatching {
                        connection.close()
                    }.onFailure { exception ->
                        Log.w(TAG, "Failed to close scan jobs hub", exception)
                    }
                } finally {
                    scanJobsHubConnection = null
                    scanJobsStopping = false
                }
            }
        }
    }

    suspend fun stop() {
        withContext(Dispatchers.IO) {
            hubMutex.withLock {
                monitorHandlers = null

                val connection = hubConnection ?: return@withLock
                stopping = true
                try {
                    if (connection.connectionState == HubConnectionState.CONNECTED) {
                        runCatching {
                            connection.invoke("ClearScanJobMonitor")
                                .timeout(HUB_STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                                .blockingAwait()
                        }.onFailure { exception ->
                            Log.w(TAG, "Failed to clear scan job monitor before stopping", exception)
                        }
                    }
                    runCatching {
                        connection.stop()
                            .timeout(HUB_STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .blockingAwait()
                    }.onFailure { exception ->
                        Log.w(TAG, "Failed to stop scan job monitor hub", exception)
                    }
                    runCatching {
                        connection.close()
                    }.onFailure { exception ->
                        Log.w(TAG, "Failed to close scan job monitor hub", exception)
                    }
                } finally {
                    hubConnection = null
                    stopping = false
                }
            }
        }
    }

    fun closeInBackground() {
        if (!closeStarted.compareAndSet(false, true)) {
            return
        }
        cleanupScope.launch {
            runCatching {
                stop()
            }.onFailure { exception ->
                Log.w(TAG, "Failed to clean up scan job monitor repository", exception)
            }
            runCatching {
                stopScanJobs()
            }.onFailure { exception ->
                Log.w(TAG, "Failed to clean up scan jobs repository", exception)
            }
            cleanupScope.cancel()
        }
    }

    private fun ensureConnection(): HubConnection {
        hubConnection?.let { return it }

        val connection = HubConnectionBuilder.create(hubUrl)
            .withAccessTokenProvider(Single.defer { Single.just(token) })
            .build()

        connection.on(
            "ScanJobMonitorSnapshot",
            { snapshot: ScanJobMonitorSnapshot -> monitorHandlers?.snapshot?.invoke(snapshot) },
            ScanJobMonitorSnapshot::class.java
        )
        connection.on(
            "ScanJobMonitorClosed",
            { scanJobId: Int, status: Int -> monitorHandlers?.closed?.invoke(scanJobId, status) },
            Int::class.javaObjectType,
            Int::class.javaObjectType
        )
        connection.onClosed { exception ->
            if (!stopping) {
                monitorHandlers?.connectionClosed?.invoke(exception)
            }
        }

        hubConnection = connection
        return connection
    }

    private fun ensureScanJobsConnection(): HubConnection {
        scanJobsHubConnection?.let { return it }

        val connection = HubConnectionBuilder.create(hubUrl)
            .withAccessTokenProvider(Single.defer { Single.just(token) })
            .build()

        connection.on("ScanJobsChanged") {
            scanJobsChangedHandler?.invoke()
        }
        connection.onClosed { exception ->
            if (!scanJobsStopping) {
                scanJobsConnectionClosedHandler?.invoke(exception)
            }
        }

        scanJobsHubConnection = connection
        return connection
    }
}

private const val TAG = "ScanJobMonitorRepo"
private const val HUB_OBSERVE_TIMEOUT_SECONDS = 15L
private const val HUB_START_TIMEOUT_SECONDS = 10L
private const val HUB_STOP_TIMEOUT_SECONDS = 5L

private suspend fun Completable.awaitHubStart() {
    suspendCancellableCoroutine { continuation ->
        val disposable = timeout(HUB_START_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .subscribe(
                { continuation.resume(Unit) },
                { exception -> continuation.resumeWithException(exception) }
            )
        continuation.invokeOnCancellation {
            disposable.dispose()
        }
    }
}

internal fun buildScanJobMonitorHubUrl(baseUrl: String): String {
    val trimmed = baseUrl.trimEnd('/')
    val root = if (trimmed.endsWith("/api", ignoreCase = true)) {
        trimmed.dropLast(4)
    } else {
        trimmed
    }
    return "$root/hubs/scan-jobs"
}
