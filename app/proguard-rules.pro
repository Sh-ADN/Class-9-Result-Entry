# Preserve line numbers and mask file names so mapping.txt cleanly deobfuscates release crashes.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room loads the KSP-generated AppDatabase_Impl class by name via reflection at runtime.
-keep class * extends androidx.room.RoomDatabase { *; }

# Converters.kt persists SyncState using .name and restores it via SyncState.valueOf(String).
-keepclassmembers enum com.abutorab.resultentry.data.SyncState {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

# org.json ships in the Android framework SDK (not in the APK), so no keep rule is needed.
# kotlinx.coroutines and Jetpack Compose supply their own consumer ProGuard rules via their AARs.