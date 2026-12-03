const http = require("http");
const { WebSocketServer } = require("ws");

const PORT = process.env.PORT || 8080;

// Salas activas en memoria:
// code -> { code, hostId, durationSec, level, status, remaining, timer, players: [{ ws, id, name, team, goals }] }
const rooms = new Map();
let nextPlayerSeq = 1;

function generateRoomCode() {
  const digits = Math.floor(100 + Math.random() * 900);
  const code = `GOL-${digits}`;
  return rooms.has(code) ? generateRoomCode() : code;
}

function sendJson(ws, payload) {
  if (ws && ws.readyState === 1) {
    ws.send(JSON.stringify(payload));
  }
}

function teamGoals(room, team) {
  return room.players
    .filter((p) => p.team === team)
    .reduce((acc, p) => acc + p.goals, 0);
}

function buildRoster(room) {
  return room.players.map((p) => ({
    id: p.id,
    name: p.name,
    team: p.team,
    goals: p.goals,
    isHost: p.id === room.hostId
  }));
}

function broadcastRoomState(room, extra = {}) {
  const payload = {
    type: "room_state",
    code: room.code,
    hostId: room.hostId,
    status: room.status,
    durationSec: room.durationSec,
    remaining: room.remaining,
    level: room.level,
    goalsA: teamGoals(room, "A"),
    goalsB: teamGoals(room, "B"),
    players: buildRoster(room),
    ...extra
  };
  room.players.forEach((p) => sendJson(p.ws, payload));
}

function startMatch(room) {
  if (room.timer) clearInterval(room.timer);
  room.status = "playing";
  room.remaining = room.durationSec;
  room.players.forEach((p) => {
    p.goals = 0;
  });

  broadcastRoomState(room, { event: "match_start" });

  room.timer = setInterval(() => {
    room.remaining -= 1;
    if (room.remaining <= 0) {
      clearInterval(room.timer);
      room.timer = null;
      room.remaining = 0;
      room.status = "finished";

      const goalsA = teamGoals(room, "A");
      const goalsB = teamGoals(room, "B");
      const winnerTeam = goalsA > goalsB ? "A" : goalsB > goalsA ? "B" : "DRAW";
      const sorted = [...room.players].sort((a, b) => b.goals - a.goals);
      const mvp = sorted.length > 0 && sorted[0].goals > 0
        ? `${sorted[0].name} (${sorted[0].goals})`
        : "";

      broadcastRoomState(room, {
        event: "match_end",
        winnerTeam,
        mvp
      });
    } else {
      room.players.forEach((p) =>
        sendJson(p.ws, { type: "tick", remaining: room.remaining })
      );
    }
  }, 1000);
}

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ ok: true, rooms: rooms.size }));
    return;
  }
  res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
  res.end("Futbolito Multijugador por Equipos (WebSocket) activo");
});

const wss = new WebSocketServer({ server });

wss.on("connection", (ws) => {
  let currentRoom = null;
  const playerId = `p${nextPlayerSeq++}`;

  ws.on("message", (raw) => {
    let msg;
    try {
      msg = JSON.parse(raw.toString());
    } catch {
      return;
    }

    if (msg.type === "create_room") {
      const code = generateRoomCode();
      const durationSec = [30, 60, 120, 180].includes(Number(msg.durationSec))
        ? Number(msg.durationSec)
        : 60;
      const level = [1, 2, 3, 4].includes(Number(msg.level)) ? Number(msg.level) : 2;
      const player = {
        ws,
        id: playerId,
        name: String(msg.name || "Jugador").slice(0, 18),
        team: "A",
        goals: 0
      };
      currentRoom = {
        code,
        hostId: playerId,
        durationSec,
        level,
        status: "waiting",
        remaining: durationSec,
        timer: null,
        players: [player]
      };
      rooms.set(code, currentRoom);
      sendJson(ws, { type: "welcome", playerId });
      broadcastRoomState(currentRoom);
      return;
    }

    if (msg.type === "join_room") {
      const code = String(msg.code || "").trim().toUpperCase();
      const room = rooms.get(code);
      if (!room) {
        sendJson(ws, { type: "error", message: `La sala ${code} no existe.` });
        return;
      }
      if (room.status === "playing") {
        sendJson(ws, { type: "error", message: "El partido ya está en curso." });
        return;
      }
      const countA = room.players.filter((p) => p.team === "A").length;
      const countB = room.players.filter((p) => p.team === "B").length;
      const autoTeam = countB <= countA ? "B" : "A";
      const player = {
        ws,
        id: playerId,
        name: String(msg.name || "Jugador").slice(0, 18),
        team: autoTeam,
        goals: 0
      };
      room.players.push(player);
      currentRoom = room;
      sendJson(ws, { type: "welcome", playerId });
      broadcastRoomState(room);
      return;
    }

    if (msg.type === "switch_team" && currentRoom && currentRoom.status !== "playing") {
      const me = currentRoom.players.find((p) => p.id === playerId);
      if (!me) return;
      const requested = msg.team === "A" || msg.team === "B" ? msg.team : (me.team === "A" ? "B" : "A");
      me.team = requested;
      broadcastRoomState(currentRoom);
      return;
    }

    if (msg.type === "update_settings" && currentRoom && currentRoom.hostId === playerId && currentRoom.status !== "playing") {
      if ([30, 60, 120, 180].includes(Number(msg.durationSec))) {
        currentRoom.durationSec = Number(msg.durationSec);
        currentRoom.remaining = currentRoom.durationSec;
      }
      if ([1, 2, 3, 4].includes(Number(msg.level))) {
        currentRoom.level = Number(msg.level);
      }
      broadcastRoomState(currentRoom);
      return;
    }

    if ((msg.type === "start_match" || msg.type === "rematch") && currentRoom && currentRoom.hostId === playerId) {
      if (currentRoom.players.length < 1) return;
      startMatch(currentRoom);
      return;
    }

    if (msg.type === "goal" && currentRoom && currentRoom.status === "playing") {
      const me = currentRoom.players.find((p) => p.id === playerId);
      if (!me) return;
      me.goals += 1;
      broadcastRoomState(currentRoom);
    }
  });

  ws.on("close", () => {
    if (!currentRoom) return;
    currentRoom.players = currentRoom.players.filter((p) => p.id !== playerId);
    if (currentRoom.players.length === 0) {
      if (currentRoom.timer) clearInterval(currentRoom.timer);
      rooms.delete(currentRoom.code);
    } else {
      if (currentRoom.hostId === playerId) {
        currentRoom.hostId = currentRoom.players[0].id;
      }
      broadcastRoomState(currentRoom);
    }
  });
});

server.listen(PORT, () => {
  console.log(`Futbolito Multijugador escuchando en puerto ${PORT}`);
});
