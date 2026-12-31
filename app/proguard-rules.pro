# Preserve JNA and generated UniFFI bindings under R8/ProGuard.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class uniffi.folio_pulse_uniffi.** { *; }
-dontwarn com.sun.jna.**
-dontwarn java.awt.**
