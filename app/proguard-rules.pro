# Room stores enum names and tag lists as strings; nothing here needs keeping.
-keepclassmembers enum * { *; }
-dontwarn org.jetbrains.annotations.**

# Gson is only used for the backup file and settings blob; keep the model classes.
-keep class com.sarim.khata.data.** { *; }
-keep class com.sarim.khata.domain.** { *; }
