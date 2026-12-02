# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class com.ultimate.launcher.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ultimate.launcher.**$$serializer { *; }
-keepclassmembers class com.ultimate.launcher.** {
    *** Companion;
}
# Services / receivers referenced from the manifest are kept by AAPT rules.
