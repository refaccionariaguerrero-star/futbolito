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

data class VersusSnapshot(
    val status: String = "idle", // idle, connecting, waiting, playing, finished, error
    val roomCode: String = "",
    val myPlayerId: String = "",
    val myName: String = "Tú",
    val opponentName: String = "Rival",
    val myGoals: Int = 0,
    val opponentGoals: Int = 0,
    val remainingSeconds: Int = 60,
    val levelNumber: Int = 2,
    val winnerId: String = "",
    val errorMessage: String = ""
)

/**
 * Cliente WebSocket ligero para salas 1 vs 1 en tiempo real.
 */
class MatchRoomClient(
    private val onStateChange: (VersusSnapshot) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var snapshot = VersusSnapshot()

    private fun emit(newState: VersusSnapshot) {
        snapshot = newState
        mainHandler.post { onStateChange(newState) }
    }

    fun createRoom(serverUrl: String, playerName: String, durationSec: Int, levelNumber: Int) {
        connect(serverUrl) { ws ->
            val payload = JSONObject().apply {
                put("type", "create_room")
                put("name", playerName)
                put("durationSec", durationSec)
                put("level", levelNumber)
            }
            ws.send(payload.toString())
        }
    }

    fun joinRoom(serverUrl: String, code: String, playerName: String) {
        connect(serverUrl) { ws ->
            val payload = JSONObject().apply {
                put("type", "join_room")
                put("code", code.trim().uppercase())
                put("name", playerName)
            }
            ws.send(payload.toString())
        }
    }

    fun sendGoal() {
        socket?.send(JSONObject().put("type", "goal").toString())
    }

    fun requestRematch() {
        socket?.send(JSONObject().put("type", "rematch").toString())
    }

    fun disconnect() {
        try {
            socket?.close(1000, "Saliendo")
        } catch (_: Exception) {
        }
        socket = null
        emit(VersusSnapshot(status = "idle"))
    }

    private fun connect(serverUrl: String, onOpenAction: (WebSocket) -> Unit) {
        disconnect()
        emit(VersusSnapshot(status = "connecting"))
        val cleanUrl = serverUrl.trim()
            .replace("https://", "wss://")
            .replace("http://", "ws://")

        val request = try {
            Request.Builder().url(cleanUrl).build()
        } catch (_: Exception) {
            emit(VersusSnapshot(status = "error", errorMessage = "URL de servidor inválida."))
            return
        }

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onOpenAction(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                emit(
                    snapshot.copy(
                        status = "error",
                        errorMessage = "No se pudo conectar a la sala 1 vs 1. Verifica que el servidor en Render esté activo."
                    )
                )
            }
        })
    }

    private fun handleMessage(text: String) {
        try {
            val json = JSONObject(text)
            when (json.optString("type")) {
                "room_created" -> emit(
                    snapshot.copy(
                        status = "waiting",
                        roomCode = json.optString("code"),
                        myPlayerId = json.optString("playerId", "p1"),
                        remainingSeconds = json.optInt("durationSec", 60),
                        levelNumber = json.optInt("level", 2),
                        errorMessage = ""
                    )
                )
                "joined" -> emit(
                    snapshot.copy(
                        roomCode = json.optString("code"),
                        myPlayerId = json.optString("playerId", "p2")
                    )
                )
                "match_start" -> {
                    val p1 = json.optJSONObject("p1")
                    val p2 = json.optJSONObject("p2")
                    val amP1 = snapshot.myPlayerId == "p1"
                    val myObj = if (amP1) p1 else p2
                    val oppObj = if (amP1) p2 else p1
                    emit(
                        snapshot.copy(
                            status = "playing",
                            roomCode = json.optString("code", snapshot.roomCode),
                            remainingSeconds = json.optInt("durationSec", 60),
                            levelNumber = json.optInt("level", 2),
                            myName = myObj?.optString("name", "Tú") ?: "Tú",
                            opponentName = oppObj?.optString("name", "Rival") ?: "Rival",
                            myGoals = 0,
                            opponentGoals = 0,
                            winnerId = ""
                        )
                    )
                }
                "score_update" -> {
                    val p1 = json.optJSONObject("p1")
                    val p2 = json.optJSONObject("p2")
                    val amP1 = snapshot.myPlayerId == "p1"
                    val myObj = if (amP1) p1 else p2
                    val oppObj = if (amP1) p2 else p1
                    emit(
                        snapshot.copy(
                            myGoals = myObj?.optInt("goals", snapshot.myGoals) ?: snapshot.myGoals,
                            opponentGoals = oppObj?.optInt("goals", snapshot.opponentGoals) ?: snapshot.opponentGoals
                        )
                    )
                }
                "tick" -> emit(
                    snapshot.copy(remainingSeconds = json.optInt("remaining", snapshot.remainingSeconds))
                )
                "match_end" -> {
                    val p1 = json.optJSONObject("p1")
                    val p2 = json.optJSONObject("p2")
                    val amP1 = snapshot.myPlayerId == "p1"
                    val myObj = if (amP1) p1 else p2
                    val oppObj = if (amP1) p2 else p1
                    emit(
                        snapshot.copy(
                            status = "finished",
                            winnerId = json.optString("winnerId", "draw"),
                            myGoals = myObj?.optInt("goals", snapshot.myGoals) ?: snapshot.myGoals,
                            opponentGoals = oppObj?.optInt("goals", snapshot.opponentGoals) ?: snapshot.opponentGoals
                        )
                    )
                }
                "opponent_left", "error" -> emit(
                    snapshot.copy(
                        status = "error",
                        errorMessage = json.optString("message", "Conexión interrumpida.")
                    )
                )
            }
        } catch (_: Exception) {
        }
    }
}

