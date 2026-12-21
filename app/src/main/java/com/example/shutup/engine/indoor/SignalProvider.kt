package com.example.shutup.engine.indoor

import com.example.shutup.domain.classifier.IndoorScanSample

/**
 * Modular indoor signal provider abstraction.
 * v1 uses Multi-AP Wi-Fi RSSI (+ optional barometer). Future BLE beacons plug in here cleanly.
 */
interface SignalProvider {
    val name: String
    suspend fun scanOnce(pressureHpa: Float?): IndoorScanSample
}
