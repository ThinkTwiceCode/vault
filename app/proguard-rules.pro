# Keep kotlinx.serialization generated serializers and data models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.vault.app.data.**$$serializer { *; }
-keepclassmembers class com.vault.app.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.vault.app.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep kaml / snakeyaml-engine classes used during YAML serialization
-dontwarn org.snakeyaml.engine.**
-keep class com.charleskorn.kaml.** { *; }
-keep class org.snakeyaml.engine.** { *; }
