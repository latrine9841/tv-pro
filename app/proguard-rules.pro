# Keep ALL model classes, fields, and constructors intact for Kotlinx Serialization across OTA updates!
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keep class com.tvhelper.app.model.** { *; }
-keepclassmembers class com.tvhelper.app.model.** { *; }
-keep,includedescriptorclasses class com.tvhelper.app.model.**$$serializer { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.tvhelper.app.server.WebAdminServer$* { *; }

# Keep Android components
-keep class com.tvhelper.app.MainActivity { *; }
-keep class com.tvhelper.app.BootReceiver { *; }
-keep class com.tvhelper.app.HomeAccessibilityService { *; }

# Keep NanoHTTPD, OkHttp & YouTube JS Bridge
-dontwarn fi.iki.elonen.**
-keep class fi.iki.elonen.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# NewPipeExtractor & Rhino JS engine & transitive parsers
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
-dontwarn org.schabi.newpipe.extractor.**
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
