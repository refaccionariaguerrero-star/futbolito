package com.futbolito.app.network

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Motor multijugador LOCAL SIN INTERNET (Wi-Fi local o Zona Wi-Fi / Hotspot sin datos móviles).
 * - El anfitrión abre un ServerSocket TCP local y anuncia su sala por UDP broadcast cada 1.2 s.
 * - Los demás celulares descubren la sala automáticamente y se conectan con 1 toque (o por IP local).
 * - Soporta 1v1, 2v2, 3v3 o cualquier cantidad de jugadores divididos en Equipo A y Equipo B.
 */
class LocalLanMatchEngine(
    private val onStateChange: (TeamRoomSnapshot) -> Unit,
    private val onRoomsDiscovered: (List<DiscoveredLocalRoom>) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioPool = Executors.newCachedThreadPool()

    private val running = AtomicBoolean(false)
    private val discovering = AtomicBoolean(false)
    private val playerSeq = AtomicInteger(1)

    // Estado cuando ESTE celular es el anfitrión (servidor local)
    private var serverSocket: ServerSocket? = null
    private val hostPlayers = CopyOnWriteArrayList<LocalPlayerConn>()
    @Volatile private var hostDurationSec = 60
    @Volatile private var hostRemaining = 60
    @Volatile private var hostLevel = 2
    @Volatile private var hostStatus = "waiting"
    @Volatile private var hostIp = ""
    @Volatile private var hostName = "Jugador"

    // Estado cuando ESTE celular se conecta como cliente a otro anfitrión local
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null

    private var snapshot = TeamRoomSnapshot(isLocal = true)
    private val discoveredMap = LinkedHashMap<String, DiscoveredLocalRoom>()

    private data class LocalPlayerConn(
        val id: String,
        val name: String,
        @Volatile var team: String,
        @Volatile var goals: Int,
        val isHost: Boolean,
        val socket: Socket? = null,
        val writer: BufferedWriter? = null
    )

    private fun emit(newState: TeamRoomSnapshot) {
        snapshot = newState
        mainHandler.post { onStateChange(newState) }
    }

    fun startDiscovery() {
        if (discovering.getAndSet(true)) return
        ioPool.execute {
            var udp: DatagramSocket? = null
            try {
                udp = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 1000
                    bind(InetSocketAddress(DISCOVERY_PORT))
                }
                val buf = ByteArray(512)
                while (discovering.get()) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        udp.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val json = JSONObject(msg)
                        if (json.optString("magic") == MAGIC) {
                            val ip = packet.address.hostAddress ?: continue
                            val room = DiscoveredLocalRoom(
                                hostIp = ip,
                                port = json.optInt("port", TCP_PORT),
                                hostName = json.optString("hostName", "Sala Local"),
                                playerCount = json.optInt("players", 1),
                                durationSec = json.optInt("durationSec", 60),
                                lastSeenMs = System.currentTimeMillis()
                            )
                            synchronized(discoveredMap) {
                                discoveredMap[ip] = room
                            }
                        }
                    } catch (_: Exception) {
                    }
                    // Limpiar salas que dejaron de anunciarse hace > 4 s
                    val now = System.currentTimeMillis()
                    val activeList = synchronized(discoveredMap) {
                        discoveredMap.entries.removeIf { now - it.value.lastSeenMs > 4000L }
                        discoveredMap.values.toList()
                    }
                    mainHandler.post { onRoomsDiscovered(activeList) }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    udp?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopDiscovery() {
        discovering.set(false)
    }

    fun createLocalRoom(playerName: String, durationSec: Int, levelNumber: Int) {
        stopAll()
        running.set(true)
        hostName = playerName.trim().ifBlank { "Jugador" }
        hostDurationSec = durationSec
        hostRemaining = durationSec
        hostLevel = levelNumber
        hostStatus = "waiting"
        hostIp = getLocalIpv4Address() ?: "192.168.43.1"

        val hostPlayer = LocalPlayerConn(
            id = "host",
            name = hostName,
            team = "A",
            goals = 0,
            isHost = true
        )
        hostPlayers.clear()
        hostPlayers.add(hostPlayer)

        emit(
            TeamRoomSnapshot(
                status = "waiting",
                isLocal = true,
                roomCode = hostIp,
                myPlayerId = "host",
                hostId = "host",
                durationSec = hostDurationSec,
                remainingSeconds = hostRemaining,
                levelNumber = hostLevel,
                players = listOf(TeamMember("host", hostName, "A", 0, true))
            )
        )

        // 1) Hilo servidor TCP para aceptar todos los jugadores que se unan
        ioPool.execute {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(TCP_PORT))
                serverSocket = ss
                while (running.get() && !ss.isClosed) {
                    val sock = ss.accept()
                    handleIncomingClient(sock)
                }
            } catch (_: Exception) {
                if (running.get()) {
                    emit(snapshot.copy(status = "error", errorMessage = "No se pudo abrir la sala local."))
                }
            }
        }

        // 2) Hilo anunciador UDP broadcast (para que los demás celulares encuentren la sala solos)
        ioPool.execute {
            var udp: DatagramSocket? = null
            try {
                udp = DatagramSocket().apply { broadcast = true }
                while (running.get()) {
                    if (hostStatus == "waiting") {
                        val payload = JSONObject().apply {
                            put("magic", MAGIC)
                            put("port", TCP_PORT)
                            put("hostName", hostName)
                            put("players", hostPlayers.size)
                            put("durationSec", hostDurationSec)
                        }.toString().toByteArray(Charsets.UTF_8)

                        val targets = getBroadcastAddresses()
                        for (addr in targets) {
                            try {
                                udp.send(DatagramPacket(payload, payload.size, addr, DISCOVERY_PORT))
                            } catch (_: Exception) {
                            }
                        }
                    }
                    Thread.sleep(1200L)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    udp?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun handleIncomingClient(sock: Socket) {
        ioPool.execute {
            val pid = "lan_${playerSeq.incrementAndGet()}"
            var conn: LocalPlayerConn? = null
            try {
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))

                while (running.get() && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    val json = JSONObject(line)
                    when (json.optString("type")) {
                        "join" -> {
                            val name = json.optString("name", "Jugador").take(18)
                            val countA = hostPlayers.count { it.team == "A" }
                            val countB = hostPlayers.count { it.team == "B" }
                            val autoTeam = if (countB <= countA) "B" else "A"
                            conn = LocalPlayerConn(pid, name, autoTeam, 0, false, sock, writer)
                            hostPlayers.add(conn)
                            sendLine(writer, JSONObject().put("type", "welcome").put("playerId", pid).toString())
                            broadcastHostState()
                        }
                        "switch_team" -> {
                            if (hostStatus != "playing") {
                                val t = json.optString("team", "A")
                                conn?.team = if (t == "B") "B" else "A"
                                broadcastHostState()
                            }
                        }
                        "goal" -> {
                            if (hostStatus == "playing") {
                                conn?.let { it.goals += 1 }
                                broadcastHostState()
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn?.let { hostPlayers.remove(it) }
                try {
                    sock.close()
                } catch (_: Exception) {
                }
                if (running.get()) broadcastHostState()
            }
        }
    }

    fun joinLocalRoom(targetIp: String, playerName: String, port: Int = TCP_PORT) {
        stopAll()
        running.set(true)
        val cleanIp = targetIp.trim()
        emit(TeamRoomSnapshot(status = "connecting", isLocal = true, roomCode = cleanIp))

        ioPool.execute {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(cleanIp, port), 5000)
                clientSocket = sock
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                clientWriter = writer

                sendLine(
                    writer,
                    JSONObject().put("type", "join").put("name", playerName.trim().ifBlank { "Jugador" }).toString()
                )

                while (running.get() && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    handleClientLine(line, cleanIp)
                }
            } catch (_: Exception) {
                if (running.get()) {
                    emit(
                        TeamRoomSnapshot(
                            status = "error",
                            isLocal = true,
                            errorMessage = "No se pudo conectar a $cleanIp. Verifica estar en el mismo Wi-Fi o Hotspot."
                        )
                    )
                }
            }
        }
    }

    private fun handleClientLine(line: String, ip: String) {
        try {
            val json = JSONObject(line)
            when (json.optString("type")) {
                "welcome" -> emit(snapshot.copy(myPlayerId = json.optString("playerId")))
                "room_state" -> {
                    val arr = json.optJSONArray("players")
                    val list = mutableListOf<TeamMember>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            list.add(
                                TeamMember(
                                    id = o.optString("id"),
                                    name = o.optString("name"),
                                    team = o.optString("team", "A"),
                                    goals = o.optInt("goals", 0),
                                    isHost = o.optBoolean("isHost", false)
                                )
                            )
                        }
                    }
                    emit(
                        snapshot.copy(
                            status = json.optString("status", "waiting"),
                            isLocal = true,
                            roomCode = ip,
                            hostId = "host",
                            durationSec = json.optInt("durationSec", snapshot.durationSec),
                            remainingSeconds = json.optInt("remaining", snapshot.remainingSeconds),
                            levelNumber = json.optInt("level", snapshot.levelNumber),
                            goalsA = json.optInt("goalsA", 0),
                            goalsB = json.optInt("goalsB", 0),
                            players = list,
                            winnerTeam = json.optString("winnerTeam", ""),
                            mvpLabel = json.optString("mvp", ""),
                            errorMessage = ""
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    fun switchTeam(team: String) {
        val cleanTeam = if (team == "B") "B" else "A"
        if (snapshot.isHost) {
            if (hostStatus != "playing") {
                hostPlayers.firstOrNull { it.isHost }?.team = cleanTeam
                broadcastHostState()
            }
        } else {
            ioPool.execute {
                clientWriter?.let {
                    sendLine(it, JSONObject().put("type", "switch_team").put("team", cleanTeam).toString())
                }
            }
        }
    }

    fun updateHostSettings(durationSec: Int, levelNumber: Int) {
        if (!snapshot.isHost || hostStatus == "playing") return
        hostDurationSec = durationSec
        hostRemaining = durationSec
        hostLevel = levelNumber
        broadcastHostState()
    }

    fun startMatch() {
        if (!snapshot.isHost) return
        hostStatus = "playing"
        hostRemaining = hostDurationSec
        hostPlayers.forEach { it.goals = 0 }
        broadcastHostState()

        ioPool.execute {
            while (running.get() && hostStatus == "playing") {
                Thread.sleep(1000L)
                if (!running.get() || hostStatus != "playing") break
                hostRemaining -= 1
                if (hostRemaining <= 0) {
                    hostRemaining = 0
                    hostStatus = "finished"
                    val gA = hostPlayers.filter { it.team == "A" }.sumOf { it.goals }
                    val gB = hostPlayers.filter { it.team == "B" }.sumOf { it.goals }
                    val winner = when {
                        gA > gB -> "A"
                        gB > gA -> "B"
                        else -> "DRAW"
                    }
                    val top = hostPlayers.maxByOrNull { it.goals }
                    val mvp = if (top != null && top.goals > 0) "${top.name} (${top.goals})" else ""
                    broadcastHostState(winnerTeam = winner, mvp = mvp)
                    break
                } else {
                    broadcastHostState()
                }
            }
        }
    }

    fun sendGoal() {
        if (snapshot.isHost) {
            if (hostStatus == "playing") {
                hostPlayers.firstOrNull { it.isHost }?.let { it.goals += 1 }
                broadcastHostState()
            }
        } else {
            ioPool.execute {
                clientWriter?.let { sendLine(it, JSONObject().put("type", "goal").toString()) }
            }
        }
    }

    private fun broadcastHostState(winnerTeam: String = "", mvp: String = "") {
        val gA = hostPlayers.filter { it.team == "A" }.sumOf { it.goals }
        val gB = hostPlayers.filter { it.team == "B" }.sumOf { it.goals }
        val roster = hostPlayers.map { TeamMember(it.id, it.name, it.team, it.goals, it.isHost) }

        val jsonPlayers = JSONArray()
        roster.forEach { p ->
            jsonPlayers.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("team", p.team)
                    .put("goals", p.goals)
                    .put("isHost", p.isHost)
            )
        }

        val packet = JSONObject()
            .put("type", "room_state")
            .put("status", hostStatus)
            .put("durationSec", hostDurationSec)
            .put("remaining", hostRemaining)
            .put("level", hostLevel)
            .put("goalsA", gA)
            .put("goalsB", gB)
            .put("players", jsonPlayers)
            .put("winnerTeam", winnerTeam)
            .put("mvp", mvp)
            .toString()

        emit(
            TeamRoomSnapshot(
                status = hostStatus,
                isLocal = true,
                roomCode = hostIp,
                myPlayerId = "host",
                hostId = "host",
                durationSec = hostDurationSec,
                remainingSeconds = hostRemaining,
                levelNumber = hostLevel,
                goalsA = gA,
                goalsB = gB,
                players = roster,
                winnerTeam = winnerTeam,
                mvpLabel = mvp
            )
        )

        ioPool.execute {
            hostPlayers.forEach { conn ->
                conn.writer?.let { sendLine(it, packet) }
            }
        }
    }

    private fun sendLine(writer: BufferedWriter, line: String) {
        try {
            synchronized(writer) {
                writer.write(line)
                writer.newLine()
                writer.flush()
            }
        } catch (_: Exception) {
        }
    }

    fun stopAll() {
        running.set(false)
        hostStatus = "idle"
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        hostPlayers.forEach {
            try {
                it.socket?.close()
            } catch (_: Exception) {
            }
        }
        hostPlayers.clear()
        try {
            clientSocket?.close()
        } catch (_: Exception) {
        }
        clientSocket = null
        clientWriter = null
        emit(TeamRoomSnapshot(status = "idle", isLocal = true))
    }

    private fun getLocalIpv4Address(): String? {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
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

    private fun getBroadcastAddresses(): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (ia in iface.interfaceAddresses) {
                    ia.broadcast?.let { result.add(it) }
                }
            }
        } catch (_: Exception) {
        }
        if (result.isEmpty()) {
            try {
                result.add(InetAddress.getByName("255.255.255.255"))
            } catch (_: Exception) {
            }
        }
        return result
    }

    companion object {
        const val TCP_PORT = 45455
        const val DISCOVERY_PORT = 45456
        private const val MAGIC = "FUTBOLITO_LAN_V1"
    }
}

