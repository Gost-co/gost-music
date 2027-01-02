# R8 / ProGuard rules for the release build.
#
# STATUS: release builds currently ship with `isMinifyEnabled = false` (app/build.gradle.kts), so
# these rules are not applied yet. They are written and kept here because the file used to be the
# untouched Android Studio template — i.e. the `proguardFiles(...)` line in the release block looked
# like a configured, working optimization step while it could not have kept anything alive.
#
# Before flipping `isMinifyEnabled` to true, verify on a real device: playback start/stop from the
# notification, the LAN sync server, Room queries, and artwork loading (the classes below are the
# ones the default optimize profile can strip or rename out from under).

# --- Reflection / framework lookups -------------------------------------------------------------

# Room generates GostDatabase_Impl at build time and loads it with Class.forName("<name>_Impl"), so
# both sides of that pair must survive renaming. room-runtime ships a consumer rule for the _Impl
# constructor; the explicit keeps below cover this project's own names as well.
-keep class com.example.data.local.GostDatabase { *; }
-keep class com.example.data.local.GostDatabase_Impl { *; }

# Room entity/DAO types are also referenced from generated adapters.
-keep class com.example.data.local.TrackEntity { *; }
-keep class com.example.data.local.PlaylistEntity { *; }
-keep class com.example.data.local.PlaylistTrackCrossRef { *; }
-keep class com.example.data.local.HistoryEntity { *; }
-keep class com.example.data.local.PlayEventEntity { *; }

# The manifest-declared receiver is instantiated by name from the notification PendingIntents.
# AGP auto-generates a keep rule for manifest components, but the receiver is also reached from
# hand-built intents, so pin it explicitly.
-keep class com.example.player.PlaybackActionReceiver { *; }

# --- Third-party libraries ----------------------------------------------------------------------
# OkHttp, Coil, kotlinx.coroutines and androidx.* all ship consumer ProGuard rules in their AARs,
# so they intentionally have no entry here. Do not add `-keep class okhttp3.** { *; }` style
# blanket rules: they cancel most of the size win for libraries that already know how to shrink.

# --- Diagnostics -------------------------------------------------------------------------------

# Crash reports from a signed release are unreadable without a mapping file. Upload the per-build
# mapping (RELEASING.md) rather than disabling obfuscation; keep the file names so stack traces still
# say which class failed.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Annotations the app actually inspects at runtime (Compose/Room metadata, Kotlin nullability).
-keepattributes *Annotation*, InnerClasses, Signature

# --- What NOT to strip -------------------------------------------------------------------------

# Kotlin serialization-free domain models: the app hand-rolls org.json, so no field-based
# reflection keep rules are needed. Keep enum name()/valueOf used by AudioSource/RepeatMode/…
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
