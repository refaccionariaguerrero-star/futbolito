const http = require("http");
const { WebSocketServer } = require("ws");

const PORT = process.env.PORT || 8080;

// Salas activas en memoria: code -> { code, durationSec, level, players: [{ ws, id, name, goals }], timer, remaining, status }
const rooms = new Map();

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

function broadcast(room, payload) {
  room.players.forEach((p) => sendJson(p.ws, payload));
}

function startMatch(room) {
  if (room.timer) clearInterval(room.timer);
  room.status = "playing";
  room.remaining = room.durationSec;
  room.players.forEach((p) => {
    p.goals = 0;
  });

  const [p1, p2] = room.players;
  broadcast(room, {
    type: "match_start",
    code: room.code,
    durationSec: room.durationSec,
    level: room.level,
    p1: { id: p1.id, name: p1.name, goals: 0 },
    p2: { id: p2.id, name: p2.name, goals: 0 }
  });

  room.timer = setInterval(() => {
    room.remaining -= 1;
    broadcast(room, {
      type: "tick",
      remaining: Math.max(0, room.remaining)
    });
    if (room.remaining <= 0) {
      clearInterval(room.timer);
      room.timer = null;
      room.status = "finished";
      const [a, b] = room.players;
      let winnerId = "draw";
      if (a && b) {
        if (a.goals > b.goals) winnerId = a.id;
        else if (b.goals > a.goals) winnerId = b.id;
      }
      broadcast(room, {
        type: "match_end",
        winnerId,
        p1: a ? { id: a.id, name: a.name, goals: a.goals } : null,
        p2: b ? { id: b.id, name: b.name, goals: b.goals } : null
      });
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
  res.end("Futbolito 1 vs 1 WebSocket Server activo");
});

const wss = new WebSocketServer({ server });

wss.on("connection", (ws) => {
  let currentRoom = null;
  let playerId = null;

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
      playerId = "p1";
      const player = {
        ws,
        id: playerId,
        name: String(msg.name || "Jugador 1").slice(0, 18),
        goals: 0
      };
      currentRoom = {
        code,
        durationSec,
        level,
        players: [player],
        timer: null,
        remaining: durationSec,
        status: "waiting"
      };
      rooms.set(code, currentRoom);
      sendJson(ws, {
        type: "room_created",
        code,
        playerId,
        durationSec,
        level
      });
      return;
    }

    if (msg.type === "join_room") {
      const code = String(msg.code || "").trim().toUpperCase();
      const room = rooms.get(code);
      if (!room) {
        sendJson(ws, { type: "error", message: `La sala ${code} no existe.` });
        return;
      }
      if (room.players.length >= 2) {
        sendJson(ws, { type: "error", message: "La sala ya está llena." });
        return;
      }
      playerId = "p2";
      const player = {
        ws,
        id: playerId,
        name: String(msg.name || "Jugador 2").slice(0, 18),
        goals: 0
      };
      room.players.push(player);
      currentRoom = room;
      sendJson(ws, { type: "joined", code, playerId });
      startMatch(room);
      return;
    }

    if (msg.type === "goal" && currentRoom && currentRoom.status === "playing") {
      const me = currentRoom.players.find((p) => p.id === playerId);
      if (!me) return;
      me.goals += 1;
      const [p1, p2] = currentRoom.players;
      broadcast(currentRoom, {
        type: "score_update",
        p1: p1 ? { id: p1.id, name: p1.name, goals: p1.goals } : null,
        p2: p2 ? { id: p2.id, name: p2.name, goals: p2.goals } : null
      });
      return;
    }

    if (msg.type === "rematch" && currentRoom && currentRoom.players.length === 2) {
      startMatch(currentRoom);
    }
  });

  ws.on("close", () => {
    if (!currentRoom) return;
    if (currentRoom.timer) clearInterval(currentRoom.timer);
    currentRoom.players = currentRoom.players.filter((p) => p.ws !== ws);
    if (currentRoom.players.length === 0) {
      rooms.delete(currentRoom.code);
    } else {
      broadcast(currentRoom, {
        type: "opponent_left",
        message: "Tu rival salió de la sala."
      });
      rooms.delete(currentRoom.code);
    }
  });
});

server.listen(PORT, () => {
  console.log(`Futbolito 1 vs 1 escuchando en puerto ${PORT}`);
});

