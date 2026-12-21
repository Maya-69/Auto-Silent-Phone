package com.example.shutup.data.repository

import android.content.ContentValues
import com.example.shutup.data.local.ShutUpDatabase
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.QuietEvent
import com.example.shutup.domain.model.QuietEventType
import com.example.shutup.domain.model.RoomZone
import com.example.shutup.domain.model.ZoneValidators
import com.example.shutup.platform.QuietMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for local buildings, rooms, quiet events, and engine state.
 * Synchronized writes + StateFlow snapshots keep UI and background receivers consistent.
 */
class ShutUpRepository(private val database: ShutUpDatabase) {

    private val lock = Any()

    private val _buildings = MutableStateFlow<List<BuildingZone>>(emptyList())
    val buildings: StateFlow<List<BuildingZone>> = _buildings.asStateFlow()

    private val _rooms = MutableStateFlow<List<RoomZone>>(emptyList())
    val rooms: StateFlow<List<RoomZone>> = _rooms.asStateFlow()

    private val _events = MutableStateFlow<List<QuietEvent>>(emptyList())
    val events: StateFlow<List<QuietEvent>> = _events.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        synchronized(lock) {
            _buildings.value = queryBuildingsInternal()
            _rooms.value = queryRoomsInternal()
            _events.value = queryEventsInternal(limit = 50)
        }
    }

    fun getBuildingsSync(): List<BuildingZone> = synchronized(lock) {
        queryBuildingsInternal()
    }

    fun getBuildingByIdSync(id: Long): BuildingZone? = synchronized(lock) {
        val db = database.readableDatabase
        db.rawQuery(
            "SELECT id, name, latitude, longitude, radius_meters, quiet_mode, enabled, anchor_wifi_ssid, created_at FROM ${ShutUpDatabase.TABLE_BUILDINGS} WHERE id = ? LIMIT 1",
            arrayOf(id.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else readBuilding(cursor)
        }
    }

    fun insertBuilding(zone: BuildingZone): BuildingZone = synchronized(lock) {
        val db = database.writableDatabase
        val values = ContentValues().apply {
            put("name", ZoneValidators.sanitizeName(zone.name))
            put("latitude", zone.latitude)
            put("longitude", zone.longitude)
            put("radius_meters", ZoneValidators.clampRadius(zone.radiusMeters))
            put("quiet_mode", zone.quietMode.name)
            put("enabled", if (zone.enabled) 1 else 0)
            put("anchor_wifi_ssid", zone.anchorWifiSsid?.trim()?.takeIf { it.isNotEmpty() })
            put("created_at", zone.createdAtMillis)
        }
        val rowId = db.insertOrThrow(ShutUpDatabase.TABLE_BUILDINGS, null, values)
        val saved = zone.copy(id = rowId)
        _buildings.value = queryBuildingsInternal()
        saved
    }

    fun setBuildingEnabled(id: Long, enabled: Boolean) = synchronized(lock) {
        val db = database.writableDatabase
        val values = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        db.update(ShutUpDatabase.TABLE_BUILDINGS, values, "id = ?", arrayOf(id.toString()))
        _buildings.value = queryBuildingsInternal()
    }

    fun updateBuildingQuietMode(id: Long, mode: QuietMode) = synchronized(lock) {
        val db = database.writableDatabase
        val values = ContentValues().apply { put("quiet_mode", mode.name) }
        db.update(ShutUpDatabase.TABLE_BUILDINGS, values, "id = ?", arrayOf(id.toString()))
        _buildings.value = queryBuildingsInternal()
    }

    fun deleteBuilding(id: Long) = synchronized(lock) {
        val db = database.writableDatabase
        db.delete(ShutUpDatabase.TABLE_BUILDINGS, "id = ?", arrayOf(id.toString()))
        _buildings.value = queryBuildingsInternal()
        _rooms.value = queryRoomsInternal()
    }

    fun recordEvent(
        zoneKey: String,
        zoneName: String,
        type: QuietEventType,
        detail: String
    ) = synchronized(lock) {
        val db = database.writableDatabase
        val values = ContentValues().apply {
            put("zone_key", zoneKey)
            put("zone_name", zoneName.take(80))
            put("event_type", type.name)
            put("detail", detail.take(200))
            put("timestamp", System.currentTimeMillis())
        }
        db.insert(ShutUpDatabase.TABLE_QUIET_EVENTS, null, values)
        // Trim event history so local DB stays tiny
        db.execSQL(
            """
            DELETE FROM ${ShutUpDatabase.TABLE_QUIET_EVENTS}
            WHERE id NOT IN (
                SELECT id FROM ${ShutUpDatabase.TABLE_QUIET_EVENTS}
                ORDER BY timestamp DESC LIMIT 200
            )
            """.trimIndent()
        )
        _events.value = queryEventsInternal(limit = 50)
    }

    fun getEngineState(key: String): String? = synchronized(lock) {
        val db = database.readableDatabase
        db.rawQuery(
            "SELECT state_value FROM ${ShutUpDatabase.TABLE_ENGINE_STATE} WHERE state_key = ? LIMIT 1",
            arrayOf(key)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    fun putEngineState(key: String, value: String?) = synchronized(lock) {
        val db = database.writableDatabase
        if (value == null) {
            db.delete(ShutUpDatabase.TABLE_ENGINE_STATE, "state_key = ?", arrayOf(key))
        } else {
            val values = ContentValues().apply {
                put("state_key", key)
                put("state_value", value)
            }
            db.insertWithOnConflict(
                ShutUpDatabase.TABLE_ENGINE_STATE,
                null,
                values,
                android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE
            )
        }
    }

    private fun queryBuildingsInternal(): List<BuildingZone> {
        val db = database.readableDatabase
        val result = mutableListOf<BuildingZone>()
        db.rawQuery(
            "SELECT id, name, latitude, longitude, radius_meters, quiet_mode, enabled, anchor_wifi_ssid, created_at FROM ${ShutUpDatabase.TABLE_BUILDINGS} ORDER BY created_at DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readBuilding(cursor))
            }
        }
        return result
    }

    private fun readBuilding(cursor: android.database.Cursor): BuildingZone = BuildingZone(
        id = cursor.getLong(0),
        name = cursor.getString(1),
        latitude = cursor.getDouble(2),
        longitude = cursor.getDouble(3),
        radiusMeters = cursor.getFloat(4),
        quietMode = QuietMode.fromStorageKey(cursor.getString(5)),
        enabled = cursor.getInt(6) == 1,
        anchorWifiSsid = cursor.getString(7),
        createdAtMillis = cursor.getLong(8)
    )

    private fun queryRoomsInternal(): List<RoomZone> {
        val db = database.readableDatabase
        val result = mutableListOf<RoomZone>()
        db.rawQuery(
            "SELECT id, building_id, floor_number, name, quiet_mode, enabled, pressure_hpa, sample_count, created_at FROM ${ShutUpDatabase.TABLE_ROOMS} ORDER BY created_at DESC",
            null
        ).use { cursor ->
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

    private fun queryEventsInternal(limit: Int): List<QuietEvent> {
        val db = database.readableDatabase
        val result = mutableListOf<QuietEvent>()
        db.rawQuery(
            "SELECT id, zone_key, zone_name, event_type, detail, timestamp FROM ${ShutUpDatabase.TABLE_QUIET_EVENTS} ORDER BY timestamp DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val rawType = cursor.getString(3)
                val type = QuietEventType.entries.firstOrNull { it.name == rawType }
                    ?: QuietEventType.APPLIED_MODE
                result.add(
                    QuietEvent(
                        id = cursor.getLong(0),
                        zoneKey = cursor.getString(1),
                        zoneName = cursor.getString(2),
                        eventType = type,
                        detail = cursor.getString(4),
                        timestampMillis = cursor.getLong(5)
                    )
                )
            }
        }
        return result
    }
}
