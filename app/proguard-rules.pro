# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# --- Minification release ---

# Moshi codegen : conserve les adaptateurs générés (recherche réflexive par Moshi)
-keepnames @com.squareup.moshi.JsonClass class *
-if @com.squareup.moshi.JsonClass class *
-keep class <1>JsonAdapter {
    <init>(com.squareup.moshi.Moshi);
}

# Rétention des annotations nécessaires à la sérialisation / kotlin-reflect
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Retrofit : signatures génériques des méthodes de service
# (Retrofit fournit ses règles consumer ; celles-ci sont redondantes par sécurité)
-keepattributes Exceptions
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
