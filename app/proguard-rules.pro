# Reglas ProGuard / R8 para Futbolito
-keepattributes *Annotation*
-keep class com.futbolito.app.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

