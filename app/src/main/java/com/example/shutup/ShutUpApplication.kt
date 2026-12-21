package com.example.shutup

import android.app.Application
import android.app.NotificationManager
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import com.example.shutup.data.local.ShutUpDatabase
import com.example.shutup.data.repository.RoomFingerprintRepository
import com.example.shutup.data.repository.ShutUpRepository
import com.example.shutup.engine.AudioModeController
import com.example.shutup.engine.GeofenceManager
import com.example.shutup.engine.ZoneEngineCoordinator
import com.example.shutup.engine.indoor.BarometerReader
import com.example.shutup.engine.indoor.IndoorRoomMonitor
import com.example.shutup.engine.indoor.MotionGate
import com.example.shutup.engine.indoor.WifiRssiSignalProvider
import com.example.shutup.engine.receivers.RingerModeChangeReceiver

/**
 * Lightweight manual dependency container for ShutUp.
 */
class ShutUpApplication : Application() {

    lateinit var database: ShutUpDatabase
        private set

    lateinit var repository: ShutUpRepository
        private set

    lateinit var roomRepository: RoomFingerprintRepository
        private set

    lateinit var audioModeController: AudioModeController
        private set

    lateinit var geofenceManager: GeofenceManager
        private set

    lateinit var zoneCoordinator: ZoneEngineCoordinator
        private set

    lateinit var indoorRoomMonitor: IndoorRoomMonitor
        private set

    private var ringerReceiver: RingerModeChangeReceiver? = null

    override fun onCreate() {
        super.onCreate()
        database = ShutUpDatabase(this)
        repository = ShutUpRepository(database)
        roomRepository = RoomFingerprintRepository(database)
        audioModeController = AudioModeController(this)
        geofenceManager = GeofenceManager(this, repository)
        zoneCoordinator = ZoneEngineCoordinator(repository, audioModeController)
        indoorRoomMonitor = IndoorRoomMonitor(
            signalProvider = WifiRssiSignalProvider(this),
            barometerReader = BarometerReader(this),
            motionGate = MotionGate(this),
            roomRepository = roomRepository,
            zoneCoordinator = zoneCoordinator
        )

        // Register dynamically so manual ringer/DND overrides are caught reliably on Android 15+
        val receiver = RingerModeChangeReceiver()
        val filter = IntentFilter().apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ringerReceiver = receiver
    }

    override fun onTerminate() {
        ringerReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onTerminate()
    }
}
