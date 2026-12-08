package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.util.SparseArray
import androidx.core.content.ContextCompat
import com.example.model.AudioOutputRoute
import com.example.model.BluetoothEnvironmentState
import com.example.model.HardwareCapabilities
import com.example.model.HardwareTransport
import com.example.model.NodeConnectionState
import com.example.model.PowerProfile
import com.example.model.SpeakerNode
import com.example.model.TelemetryEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BluetoothSyncManager(private val context: Context) {

  companion object {
    const val MAX_SIMULTANEOUS_SLOTS = 3

    private val BATTERY_SERVICE_UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    private val BATTERY_LEVEL_CHAR_UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    private val DEVICE_INFO_SERVICE_UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
    private val MANUFACTURER_NAME_CHAR_UUID =
      UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
  private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
  private val audioManager = context.getSystemService(AudioManager::class.java)

  private val connectedGatts = ConcurrentHashMap<String, BluetoothGatt>()
  private val deviceLookup = ConcurrentHashMap<String, BluetoothDevice>()
  private val pendingReads = ConcurrentHashMap<String, ArrayDeque<BluetoothGattCharacteristic>>()
  private val operationStartNs = ConcurrentHashMap<String, Long>()
  private val slotAssignments = ConcurrentHashMap<String, Int>()
  private val eventCounter = AtomicLong(1L)
  private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

  private val _environmentState = MutableStateFlow(BluetoothEnvironmentState.PERMISSION_REQUIRED)
  val environmentState: StateFlow<BluetoothEnvironmentState> = _environmentState.asStateFlow()

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  private val _nodes = MutableStateFlow<List<SpeakerNode>>(emptyList())
  val nodes: StateFlow<List<SpeakerNode>> = _nodes.asStateFlow()

  private val _audioRoutes = MutableStateFlow<List<AudioOutputRoute>>(emptyList())
  val audioRoutes: StateFlow<List<AudioOutputRoute>> = _audioRoutes.asStateFlow()

  private val _capabilities = MutableStateFlow(HardwareCapabilities())
  val capabilities: StateFlow<HardwareCapabilities> = _capabilities.asStateFlow()

  private val _telemetryEvents = MutableStateFlow<List<TelemetryEvent>>(emptyList())
  val telemetryEvents: StateFlow<List<TelemetryEvent>> = _telemetryEvents.asStateFlow()

  private var currentProfile: PowerProfile = PowerProfile.LOW_LATENCY
  private var isForegroundActive: Boolean = true
  private var scanTimeoutJob: Job? = null
  private var heartbeatJob: Job? = null
  private var activeScanner: BluetoothLeScanner? = null
  private var receiversRegistered = false

  private val bluetoothReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        when (intent?.action) {
          BluetoothAdapter.ACTION_STATE_CHANGED -> {
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            if (state == BluetoothAdapter.STATE_OFF) {
              stopScan()
              disconnectAllNodes()
              logEvent("BT_RADIO", "Bluetooth adapter turned off", isWarning = true)
            } else if (state == BluetoothAdapter.STATE_ON) {
              logEvent("BT_RADIO", "Bluetooth adapter active")
            }
            refreshEnvironment()
          }
          BluetoothDevice.ACTION_BOND_STATE_CHANGED,
          BluetoothDevice.ACTION_ACL_CONNECTED,
          BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
            refreshBondedAndConnectedDevices()
          }
        }
      }
    }

  private val audioDeviceCallback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        refreshAudioOutputRoutes()
        addedDevices?.forEach { info ->
          if (isBluetoothAudioType(info.type)) {
            logEvent("AUDIO_ROUTE", "Audio output linked: ${info.productName}")
          }
        }
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        refreshAudioOutputRoutes()
        removedDevices?.forEach { info ->
          if (isBluetoothAudioType(info.type)) {
            logEvent("AUDIO_ROUTE", "Audio output removed: ${info.productName}", isWarning = true)
          }
        }
      }
    }

  private val scanCallback =
    object : ScanCallback() {
      override fun onScanResult(callbackType: Int, result: ScanResult) {
        handleScanResult(result)
      }

      override fun onBatchScanResults(results: MutableList<ScanResult>) {
        results.forEach { handleScanResult(it) }
      }

      override fun onScanFailed(errorCode: Int) {
        _isScanning.value = false
        logEvent("BLE_SCAN", "BLE scan error code $errorCode", isWarning = true)
      }
    }

  init {
    registerSystemMonitors()
    refreshCapabilities()
    refreshAudioOutputRoutes()
    refreshEnvironment()
  }

  private fun registerSystemMonitors() {
    if (!receiversRegistered) {
      val filter =
        IntentFilter().apply {
          addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
          addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
          addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
          addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
      ContextCompat.registerReceiver(
        context,
        bluetoothReceiver,
        filter,
        ContextCompat.RECEIVER_EXPORTED,
      )
      audioManager?.registerAudioDeviceCallback(audioDeviceCallback, null)
      receiversRegistered = true
    }
  }

  fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
      )
    } else {
      arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
      )
    }

  fun hasRequiredPermissions(): Boolean =
    requiredPermissions().all { permission ->
      ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

  fun refreshEnvironment() {
    val adapter = bluetoothAdapter
    val nextState =
      when {
        adapter == null -> BluetoothEnvironmentState.UNSUPPORTED
        !hasRequiredPermissions() -> BluetoothEnvironmentState.PERMISSION_REQUIRED
        !adapter.isEnabled -> BluetoothEnvironmentState.DISABLED
        else -> BluetoothEnvironmentState.READY
      }
    _environmentState.value = nextState
    refreshCapabilities()
    refreshAudioOutputRoutes()
    if (nextState == BluetoothEnvironmentState.READY) {
      refreshBondedAndConnectedDevices()
    }
  }

  fun setPowerProfile(profile: PowerProfile) {
    if (currentProfile == profile) return
    currentProfile = profile
    logEvent(
      "POWER_PROFILE",
      "Switched to ${profile.label} (${profile.gattIntervalMs}ms GATT cycle)",
    )
    if (hasConnectPermission()) {
      val priority =
        if (profile == PowerProfile.LOW_LATENCY) {
          BluetoothGatt.CONNECTION_PRIORITY_HIGH
        } else {
          BluetoothGatt.CONNECTION_PRIORITY_BALANCED
        }
      connectedGatts.values.forEach { gatt ->
        try {
          gatt.requestConnectionPriority(priority)
        } catch (_: SecurityException) {}
      }
    }
    restartHeartbeatLoopIfNeeded()
  }

  fun setForegroundActive(active: Boolean) {
    isForegroundActive = active
    if (!active) {
      stopScan()
      heartbeatJob?.cancel()
    } else {
      restartHeartbeatLoopIfNeeded()
    }
  }

  @SuppressLint("MissingPermission")
  fun toggleScan() {
    if (_isScanning.value) {
      stopScan()
    } else {
      startScan()
    }
  }

  @SuppressLint("MissingPermission")
  fun startScan() {
    if (_environmentState.value != BluetoothEnvironmentState.READY) {
      refreshEnvironment()
      return
    }
    if (!hasScanPermission()) {
      _environmentState.value = BluetoothEnvironmentState.PERMISSION_REQUIRED
      return
    }
    val scanner = bluetoothAdapter?.bluetoothLeScanner
    if (scanner == null) {
      logEvent("BLE_SCAN", "BLE scanner unavailable on this adapter", isWarning = true)
      return
    }

    stopScan()
    activeScanner = scanner
    val scanMode =
      if (currentProfile == PowerProfile.LOW_LATENCY) {
        ScanSettings.SCAN_MODE_LOW_LATENCY
      } else {
        ScanSettings.SCAN_MODE_LOW_POWER
      }
    val settings =
      ScanSettings.Builder()
        .setScanMode(scanMode)
        .setReportDelay(0L)
        .build()

    try {
      scanner.startScan(null, settings, scanCallback)
      _isScanning.value = true
      logEvent(
        "BLE_SCAN",
        "Started ${currentProfile.label} scan (${currentProfile.scanDurationMs / 1000}s window)",
      )
      scanTimeoutJob?.cancel()
      scanTimeoutJob =
        scope.launch {
          delay(currentProfile.scanDurationMs)
          stopScan()
        }
    } catch (se: SecurityException) {
      _environmentState.value = BluetoothEnvironmentState.PERMISSION_REQUIRED
      logEvent("BLE_SCAN", "Permission denied starting scan: ${se.message}", isWarning = true)
    }
  }

  @SuppressLint("MissingPermission")
  fun stopScan() {
    scanTimeoutJob?.cancel()
    scanTimeoutJob = null
    if (_isScanning.value && hasScanPermission()) {
      try {
        activeScanner?.stopScan(scanCallback)
        logEvent("BLE_SCAN", "Scan stopped (radio idle for battery efficiency)")
      } catch (_: SecurityException) {}
    }
    _isScanning.value = false
  }

  @SuppressLint("MissingPermission")
  fun refreshBondedAndConnectedDevices() {
    if (!hasConnectPermission()) return
    val adapter = bluetoothAdapter ?: return

    val activeAudioNames =
      _audioRoutes.value
        .filter { it.isBluetooth }
        .map { it.productName.lowercase() }
        .toSet()

    try {
      val bonded = adapter.bondedDevices.orEmpty()
      val gattConnectedAddresses =
        bluetoothManager
          ?.getConnectedDevices(BluetoothProfile.GATT)
          ?.map { it.address }
          ?.toSet()
          .orEmpty()

      bonded.forEach { device ->
        deviceLookup[device.address] = device
        val rawName = device.name ?: "Bluetooth Device"
        val isAudioClass = isAudioBluetoothDevice(device)
        val isRouted = activeAudioNames.any { rawName.lowercase().contains(it) || it.contains(rawName.lowercase()) }
        val transport =
          when {
            isRouted && isAudioClass -> HardwareTransport.DUAL_MODE
            isAudioClass -> HardwareTransport.CLASSIC_A2DP
            else -> HardwareTransport.BLE_GATT
          }

        val currentSlot = slotAssignments[device.address]
        val existingNode = _nodes.value.firstOrNull { it.address == device.address }
        val connectionState =
          when {
            connectedGatts.containsKey(device.address) ->
              existingNode?.connectionState ?: NodeConnectionState.SYNC_LOCKED
            device.address in gattConnectedAddresses -> NodeConnectionState.SYNC_LOCKED
            else -> NodeConnectionState.BONDED
          }

        upsertNode(
          SpeakerNode(
            address = device.address,
            name = rawName,
            brand = BrandResolver.resolve(rawName, emptyList(), existingNode?.manufacturerName),
            transport = transport,
            rssiDbm = existingNode?.rssiDbm ?: -58,
            batteryPercent = existingNode?.batteryPercent,
            gattLatencyMs = existingNode?.gattLatencyMs ?: 0,
            phaseOffsetMs = existingNode?.phaseOffsetMs ?: 0,
            gainPercent = existingNode?.gainPercent ?: 1.0f,
            isMuted = existingNode?.isMuted ?: false,
            connectionState = connectionState,
            slotIndex = currentSlot,
            manufacturerName = existingNode?.manufacturerName,
            discoveredServicesCount = existingNode?.discoveredServicesCount ?: 0,
            isAudioRouted = isRouted,
            lastSyncTimestampMs = existingNode?.lastSyncTimestampMs ?: 0L,
            statusDetail =
              if (isRouted) "Active Audio Route" else "Paired (${transport.badge})",
          )
        )
      }
    } catch (se: SecurityException) {
      logEvent("BT_SYNC", "Missing connect permission: ${se.message}", isWarning = true)
    }
  }

  @SuppressLint("MissingPermission")
  fun connectNode(address: String) {
    if (!hasConnectPermission()) {
      _environmentState.value = BluetoothEnvironmentState.PERMISSION_REQUIRED
      return
    }
    if (connectedGatts.containsKey(address)) return

    if (connectedGatts.size >= MAX_SIMULTANEOUS_SLOTS) {
      logEvent(
        "MULTI_LINK",
        "All $MAX_SIMULTANEOUS_SLOTS simultaneous slots active; disconnect a speaker first",
        isWarning = true,
      )
      return
    }

    val device =
      deviceLookup[address]
        ?: try {
          bluetoothAdapter?.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
          null
        }

    if (device == null) {
      logEvent("GATT_LINK", "Device $address unavailable", isWarning = true)
      return
    }

    val assignedSlot = findNextFreeSlot()
    slotAssignments[address] = assignedSlot
    updateNodeState(address) {
      it.copy(
        connectionState = NodeConnectionState.CONNECTING,
        slotIndex = assignedSlot,
        statusDetail = "Opening GATT channel…",
      )
    }

    operationStartNs[address] = SystemClock.elapsedRealtimeNanos()
    try {
      val gatt =
        device.connectGatt(
          context,
          false,
          createGattCallback(address),
          BluetoothDevice.TRANSPORT_LE,
        )
      if (gatt != null) {
        connectedGatts[address] = gatt
        logEvent("GATT_LINK", "Connecting ${device.name ?: address} to Slot ${assignedSlot + 1}")
        restartHeartbeatLoopIfNeeded()
      } else {
        slotAssignments.remove(address)
        updateNodeState(address) {
          it.copy(
            connectionState = NodeConnectionState.ERROR,
            slotIndex = null,
            statusDetail = "GATT connection returned null",
          )
        }
      }
    } catch (se: SecurityException) {
      slotAssignments.remove(address)
      _environmentState.value = BluetoothEnvironmentState.PERMISSION_REQUIRED
      logEvent("GATT_LINK", "Permission error connecting $address", isWarning = true)
    }
  }

  @SuppressLint("MissingPermission")
  fun disconnectNode(address: String) {
    val gatt = connectedGatts.remove(address)
    pendingReads.remove(address)
    slotAssignments.remove(address)
    if (gatt != null) {
      try {
        gatt.disconnect()
        gatt.close()
      } catch (_: SecurityException) {}
      logEvent("GATT_LINK", "Disconnected $address cleanly")
    }
    updateNodeState(address) { node ->
      node.copy(
        connectionState = NodeConnectionState.DISCONNECTED,
        slotIndex = null,
        gattLatencyMs = 0,
        statusDetail = "Disconnected",
      )
    }
    if (connectedGatts.isEmpty()) {
      heartbeatJob?.cancel()
    }
  }

  @SuppressLint("MissingPermission")
  fun disconnectAllNodes() {
    connectedGatts.keys.toList().forEach { disconnectNode(it) }
  }

  fun broadcastPlaybackSyncMarker(isPlaying: Boolean, trackTitle: String) {
    val activeCount = connectedGatts.size
    val routedCount = _audioRoutes.value.count { it.isBluetooth }
    val action = if (isPlaying) "PLAY_SYNC" else "PAUSE_SYNC"
    logEvent(
      action,
      "Timestamped frame dispatched • $trackTitle ($activeCount GATT nodes, $routedCount BT audio outputs)",
    )
    if (isPlaying && hasConnectPermission()) {
      connectedGatts.values.forEach { gatt ->
        try {
          gatt.readRemoteRssi()
        } catch (_: SecurityException) {}
      }
    }
  }

  fun logSpeakerRoutingSelection(selectedNames: List<String>, modeLabel: String) {
    val summary =
      if (selectedNames.isEmpty()) {
        "Playback muted across connected speakers ($modeLabel)"
      } else {
        "Playing on ${selectedNames.joinToString(", ")} ($modeLabel)"
      }
    logEvent("SPEAKER_ROUTE", summary)
    if (hasConnectPermission()) {
      connectedGatts.values.forEach { gatt ->
        try {
          gatt.readRemoteRssi()
        } catch (_: SecurityException) {}
      }
    }
  }

  @SuppressLint("MissingPermission")
  private fun handleScanResult(result: ScanResult) {
    val device = result.device ?: return
    val address = device.address ?: return
    deviceLookup[address] = device

    val record = result.scanRecord
    val name = record?.deviceName ?: device.name
    // Filter out completely unnamed background beacons unless already bonded
    val isBonded = device.bondState == BluetoothDevice.BOND_BONDED
    if (name.isNullOrBlank() && !isBonded) return

    val displayName = name ?: "BLE Node ${address.takeLast(5)}"
    val manufacturerIds = extractManufacturerIds(record?.manufacturerSpecificData)
    val brand = BrandResolver.resolve(displayName, manufacturerIds)

    val hasLeAudioUuid =
      record?.serviceUuids?.any {
        val uuidStr = it.uuid.toString().lowercase()
        uuidStr.startsWith("0000184e") || // ASCS
          uuidStr.startsWith("00001850") || // PACS
          uuidStr.startsWith("00001852") // BAA / Auracast
      } == true

    val transport =
      when {
        hasLeAudioUuid -> HardwareTransport.LE_AUDIO
        isAudioBluetoothDevice(device) -> HardwareTransport.DUAL_MODE
        else -> HardwareTransport.BLE_GATT
      }

    val existing = _nodes.value.firstOrNull { it.address == address }
    upsertNode(
      SpeakerNode(
        address = address,
        name = displayName,
        brand = brand,
        transport = transport,
        rssiDbm = result.rssi,
        batteryPercent = existing?.batteryPercent,
        gattLatencyMs = existing?.gattLatencyMs ?: 0,
        phaseOffsetMs = existing?.phaseOffsetMs ?: 0,
        gainPercent = existing?.gainPercent ?: 1.0f,
        isMuted = existing?.isMuted ?: false,
        connectionState =
          existing?.connectionState
            ?: if (isBonded) NodeConnectionState.BONDED else NodeConnectionState.DISCOVERED,
        slotIndex = existing?.slotIndex,
        manufacturerName = existing?.manufacturerName,
        discoveredServicesCount = existing?.discoveredServicesCount ?: 0,
        isAudioRouted = existing?.isAudioRouted ?: false,
        lastSyncTimestampMs = System.currentTimeMillis(),
        statusDetail =
          existing?.statusDetail?.takeIf { it.isNotBlank() }
            ?: "Signal ${result.rssi} dBm • ${brand.chipFamily}",
      )
    )
  }

  private fun createGattCallback(address: String): BluetoothGattCallback =
    object : BluetoothGattCallback() {
      @SuppressLint("MissingPermission")
      override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
        if (status != BluetoothGatt.GATT_SUCCESS && newState != BluetoothProfile.STATE_CONNECTED) {
          connectedGatts.remove(address)
          slotAssignments.remove(address)
          try {
            gatt.close()
          } catch (_: SecurityException) {}
          updateNodeState(address) {
            it.copy(
              connectionState = NodeConnectionState.ERROR,
              slotIndex = null,
              statusDetail = "GATT status $status",
            )
          }
          logEvent("GATT_ERR", "Connection error ($status) on $address", isWarning = true)
          return
        }

        if (newState == BluetoothProfile.STATE_CONNECTED) {
          val rttMs = measureElapsedMs(address).coerceIn(4, 180)
          logEvent("GATT_LINK", "Connected $address in ${rttMs}ms — negotiating MTU 247")
          try {
            val priority =
              if (currentProfile == PowerProfile.LOW_LATENCY) {
                BluetoothGatt.CONNECTION_PRIORITY_HIGH
              } else {
                BluetoothGatt.CONNECTION_PRIORITY_BALANCED
              }
            gatt.requestConnectionPriority(priority)
            gatt.requestMtu(247)
            operationStartNs[address] = SystemClock.elapsedRealtimeNanos()
            gatt.discoverServices()
          } catch (_: SecurityException) {}

          updateNodeState(address) {
            it.copy(
              connectionState = NodeConnectionState.SYNC_LOCKED,
              gattLatencyMs = rttMs,
              lastSyncTimestampMs = System.currentTimeMillis(),
              statusDetail = "Sync Locked • ${rttMs}ms RTT",
            )
          }
        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
          connectedGatts.remove(address)
          slotAssignments.remove(address)
          pendingReads.remove(address)
          try {
            gatt.close()
          } catch (_: SecurityException) {}
          updateNodeState(address) {
            it.copy(
              connectionState = NodeConnectionState.DISCONNECTED,
              slotIndex = null,
              gattLatencyMs = 0,
              statusDetail = "Disconnected",
            )
          }
          logEvent("GATT_LINK", "Disconnected $address", isWarning = true)
        }
      }

      @SuppressLint("MissingPermission")
      override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
        if (status != BluetoothGatt.GATT_SUCCESS) return
        val rttMs = measureElapsedMs(address).coerceIn(4, 180)
        val services = gatt.services.orEmpty()
        val queue = ArrayDeque<BluetoothGattCharacteristic>()

        services
          .firstOrNull { it.uuid == DEVICE_INFO_SERVICE_UUID }
          ?.getCharacteristic(MANUFACTURER_NAME_CHAR_UUID)
          ?.let { queue.addLast(it) }

        services
          .firstOrNull { it.uuid == BATTERY_SERVICE_UUID }
          ?.getCharacteristic(BATTERY_LEVEL_CHAR_UUID)
          ?.let { queue.addLast(it) }

        pendingReads[address] = queue
        updateNodeState(address) {
          it.copy(
            discoveredServicesCount = services.size,
            gattLatencyMs = rttMs,
            statusDetail = "Synced • ${services.size} GATT services",
          )
        }
        logEvent("GATT_SVC", "$address discovered ${services.size} services (${rttMs}ms)")
        readNextCharacteristic(address, gatt)
      }

      override fun onCharacteristicRead(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int,
      ) {
        handleCharacteristicRead(gatt, characteristic, value, status)
      }

      @Deprecated("Deprecated in Java")
      override fun onCharacteristicRead(
        gatt: BluetoothGatt?,
        characteristic: BluetoothGattCharacteristic?,
        status: Int,
      ) {
        if (gatt == null || characteristic == null) return
        @Suppress("DEPRECATION")
        val value = characteristic.value ?: ByteArray(0)
        handleCharacteristicRead(gatt, characteristic, value, status)
      }

      @SuppressLint("MissingPermission")
      override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS) {
          val rttMs = measureElapsedMs(address).coerceIn(3, 120)
          updateNodeState(address) {
            it.copy(
              rssiDbm = rssi,
              gattLatencyMs = rttMs,
              lastSyncTimestampMs = System.currentTimeMillis(),
            )
          }
        }
      }

      override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS) {
          logEvent("GATT_MTU", "$address MTU negotiated: $mtu bytes")
        }
      }
    }

  @SuppressLint("MissingPermission")
  private fun handleCharacteristicRead(
    gatt: BluetoothGatt,
    characteristic: BluetoothGattCharacteristic,
    value: ByteArray,
    status: Int,
  ) {
    val address = gatt.device.address
    if (status == BluetoothGatt.GATT_SUCCESS) {
      when (characteristic.uuid) {
        BATTERY_LEVEL_CHAR_UUID -> {
          val level = value.firstOrNull()?.toInt()?.and(0xFF)?.coerceIn(0, 100)
          if (level != null) {
            updateNodeState(address) { it.copy(batteryPercent = level) }
            logEvent("BATTERY", "$address battery: $level%")
          }
        }
        MANUFACTURER_NAME_CHAR_UUID -> {
          val mfg = value.decodeToString().trim('\u0000', ' ')
          if (mfg.isNotBlank()) {
            updateNodeState(address) { node ->
              node.copy(
                manufacturerName = mfg,
                brand = BrandResolver.resolve(node.name, emptyList(), mfg),
              )
            }
            logEvent("HARDWARE", "$address manufacturer: $mfg")
          }
        }
      }
    }
    readNextCharacteristic(address, gatt)
  }

  @SuppressLint("MissingPermission")
  private fun readNextCharacteristic(address: String, gatt: BluetoothGatt) {
    val queue = pendingReads[address] ?: return
    val next = queue.removeFirstOrNull() ?: return
    try {
      operationStartNs[address] = SystemClock.elapsedRealtimeNanos()
      gatt.readCharacteristic(next)
    } catch (_: SecurityException) {}
  }

  @SuppressLint("MissingPermission")
  private fun restartHeartbeatLoopIfNeeded() {
    heartbeatJob?.cancel()
    if (connectedGatts.isEmpty() || !isForegroundActive) return

    heartbeatJob =
      scope.launch {
        while (isActive && connectedGatts.isNotEmpty() && isForegroundActive) {
          delay(currentProfile.gattIntervalMs)
          if (hasConnectPermission()) {
            connectedGatts.forEach { (addr, gatt) ->
              try {
                operationStartNs[addr] = SystemClock.elapsedRealtimeNanos()
                gatt.readRemoteRssi()
              } catch (_: SecurityException) {}
            }
          }
        }
      }
  }

  private fun refreshCapabilities() {
    val pm = context.packageManager
    val hasClassic = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
    val hasBle = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    var leAudioSupported = false
    var leBroadcastSupported = false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bluetoothAdapter != null) {
      try {
        leAudioSupported =
          bluetoothAdapter.isLeAudioSupported == BluetoothStatusCodes.FEATURE_SUPPORTED
        leBroadcastSupported =
          bluetoothAdapter.isLeAudioBroadcastSourceSupported ==
            BluetoothStatusCodes.FEATURE_SUPPORTED
      } catch (_: Throwable) {}
    }

    val frames =
      audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
        ?: 256
    val rate =
      audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000

    _capabilities.value =
      HardwareCapabilities(
        hasClassicBluetooth = hasClassic,
        hasBle = hasBle,
        isLeAudioSupported = leAudioSupported,
        isLeAudioBroadcastSupported = leBroadcastSupported,
        audioOutputBufferFrames = frames,
        audioSampleRateHz = rate,
      )
  }

  private fun refreshAudioOutputRoutes() {
    val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
    val routes =
      devices
        .filter { info ->
          info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            info.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
            info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            info.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            info.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
              (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              info.type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
        }
        .map { info ->
          AudioOutputRoute(
            id = info.id,
            productName = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: "System Output",
            typeLabel = audioDeviceTypeLabel(info.type),
            isBluetooth = isBluetoothAudioType(info.type),
            isLeAudio =
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                  info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                  (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    info.type == AudioDeviceInfo.TYPE_BLE_BROADCAST)),
            sampleRates = info.sampleRates.toList(),
            channelCounts = info.channelCounts.toList(),
          )
        }
    _audioRoutes.value = routes
  }

  private fun isBluetoothAudioType(type: Int): Boolean =
    type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
      type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
      (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
      (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        type == AudioDeviceInfo.TYPE_BLE_BROADCAST)

  private fun audioDeviceTypeLabel(type: Int): String =
    when {
      type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
      type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speaker"
      type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ->
        "Wired Audio"
      type == AudioDeviceInfo.TYPE_USB_DEVICE -> "USB DAC"
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_SPEAKER ->
        "LE Audio Speaker"
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET ->
        "LE Audio Headset"
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        type == AudioDeviceInfo.TYPE_BLE_BROADCAST -> "Auracast Broadcast"
      else -> "Audio Sink"
    }

  @SuppressLint("MissingPermission")
  private fun isAudioBluetoothDevice(device: BluetoothDevice): Boolean =
    try {
      device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
    } catch (_: SecurityException) {
      false
    }

  private fun extractManufacturerIds(sparseArray: SparseArray<ByteArray>?): List<Int> {
    if (sparseArray == null || sparseArray.size() == 0) return emptyList()
    val ids = mutableListOf<Int>()
    for (i in 0 until sparseArray.size()) {
      ids.add(sparseArray.keyAt(i))
    }
    return ids
  }

  private fun findNextFreeSlot(): Int {
    val used = slotAssignments.values.toSet()
    for (slot in 0 until MAX_SIMULTANEOUS_SLOTS) {
      if (slot !in used) return slot
    }
    return 0
  }

  private fun measureElapsedMs(address: String): Int {
    val start = operationStartNs.remove(address) ?: return 12
    val elapsedNs = (SystemClock.elapsedRealtimeNanos() - start).coerceAtLeast(1_000_000L)
    return (elapsedNs / 1_000_000L).toInt()
  }

  private fun upsertNode(node: SpeakerNode) {
    _nodes.update { current ->
      val index = current.indexOfFirst { it.address == node.address }
      val updated =
        if (index >= 0) {
          current.toMutableList().apply { set(index, node) }
        } else {
          current + node
        }
      updated.sortedWith(
        compareBy<SpeakerNode> { it.slotIndex ?: Int.MAX_VALUE }
          .thenByDescending { it.connectionState == NodeConnectionState.SYNC_LOCKED }
          .thenByDescending { it.isAudioRouted }
          .thenByDescending { it.rssiDbm }
      )
    }
  }

  private fun updateNodeState(address: String, transform: (SpeakerNode) -> SpeakerNode) {
    _nodes.update { current ->
      current.map { node -> if (node.address == address) transform(node) else node }
    }
  }

  private fun logEvent(tag: String, message: String, isWarning: Boolean = false) {
    val event =
      TelemetryEvent(
        id = eventCounter.getAndIncrement(),
        timestampLabel = timeFormatter.format(Date()),
        tag = tag,
        message = message,
        isWarning = isWarning,
      )
    _telemetryEvents.update { existing -> (listOf(event) + existing).take(40) }
  }

  private fun hasConnectPermission(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  private fun hasScanPermission(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    }

  fun release() {
    stopScan()
    heartbeatJob?.cancel()
    disconnectAllNodes()
    if (receiversRegistered) {
      try {
        context.unregisterReceiver(bluetoothReceiver)
      } catch (_: IllegalArgumentException) {}
      try {
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
      } catch (_: Throwable) {}
      receiversRegistered = false
    }
    scope.cancel()
  }
}
