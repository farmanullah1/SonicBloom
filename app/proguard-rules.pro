# SonicBloom R8 / ProGuard keep rules

# Keep @Serializable navigation routes and backup/smart-playlist/diagnostics models
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.example.ui.navigation.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.data.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.ui.util.**$$serializer { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}

# Keep Room database entities, DAOs & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-keep @androidx.room.Dao interface com.example.data.local.** { *; }
-dontwarn androidx.room.**

# Keep WorkManager Workers & reflection-constructed Android entrypoints
-keep public class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep public class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.data.repository.WaveformPreIndexWorker { *; }
-keep class com.example.playback.SonicBloomPlaybackService { *; }
-keep class com.example.playback.SonicBloomTileService { *; }
-keep class com.example.widget.SonicBloomWidgetProvider { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.SonicBloomApplication { *; }

# Keep Media3 AudioProcessor and reflection hooks
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep AndroidX FileProvider & Diagnostics models/codecs
-keep class androidx.core.content.FileProvider { *; }
-keep class com.example.diagnostics.** { *; }

# Keep DataStore protobufs and Coroutines Main dispatcher
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**
-keepclassmembers class * implements androidx.datastore.core.Serializer { *; }
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

