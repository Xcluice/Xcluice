# Keep WorkManager worker and Android components instantiated by reflection
-keep class com.xcluice.app.data.CheckWorker { *; }
-keep class com.xcluice.app.data.NotifyService { *; }
-keep class com.xcluice.app.data.XPushService { *; }
-keep class com.xcluice.app.data.BootReceiver { *; }

# Silence harmless optional dependency warnings from OkHttp / Tink / Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
