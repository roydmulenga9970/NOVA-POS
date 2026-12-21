# Room
-keep class androidx.room.concurrent.TableStates { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class * {
    @androidx.room.Database *;
    @androidx.room.Dao *;
    @androidx.room.Entity *;
    @androidx.room.Fts3 *;
    @androidx.room.Fts4 *;
    @androidx.room.ColumnInfo *;
    @androidx.room.PrimaryKey *;
    @androidx.room.Embedded *;
    @androidx.room.Ignore *;
    @androidx.room.Relation *;
    @androidx.room.Transaction *;
}

# POS Data Models and Exceptions
-keep class com.example.pos.data.** { *; }

# Disable heavy optimizations to save memory
-dontoptimize

# Guava
-dontwarn com.google.common.**
-keep class com.google.common.** { *; }

# Firebase
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Kotlin Coroutines
-keep class kotlinx.coroutines.** { *; }

# ML Kit Barcode Scanning
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
-dontwarn com.google.mlkit.**

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ============================================================
# Phase F2: ProGuard rules for Phase E/D network dependencies
# Added 2026-12-18. Retains Retrofit/OkHttp/Gson/security.crypto
# and the network DTOs that R8 would otherwise obfuscate.
# ============================================================

# JSON field-name and generic-type preservation for Gson
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# --- Gson ---
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-dontwarn sun.misc.**

# --- Network DTOs (Gson reflects on field names; server contract breaks if renamed) ---
-keep class com.example.pos.network.dto.** { *; }

# --- Retrofit ---
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# --- OkHttp ---
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# --- androidx.security.crypto (EncryptedSharedPreferences / MasterKey; uses Tink) ---
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

# --- Phase D3 WorkManager workers (instantiated by class name via reflection) ---
-keep class com.example.pos.sync.** { *; }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
