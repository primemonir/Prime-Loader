-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'p'
-mergeinterfacesaggressively

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

-keep public class com.primemonir.loader.PrimeLoaderApp { *; }
-keep public class com.primemonir.loader.MainActivity { *; }
-keep public class com.primemonir.loader.core.BootCompletedReceiver { *; }

# Keep Enum values() and valueOf() for DataStore & JSON ConfigBackupManager under R8 Full Mode
-keepclassmembers enum com.primemonir.loader.core.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keep class com.topjohnwu.superuser.** { *; }
-dontwarn com.topjohnwu.superuser.**

-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
