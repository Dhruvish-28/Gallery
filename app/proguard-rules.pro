# Keep Room generated implementations and models safe under R8
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn java.lang.instrument.**
