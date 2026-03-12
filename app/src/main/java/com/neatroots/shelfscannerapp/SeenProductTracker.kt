package com.neatroots.shelfscannerapp

import java.util.concurrent.atomic.AtomicLong

class SeenProductTracker(
    private val hammingThreshold: Int = 10,
) {
    private val nextId = AtomicLong(1)

    // ML Kit stream tracking id -> stable id
    private val trackingIdToStableId = LinkedHashMap<Int, String>()

    // Stable id -> fingerprint representative
    private val stableIdToFingerprint = LinkedHashMap<String, ULong>()

    fun update(detections: List<MappedDetection>): SeenUpdateResult {
        val overlays = ArrayList<OverlayItem>(detections.size)

        for (det in detections) {
            val match = resolveStableId(det)
            overlays += OverlayItem(
                id = match.stableId,
                rect = det.rect,
                label = det.label,
                isNew = match.isNew
            )
        }

        return SeenUpdateResult(
            overlayItems = overlays,
            totalUnique = stableIdToFingerprint.size
        )
    }

    private fun resolveStableId(det: MappedDetection): MatchResult {
        det.trackingId?.let { tid ->
            trackingIdToStableId[tid]?.let { stableId ->
                return MatchResult(stableId = stableId, isNew = false)
            }
        }

        // Try fingerprint match against previously seen items.
        val (bestId, bestDist) = findBestFingerprintMatch(det.fingerprint64)
        if (bestId != null && bestDist <= hammingThreshold) {
            det.trackingId?.let { trackingIdToStableId[it] = bestId }
            return MatchResult(stableId = bestId, isNew = false)
        }

        // New unique item.
        val newId = "P${nextId.getAndIncrement()}"
        stableIdToFingerprint[newId] = det.fingerprint64
        det.trackingId?.let { trackingIdToStableId[it] = newId }
        return MatchResult(stableId = newId, isNew = true)
    }

    private fun findBestFingerprintMatch(fp: ULong): Pair<String?, Int> {
        var bestId: String? = null
        var bestDist = Int.MAX_VALUE
        for ((id, seenFp) in stableIdToFingerprint) {
            val dist = FingerprintUtils.hammingDistance(fp, seenFp)
            if (dist < bestDist) {
                bestDist = dist
                bestId = id
            }
        }
        return bestId to bestDist
    }

    private data class MatchResult(
        val stableId: String,
        val isNew: Boolean,
    )
}

