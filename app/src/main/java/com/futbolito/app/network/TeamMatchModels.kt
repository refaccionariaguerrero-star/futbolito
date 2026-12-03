package com.futbolito.app.network

/**
 * Integrante conectado dentro de una sala multijugador (Local LAN o En Línea).
 */
data class TeamMember(
    val id: String,
    val name: String,
    val team: String, // "A" o "B"
    val goals: Int = 0,
    val isHost: Boolean = false
)

/**
 * Sala local detectada automáticamente en la red Wi-Fi o Zona Wi-Fi (Hotspot).
 */
data class DiscoveredLocalRoom(
    val hostIp: String,
    val port: Int,
    val hostName: String,
    val playerCount: Int,
    val durationSec: Int,
    val lastSeenMs: Long
)

/**
 * Estado unificado de una sala multijugador por equipos (funciona igual en Local y En Línea).
 */
data class TeamRoomSnapshot(
    val status: String = "idle", // idle, connecting, waiting, playing, finished, error
    val isLocal: Boolean = false,
    val roomCode: String = "",   // Código GOL-XXX en línea, o IP local en modo Local
    val myPlayerId: String = "",
    val hostId: String = "",
    val durationSec: Int = 60,
    val remainingSeconds: Int = 60,
    val levelNumber: Int = 2,
    val goalsA: Int = 0,
    val goalsB: Int = 0,
    val players: List<TeamMember> = emptyList(),
    val winnerTeam: String = "", // "A", "B", "DRAW"
    val mvpLabel: String = "",
    val errorMessage: String = ""
) {
    val isHost: Boolean get() = myPlayerId.isNotBlank() && myPlayerId == hostId
    val myTeam: String get() = players.firstOrNull { it.id == myPlayerId }?.team ?: "A"
    val teamAPlayers: List<TeamMember> get() = players.filter { it.team == "A" }
    val teamBPlayers: List<TeamMember> get() = players.filter { it.team == "B" }
}

