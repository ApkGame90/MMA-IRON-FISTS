package com.example.multiplayer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.combat.CombatInput
import com.example.combat.FightPhase
import com.example.combat.FightSnapshot
import com.example.combat.GroundPosition
import com.example.engine3d.FighterActionType
import com.example.model.ArenaId
import com.example.model.MatchMethod
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.*

enum class WifiConnStatus {
  IDLE,
  HOSTING_WAITING,
  CONNECTING,
  CONNECTED_LOBBY,
  IN_MATCH,
  DISCONNECTED,
  ERROR_INVALID_CODE,
}

data class DiscoveredRoom(
  val serviceName: String,
  val hostIp: String,
  val port: Int,
  val roomCode: String,
)

data class WifiLobbyState(
  val status: WifiConnStatus = WifiConnStatus.IDLE,
  val isHost: Boolean = false,
  val roomCode: String = "",
  val localIp: String = "",
  val port: Int = DEFAULT_PORT,
  val arenaId: ArenaId = ArenaId.IRON_DOME,
  val rounds: Int = 3,
  val hostFighterId: String = "f01",
  val guestFighterId: String = "f02",
  val hostReady: Boolean = false,
  val guestReady: Boolean = false,
  val pingMs: Int = 0,
  val errorMessage: String = "",
  val discoveredRooms: List<DiscoveredRoom> = emptyList(),
)

data class NetworkFightState(
  val p1X: Float,
  val p2X: Float,
  val p1Facing: Float,
  val p2Facing: Float,
  val p1Health: Float,
  val p2Health: Float,
  val p1Head: Float,
  val p2Head: Float,
  val p1Body: Float,
  val p2Body: Float,
  val p1Leg: Float,
  val p2Leg: Float,
  val p1Stamina: Float,
  val p2Stamina: Float,
  val p1Action: FighterActionType,
  val p2Action: FighterActionType,
  val p1Progress: Float,
  val p2Progress: Float,
  val p1Ground: GroundPosition,
  val p2Ground: GroundPosition,
  val round: Int,
  val timerSec: Float,
  val phase: FightPhase,
  val subMeter: Float,
  val winnerIsP1: Int, // -1 none, 1 p1, 0 p2
  val methodOrdinal: Int,
)

const val DEFAULT_PORT = 48291
private const val SERVICE_TYPE = "_mmaironfists._tcp."

class LocalWifiMultiplayerManager(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _lobby = MutableStateFlow(WifiLobbyState())
  val lobby: StateFlow<WifiLobbyState> = _lobby.asStateFlow()

  private val _remoteInput = MutableStateFlow(CombatInput())
  val remoteInput: StateFlow<CombatInput> = _remoteInput.asStateFlow()

  private val _remoteState = MutableStateFlow<NetworkFightState?>(null)
  val remoteState: StateFlow<NetworkFightState?> = _remoteState.asStateFlow()

  private var serverSocket: ServerSocket? = null
  private var clientSocket: Socket? = null
  private var writer: BufferedWriter? = null
  private var ioJob: Job? = null
  private var nsdManager: NsdManager? = null
  private var regListener: NsdManager.RegistrationListener? = null
  private var discListener: NsdManager.DiscoveryListener? = null
  private var lastPacketTimeMs = 0L

  fun startDiscovery() {
    stopDiscovery()
    try {
      val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
      nsdManager = mgr
      val listener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) {}
        override fun onServiceFound(service: NsdServiceInfo) {
          if (service.serviceType == SERVICE_TYPE) {
            @Suppress("DEPRECATION")
            mgr.resolveService(service, object : NsdManager.ResolveListener {
              override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
              override fun onServiceResolved(resolved: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                val ip = resolved.host?.hostAddress ?: return
                val port = resolved.port
                val code = encodeRoomCode(ip, port)
                val list = _lobby.value.discoveredRooms.filterNot { it.hostIp == ip && it.port == port } +
                  DiscoveredRoom(resolved.serviceName, ip, port, code)
                _lobby.value = _lobby.value.copy(discoveredRooms = list)
              }
            })
          }
        }
        override fun onServiceLost(service: NsdServiceInfo) {}
        override fun onDiscoveryStopped(serviceType: String) {}
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
      }
      discListener = listener
      mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    } catch (_: Exception) {
    }
  }

  fun stopDiscovery() {
    try {
      discListener?.let { nsdManager?.stopServiceDiscovery(it) }
    } catch (_: Exception) {
    }
    discListener = null
  }

  fun hostRoom(arenaId: ArenaId, rounds: Int, fighterId: String) {
    disconnect()
    val ip = getLocalIpv4Address() ?: "192.168.43.1"
    ioJob = scope.launch {
      try {
        val srv = ServerSocket(DEFAULT_PORT).apply { reuseAddress = true }
        serverSocket = srv
        val code = encodeRoomCode(ip, srv.localPort)
        _lobby.value = WifiLobbyState(
          status = WifiConnStatus.HOSTING_WAITING,
          isHost = true,
          roomCode = code,
          localIp = ip,
          port = srv.localPort,
          arenaId = arenaId,
          rounds = rounds,
          hostFighterId = fighterId,
          hostReady = true,
        )
        registerNsd(srv.localPort, code)

        val sock = srv.accept()
        sock.tcpNoDelay = true
        clientSocket = sock
        writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
        lastPacketTimeMs = System.currentTimeMillis()
        _lobby.value = _lobby.value.copy(status = WifiConnStatus.CONNECTED_LOBBY)
        sendLobbySync()
        readLoop(sock)
      } catch (e: Exception) {
        if (_lobby.value.status != WifiConnStatus.IDLE) {
          _lobby.value = _lobby.value.copy(
            status = WifiConnStatus.DISCONNECTED,
            errorMessage = e.message ?: "Host error",
          )
        }
      }
    }
  }

  fun joinRoom(rawCode: String, guestFighterId: String) {
    val parsed = decodeRoomCode(rawCode.trim())
    if (parsed == null) {
      _lobby.value = _lobby.value.copy(
        status = WifiConnStatus.ERROR_INVALID_CODE,
        errorMessage = "Invalid Room Code",
      )
      return
    }
    val (hostIp, port) = parsed
    disconnect()
    _lobby.value = _lobby.value.copy(
      status = WifiConnStatus.CONNECTING,
      isHost = false,
      roomCode = rawCode.trim().uppercase(),
      guestFighterId = guestFighterId,
    )
    ioJob = scope.launch {
      try {
        val sock = Socket()
        sock.connect(InetSocketAddress(hostIp, port), 4500)
        sock.tcpNoDelay = true
        clientSocket = sock
        writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
        lastPacketTimeMs = System.currentTimeMillis()
        _lobby.value = _lobby.value.copy(status = WifiConnStatus.CONNECTED_LOBBY)
        sendJson(JSONObject().apply {
          put("type", "GUEST_HELLO")
          put("fighterId", guestFighterId)
          put("ready", true)
          put("ts", System.currentTimeMillis())
        })
        readLoop(sock)
      } catch (_: Exception) {
        _lobby.value = _lobby.value.copy(
          status = WifiConnStatus.ERROR_INVALID_CODE,
          errorMessage = "Could not connect to $hostIp:$port",
        )
      }
    }
  }

  fun updateLobbySelection(arenaId: ArenaId, rounds: Int, fighterId: String) {
    val cur = _lobby.value
    if (cur.isHost) {
      _lobby.value = cur.copy(arenaId = arenaId, rounds = rounds, hostFighterId = fighterId)
      sendLobbySync()
    } else {
      _lobby.value = cur.copy(guestFighterId = fighterId, guestReady = true)
      sendJson(JSONObject().apply {
        put("type", "GUEST_HELLO")
        put("fighterId", fighterId)
        put("ready", true)
        put("ts", System.currentTimeMillis())
      })
    }
  }

  fun startHostMatch() {
    if (!_lobby.value.isHost || _lobby.value.status != WifiConnStatus.CONNECTED_LOBBY) return
    _lobby.value = _lobby.value.copy(status = WifiConnStatus.IN_MATCH)
    sendJson(JSONObject().apply {
      put("type", "START_MATCH")
      put("arena", _lobby.value.arenaId.name)
      put("rounds", _lobby.value.rounds)
      put("hostFighter", _lobby.value.hostFighterId)
      put("guestFighter", _lobby.value.guestFighterId)
    })
  }

  fun sendGuestInput(input: CombatInput) {
    sendJson(JSONObject().apply {
      put("type", "INPUT")
      put("mx", input.moveX.toDouble())
      put("my", input.moveY.toDouble())
      put("p", input.punchTap)
      put("k", input.kickTap)
      put("b", input.blockHeld)
      put("d", input.dodgeTap)
      put("h", input.heavyTap)
      put("s", input.specialTap)
      put("ts", System.currentTimeMillis())
    })
  }

  fun sendHostFightState(snap: FightSnapshot) {
    sendJson(JSONObject().apply {
      put("type", "STATE")
      put("p1x", snap.p1.x.toDouble())
      put("p2x", snap.p2.x.toDouble())
      put("p1f", snap.p1.facing.toDouble())
      put("p2f", snap.p2.facing.toDouble())
      put("p1h", snap.p1.health.toDouble())
      put("p2h", snap.p2.health.toDouble())
      put("p1hd", snap.p1.headHealth.toDouble())
      put("p2hd", snap.p2.headHealth.toDouble())
      put("p1bd", snap.p1.bodyHealth.toDouble())
      put("p2bd", snap.p2.bodyHealth.toDouble())
      put("p1lg", snap.p1.legHealth.toDouble())
      put("p2lg", snap.p2.legHealth.toDouble())
      put("p1st", snap.p1.stamina.toDouble())
      put("p2st", snap.p2.stamina.toDouble())
      put("p1a", snap.p1.action.ordinal)
      put("p2a", snap.p2.action.ordinal)
      put("p1p", if (snap.p1.actionDuration > 0f) (snap.p1.actionTimer / snap.p1.actionDuration).toDouble() else 0.0)
      put("p2p", if (snap.p2.actionDuration > 0f) (snap.p2.actionTimer / snap.p2.actionDuration).toDouble() else 0.0)
      put("p1g", snap.p1.groundPos.ordinal)
      put("p2g", snap.p2.groundPos.ordinal)
      put("rnd", snap.currentRound)
      put("tm", snap.roundTimerSec.toDouble())
      put("ph", snap.phase.ordinal)
      put("sub", snap.submissionMeter.toDouble())
      put("win", when (snap.winnerIsP1) { true -> 1; false -> 0; null -> -1 })
      put("mth", snap.finishMethod?.ordinal ?: -1)
      put("ts", System.currentTimeMillis())
    })
  }

  private fun sendLobbySync() {
    val l = _lobby.value
    sendJson(JSONObject().apply {
      put("type", "LOBBY")
      put("arena", l.arenaId.name)
      put("rounds", l.rounds)
      put("hostFighter", l.hostFighterId)
      put("guestFighter", l.guestFighterId)
      put("hostReady", l.hostReady)
      put("guestReady", l.guestReady)
    })
  }

  private fun sendJson(obj: JSONObject) {
    scope.launch {
      try {
        val w = writer ?: return@launch
        w.write(obj.toString())
        w.newLine()
        w.flush()
      } catch (_: Exception) {
        if (_lobby.value.status == WifiConnStatus.IN_MATCH || _lobby.value.status == WifiConnStatus.CONNECTED_LOBBY) {
          _lobby.value = _lobby.value.copy(status = WifiConnStatus.DISCONNECTED)
        }
      }
    }
  }

  private suspend fun readLoop(sock: Socket) {
    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
    while (sock.isConnected && !sock.isClosed) {
      val line = reader.readLine() ?: break
      lastPacketTimeMs = System.currentTimeMillis()
      try {
        val json = JSONObject(line)
        when (json.optString("type")) {
          "LOBBY" -> {
            _lobby.value = _lobby.value.copy(
              arenaId = ArenaId.valueOf(json.optString("arena", ArenaId.IRON_DOME.name)),
              rounds = json.optInt("rounds", 3),
              hostFighterId = json.optString("hostFighter", "f01"),
              hostReady = json.optBoolean("hostReady", true),
            )
          }
          "GUEST_HELLO" -> {
            _lobby.value = _lobby.value.copy(
              guestFighterId = json.optString("fighterId", "f02"),
              guestReady = json.optBoolean("ready", true),
            )
            sendLobbySync()
          }
          "START_MATCH" -> {
            _lobby.value = _lobby.value.copy(
              status = WifiConnStatus.IN_MATCH,
              arenaId = ArenaId.valueOf(json.optString("arena", ArenaId.IRON_DOME.name)),
              rounds = json.optInt("rounds", 3),
              hostFighterId = json.optString("hostFighter", "f01"),
              guestFighterId = json.optString("guestFighter", "f02"),
            )
          }
          "INPUT" -> {
            _remoteInput.value = CombatInput(
              moveX = json.optDouble("mx", 0.0).toFloat(),
              moveY = json.optDouble("my", 0.0).toFloat(),
              punchTap = json.optBoolean("p", false),
              kickTap = json.optBoolean("k", false),
              blockHeld = json.optBoolean("b", false),
              dodgeTap = json.optBoolean("d", false),
              heavyTap = json.optBoolean("h", false),
              specialTap = json.optBoolean("s", false),
            )
            val ts = json.optLong("ts", System.currentTimeMillis())
            val ping = kotlin.math.abs(System.currentTimeMillis() - ts).toInt().coerceIn(2, 400)
            _lobby.value = _lobby.value.copy(pingMs = ping)
          }
          "STATE" -> {
            val actions = FighterActionType.entries
            val grounds = GroundPosition.entries
            val phases = FightPhase.entries
            _remoteState.value = NetworkFightState(
              p1X = json.optDouble("p1x", -1.2).toFloat(),
              p2X = json.optDouble("p2x", 1.2).toFloat(),
              p1Facing = json.optDouble("p1f", 1.0).toFloat(),
              p2Facing = json.optDouble("p2f", -1.0).toFloat(),
              p1Health = json.optDouble("p1h", 100.0).toFloat(),
              p2Health = json.optDouble("p2h", 100.0).toFloat(),
              p1Head = json.optDouble("p1hd", 100.0).toFloat(),
              p2Head = json.optDouble("p2hd", 100.0).toFloat(),
              p1Body = json.optDouble("p1bd", 100.0).toFloat(),
              p2Body = json.optDouble("p2bd", 100.0).toFloat(),
              p1Leg = json.optDouble("p1lg", 100.0).toFloat(),
              p2Leg = json.optDouble("p2lg", 100.0).toFloat(),
              p1Stamina = json.optDouble("p1st", 100.0).toFloat(),
              p2Stamina = json.optDouble("p2st", 100.0).toFloat(),
              p1Action = actions.getOrElse(json.optInt("p1a", 0)) { FighterActionType.IDLE },
              p2Action = actions.getOrElse(json.optInt("p2a", 0)) { FighterActionType.IDLE },
              p1Progress = json.optDouble("p1p", 0.0).toFloat(),
              p2Progress = json.optDouble("p2p", 0.0).toFloat(),
              p1Ground = grounds.getOrElse(json.optInt("p1g", 0)) { GroundPosition.STANDING },
              p2Ground = grounds.getOrElse(json.optInt("p2g", 0)) { GroundPosition.STANDING },
              round = json.optInt("rnd", 1),
              timerSec = json.optDouble("tm", 90.0).toFloat(),
              phase = phases.getOrElse(json.optInt("ph", 1)) { FightPhase.FIGHTING },
              subMeter = json.optDouble("sub", 0.0).toFloat(),
              winnerIsP1 = json.optInt("win", -1),
              methodOrdinal = json.optInt("mth", -1),
            )
            val ts = json.optLong("ts", System.currentTimeMillis())
            val ping = kotlin.math.abs(System.currentTimeMillis() - ts).toInt().coerceIn(2, 400)
            _lobby.value = _lobby.value.copy(pingMs = ping)
          }
        }
      } catch (_: Exception) {
      }
    }
    if (_lobby.value.status == WifiConnStatus.IN_MATCH || _lobby.value.status == WifiConnStatus.CONNECTED_LOBBY) {
      _lobby.value = _lobby.value.copy(status = WifiConnStatus.DISCONNECTED)
    }
  }

  fun disconnect() {
    ioJob?.cancel()
    ioJob = null
    try { regListener?.let { nsdManager?.unregisterService(it) } } catch (_: Exception) {}
    regListener = null
    try { writer?.close() } catch (_: Exception) {}
    try { clientSocket?.close() } catch (_: Exception) {}
    try { serverSocket?.close() } catch (_: Exception) {}
    writer = null
    clientSocket = null
    serverSocket = null
    _remoteState.value = null
    _lobby.value = WifiLobbyState()
  }

  private fun registerNsd(port: Int, roomCode: String) {
    try {
      val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
      nsdManager = mgr
      val info = NsdServiceInfo().apply {
        serviceName = "IronFists-$roomCode"
        serviceType = SERVICE_TYPE
        setPort(port)
      }
      val listener = object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(NsdServiceInfo: NsdServiceInfo) {}
        override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
        override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
      }
      regListener = listener
      mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    } catch (_: Exception) {
    }
  }

  companion object {
    fun encodeRoomCode(ip: String, port: Int): String {
      val parts = ip.split(".")
      if (parts.size != 4) return "$ip:$port"
      val hexIp = parts.joinToString("") { p ->
        val v = p.toIntOrNull()?.coerceIn(0, 255) ?: 0
        v.toString(16).padStart(2, '0').uppercase()
      }
      return if (port == DEFAULT_PORT) "IF-$hexIp" else "IF-$hexIp-$port"
    }

    fun decodeRoomCode(code: String): Pair<String, Int>? {
      val cleaned = code.trim().uppercase()
      if (cleaned.startsWith("IF-")) {
        val tokens = cleaned.removePrefix("IF-").split("-")
        val hex = tokens[0]
        if (hex.length != 8) return null
        val octets = (0 until 4).map { idx ->
          hex.substring(idx * 2, idx * 2 + 2).toIntOrNull(16) ?: return null
        }
        val port = tokens.getOrNull(1)?.toIntOrNull() ?: DEFAULT_PORT
        return "${octets[0]}.${octets[1]}.${octets[2]}.${octets[3]}" to port
      }
      // Also support direct IP or IP:PORT
      val ipPort = cleaned.split(":")
      val ipParts = ipPort[0].split(".")
      if (ipParts.size == 4 && ipParts.all { it.toIntOrNull() in 0..255 }) {
        val port = ipPort.getOrNull(1)?.toIntOrNull() ?: DEFAULT_PORT
        return ipPort[0] to port
      }
      return null
    }

    fun getLocalIpv4Address(): String? {
      return try {
        val ifaces = NetworkInterface.getNetworkInterfaces()
        for (iface in ifaces) {
          if (!iface.isUp || iface.isLoopback) continue
          for (addr in iface.inetAddresses) {
            if (addr is Inet4Address && !addr.isLoopbackAddress) {
              return addr.hostAddress
            }
          }
        }
        null
      } catch (_: Exception) {
        null
      }
    }
  }
}
