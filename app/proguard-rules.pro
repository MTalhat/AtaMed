# Preserve annotations, generics, and enclosing metadata required by R8 full mode
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# kotlinx.serialization (ScheduleBundle, UserBackup, nested DTOs, and generated $$serializer classes)
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.talha.atamed.data.model.** { *; }
-keep,includedescriptorclasses class com.talha.atamed.**$$serializer { *; }
-keepclassmembers class com.talha.atamed.** {
    *** Companion;
}
-keepclasseswithmembers class com.talha.atamed.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities, DAOs, database subclasses, and generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.talha.atamed.data.db.** { *; }
-keep @androidx.room.Dao interface com.talha.atamed.data.db.** { *; }
-keep class com.talha.atamed.data.db.**_Impl { *; }
-keep class com.talha.atamed.data.db.DateBounds { *; }
-dontwarn androidx.room.paging.**
