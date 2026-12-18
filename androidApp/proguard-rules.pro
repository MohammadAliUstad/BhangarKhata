# kotlinx.serialization: keep generated serializers for the AI request/response models.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.bhangarkhata.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.bhangarkhata.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn org.slf4j.**
