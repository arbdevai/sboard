# Sboard Proguard Rules
-keepattributes *Annotation*, InnerClasses
-dontwarn java.lang.invoke.**

# kotlinx-serialization: keep the generated serializers for the @Serializable
# models (ClipItem for clipboard history JSON, ThemeConfig for themes).
# Without these, R8 renames/removes the serializer classes and reading the
# saved clipboard history or theme crashes on startup.
-dontwarn kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.sahalos.sboard.** {
    *** Companion;
}
-keep class com.sahalos.sboard.**$$serializer { *; }
-keepclassmembers class com.sahalos.sboard.** {
    @kotlinx.serialization.SerialName <fields>;
}

# JNI: keep the native method names in NativeCoreBridge so the Rust
# library (libsboard_core.so) can still find them after obfuscation.
-keepclasseswithmembernames class com.sahalos.sboard.core.NativeCoreBridge {
    native <methods>;
}
