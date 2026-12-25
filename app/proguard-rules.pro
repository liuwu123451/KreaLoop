# Gson 用反射读写这些混淆字段名，release 构建若开启混淆需要保留字段名。
-keepclassmembers class com.krealoop.loopsmith.data.network.model.** {
    <fields>;
}
-keep class com.krealoop.loopsmith.data.network.model.** { *; }

# Retrofit
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**

# AppsFlyer
-keep class com.appsflyer.** { *; }
-dontwarn com.appsflyer.**

# Media3 / Coil 的反射入口
-dontwarn androidx.media3.**
