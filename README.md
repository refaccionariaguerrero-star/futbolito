# Futbolito — Laberinto de Fútbol con Balín para Android

Aplicación nativa para Android (**Kotlin + Jetpack Compose**) inspirada en el clásico juguete de acrílico de laberinto de fútbol con balín metálico, controlada inclinando el celular con el acelerómetro.

## Características
- **Física real con acelerómetro** + botón **Calibrar** para jugar cómodo en cualquier postura.
- **Escudo personalizado desde tu galería:** coloca el logo de tu equipo favorito en el círculo central de la cancha y elige su color.
- **3 modos individuales + 1 vs 1 en vivo:**
  - **Contrarreloj (60 s):** mete todos los goles que puedas antes de que acabe el tiempo (+5 s con estrellas de bono).
  - **Niveles / Torneo:** 4 canchas progresivas (Fácil, Clásico, Difícil con portero móvil y Experto con zonas de falta).
  - **Ida y Vuelta:** alterna portería superior e inferior tras cada gol.
  - **1 vs 1 por Sala:** crea una sala con código, elige el tiempo del reto (30 s, 1, 2 o 3 min) e invita a tu rival por WhatsApp.
- **Sonidos ASMR metálicos/acrílicos**, vibración proporcional al impacto, **Estadio Día / Noche**, compartir con descarga directa y auto-actualización desde GitHub Releases.

## Despliegue gratuito del servidor 1 vs 1 en Render.com
1. Entra a [Render.com](https://render.com) → **New → Blueprint** y conecta este repositorio.
2. Render detectará `render.yaml` automáticamente y creará tu servidor gratuito `wss://futbolito-server-xxxx.onrender.com`.
3. (Opcional) Si tu URL cambia, puedes pegarla dentro de **Futbolito → 1 vs 1 Sala → Configurar URL de servidor Render**.

