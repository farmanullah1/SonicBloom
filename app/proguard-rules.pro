# SonicBloom R8 / ProGuard keep rules

# Keep @Serializable navigation routes and backup/smart-playlist models
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.example.ui.navigation.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.data.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.ui.util.**$$serializer { *; }

# Keep Room database entities & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-dontwarn androidx.room.**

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
