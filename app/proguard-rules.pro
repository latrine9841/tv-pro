# Keep Kotlinx Serialization models & serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.tvhelper.app.model.**$$serializer { *; }
-keepclassmembers class com.tvhelper.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.tvhelper.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.tvhelper.app.server.WebAdminServer$* { *; }

# Keep Android components
-keep class com.tvhelper.app.MainActivity { *; }
-keep class com.tvhelper.app.BootReceiver { *; }
-keep class com.tvhelper.app.HomeAccessibilityService { *; }

# Keep NanoHTTPD & OkHttp
-dontwarn fi.iki.elonen.**
-keep class fi.iki.elonen.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
