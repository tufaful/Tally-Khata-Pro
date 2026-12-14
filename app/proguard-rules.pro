# Tally Khata Pro R8 / ProGuard Configuration

# Keep Room Database and Entity/DAO query result classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.example.data.dao.CustomerBalanceSummary { *; }
-keep class com.example.data.dao.TransactionSummaryStats { *; }

# Keep AndroidX DataStore preferences
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Strip verbose and debug logs in release builds to prevent data leakage
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Hide original source filenames in stack traces while keeping line numbers for crash triage
-keepattributes LineNumberTable
-renamesourcefileattribute SourceFile
