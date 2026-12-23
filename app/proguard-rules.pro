# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers for stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class dev.vitalab.airplayer.**$$serializer { *; }
-keepclassmembers class dev.vitalab.airplayer.** {
    *** Companion;
}
-keepclasseswithmembers class dev.vitalab.airplayer.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class dev.vitalab.airplayer.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.session.** { *; }
-keep class androidx.media3.common.** { *; }
-dontwarn androidx.media3.**

# Compose
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# App components (Service / Widget / MainActivity)
-keep public class dev.vitalab.airplayer.MainActivity
-keep public class dev.vitalab.airplayer.AirPlayerApp
-keep public class dev.vitalab.airplayer.player.AirPlaybackService
-keep public class dev.vitalab.airplayer.widget.AirPlayerWidgetProvider
-keepclassmembers class * extends android.appwidget.AppWidgetProvider { *; }

# DataStore protobuf
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# ServiceLoader / META-INF/services preservation for coroutines, media3, and serialization
-dontwarn java.util.ServiceLoader
-keepclassmembers class * {
    public static ** provider();
}
-keep class * implements kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keep class * implements kotlinx.coroutines.CoroutineExceptionHandler { *; }


