# kotlinx.serialization: keep generated serializers for @Serializable classes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.presetcam.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.presetcam.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# TensorFlow Lite runtime (AI editing): JNI looks these classes up by name.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
