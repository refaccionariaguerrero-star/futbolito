package com.futbolito.app.network

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente WebSocket para salas multijugador por equipos EN LÍNEA (Wi-Fi / Datos móviles vía Render).
 */
class MatchRoomClient(
    private val onStateChange: (TeamRoomSnapshot) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var snapshot = TeamRoomSnapshot()

    private fun emit(newState: TeamRoomSnapshot) {
        snapshot = newState
        mainHandler.post { onStateChange(newState) }
    }

    fun createRoom(serverUrl: String, playerName: String, durationSec: Int, levelNumber: Int) {
        connect(serverUrl) { ws ->
            ws.send(
                JSONObject().apply {
                    put("type", "create_room")
                    put("name", playerName)
                    put("durationSec", durationSec)
                    put("level", levelNumber)
                }.toString()
            )
        }
    }

    fun joinRoom(serverUrl: String, code: String, playerName: String) {
        connect(serverUrl) { ws ->
            ws.send(
                JSONObject().apply {
                    put("type", "join_room")
                    put("code", code.trim().uppercase())
                    put("name", playerName)
                }.toString()
            )
        }
    }

    fun switchTeam(team: String) {
        socket?.send(JSONObject().put("type", "switch_team").put("team", team).toString())
    }

    fun updateSettings(durationSec: Int, levelNumber: Int) {
        socket?.send(
            JSONObject()
                .put("type", "update_settings")
                .put("durationSec", durationSec)
                .put("level", levelNumber)
                .toString()
        )
    }

    fun startMatch() {
        socket?.send(JSONObject().put("type", "start_match").toString())
    }

    fun sendGoal() {
        socket?.send(JSONObject().put("type", "goal").toString())
    }

    fun disconnect() {
        try {
            socket?.close(1000, "Saliendo")
        } catch (_: Exception) {
        }
        socket = null
        emit(TeamRoomSnapshot(status = "idle", isLocal = false))
    }

    private fun connect(serverUrl: String, onOpenAction: (WebSocket) -> Unit) {
        try {
            socket?.close(1000, "Reconectando")
        } catch (_: Exception) {
        }
        socket = null
        emit(TeamRoomSnapshot(status = "connecting", isLocal = false))

        val cleanUrl = serverUrl.trim()
            .replace("https://", "wss://")
            .replace("http://", "ws://")

        val request = try {
            Request.Builder().url(cleanUrl).build()
        } catch (_: Exception) {
            emit(TeamRoomSnapshot(status = "error", isLocal = false, errorMessage = "URL de servidor inválida."))
            return
        }

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onOpenAction(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleJsonMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                emit(
                    snapshot.copy(
                        status = "error",
                        isLocal = false,
                        errorMessage = "Sin conexión al servidor en línea. Verifica Render o usa modo Local."
                    )
                )
            }
        })
    }

    private fun handleJsonMessage(text: String) {
        try {
            val json = JSONObject(text)
            when (json.optString("type")) {
                "welcome" -> emit(snapshot.copy(myPlayerId = json.optString("playerId")))
                "room_state" -> {
                    val arr = json.optJSONArray("players")
                    val list = mutableListOf<TeamMember>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            list.add(
                                TeamMember(
                                    id = obj.optString("id"),
                                    name = obj.optString("name"),
                                    team = obj.optString("team", "A"),
                                    goals = obj.optInt("goals", 0),
                                    isHost = obj.optBoolean("isHost", false)
                                )
                            )
                        }
                    }
                    emit(
                        snapshot.copy(
                            status = json.optString("status", "waiting"),
                            isLocal = false,
                            roomCode = json.optString("code", snapshot.roomCode),
                            hostId = json.optString("hostId", snapshot.hostId),
                            durationSec = json.optInt("durationSec", snapshot.durationSec),
                            remainingSeconds = json.optInt("remaining", snapshot.remainingSeconds),
                            levelNumber = json.optInt("level", snapshot.levelNumber),
                            goalsA = json.optInt("goalsA", 0),
                            goalsB = json.optInt("goalsB", 0),
                            players = list,
                            winnerTeam = json.optString("winnerTeam", snapshot.winnerTeam),
                            mvpLabel = json.optString("mvp", snapshot.mvpLabel),
                            errorMessage = ""
                        )
                    )
                }
                "tick" -> emit(snapshot.copy(remainingSeconds = json.optInt("remaining", snapshot.remainingSeconds)))
                "error" -> emit(
                    snapshot.copy(
                        status = "error",
                        errorMessage = json.optString("message", "Error en la sala.")
                    )
                )
            }
        } catch (_: Exception) {
        }
    }
}
