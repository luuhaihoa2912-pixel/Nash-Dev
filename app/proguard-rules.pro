# Keep Shizuku UserService and AIDL interfaces intact
-keep class com.example.engine.NashShizukuUserService { *; }
-keep class com.example.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }
-keepclassmembers class * extends android.os.Binder { *; }
