# Used only with -Psehat5.shrink=true (see app/build.gradle.kts). Shrink, but never rename or drop
# anything reached from native code or by reflection.
-dontobfuscate

# MediaPipe Tasks (JNI + protobuf-lite reflection)
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**

# Vosk + JNA (JNA builds structures and callbacks by reflection)
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**

# SQLCipher (JNI)
-keep class net.zetetic.** { *; }

# Our own model and data classes (Room entities are kept by Room's rules; this is belt and braces)
-keep class com.team1032.sehat5.core.** { *; }

# ML Kit text recognition (bundled model, JNI)
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-dontwarn com.google.mlkit.**
