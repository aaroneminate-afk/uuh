package com.example.truckershiddkeyboard

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.truckershiddkeyboard.databinding.ActivityMainBinding

/**
 * Main landscape activity for the Truckers HID Keyboard app.
 *
 * Shows a large steering area on the left and a grouped button grid on the right.
 * Supports touch-drag steering and tilt/gyro steering (toggle in settings).
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val LOG_TAG = "MainActivity"
        private const val REQUEST_BLUETOOTH_CONNECT = 1001
        private const val TILT_SAMPLE_WINDOW_MS = 80L
    }

    private lateinit var binding: ActivityMainBinding
    private var hidService: HidKeyboardService? = null
    private var isServiceBound = false
    private var discoveredDeviceAddress: String? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val connectOk = permissions[ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.BLUETOOTH_CONNECT
        )] == PackageManager.PERMISSION_GRANTED
        if (connectOk) {
            startHidService()
        } else {
            showStatus("Permission denied - keyboard disabled")
        }
    }

    private val discoverableReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> {
                    val mode = intent.getIntExtra(BluetoothAdapter.EXTRA_SCAN_MODE, -1)
                    updateDiscoverableUI(mode)
                }
            }
        }
    }

    // Tilt / gyro steering
    private var sensorManager: SensorManager? = null
    private var tiltSensor: Sensor? = null
    private var sensorEventListener: SensorEventListener? = null
    private var tiltEnabled = false
    private var tiltActive = false
    private val tiltHistory = ArrayDeque<Pair<Long, Float>>(capacity = 100)

    // Touch-drag steering state
    private var steeringActive = false
    private var steeringStartX = 0f
    private var lastSteerX = 0f
    private var lastSteerKey: String? = null

    private val tiltLooper = Looper.getMainLooper()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setupViews()
        setupDiscoverableReceiver()
        checkBluetoothPermissions()
        bindHidService()
        setupSettingsPanel()
        setupButtonGrid()
        setupSteering()
        updateStatusUI()
    }

    private fun setupViews() {
        binding.btnMakeDiscoverable.setOnClickListener { makeDiscoverable() }
        binding.btnConnect.setOnClickListener { selectDevice() }
        binding.btnSettings.setOnClickListener { toggleSettings() }
        binding.btnSettingsClose.setOnClickListener { toggleSettings() }
        binding.statusIcon.setImageResource(R.drawable.ic_keyboard)
    }

    private fun setupDiscoverableReceiver() {
        val filter = IntentFilter(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
        registerReceiver(discoverableReceiver, filter)
    }

    private fun checkBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when {
                ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED -> {
                    startHidService()
                }
                shouldShowRequestPermissionRationale(
                    android.Manifest.permission.BLUETOOTH_CONNECT
                ) -> {
                    showStatus("Bluetooth permission needed for keyboard")
                    requestBluetoothConnectPermission()
                }
                else -> {
                    requestBluetoothConnectPermission()
                }
            }
        } else {
            // Pre-S: BLUETOOTH_CONNECT not needed
            startHidService()
        }
    }

    private fun requestBluetoothConnectPermission() {
        permissionLauncher.launch(
            arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT)
        )
    }

    private fun startHidService() {
        val intent = Intent(this, HidKeyboardService::class.java).apply {
            action = HidKeyboardService.ACTION_START
        }
        startForegroundService(intent)
        startForegroundNotificationCompat()
    }

    private fun startForegroundNotificationCompat() {
        try {
            val notification = android.app.Notification.Builder(this, HidKeyboardService.CHANNEL_ID)
                .setContentTitle("Truckers HID Keyboard")
                .setContentText("Running in background")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setOngoing(true)
                .build()
            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager.notify(HidKeyboardService.NOTIFICATION_ID, notification)
        } catch (_: Exception) {
            // Fallback handled by service itself
        }
    }

    // ---------- Service binding ----------
    private val binderConnection = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: android.os.IBinder?) {
            val binder = service as HidKeyboardService.LocalBinder
            hidService = binder.getService()
            isServiceBound = true
            hidService?.addListener { registered, connected, address ->
                updateStatusUI()
                discoveredDeviceAddress = address
            }
            updateStatusUI()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isServiceBound = false
            hidService = null
            updateStatusUI()
        }
    }

    private fun bindHidService() {
        val intent = Intent(this, HidKeyboardService::class.java)
        bindService(intent, binderConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        unbindService(binderConnection)
        isServiceBound = false
        hidService = null
        unregisterReceiver(discoverableReceiver)
        stopTiltSteering()
    }

    // ---------- Status UI ----------
    private fun updateStatusUI() {
        val registered = hidService?.isRegistered() ?: false
        val connected = hidService?.isConnected() ?: false
        val address = hidService?.connectedDeviceAddress()

        if (!isServiceBound) {
            binding.statusText.text = "Service starting…"
            binding.statusIcon.setColorFilter(android.graphics.Color.GRAY)
            return
        }

        if (!registered) {
            binding.statusText.text = "HID not registered"
            binding.statusIcon.setImageResource(R.drawable.ic_cancel)
            binding.btnConnect.isEnabled = false
            return
        }

        if (!connected) {
            binding.statusText.text = "Not connected"
            binding.statusIcon.setImageResource(R.drawable.ic_bluetooth)
            binding.btnConnect.isEnabled = discoveredDeviceAddress != null
            return
        }

        binding.statusText.text = "Connected"
        binding.statusIcon.setImageResource(R.drawable.ic_connect)
        binding.btnConnect.isEnabled = false
    }

    private fun showStatus(msg: String) {
        binding.statusText.text = msg
    }

    private fun updateDiscoverableUI(mode: Int) {
        when (mode) {
            BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE -> {
                binding.btnMakeDiscoverable.text = "Discoverable"
                Toast.makeText(this, "Discoverable", Toast.LENGTH_SHORT).show()
            }
            BluetoothAdapter.SCAN_MODE_CONNECTABLE -> {
                binding.btnMakeDiscoverable.text = "Make discoverable"
                Toast.makeText(this, "Not discoverable", Toast.LENGTH_SHORT).show()
            }
            BluetoothAdapter.SCAN_MODE_NONE -> {
                binding.btnMakeDiscoverable.text = "Make discoverable"
                Toast.makeText(this, "Bluetooth off", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------- Discoverable ----------
    private fun makeDiscoverable() {
        val adapter = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?.adapter ?: return
        if (adapter.isEnabled.not()) {
            Toast.makeText(this, "Turn on Bluetooth first", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
            }
            startActivity(intent)
        } catch (_: SecurityException) {
            Toast.makeText(this, "Cannot make discoverable", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Device selection ----------
    private fun selectDevice() {
        // In a minimal implementation, we rely on the user pairing from Windows.
        // Here we just remind the user.
        Toast.makeText(this, "Pair from Windows Bluetooth settings", Toast.LENGTH_LONG).show()
    }

    // ---------- Steering ----------
    private fun setupSteering() {
        sensorManager = getSystemService(SensorManager::class.java)
        tiltSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        tiltEnabled = binding.radioTiltGyro.isChecked

        binding.steeringPanel.setOnTouchListener { _, event ->
            onSteeringTouch(event)
            true
        }
    }

    private fun onSteeringTouch(event: MotionEvent): Boolean {
        if (!tiltEnabled) {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    steeringActive = true
                    steeringStartX = event.x
                    lastSteerX = event.x
                    sendSteering(0f)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - lastSteerX
                    lastSteerX = event.x
                    val normalized = clamp((event.x - steeringStartX) / widthFraction(), -1f, 1f)
                    sendSteering(normalized)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    steeringActive = false
                    releaseSteering()
                }
            }
        }
        return true
    }

    private fun widthFraction(): Float = binding.steeringPanel.width.toFloat().coerceAtLeast(1f)

    private fun clamp(v: Float, min: Float, max: Float): Float = v.coerceIn(min, max)

    private fun sendSteering(normalized: Float) {
        val threshold = sensitivityThreshold()
        if (kahanMagnitude(normalized) < threshold) {
            releaseSteering()
            return
        }
        val dir = if (normalized < 0) "left" else "right"
        val keyId = if (binding.radioArrowKeys.isChecked) {
            if (dir == "left") "steerLeftArrow" else "steerRightArrow"
        } else {
            if (dir == "left") "steerLeft" else "steerRight"
        }
        val (modifier, keyCode) = KeyMapper.bindFor(keyId)
        if (lastSteerKey != keyId) {
            // Release previous key before switching
            releaseSteeringKey()
            hidService?.keyDown(keyCode, modifier)
            lastSteerKey = keyId
        }
    }

    private fun kahanMagnitude(v: Float): Float = kahanAbs(v)

    private fun kahanAbs(v: Float): Float = if (v < 0) -v else v

    private fun sensitivityThreshold(): Float {
        val sens = sensitivityValue()
        // sensitivity 1 -> threshold 0.15, sensitivity 5 -> threshold 0.05
        return 0.15f - (sens - 1f) * 0.025f
    }

    private fun sensitivityValue(): Float {
        return binding.sensitivitySlider.value
    }

    private fun releaseSteering() {
        releaseSteeringKey()
        lastSteerKey = null
    }

    private fun releaseSteeringKey() {
        hidService?.keyUp()
    }

    // ---------- Tilt steering ----------
    private fun setupTiltSteering() {
        if (tiltSensor == null) return
        sensorEventListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (!tiltEnabled) return
                val value = if (event.sensor.type == Sensor.TYPE_GRAVITY) {
                    event.values[0]
                } else {
                    event.values[0]
                }
                val now = System.currentTimeMillis()
                tiltHistory.addLast(now to value)
                // keep window
                while (tiltHistory.isNotEmpty() && now - tiltHistory.first.first > TILT_SAMPLE_WINDOW_MS * 5) {
                    tiltHistory.removeFirst()
                }
                if (!tiltActive && kahanMagnitude(averageTilt()) < tiltThreshold()) {
                    return
                }
                tiltActive = true
                val avg = averageTilt()
                val normalized = clamp(avg / 8f, -1f, 1f)
                if (kahanMagnitude(normalized) >= sensitivityThreshold()) {
                    val dir = if (normalized < 0) "left" else "right"
                    val keyId = if (binding.radioArrowKeys.isChecked) {
                        if (dir == "left") "steerLeftArrow" else "steerRightArrow"
                    } else {
                        if (dir == "left") "steerLeft" else "steerRight"
                    }
                    val (modifier, keyCode) = KeyMapper.bindFor(keyId)
                    if (lastSteerKey != keyId) {
                        releaseSteeringKey()
                        hidService?.keyDown(keyCode, modifier)
                        lastSteerKey = keyId
                    }
                } else {
                    releaseSteering()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorManager?.registerListener(
            sensorEventListener!!,
            tiltSensor!!,
            SensorManager.SENSOR_DELAY_GAME
        )
    }

    private fun averageTilt(): Float {
        if (tiltHistory.isEmpty()) return 0f
        var sum = 0f
        for ((_, v) in tiltHistory) sum += v
        return sum / tiltHistory.size
    }

    private fun tiltThreshold(): Float = 0.3f

    private fun stopTiltSteering() {
        if (sensorEventListener != null && tiltSensor != null) {
            sensorManager?.unregisterListener(sensorEventListener!!, tiltSensor!!)
        }
        tiltActive = false
        tiltHistory.clear()
        releaseSteering()
    }

    // ---------- Settings ----------
    private fun setupSettingsPanel() {
        binding.radioTouchDrag.setOnClickListener {
            binding.radioTiltGyro.isChecked = false
            tiltEnabled = false
            stopTiltSteering()
            Toast.makeText(this, "Touch drag steering", Toast.LENGTH_SHORT).show()
        }
        binding.radioTiltGyro.setOnClickListener {
            binding.radioTouchDrag.isChecked = false
            tiltEnabled = true
            setupTiltSteering()
            Toast.makeText(this, "Tilt/gyro steering", Toast.LENGTH_SHORT).show()
        }
        binding.sensitivitySlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                binding.sensitivityValue.text = value.toString()
            }
        }
    }

    private fun toggleSettings() {
        val isVisible = binding.settingsPanel.visibility == View.VISIBLE
        binding.settingsPanel.visibility = if (isVisible) View.GONE else View.VISIBLE
    }

    // ---------- Button grid ----------
    private fun setupButtonGrid() {
        // Driving
        binding.btnThrottle.setOnTouchListener { v, event -> onButtonTouch(v, event, "throttle") }
        binding.btnBrake.setOnTouchListener { v, event -> onButtonTouch(v, event, "brake") }
        binding.btnShiftUp.setOnTouchListener { v, event -> onButtonTouch(v, event, "shiftUp") }
        binding.btnShiftDown.setOnTouchListener { v, event -> onButtonTouch(v, event, "shiftDown") }
        binding.btnEngine.setOnTouchListener { v, event -> onButtonTouch(v, event, "engine") }
        binding.btnParkingBrake.setOnTouchListener { v, event -> onButtonTouch(v, event, "parkingBrake") }
        binding.btnExhaustBrake.setOnTouchListener { v, event -> onButtonTouch(v, event, "exhaustBrake") }
        binding.btnRetarderDown.setOnTouchListener { v, event -> onButtonTouch(v, event, "retarderDown") }
        binding.btnRetarderUp.setOnTouchListener { v, event -> onButtonTouch(v, event, "retarderUp") }
        binding.btnCruise.setOnTouchListener { v, event -> onButtonTouch(v, event, "cruise") }
        binding.btnDashboard.setOnTouchListener { v, event -> onButtonTouch(v, event, "dashboard") }

        // Lights
        binding.btnIndicatorLeft.setOnTouchListener { v, event -> onButtonTouch(v, event, "indicatorLeft") }
        binding.btnIndicatorRight.setOnTouchListener { v, event -> onButtonTouch(v, event, "indicatorRight") }
        binding.btnHazard.setOnTouchListener { v, event -> onButtonTouch(v, event, "hazard") }
        binding.btnLightModes.setOnTouchListener { v, event -> onButtonTouch(v, event, "lightModes") }
        binding.btnHighBeams.setOnTouchListener { v, event -> onButtonTouch(v, event, "highBeams") }
        binding.btnBeacon.setOnTouchListener { v, event -> onButtonTouch(v, event, "beacon") }
        binding.btnLightHorn.setOnTouchListener { v, event -> onButtonTouch(v, event, "lightHorn") }

        // Horns/wipers
        binding.btnHorn.setOnTouchListener { v, event -> onButtonTouch(v, event, "horn") }
        binding.btnAirHorn.setOnTouchListener { v, event -> onButtonTouch(v, event, "airHorn") }
        binding.btnWipers.setOnTouchListener { v, event -> onButtonTouch(v, event, "wipers") }

        // Camera
        binding.btnCam1.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam1") }
        binding.btnCam2.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam2") }
        binding.btnCam3.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam3") }
        binding.btnCam4.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam4") }
        binding.btnCam5.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam5") }
        binding.btnCam6.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam6") }
        binding.btnCam7.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam7") }
        binding.btnCam8.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam8") }
        binding.btnCam9.setOnTouchListener { v, event -> onButtonTouch(v, event, "cam9") }
        binding.btnRotateCcw.setOnTouchListener { v, event -> onButtonTouch(v, event, "rotateCcw") }
        binding.btnRotateCw.setOnTouchListener { v, event -> onButtonTouch(v, event, "rotateCw") }
        binding.btnNumpad0.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad0") }
        binding.btnNumpad1.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad1") }
        binding.btnNumpad3.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad3") }
        binding.btnNumpad5.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad5") }
        binding.btnNumpad7.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad7") }
        binding.btnNumpad8.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad8") }
        binding.btnNumpad9.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpad9") }
        binding.btnNumpadDiv.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpadDiv") }
        binding.btnNumpadMult.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpadMult") }
        binding.btnNumpadAdd.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpadAdd") }
        binding.btnNumpadSub.setOnTouchListener { v, event -> onButtonTouch(v, event, "numpadSub") }

        // Misc
        binding.btnF1.setOnTouchListener { v, event -> onButtonTouch(v, event, "f1") }
        binding.btnF2.setOnTouchListener { v, event -> onButtonTouch(v, event, "f2") }
        binding.btnF3.setOnTouchListener { v, event -> onButtonTouch(v, event, "f3") }
        binding.btnF4.setOnTouchListener { v, event -> onButtonTouch(v, event, "f4") }
        binding.btnF5.setOnTouchListener { v, event -> onButtonTouch(v, event, "f5") }
        binding.btnF6.setOnTouchListener { v, event -> onButtonTouch(v, event, "f6") }
        binding.btnF7.setOnTouchListener { v, event -> onButtonTouch(v, event, "f7") }
        binding.btnF8.setOnTouchListener { v, event -> onButtonTouch(v, event, "f8") }
        binding.btnConfirm.setOnTouchListener { v, event -> onButtonTouch(v, event, "confirm") }
        binding.btnTrailer.setOnTouchListener { v, event -> onButtonTouch(v, event, "trailer") }
        binding.btnAudio.setOnTouchListener { v, event -> onButtonTouch(v, event, "audio") }
        binding.btnWorldMap.setOnTouchListener { v, event -> onButtonTouch(v, event, "worldMap") }
        binding.btnGarage.setOnTouchListener { v, event -> onButtonTouch(v, event, "garage") }
        binding.btnPause.setOnTouchListener { v, event -> onButtonTouch(v, event, "pause") }
        binding.btnQuickSave.setOnTouchListener { v, event -> onButtonTouch(v, event, "quickSave") }
        binding.btnScreenshot.setOnTouchListener { v, event -> onButtonTouch(v, event, "screenshot") }
        binding.btnEsc.setOnTouchListener { v, event -> onButtonTouch(v, event, "esc") }
        binding.btnBackspace.setOnTouchListener { v, event -> onButtonTouch(v, event, "backspace") }
        binding.btnEnter.setOnTouchListener { v, event -> onButtonTouch(v, event, "enter") }
    }

    private fun onButtonTouch(view: View, event: MotionEvent, keyId: String): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val (modifier, keyCode) = KeyMapper.bindFor(keyId)
                hidService?.keyDown(keyCode, modifier)
                view.alpha = 0.75f
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                hidService?.keyUp()
                view.alpha = 1f
            }
        }
        return true
    }

    // ---------- Orientation ----------
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Keep landscape; force if needed
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }

    override fun onResume() {
        super.onResume()
        // Re-check permission on resume
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestBluetoothConnectPermission()
            }
        }
    }
}
