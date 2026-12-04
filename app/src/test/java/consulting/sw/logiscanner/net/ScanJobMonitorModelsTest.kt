// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.net

import com.microsoft.signalr.GsonHubProtocol
import com.microsoft.signalr.InvocationBinder
import com.microsoft.signalr.InvocationMessage
import com.squareup.moshi.Moshi
import java.lang.reflect.Type
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanJobMonitorModelsTest {

    @Test
    fun lookupPageDecodesTargetStatusIndependentlyOfStickerAndBoxStatus() {
        val adapter = Moshi.Builder().build().adapter(ScanJobMonitorSnapshot::class.java)
        val snapshot = adapter.fromJson("""
            {"area":4,"lookupPage":{"page":2,"totalCount":51,"followedParcelId":52,"items":[
                {"parcel":{"parcelId":51,"stickerScanned":true},"found":null,"boxNumber":"017",
                 "boxStickerScanned":true,"boxFoundCount":0,"boxTargetCount":1},
                {"parcel":{"parcelId":52},"found":true}]}}
        """)!!
        val page = snapshot.lookupPage!!
        assertEquals(ScanJobMonitorAreas.LOOKUP, snapshot.area)
        assertEquals(2, page.page)
        assertEquals(51, page.totalCount)
        assertEquals(52, page.followedParcelId)
        assertEquals(null, page.items[0].found)
        assertTrue(page.items[0].boxStickerScanned)
        assertEquals(null, page.items[0].boxId)
        assertEquals(true, page.items[1].found)
    }

    @Test
    fun lookupProgressDistinguishesZeroFromLegacyPayload() {
        val adapter = Moshi.Builder().build().adapter(ScanJobMonitorSnapshot::class.java)
        val complete = adapter.fromJson("""
            {"lookupRemainingCount":2,"lookupFoundCount":2,"lookupNotFoundCount":0,
             "boxes":[{"boxId":7,"lookupFoundCount":0,"lookupNotFoundCount":1},{"boxId":8}]}
        """)!!
        assertEquals(2, complete.lookupRemainingCount)
        assertEquals(2, complete.lookupFoundCount)
        assertEquals(0, complete.lookupNotFoundCount)
        assertEquals(0, complete.boxes[0].lookupFoundCount)
        assertEquals(1, complete.boxes[0].lookupNotFoundCount)
        assertEquals(null, complete.boxes[1].lookupFoundCount)
        assertEquals(null, complete.boxes[1].lookupNotFoundCount)
        val legacy = adapter.fromJson("""{"lookupRemainingCount":3}""")!!
        assertEquals(3, legacy.lookupRemainingCount)
        assertEquals(null, legacy.lookupFoundCount)
        assertEquals(null, legacy.lookupNotFoundCount)
    }

    @Test
    fun signalRSnapshotDecodesLookupProgressOnObserveAndReobserve() {
        val binder = object : InvocationBinder {
            override fun getReturnType(invocationId: String): Type = Void.TYPE
            override fun getParameterTypes(methodName: String): List<Type> {
                assertEquals("ScanJobMonitorSnapshot", methodName)
                return listOf(ScanJobMonitorSnapshot::class.java)
            }
        }
        val protocol = GsonHubProtocol()
        fun snapshot(found: Int, notFound: Int): ScanJobMonitorSnapshot {
            val json = """{"type":1,"target":"ScanJobMonitorSnapshot","arguments":[{"scanJobId":7,
                "lookupRemainingCount":$notFound,"lookupFoundCount":$found,"lookupNotFoundCount":$notFound}]}"""
            val message = protocol.parseMessages(ByteBuffer.wrap((json + '\u001e').toByteArray()), binder)
                .single() as InvocationMessage
            return message.arguments.single() as ScanJobMonitorSnapshot
        }
        val initial = snapshot(found = 0, notFound = 1)
        assertEquals(7, initial.scanJobId)
        assertEquals(0, initial.lookupFoundCount)
        assertEquals(1, initial.lookupNotFoundCount)
        val refreshed = snapshot(found = 1, notFound = 0)
        assertEquals(1, refreshed.lookupFoundCount)
        assertEquals(0, refreshed.lookupNotFoundCount)
    }

    @Test
    fun lookupInspectionFeedbackDecodesSeparatelyFromBoxIdentifiers() {
        val adapter = Moshi.Builder().build().adapter(ScanResultItem::class.java)
        val result = adapter.fromJson("""
            {"count":0,"parcelCount":0,"boxCount":1,"scanSource":20,"itemNumbers":["BOX-7"],
             "extData":"Откройте коробку и проверьте посылки","lookupOutcome":"inspectBox",
             "lookupCandidates":[{"parcelId":21,"parcelNumber":"P-21","boxNumber":"BOX-7"}]}
        """)!!
        assertEquals(listOf("BOX-7"), result.itemNumbers)
        assertEquals("inspectBox", result.lookupOutcome)
        assertEquals(listOf(LookupScanCandidate(21, "P-21", "BOX-7")), result.lookupCandidates)
        assertEquals(0, result.count)
    }

    @Test
    fun sharedLabelProtocolDecodesOffersAndPerParcelResultsAndEncodesSkip() {
        val moshi = Moshi.Builder().build()
        val adapter = moshi.adapter(ScanResultItem::class.java)
        val offer = adapter.fromJson("""
            {"count":0,"parcelCount":0,"boxCount":0,"scanSource":10,"itemNumbers":[],"extData":null,
             "parcelSelection":{"id":"f00c98e9-09e5-4a94-88cb-d19af0e23299","candidates":[
               {"parcelId":21,"productName":"Cable","boxNumber":"017","sortMessage":"Проверьте"},
               {"parcelId":22,"productName":"Charger","boxNumber":"018"}]}}
        """)!!.parcelSelection!!
        assertEquals(listOf(21, 22), offer.candidates.map { it.parcelId })
        assertEquals("Проверьте", offer.candidates.first().sortMessage)

        val result = adapter.fromJson("""
            {"count":1,"parcelCount":1,"boxCount":0,"scanSource":10,"itemNumbers":[],"extData":null,
             "selectionResults":[{"count":1,"parcelCount":1,"boxCount":0,"scanSource":10,
             "itemNumbers":["P-21"],"extData":"Проверьте","hasIssues":true,"scanCodeId":95}]}
        """)!!.selectionResults!!.single()
        assertEquals(95, result.scanCodeId)
        assertTrue(result.hasIssues)

        val requestAdapter = moshi.adapter(ScanRequest::class.java)
        val request = ScanRequest(7, " LABEL ", selectionId = offer.id, selectedParcelIds = emptyList())
        val json = requestAdapter.toJson(request)
        assertTrue(json.contains("\"supportsParcelSelection\":true"))
        assertTrue(json.contains("\"selectedParcelIds\":[]"))
        assertEquals(request, requestAdapter.fromJson(json))
    }

    @Test
    fun savedBoxStickerParsesWithoutChangingCurrentJobIndicators() {
        val adapter = Moshi.Builder().build().adapter(ScanJobMonitorSnapshot::class.java)
        val snapshot = adapter.fromJson("""{"companyId":2,"registerType":2097154,
            "boxes":[{"boxId":7,"boxSticker":"$1:1:4542503776:362877","printableTemplates":["WBR_BOX"]}]}""")!!
        assertEquals(2, snapshot.companyId)
        val box = snapshot.boxes.single()
        assertEquals("$1:1:4542503776:362877", box.boxSticker)
        assertEquals(listOf("WBR_BOX"), box.printableTemplates)
        assertTrue(!box.boxStickerScanned)
        assertEquals(null, box.boxScannedTime)
        val legacy = adapter.fromJson("""{"boxes":[{"boxId":7}]}""")!!
        assertEquals(0, legacy.companyId)
        assertEquals(null, legacy.boxes.single().boxSticker)
        assertTrue(legacy.boxes.single().printableTemplates.isEmpty())
        val labels = Moshi.Builder().build().adapter(LabelPrintPayload::class.java)
        assertEquals("WBR_BOX", labels.fromJson("""{"template":"WBR_BOX","contentBase64":"QQ==","language":"TSPL","widthMm":58,"heightMm":40}""")!!.template)
    }

    @Test
    fun scanJob_parsesRegisterTypeAndStickerTemplate() {
        val json = """
            {
              "id": 7,
              "name": "Packing",
              "description": null,
              "status": "InProgress",
              "type": "Scan",
              "registerId": 44,
              "registerType": 2,
              "stickerTemplate": "TJ_EXPORT",
              "operation": 30
            }
        """.trimIndent()

        val adapter = Moshi.Builder().build().adapter(ScanJob::class.java)
        val job = adapter.fromJson(json)

        assertNotNull(job)
        assertEquals(RegisterTypes.WBR, job!!.registerType)
        assertEquals(StickerTemplates.TAJIKISTAN_EXPORT, job.stickerTemplate)
        assertEquals(SCAN_JOB_OPERATION_LOOKUP, job.operation)
    }

    @Test
    fun scanJob_parsesWbrNRegisterType() {
        val json = """
            {
              "id": 8,
              "name": "Packing WbrN",
              "description": null,
              "status": "InProgress",
              "type": "Scan",
              "registerId": 45,
              "registerType": ${RegisterTypes.WBR_N}
            }
        """.trimIndent()

        val adapter = Moshi.Builder().build().adapter(ScanJob::class.java)
        val job = adapter.fromJson(json)

        assertNotNull(job)
        assertEquals(RegisterTypes.WBR_N, job!!.registerType)
    }

    @Test
    fun scanJobMonitorSnapshot_parsesBackendShape() {
        val json = """
            {
              "scanJobId": 42,
              "scanJobName": "Packing",
              "type": 30,
              "operation": 15,
              "mode": 10,
              "status": 15,
              "registerId": 101,
              "registerType": 1,
              "dealNumber": "D-1",
              "warehouseId": 3,
              "realWeightKg": 5.0,
              "totalWeightKgToRelease": 10.0,
              "generatedAt": "2026-05-15T21:30:45+03:00",
              "area": 0,
              "totalBoxes": 2,
              "boxesWithStickerScanned": 1,
              "boxesWithStickerNotScanned": 1,
              "totalParcels": 3,
              "parcelsWithStickerScanned": 2,
              "parcelsWithStickerNotScanned": 1,
              "restrictedParcels": 1,
              "scannedItemsNotInRegister": 1,
              "boxes": [
                {
                  "area": 1,
                  "boxId": 7,
                  "boxCode": "BOX-1",
                  "lengthCm": 10.5,
                  "widthCm": 20.0,
                  "heightCm": 30.25,
                  "weightKg": 4.125,
                  "boxStickerScanned": true,
                  "boxSticker": "BOX-1",
                  "boxScannedUserName": "Operator",
                  "boxScannedTime": "2026-05-15T21:31:00+03:00",
                  "totalParcels": 3,
                  "parcelsWithStickerScanned": 2,
                  "parcelsWithStickerNotScanned": 1,
                  "restrictedParcels": 1
                }
              ],
              "box": {
                "area": 1,
                "boxId": 7,
                "boxCode": "BOX-1",
                "lengthCm": 11.0,
                "widthCm": 22.0,
                "heightCm": 33.0,
                "weightKg": 5.555,
                "boxStickerScanned": true,
                "totalParcels": 1,
                "parcelsWithStickerScanned": 1,
                "parcelsWithStickerNotScanned": 0,
                "restrictedParcels": 1,
                "parcels": [
                  {
                    "isInRegister": true,
                    "stickerScanned": true,
                    "scannedSticker": "P-1",
                    "scannedUserName": "Operator",
                    "scannedTime": "2026-05-15T21:31:01+03:00",
                    "parcelId": 99,
                    "parcelNumber": "P-1",
                    "extId": "15",
                    "barcode": "WBR-BAR-1",
                    "destinationCity": "Tashkent",
                    "zone": 10,
                    "zoneName": "Green",
                    "statusId": 5,
                    "statusTitle": "Ready",
                    "weightCorrectionEligible": true,
                    "checkStatusProjection": {
                      "kind": 20,
                      "title": "Запрет",
                      "restrictionReason": "Стоп-слово"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val adapter = Moshi.Builder().build().adapter(ScanJobMonitorSnapshot::class.java)
        val snapshot = adapter.fromJson(json)

        assertNotNull(snapshot)
        assertEquals(42, snapshot!!.scanJobId)
        assertEquals(SCAN_JOB_STATUS_IN_PROGRESS, snapshot.status)
        assertEquals(ScanJobMonitorAreas.BOXES, snapshot.area)
        assertEquals(5.0, snapshot.realWeightKg!!, 0.0)
        assertEquals(10.0, snapshot.totalWeightKgToRelease, 0.0)
        assertEquals(1, snapshot.restrictedParcels)
        assertEquals(1, snapshot.boxes.size)
        assertTrue(snapshot.boxes.first().boxStickerScanned)
        assertEquals(10.5, snapshot.boxes.first().lengthCm!!, 0.0)
        assertEquals(20.0, snapshot.boxes.first().widthCm!!, 0.0)
        assertEquals(30.25, snapshot.boxes.first().heightCm!!, 0.0)
        assertEquals(4.125, snapshot.boxes.first().weightKg!!, 0.0)
        assertEquals(1, snapshot.boxes.first().restrictedParcels)
        assertEquals(1, snapshot.box?.restrictedParcels)
        assertEquals(11.0, snapshot.box?.lengthCm!!, 0.0)
        assertEquals(22.0, snapshot.box?.widthCm!!, 0.0)
        assertEquals(33.0, snapshot.box?.heightCm!!, 0.0)
        assertEquals(5.555, snapshot.box?.weightKg!!, 0.0)
        assertEquals(1, snapshot.box?.parcels?.size)
        assertTrue(snapshot.box!!.parcels!!.first().isInRegister)
        assertTrue(snapshot.box!!.parcels!!.first().weightCorrectionEligible)
        assertEquals("15", snapshot.box!!.parcels!!.first().extId)
        assertEquals("WBR-BAR-1", snapshot.box!!.parcels!!.first().barcode)
        assertEquals("Tashkent", snapshot.box!!.parcels!!.first().destinationCity)
        assertEquals(ParcelCheckStatusProjectionKinds.RESTRICTION, snapshot.box!!.parcels!!.first().checkStatusProjection?.kind)
        assertEquals("Запрет", snapshot.box!!.parcels!!.first().checkStatusProjection?.title)
        assertEquals("Стоп-слово", snapshot.box!!.parcels!!.first().checkStatusProjection?.restrictionReason)
    }

    @Test
    fun scanJobMonitorBox_acceptsMissingMetricsFromOlderCore() {
        val adapter = Moshi.Builder().build().adapter(ScanJobMonitorBox::class.java)

        val box = adapter.fromJson("{\"boxId\":7,\"boxCode\":\"BOX-1\"}")

        assertNotNull(box)
        assertEquals(null, box!!.lengthCm)
        assertEquals(null, box.widthCm)
        assertEquals(null, box.heightCm)
        assertEquals(null, box.weightKg)
    }

    @Test
    fun scanResultItem_parsesFollowTarget() {
        val json = """
            {
              "count": 1,
              "parcelCount": 1,
              "boxCount": 0,
              "scanSource": 10,
              "itemNumbers": ["P-1"],
              "extData": "ok",
              "extId": "15",
              "hasIssues": false,
              "scanCodeId": 900,
              "scanTime": "2026-05-15T21:31:00+03:00",
              "followTarget": {
                "area": 1,
                "boxId": 7,
                "bucketIndex": null,
                "parcelId": 99
              }
            }
        """.trimIndent()

        val adapter = Moshi.Builder().build().adapter(ScanResultItem::class.java)
        val result = adapter.fromJson(json)

        assertNotNull(result)
        assertEquals(900, result!!.scanCodeId)
        assertEquals("15", result.extId)
        assertEquals("2026-05-15T21:31:00+03:00", result.scanTime)
        assertEquals(ScanJobMonitorAreas.BOX, result.followTarget.area)
        assertEquals(7, result.followTarget.boxId)
        assertEquals(99, result.followTarget.parcelId)
        assertEquals(ScannedItemSources.PARCEL_STICKER, result.scanSource)
    }

    @Test
    fun scanRequest_serializesBulkyItemsMode() {
        val adapter = Moshi.Builder().build().adapter(ScanRequest::class.java)

        val json = adapter.toJson(
            ScanRequest(
                id = 7,
                code = "SHK-1",
                bulkyItemsMode = BulkyItemsModes.NOTIFY
            )
        )

        assertTrue(json.contains("\"id\":7"))
        assertTrue(json.contains("\"code\":\"SHK-1\""))
        assertTrue(json.contains("\"bulkyItemsMode\":2"))
    }

    @Test
    fun parcelCheckStatusProjection_parsesDefectKind() {
        val json = """
            {
              "kind": 25,
              "title": "Брак",
              "restrictionReason": "Брак"
            }
        """.trimIndent()

        val adapter = Moshi.Builder().build().adapter(ParcelCheckStatusProjection::class.java)
        val projection = adapter.fromJson(json)

        assertNotNull(projection)
        assertEquals(ParcelCheckStatusProjectionKinds.DEFECT, projection!!.kind)
        assertEquals("Брак", projection.title)
        assertEquals("Брак", projection.restrictionReason)
    }

    @Test
    fun scanJobMonitorTarget_parsesParcelTarget() {
        val json = """
            {
              "kind": 2,
              "area": 2,
              "boxId": null,
              "bucketIndex": 1,
              "parcelId": 501,
              "number": "PU-501",
              "boxCode": "Без коробки 2",
              "parcelNumber": "PU-501"
            }
        """.trimIndent()

        val adapter = Moshi.Builder().build().adapter(ScanJobMonitorTarget::class.java)
        val target = adapter.fromJson(json)

        assertNotNull(target)
        assertEquals(ScanJobMonitorTargetKinds.PARCEL, target!!.kind)
        assertEquals(ScanJobMonitorAreas.UNASSIGNED, target.area)
        assertEquals(1, target.bucketIndex)
        assertEquals(501, target.parcelId)
        assertEquals("Без коробки 2", target.boxCode)
        assertEquals("PU-501", target.parcelNumber)
    }
}
