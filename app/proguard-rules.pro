# AyX WhatsApp — ProGuard / R8 rules (release builds only).
#
# Narrowly-scoped keeps. The old blanket "-keep class ayx.whatsapp.** { *; }"
# defeated obfuscation for the entire app; it is replaced below with keeps for
# actual JNI entry points, Android components, serialization and reflection.
#
# If the release APK misbehaves (ClassNotFoundException, missing JNI methods at
# runtime), report it — then tighten these keeps instead of shipping unshrunk.

# --- JNI bridge to libnode.so — native side looks these methods up by name ---
-keepclasseswithmembernames class ayx.whatsapp.NodeBridge {
    native <methods>;
}

# --- Android components (instantiated by the framework) ---
# EVERY manifest component must be kept: R8 renaming/stripping any of
# these kills that service/receiver at runtime (gateway down).
-keep class ayx.whatsapp.MainActivity { *; }
-keep class ayx.whatsapp.ReturnUnlockActivity { *; }
-keep class ayx.whatsapp.IconAxAurora { *; }
-keep class ayx.whatsapp.IconAyxAurora { *; }
-keep class ayx.whatsapp.IconAyxGreen { *; }
-keep class ayx.whatsapp.IconAyxPeri { *; }
-keep class ayx.whatsapp.IconAxGreen { *; }
-keep class ayx.whatsapp.NodeService { *; }
-keep class ayx.whatsapp.Gateway2Service { *; }
-keep class ayx.whatsapp.BroadcastService { *; }
-keep class ayx.whatsapp.AyxFcmService { *; }
-keep class ayx.whatsapp.ReplyReceiver { *; }
-keep class ayx.whatsapp.AyxBgSyncReceiver { *; }
-keep class ayx.whatsapp.NodeRestartReceiver { *; }

# --- WorkManager (instantiated by name from the scheduler) ---
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# --- Data classes used in JSON serialization (Gson/org.json reflection) ---
# Keep fields for model classes serialized to/from the backend.
-keepclassmembers class ayx.whatsapp.** {
    <fields>;
}

# --- Libraries: keep only what R8 cannot infer ---
# Compose: keep composable metadata
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# Coroutines: keep service-loader entries
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# ZXing (QR): keep core decoder
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Emoji2
-keep class androidx.emoji2.** { *; }
-dontwarn androidx.emoji2.**

# Security-crypto (EncryptedSharedPreferences)
-keep class androidx.security.crypto.** { *; }
-dontwarn androidx.security.crypto.**

# WorkManager internals
-keep class androidx.work.** { *; }
-dontwarn androidx.work.**

# Tink (pulled in by security-crypto) references javax.annotation.concurrent.GuardedBy,
# a compile-time-only annotation absent from the APK — safe to silence for R8.
-dontwarn com.google.crypto.tink.**
-dontwarn javax.annotation.concurrent.**

# --- Release hardening ---
# Tighten obfuscation and strip debug/info logging from release builds (keep w/e).
-repackageclasses 'a'
-allowaccessmodification
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}

# --- Deliberately NOT added ---------------------------------------------------
# No certificate pinning: api.imayx.in is served through a Cloudflare Tunnel and
# edge certificates rotate. Pinning would break the app on rotation, so the
# standard Android CA trust store is used instead.
# No blanket "-keep class ayx.whatsapp.**" — see header.

# --- Voice Studio (sherpa-onnx JNI + Commons Compress tar.bz2 extraction) ---
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.apache.commons.compress.**
