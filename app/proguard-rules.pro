# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.silo.notes.**$$serializer { *; }
-keepclassmembers class app.silo.notes.** {
    *** Companion;
}
-keepclasseswithmembers class app.silo.notes.** {
    kotlinx.serialization.KSerializer serializer(...);
}
