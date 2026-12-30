# Keep kotlinx.serialization annotations and generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.iconcraft.studio.model.** { *; }
-keep,includedescriptorclasses class com.iconcraft.studio.model.**$$serializer { *; }
-keepclassmembers class com.iconcraft.studio.model.** {
    *** Companion;
}

# Keep Android apksig for on-device APK v1/v2/v3 signing
-keep class com.android.apksig.** { *; }
-dontwarn com.android.apksig.**

# OkHttp / Okio / TLS optional deps
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**
