-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class id.campusmart.app.** {
    *** Companion;
}
-keepclasseswithmembers class id.campusmart.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.campusmart.app.**$$serializer { *; }
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-keep interface retrofit2.** { *; }
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
