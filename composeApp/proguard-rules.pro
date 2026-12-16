# Mintara Android R8 Optimization Rules
# Strips unused Material Extended icons (~2,170+ unused vectors), dead code, and debug checks
# while preserving Kotlinx Serialization, Ktor OkHttp, and SQLDelight reflection metadata.

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Kotlinx Serialization
-keep,includedescriptorclasses class app.mintara.**$$serializer { *; }
-keepclassmembers class app.mintara.** {
    *** Companion;
}
-keepclasseswithmembers class app.mintara.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor / OkHttp
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
-keep class io.ktor.** { *; }
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# SQLDelight
-keep class app.mintara.database.** { *; }
