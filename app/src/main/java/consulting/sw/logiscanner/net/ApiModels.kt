// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.net

import com.squareup.moshi.JsonClass
import java.util.Base64

@JsonClass(generateAdapter = true)
data class Credentials(
    val email: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class ErrMessage(
    val msg: String
)

@JsonClass(generateAdapter = true)
data class UserViewItemWithJWT(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val patronymic: String?,
    val email: String,
    val roles: List<String>,
    val token: String
)

@JsonClass(generateAdapter = true)
data class ScanJob(
    val id: Int,
    val name: String,
    val description: String?,
    val status: String,
    val type: String,
    val registerType: Int = 0,
    val stickerTemplate: String? = null,
    val operation: Int = 0
)

/** Register type ids used by scanner-only feature gates. */
object RegisterTypes {
    const val OZON = 1
    const val WBR = 2
    const val WBR_N = 2 * 1024 * 1024 + WBR
}

/** Bulky item mode values sent with scan requests. */
object BulkyItemsModes {
    const val OFF = 0
    const val SILENT = 1
    const val NOTIFY = 2
}

object ScanJobMonitorAreas {
    const val BOXES = 0
    const val BOX = 1
    const val UNASSIGNED = 2
    const val NOT_IN_REGISTER = 3
    const val LOOKUP = 4
}

const val SCAN_JOB_OPERATION_LOOKUP = 30

object ScanJobMonitorTargetKinds {
    const val NONE = 0
    const val BOX = 1
    const val PARCEL = 2
}

object ScannedItemSources {
    const val UNKNOWN = 0
    const val PARCEL_STICKER = 10
    const val BOX_STICKER = 20
    const val NOT_IN_REGISTER = 30
}

object StickerTemplates {
    const val WBR_BOX = "WBR_BOX"
    const val OZON_BOX = "OZON_BOX"
    const val OZON_PARCEL = "OZON"
    const val TAJIKISTAN_EXPORT = "TJ_EXPORT"
}

object ParcelCheckStatusProjectionKinds {
    const val NOT_CHECKED = 10
    const val RESTRICTION = 20
    const val DEFECT = 25
    const val CHECKED = 30
}

const val SCAN_JOB_STATUS_IN_PROGRESS = 15

@JsonClass(generateAdapter = true)
data class ScanJobMonitorObserveRequest(
    var scanJobId: Int = 0,
    var area: Int = ScanJobMonitorAreas.BOXES,
    var boxId: Int? = null,
    var bucketIndex: Int? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobMonitorTarget(
    var kind: Int = ScanJobMonitorTargetKinds.NONE,
    var area: Int? = null,
    var boxId: Int? = null,
    var bucketIndex: Int? = null,
    var parcelId: Int? = null,
    var number: String = "",
    var boxCode: String? = null,
    var parcelNumber: String? = null
)

@JsonClass(generateAdapter = true)
data class ParcelCheckStatusProjection(
    var kind: Int = 0,
    var title: String = "",
    var restrictionReason: String? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobMonitorParcel(
    var printableTemplates: List<String> = emptyList(),
    var isInRegister: Boolean = true,
    var stickerScanned: Boolean = false,
    var scannedSticker: String? = null,
    var scannedUserName: String = "",
    var scannedTime: String? = null,
    var parcelId: Int? = null,
    var parcelNumber: String = "",
    /** WBR bulky item number displayed as "Номер КГТ". */
    var extId: String? = null,
    var shk: String? = null,
    var sticker: String? = null,
    var wbSticker: String? = null,
    var sellerSticker: String? = null,
    var stickerCode: String? = null,
    var postingNumber: String? = null,
    var barcode: String? = null,
    var destinationCity: String? = null,
    var productName: String? = null,
    var weightKg: Double? = null,
    var weightCorrectionEligible: Boolean = false,
    var quantity: Double? = null,
    var zone: Int = 0,
    var zoneName: String = "",
    var statusId: Int = 0,
    var statusTitle: String = "",
    var checkStatusProjection: ParcelCheckStatusProjection? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobMonitorBox(
    var area: Int = ScanJobMonitorAreas.BOX,
    var boxId: Int? = null,
    var bucketIndex: Int? = null,
    var boxCode: String = "",
    var boxSticker: String? = null,
    var printableTemplates: List<String> = emptyList(),
    var lengthCm: Double? = null,
    var widthCm: Double? = null,
    var heightCm: Double? = null,
    var weightKg: Double? = null,
    var boxStickerScanned: Boolean = false,
    var boxScannedUserName: String = "",
    var boxScannedTime: String? = null,
    var totalParcels: Int = 0,
    var parcelsWithStickerScanned: Int = 0,
    var parcelsWithStickerNotScanned: Int = 0,
    var restrictedParcels: Int = 0,
    var lookupFoundCount: Int? = null,
    var lookupNotFoundCount: Int? = null,
    var parcels: List<ScanJobMonitorParcel>? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobMonitorSnapshot(
    var scanJobId: Int = 0,
    var scanJobName: String = "",
    var type: Int = 0,
    var operation: Int = 0,
    var mode: Int = 0,
    var status: Int = 0,
    var registerId: Int = 0,
    var registerType: Int = 0,
    var companyId: Int = 0,
    var dealNumber: String = "",
    var warehouseId: Int = 0,
    var realWeightKg: Double? = null,
    var totalWeightKgToRelease: Double = 0.0,
    var generatedAt: String = "",
    var area: Int = ScanJobMonitorAreas.BOXES,
    var totalBoxes: Int = 0,
    var boxesWithStickerScanned: Int = 0,
    var boxesWithStickerNotScanned: Int = 0,
    var totalParcels: Int = 0,
    var parcelsWithStickerScanned: Int = 0,
    var parcelsWithStickerNotScanned: Int = 0,
    var restrictedParcels: Int = 0,
    var scannedItemsNotInRegister: Int = 0,
    var lookupRemainingCount: Int? = null,
    var lookupFoundCount: Int? = null,
    var lookupNotFoundCount: Int? = null,
    var boxes: List<ScanJobMonitorBox> = emptyList(),
    var box: ScanJobMonitorBox? = null,
    var lookupPage: ScanJobLookupPage? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobLookupPage(
    val page: Int,
    val totalCount: Int,
    val items: List<ScanJobLookupParcel>,
    val followedParcelId: Int? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobLookupParcel(
    val parcel: ScanJobMonitorParcel,
    val found: Boolean? = null,
    val boxNumber: String? = null,
    val boxId: Int? = null,
    val boxStickerScanned: Boolean = false,
    val boxFoundCount: Int = 0,
    val boxTargetCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class ScanJobMonitorFollowTarget(
    var area: Int = -1,
    var boxId: Int? = null,
    var bucketIndex: Int? = null,
    var parcelId: Int? = null
)

@JsonClass(generateAdapter = true)
data class LabelPrintPayload(
    val template: String,
    val contentBase64: String,
    val language: String,
    val widthMm: Int,
    val heightMm: Int
) {
    fun decodeTspl(expectedTemplate: String): ByteArray {
        require(template == expectedTemplate && language == "TSPL" && widthMm == 58 && heightMm == 40) {
            "Invalid label format"
        }
        return Base64.getDecoder().decode(contentBase64).also {
            require(it.isNotEmpty()) { "Empty label" }
        }
    }
}

@JsonClass(generateAdapter = true)
data class ScanRequest(
    val id: Int,
    val code: String,
    /** Scanner-selected bulky item mode; backend accepts non-off only for WBR. */
    val bulkyItemsMode: Int = BulkyItemsModes.OFF,
    val supportsParcelSelection: Boolean = true,
    val selectionId: String? = null,
    val selectedParcelIds: List<Int>? = null
)

@JsonClass(generateAdapter = true)
data class ScanResultItem(
    val count: Int,
    val parcelCount: Int,
    val boxCount: Int,
    val scanSource: Int,
    val itemNumbers: List<String>,
    val extData: String?,
    val lookupOutcome: String? = null,
    val lookupCandidates: List<LookupScanCandidate>? = null,
    /** WBR bulky item number returned after a BI-mode parcel scan. */
    val extId: String? = null,
    val hasIssues: Boolean = false,
    val scanCodeId: Int = 0,
    val scanTime: String? = null,
    val followTarget: ScanJobMonitorFollowTarget = ScanJobMonitorFollowTarget(),
    val stickerTemplate: String? = null,
    val exportSticker: TajikistanExportStickerPayload? = null,
    val confirmedLookupCandidates: List<LookupScanCandidate>? = null,
    val parcelSelection: ParcelScanSelection? = null,
    val selectionResults: List<ScanResultItem>? = null
)

@JsonClass(generateAdapter = true)
data class LookupScanCandidate(val parcelId: Int, val parcelNumber: String, val boxNumber: String? = null)

@JsonClass(generateAdapter = true)
data class ParcelScanSelection(val id: String, val candidates: List<ParcelScanChoice>)

@JsonClass(generateAdapter = true)
data class ParcelScanChoice(
    val parcelId: Int,
    val productName: String? = null,
    val boxNumber: String? = null,
    val lookupState: String? = null,
    val sortMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class TajikistanExportStickerPayload(
    val orderNumber: String? = null,
    val dcBankID: String? = null,
    val placesCount: Int? = null,
    val dispatchDate: String? = null,
    val weightKg: Double? = null,
    val costRub: Double? = null,
    val senderName: String? = null,
    val senderAddress: String? = null,
    val recipientAddress: String? = null,
    val recipientPhone: String? = null,
    val items: List<TajikistanExportStickerItemPayload> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TajikistanExportStickerItemPayload(
    val productName: String? = null,
    val quantity: Int? = null
)

@JsonClass(generateAdapter = true)
data class ScanJobOpsItemDto(
    val value: Int,
    val name: String
)

@JsonClass(generateAdapter = true)
data class ScanJobOps(
    val types: List<ScanJobOpsItemDto>,
    val operations: List<ScanJobOpsItemDto>,
    val modes: List<ScanJobOpsItemDto>,
    val statuses: List<ScanJobOpsItemDto>
)
