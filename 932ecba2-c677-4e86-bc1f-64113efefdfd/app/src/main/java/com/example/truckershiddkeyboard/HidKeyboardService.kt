package com.example.truckershiddkeyboard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import java.util.concurrent.Executors

class HidKeyboardService : Service() {

    companion object {
        private const val TAG = "HidKeyboardService"
        const val CHANNEL_ID = "hid_keyboard_channel"
        const val NOTIFICATION_ID = 1
        const val ACTION_START = "com.example.truckershiddkeyboard.action.START"
        const val ACTION_STOP = "com.example.truckershiddkeyboard.action.STOP"
    }

    private lateinit var binder: LocalBinder
    private var bluetoothHidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private val registered = java.util.concurrent.atomic.AtomicBoolean(false)
    private val executor = Executors.newCachedThreadPool()
    private var foregroundStarted = false

    // Callbacks for HID events
    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(device: BluetoothDevice?, registered: Boolean) {
            Log.d(TAG, "onAppStatusChanged device=$device registered=$registered")
            if (registered) {
                this@HidKeyboardService.registered.set(true)
            } else {
                this@HidKeyboardService.registered.set(false)
            }
            notifyListeners()
        }

        override fun onTransportConnectionStateChanged(device: BluetoothDevice?, connected: Boolean) {
            Log.d(TAG, "onTransportConnectionStateChanged device=$device connected=$connected")
            if (connected) {
                this@HidKeyboardService.connectedDevice = device
            } else {
                if (this@HidKeyboardService.connectedDevice == device) {
                    this@HidKeyboardService.connectedDevice = null
                }
            }
            notifyListeners()
        }

        // Report handling: not needed for a keyboard-only device, but must be provided
        override fun onGetReport(
            device: BluetoothDevice?,
            id: Int,
            type: Int,
            report: ByteArray?
        ): ByteArray? {
            Log.d(TAG, "onGetReport device=$device id=$id type=$type")
            // Return null to indicate no data
            return null
        }

        override fun onSetReport(
            device: BluetoothDevice?,
            id: Int,
            type: Int,
            report: ByteArray?
        ): Boolean {
            Log.d(TAG, "onSetReport device=$device id=$id type=$type")
            return false
        }
    }

    override fun onCreate() {
        super.onCreate()
        binder = LocalBinder()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startHid()
            ACTION_STOP -> stopHid()
        }
        return START_STICKY
    }

    private fun startHid() {
        Log.d(TAG, "startHid")
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter
        if (adapter == null) {
            Log.e(TAG, "Bluetooth not available")
            return
        }

        val profileListener = object : android.bluetooth.BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: android.bluetooth.BluetoothProfile) {
                Log.d(TAG, "onServiceConnected profile=$profile")
                if (profile == BluetoothProfile.HID_DEVICE) {
                    bluetoothHidDevice = proxy as BluetoothHidDevice
                    ensureForegroundAndRegister()
                } else {
                    Log.e(TAG, "Unexpected profile $profile")
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                Log.d(TAG, "onServiceDisconnected profile=$profile")
                if (profile == BluetoothProfile.HID_DEVICE) {
                    bluetoothHidDevice = null
                    registered.set(false)
                    notifyListeners()
                }
            }
        }

        adapter.getProfileProxy(this, profileListener, BluetoothProfile.HID_DEVICE)
    }

    private fun ensureForegroundAndRegister() {
        if (!foregroundStarted) {
            startForegroundNotification()
            foregroundStarted = true
        }
        registerApp()
    }

    private fun registerApp() {
        val hid = bluetoothHidDevice ?: return
        Log.d(TAG, "registerApp")

        val sdp = BluetoothHidDeviceAppSdpSettings(
            name = "TruckersHidKeyboard",
            description = "Truckers of Europe 2008 driving keyboard",
            provider = "Local",
            subclass = BluetoothHidDevice.SUBCLASS1_KEYBOARD,
            descriptor = BluetoothHidHelper.keyboardReportDescriptor()
        )

        val qos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_TYPE_BEST_EFFORT,
            800
        )

        val ok = hid.registerApp(sdp, null, qos, executor, hidCallback)
        Log.d(TAG, "registerApp result=$ok")
    }

    private fun stopHid() {
        Log.d(TAG, "stopHid")
        bluetoothHidDevice?.unregisterApp()
    }

    /**
     * Connect to a paired Bluetooth device that was discovered as a HID host.
     */
    fun connect(deviceAddress: String): Boolean {
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return false
        val adapter = bluetoothManager.adapter
        val device: BluetoothDevice? = try {
            adapter.getRemoteDevice(deviceAddress)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Invalid device address: $deviceAddress", e)
            null
        }
        if (device == null) return false

        Log.d(TAG, "connect to $deviceAddress")
        bluetoothHidDevice?.connect(device)
        return true
    }

    /**
     * Get the current connected device address, if any.
     */
    fun connectedDeviceAddress(): String? = connectedDevice?.address

    /**
     * Send a keyboard report via the current HID device.
     */
    fun sendReport(
        modifier: Byte = KeyMapper.MOD_NONE,
        vararg keys: Byte
    ): Boolean {
        val device = connectedDevice ?: return false
        val hid = bluetoothHidDevice ?: return false
        return BluetoothHidHelper.sendKeyboardReport(device, hid, modifier, *keys)
    }

    /**
     * Key down for a single key.
     */
    fun keyDown(keyCode: Byte, modifier: Byte = KeyMapper.MOD_NONE) {
        val device = connectedDevice ?: return
        val hid = bluetoothHidDevice ?: return
        BluetoothHidHelper.keyDown(device, hid, keyCode, modifier)
    }

    /**
     * Key up (release all).
     */
    fun keyUp() {
        val device = connectedDevice ?: return
        val hid = bluetoothHidDevice ?: return
        BluetoothHidHelper.keyUp(device, hid)
    }

    /**
     * Release all keys.
     */
    fun releaseAll() {
        keyUp()
    }

    /**
     * Whether the HID app is registered.
     */
    fun isRegistered(): Boolean = registered.get()

    /**
     * Whether a transport connection is active.
     */
    fun isConnected(): Boolean = connectedDevice != null

    // ---------- Listener ----------
    private val listeners = mutableSetOf<(Boolean, Boolean, String?) -> Unit>()

    fun addListener(listener: (Boolean, Boolean, String?) -> Unit) {
        listeners.add(listener)
        // Immediately notify with current state
        listener(registered.get(), connectedDevice != null, connectedDeviceAddress())
    }

    fun removeListener(listener: (Boolean, Boolean, String?) -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        val state = connectedDeviceAddress()
        listeners.forEach { it(registered.get(), connectedDevice != null, state) }
    }

    // ---------- Binder ----------
    inner class LocalBinder : Binder() {
        fun getService(): HidKeyboardService = this@HidKeyboardService
    }

    override fun onDestroy() {
        super.onDestroy()
        stopHid()
        unregisterReceiverIfAny()
    }

    private fun unregisterReceiverIfAny() {
        // No dynamic receivers in this minimal implementation
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HID Keyboard",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the Bluetooth HID keyboard connection alive"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Truckers HID Keyboard")
            .setContentText("Running in background to keep the Bluetooth keyboard connection")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    fun startForegroundNotification() {
        val notification = buildNotification()
        startForeground(NOTIFICATION_ID, notification)
    }

    fun updateNotification() {
        val notification = buildNotification()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }
}
