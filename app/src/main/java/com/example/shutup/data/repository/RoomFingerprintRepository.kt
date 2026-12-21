package com.example.shutup.data.repository

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.example.shutup.data.local.ShutUpDatabase
import com.example.shutup.domain.model.RoomZone
import com.example.shutup.domain.model.WifiFingerprintEntry
import com.example.shutup.domain.model.ZoneValidators
import com.example.shutup.platform.QuietMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RoomTransitionEdge(
    val fromRoomId: Long,
    val toRoomId: Long,
    val count: Int,
    val lastSeenMillis: Long
)

data class RoomProfile(
    val room: RoomZone,
    val fingerprints: Map<String, Float>
)

/**
 * Dedicated repository for rooms, Multi-AP Wi-Fi RSSI fingerprints, and doorway transition edges.
 * Uses the existing parameterized ShutUpDatabase tables with zero schema modifications.
 */
class RoomFingerprintRepository(private val database: ShutUpDatabase) {

    private val lock = Any()

    private val _rooms = MutableStateFlow<List<RoomZone>>(emptyList())
    val rooms: StateFlow<List<RoomZone>> = _rooms.asStateFlow()

    private val _transitions = MutableStateFlow<List<RoomTransitionEdge>>(emptyList())
    val transitions: StateFlow<List<RoomTransitionEdge>> = _transitions.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() = synchronized(lock) {
        _rooms.value = queryRoomsInternal(buildingId = null)
        _transitions.value = queryTransitionsInternal()
    }

    fun getRoomProfilesForBuildingSync(buildingId: Long): List<RoomProfile> = synchronized(lock) {
        val rooms = queryRoomsInternal(buildingId)
        rooms.map { room ->
            RoomProfile(
                room = room,
                fingerprints = queryFingerprintsInternal(room.id)
                    .associate { it.bssid.lowercase() to it.meanRssiDbm }
            )
        }
    }

    fun saveRoomWithFingerprint(
        buildingId: Long,
        floorNumber: Int,
        name: String,
        quietMode: QuietMode,
        pressureHpa: Float?,
        meanRssiByBssid: Map<String, Float>,
        sampleCount: Int
    ): RoomZone = synchronized(lock) {
        val cleanName = ZoneValidators.sanitizeName(name).ifEmpty { "Saved Room" }
        val db = database.writableDatabase
        var savedRoom: RoomZone? = null

        db.beginTransaction()
        try {
            val roomValues = ContentValues().apply {
                put("building_id", buildingId)
                put("floor_number", floorNumber.coerceIn(-10, 150))
                put("name", cleanName)
                put("quiet_mode", quietMode.name)
                put("enabled", 1)
                if (pressureHpa != null && pressureHpa.isFinite()) {
                    put("pressure_hpa", pressureHpa)
                } else {
                    putNull("pressure_hpa")
                }
                put("sample_count", sampleCount.coerceAtLeast(1))
                put("created_at", System.currentTimeMillis())
            }
            val roomId = db.insertOrThrow(ShutUpDatabase.TABLE_ROOMS, null, roomValues)
            val now = System.currentTimeMillis()
            for ((rawBssid, rssi) in meanRssiByBssid) {
                val bssid = rawBssid.trim().lowercase()
                if (bssid.isEmpty() || !rssi.isFinite()) continue
                val fpValues = ContentValues().apply {
                    put("room_id", roomId)
                    put("bssid", bssid)
                    put("mean_rssi", rssi.coerceIn(-110f, -10f))
                    put("sample_count", sampleCount.coerceAtLeast(1))
                    put("updated_at", now)
                }
                db.insertWithOnConflict(
                    ShutUpDatabase.TABLE_WIFI_FINGERPRINTS,
                    null,
                    fpValues,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
            savedRoom = RoomZone(
                id = roomId,
                buildingId = buildingId,
                floorNumber = floorNumber.coerceIn(-10, 150),
                name = cleanName,
                quietMode = quietMode,
                enabled = true,
                pressureHpa = pressureHpa?.takeIf { it.isFinite() },
                sampleCount = sampleCount.coerceAtLeast(1),
                createdAtMillis = now
            )
        } finally {
            db.endTransaction()
        }

        _rooms.value = queryRoomsInternal(buildingId = null)
        savedRoom!!
    }

    fun updateRoomFingerprints(roomId: Long, updatedRssi: Map<String, Float>) = synchronized(lock) {
        if (updatedRssi.isEmpty()) return@synchronized
        val db = database.writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            for ((rawBssid, rssi) in updatedRssi) {
                val bssid = rawBssid.trim().lowercase()
                if (bssid.isEmpty() || !rssi.isFinite()) continue
                val values = ContentValues().apply {
                    put("room_id", roomId)
                    put("bssid", bssid)
                    put("mean_rssi", rssi.coerceIn(-110f, -10f))
                    put("sample_count", 1)
                    put("updated_at", now)
                }
                db.insertWithOnConflict(
                    ShutUpDatabase.TABLE_WIFI_FINGERPRINTS,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.execSQL(
                "UPDATE ${ShutUpDatabase.TABLE_ROOMS} SET sample_count = sample_count + 1 WHERE id = ?",
                arrayOf(roomId.toString())
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _rooms.value = queryRoomsInternal(buildingId = null)
    }

    fun setRoomEnabled(roomId: Long, enabled: Boolean) = synchronized(lock) {
        val db = database.writableDatabase
        val values = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        db.update(ShutUpDatabase.TABLE_ROOMS, values, "id = ?", arrayOf(roomId.toString()))
        _rooms.value = queryRoomsInternal(buildingId = null)
    }

    fun updateRoomDetails(
        roomId: Long,
        name: String,
        floorNumber: Int,
        quietMode: QuietMode
    ) = synchronized(lock) {
        val cleanName = ZoneValidators.sanitizeName(name).ifEmpty { "Saved Room" }
        val db = database.writableDatabase
        val values = ContentValues().apply {
            put("name", cleanName)
            put("floor_number", floorNumber.coerceIn(-10, 150))
            put("quiet_mode", quietMode.name)
        }
        db.update(ShutUpDatabase.TABLE_ROOMS, values, "id = ?", arrayOf(roomId.toString()))
        _rooms.value = queryRoomsInternal(buildingId = null)
    }

    fun replaceRoomFingerprint(
        roomId: Long,
        meanRssiByBssid: Map<String, Float>,
        pressureHpa: Float?,
        sampleCount: Int
    ) = synchronized(lock) {
        if (meanRssiByBssid.isEmpty()) return@synchronized
        val db = database.writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete(ShutUpDatabase.TABLE_WIFI_FINGERPRINTS, "room_id = ?", arrayOf(roomId.toString()))
            for ((rawBssid, rssi) in meanRssiByBssid) {
                val bssid = rawBssid.trim().lowercase()
                if (bssid.isEmpty() || !rssi.isFinite()) continue
                val values = ContentValues().apply {
                    put("room_id", roomId)
                    put("bssid", bssid)
                    put("mean_rssi", rssi.coerceIn(-110f, -10f))
                    put("sample_count", sampleCount.coerceAtLeast(1))
                    put("updated_at", now)
                }
                db.insertWithOnConflict(
                    ShutUpDatabase.TABLE_WIFI_FINGERPRINTS,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            val roomValues = ContentValues().apply {
                put("sample_count", sampleCount.coerceAtLeast(1))
                if (pressureHpa != null && pressureHpa.isFinite()) {
                    put("pressure_hpa", pressureHpa)
                } else {
                    putNull("pressure_hpa")
                }
            }
            db.update(ShutUpDatabase.TABLE_ROOMS, roomValues, "id = ?", arrayOf(roomId.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _rooms.value = queryRoomsInternal(buildingId = null)
    }

    fun deleteRoom(roomId: Long) = synchronized(lock) {
        val db = database.writableDatabase
        db.delete(ShutUpDatabase.TABLE_ROOMS, "id = ?", arrayOf(roomId.toString()))
        _rooms.value = queryRoomsInternal(buildingId = null)
        _transitions.value = queryTransitionsInternal()
    }

    fun recordTransition(fromRoomId: Long, toRoomId: Long) = synchronized(lock) {
        if (fromRoomId == toRoomId || fromRoomId <= 0L || toRoomId <= 0L) return@synchronized
        val db = database.writableDatabase
        val now = System.currentTimeMillis()
        db.execSQL(
            """
            INSERT INTO ${ShutUpDatabase.TABLE_ROOM_TRANSITIONS}(from_room_id, to_room_id, transition_count, last_seen)
            VALUES (?, ?, 1, ?)
            ON CONFLICT(from_room_id, to_room_id) DO UPDATE SET
                transition_count = transition_count + 1,
                last_seen = excluded.last_seen
            """.trimIndent(),
            arrayOf(fromRoomId, toRoomId, now)
        )
        _transitions.value = queryTransitionsInternal()
    }

    private fun queryRoomsInternal(buildingId: Long?): List<RoomZone> {
        val db = database.readableDatabase
        val sql = if (buildingId == null) {
            "SELECT id, building_id, floor_number, name, quiet_mode, enabled, pressure_hpa, sample_count, created_at FROM ${ShutUpDatabase.TABLE_ROOMS} ORDER BY created_at DESC"
        } else {
            "SELECT id, building_id, floor_number, name, quiet_mode, enabled, pressure_hpa, sample_count, created_at FROM ${ShutUpDatabase.TABLE_ROOMS} WHERE building_id = ? ORDER BY created_at DESC"
        }
        val args = if (buildingId == null) null else arrayOf(buildingId.toString())
        val result = mutableListOf<RoomZone>()
        db.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    RoomZone(
                        id = cursor.getLong(0),
                        buildingId = cursor.getLong(1),
                        floorNumber = cursor.getInt(2),
                        name = cursor.getString(3),
                        quietMode = QuietMode.fromStorageKey(cursor.getString(4)),
                        enabled = cursor.getInt(5) == 1,
                        pressureHpa = if (cursor.isNull(6)) null else cursor.getFloat(6),
                        sampleCount = cursor.getInt(7),
                        createdAtMillis = cursor.getLong(8)
                    )
                )
            }
        }
        return result
    }

    private fun queryFingerprintsInternal(roomId: Long): List<WifiFingerprintEntry> {
        val db = database.readableDatabase
        val result = mutableListOf<WifiFingerprintEntry>()
        db.rawQuery(
            "SELECT id, room_id, bssid, mean_rssi, sample_count, updated_at FROM ${ShutUpDatabase.TABLE_WIFI_FINGERPRINTS} WHERE room_id = ?",
            arrayOf(roomId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    WifiFingerprintEntry(
                        id = cursor.getLong(0),
                        roomId = cursor.getLong(1),
                        bssid = cursor.getString(2),
                        meanRssiDbm = cursor.getFloat(3),
                        sampleCount = cursor.getInt(4),
                        updatedAtMillis = cursor.getLong(5)
                    )
                )
            }
        }
        return result
    }

    private fun queryTransitionsInternal(): List<RoomTransitionEdge> {
        val db = database.readableDatabase
        val result = mutableListOf<RoomTransitionEdge>()
        db.rawQuery(
            "SELECT from_room_id, to_room_id, transition_count, last_seen FROM ${ShutUpDatabase.TABLE_ROOM_TRANSITIONS} ORDER BY last_seen DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    RoomTransitionEdge(
                        fromRoomId = cursor.getLong(0),
                        toRoomId = cursor.getLong(1),
                        count = cursor.getInt(2),
                        lastSeenMillis = cursor.getLong(3)
                    )
                )
            }
        }
        return result
    }
}
