# Mis Reglas proyecto Futbolito
1. Responde siempre en español.
2. Explica los cambios de código de forma clara y paso a paso.
3. Prioriza soluciones limpias y bien comentadas.
4. No elimines código existente sin avisar previamente.
5. Antes de hacer algo dime si me entiendes, y cómo lo harías sin modificar nada en el código hasta planificarlo y darte la instrucción de que lo hagas.
6. Pruebas y Validación:
   - Revisar que no haya errores de sintaxis ni de compilación antes de dar por terminado un cambio.
   - Avisar siempre si se requiere reinstalar o actualizar el APK en el celular para ver los cambios.
7. Cuando te dicte algo exclusivamente en el micrófono, quiero ver en texto lo que te dije.
8. Al finalizar correctamente una nueva actualización en Futbolito, siempre incrementar la versión (`versionCode` y `versionName`), compilar el APK release firmado, hacer `commit` y `push` a GitHub, y publicar el nuevo Release en GitHub con el archivo adjunto llamado exactamente `Futbolito.apk` (para mantener siempre activo el enlace de descarga directa `.../releases/latest/download/Futbolito.apk`) y un resumen breve en español de "Qué hay de nuevo" para que se pueda actualizar directo desde el teléfono.
9. No hacer nada hasta que te dé la orden de hacerlo, y avísame si vas a hacer algo que no te pedí o lo entendiste mal.
10. Nunca subir al repositorio público de GitHub la llave de firma (`.jks` / `.keystore`), contraseñas ni tokens (mantenerlos siempre en `.gitignore`), y firmar siempre todas las versiones release con la misma llave para permitir actualizar encima sin perder datos.
11. Mantener siempre las pruebas unitarias del motor de física y detección de goles en verde, y no romper el formato de los récords ni el escudo guardado del usuario al actualizar la app.

