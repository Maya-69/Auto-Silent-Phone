package com.example.shutup.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local-only SQLite database for ShutUp.
 * All queries use parameterized placeholders to prevent injection and stay strictly on-device.
 */
class ShutUpDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_BUILDINGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                radius_meters REAL NOT NULL,
                quiet_mode TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                anchor_wifi_ssid TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ROOMS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                building_id INTEGER NOT NULL,
                floor_number INTEGER NOT NULL DEFAULT 0,
                name TEXT NOT NULL,
                quiet_mode TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                pressure_hpa REAL,
                sample_count INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                FOREIGN KEY (building_id) REFERENCES $TABLE_BUILDINGS(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rooms_building ON $TABLE_ROOMS(building_id)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WIFI_FINGERPRINTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                room_id INTEGER NOT NULL,
                bssid TEXT NOT NULL,
                mean_rssi REAL NOT NULL,
                sample_count INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL,
                UNIQUE(room_id, bssid),
                FOREIGN KEY (room_id) REFERENCES $TABLE_ROOMS(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_fp_room ON $TABLE_WIFI_FINGERPRINTS(room_id)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ROOM_TRANSITIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                from_room_id INTEGER NOT NULL,
                to_room_id INTEGER NOT NULL,
                transition_count INTEGER NOT NULL DEFAULT 1,
                last_seen INTEGER NOT NULL,
                UNIQUE(from_room_id, to_room_id),
                FOREIGN KEY (from_room_id) REFERENCES $TABLE_ROOMS(id) ON DELETE CASCADE,
                FOREIGN KEY (to_room_id) REFERENCES $TABLE_ROOMS(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_QUIET_EVENTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                zone_key TEXT NOT NULL,
                zone_name TEXT NOT NULL,
                event_type TEXT NOT NULL,
                detail TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_events_ts ON $TABLE_QUIET_EVENTS(timestamp DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ENGINE_STATE (
                state_key TEXT PRIMARY KEY,
                state_value TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 initial schema; add safe non-destructive ALTER migrations in future versions.
    }

    companion object {
        const val DB_NAME = "shutup_local.db"
        const val DB_VERSION = 1

        const val TABLE_BUILDINGS = "buildings"
        const val TABLE_ROOMS = "rooms"
        const val TABLE_WIFI_FINGERPRINTS = "wifi_fingerprints"
        const val TABLE_ROOM_TRANSITIONS = "room_transitions"
        const val TABLE_QUIET_EVENTS = "quiet_events"
        const val TABLE_ENGINE_STATE = "engine_state"
    }
}
