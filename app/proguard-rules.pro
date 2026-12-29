# Preserve kotlinx.serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.slatenote.app.model.**$$serializer { *; }
-keepclassmembers class com.slatenote.app.model.** { *** Companion; }
-keepclasseswithmembers class com.slatenote.app.model.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.slatenote.app.update.**$$serializer { *; }
-keepclassmembers class com.slatenote.app.update.** { *** Companion; }
-keepclasseswithmembers class com.slatenote.app.update.** { kotlinx.serialization.KSerializer serializer(...); }

# Preserve androidx.ink JNI callbacks
-keepclassmembers class androidx.ink.** { *; }
