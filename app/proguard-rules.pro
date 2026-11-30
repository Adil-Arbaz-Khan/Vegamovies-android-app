# Kotlinx Serialization & Navigation3 NavKeys
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.example.vegamovies.**$$serializer { *; }
-keepclassmembers class com.example.vegamovies.** { *** Companion; }
-keepclasseswithmembers class com.example.vegamovies.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.example.vegamovies.*Route* { *; }
-keep class com.example.vegamovies.MainShell* { *; }
-keep class * implements androidx.navigation3.runtime.NavKey { *; }

# WorkManager, Room & App Startup
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.ListenableWorker { public <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.startup.Initializer { <init>(); }

# Mozilla GeckoView
-keep class org.mozilla.geckoview.** { *; }
-keep class org.mozilla.gecko.** { *; }
-dontwarn org.mozilla.geckoview.**
-dontwarn org.mozilla.gecko.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
