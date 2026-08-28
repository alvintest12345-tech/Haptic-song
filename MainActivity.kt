package com.example.basshaptics

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var startStopButton: Button
    private lateinit var sensitivitySeekBar: SeekBar
    private lateinit var strengthSeekBar: SeekBar

    private var running = false

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            launchService(result.resultCode, result.data!!)
        } else {
            setRunningUi(false)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            requestProjection()
        } else {
            statusText.text = "Status: Microphone/notification permission is required"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        startStopButton = findViewById(R.id.startStopButton)
        sensitivitySeekBar = findViewById(R.id.sensitivitySeekBar)
        strengthSeekBar = findViewById(R.id.strengthSeekBar)

        running = AudioCaptureService.isRunning
        setRunningUi(running)

        startStopButton.setOnClickListener {
            if (running) {
                stopCapture()
            } else {
                ensurePermissionsThenStart()
            }
        }
    }

    private fun ensurePermissionsThenStart() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (needed.isEmpty()) {
            requestProjection()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun requestProjection() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun launchService(resultCode: Int, data: Intent) {
        val sensitivity = sensitivitySeekBar.progress / 100f
        val strength = strengthSeekBar.progress / 100f

        val serviceIntent = Intent(this, AudioCaptureService::class.java).apply {
            putExtra(AudioCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(AudioCaptureService.EXTRA_RESULT_DATA, data)
            putExtra(AudioCaptureService.EXTRA_SENSITIVITY, sensitivity)
            putExtra(AudioCaptureService.EXTRA_STRENGTH, strength)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        setRunningUi(true)
    }

    private fun stopCapture() {
        val stopIntent = Intent(this, AudioCaptureService::class.java).apply {
            action = AudioCaptureService.ACTION_STOP
        }
        startService(stopIntent)
        setRunningUi(false)
    }

    private fun setRunningUi(isRunning: Boolean) {
        running = isRunning
        startStopButton.text = if (isRunning) "Stop" else "Start"
        statusText.text = if (isRunning) "Status: Listening for bass" else "Status: Stopped"
    }
}
