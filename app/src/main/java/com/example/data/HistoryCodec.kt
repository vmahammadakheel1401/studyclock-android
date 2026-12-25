package com.example.data

import org.json.JSONArray
import org.json.JSONObject

internal object HistoryCodec {
    private const val MAX_DAYS_STORED = 180
    private const val MAX_ENTRIES_PER_DAY = 80
    private const val MIN_SESSION_SECONDS = 5
    private const val MIN_IDLE_SECONDS = 10

    fun encodeDays(days: List<DailyHistoryStats>): String {
        val trimmed = days
            .sortedByDescending { it.dateKey }
            .take(MAX_DAYS_STORED)

        val arr = JSONArray()
        for (day in trimmed) {
            val entriesArr = JSONArray()
            for (entry in day.entries.takeLast(MAX_ENTRIES_PER_DAY)) {
                entriesArr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("type", entry.type.name)
                        put("start", entry.startEpochMs)
                        put("end", entry.endEpochMs)
                        put("sec", entry.durationSeconds)
                        put("done", entry.completed)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("date", day.dateKey)
                    put("studySec", day.studySeconds)
                    put("breakSec", day.breakSeconds)
                    put("idleSec", day.idleSeconds)
                    put("studyDone", day.studySessionsCompleted)
                    put("breakDone", day.breakSessionsCompleted)
                    put("entries", entriesArr)
                }
            )
        }
        return arr.toString()
    }

    fun decodeDays(raw: String?): List<DailyHistoryStats> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val dateKey = obj.optString("date", "")
                    if (dateKey.isBlank()) continue

                    val entriesArr = obj.optJSONArray("entries")
                    val entries = buildList {
                        if (entriesArr != null) {
                            for (j in 0 until entriesArr.length()) {
                                val e = entriesArr.getJSONObject(j)
                                val sec = e.optInt("sec", 0).coerceAtLeast(0)
                                if (sec <= 0) continue
                                add(
                                    HistoryEntry(
                                        id = e.optLong("id", 0L),
                                        type = HistoryEntryType.fromKey(e.optString("type")),
                                        startEpochMs = e.optLong("start", 0L),
                                        endEpochMs = e.optLong("end", 0L),
                                        durationSeconds = sec,
                                        completed = e.optBoolean("done", true)
                                    )
                                )
                            }
                        }
                    }

                    add(
                        DailyHistoryStats(
                            dateKey = dateKey,
                            studySeconds = obj.optInt("studySec", 0).coerceAtLeast(0),
                            breakSeconds = obj.optInt("breakSec", 0).coerceAtLeast(0),
                            idleSeconds = obj.optInt("idleSec", 0).coerceAtLeast(0),
                            studySessionsCompleted = obj.optInt("studyDone", 0).coerceAtLeast(0),
                            breakSessionsCompleted = obj.optInt("breakDone", 0).coerceAtLeast(0),
                            entries = entries
                        )
                    )
                }
            }.sortedByDescending { it.dateKey }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Appends a Study, Break, or Idle segment into the matching calendar day bucket(s),
     * cleanly splitting across midnight boundaries if needed.
     */
    fun appendSegment(
        existingDays: List<DailyHistoryStats>,
        type: HistoryEntryType,
        startEpochMs: Long,
        endEpochMs: Long,
        completed: Boolean,
        nextEntryId: () -> Long
    ): List<DailyHistoryStats> {
        if (startEpochMs <= 0L || endEpochMs <= startEpochMs) return existingDays
        val minSeconds = if (type == HistoryEntryType.IDLE) MIN_IDLE_SECONDS else MIN_SESSION_SECONDS
        val totalSeconds = ((endEpochMs - startEpochMs) / 1000L).toInt()
        if (totalSeconds < minSeconds) return existingDays

        val mutableMap = existingDays.associateBy { it.dateKey }.toMutableMap()
        var cursorStart = startEpochMs
        var isFinalSlice: Boolean

        while (cursorStart < endEpochMs) {
            val dayKey = HistoryDateUtils.dayKeyFromEpochMs(cursorStart)
            val nextMidnight = HistoryDateUtils.startOfNextDayEpochMs(dayKey)
            val sliceEnd = minOf(endEpochMs, nextMidnight)
            isFinalSlice = sliceEnd >= endEpochMs
            val sliceSec = ((sliceEnd - cursorStart) / 1000L).toInt().coerceAtLeast(0)

            if (sliceSec >= minSeconds) {
                val prev = mutableMap[dayKey] ?: DailyHistoryStats(dateKey = dayKey)
                val entry = HistoryEntry(
                    id = nextEntryId(),
                    type = type,
                    startEpochMs = cursorStart,
                    endEpochMs = sliceEnd,
                    durationSeconds = sliceSec,
                    completed = completed && isFinalSlice
                )
                val updatedEntries = (prev.entries + entry)
                    .sortedBy { it.startEpochMs }
                    .takeLast(MAX_ENTRIES_PER_DAY)

                mutableMap[dayKey] = when (type) {
                    HistoryEntryType.STUDY -> prev.copy(
                        studySeconds = prev.studySeconds + sliceSec,
                        studySessionsCompleted = prev.studySessionsCompleted +
                            if (completed && isFinalSlice) 1 else 0,
                        entries = updatedEntries
                    )
                    HistoryEntryType.BREAK -> prev.copy(
                        breakSeconds = prev.breakSeconds + sliceSec,
                        breakSessionsCompleted = prev.breakSessionsCompleted +
                            if (completed && isFinalSlice) 1 else 0,
                        entries = updatedEntries
                    )
                    HistoryEntryType.IDLE -> prev.copy(
                        idleSeconds = prev.idleSeconds + sliceSec,
                        entries = updatedEntries
                    )
                }
            }

            if (sliceEnd <= cursorStart) break
            cursorStart = sliceEnd
        }

        return mutableMap.values
            .sortedByDescending { it.dateKey }
            .take(MAX_DAYS_STORED)
    }
}
