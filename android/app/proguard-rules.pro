# Aturan ProGuard/R8 untuk build release.

# Gson memakai refleksi terhadap nama field/model.
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }

# Pertahankan model/data app (dipakai Gson, Intent extras, dan refleksi internal).
-keep class id.or.id.masjidabudzar.** { *; }

# Kotlin metadata/coroutines.
-keepclassmembers class **$WhenMappings { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.**

# OkHttp / platform yang opsional.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**

# Adhan.
-keep class com.batoulapps.adhan.** { *; }

# Pertahankan enum values() yang biasa dipakai refleksi.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
