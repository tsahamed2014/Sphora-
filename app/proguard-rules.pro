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

# Keep @Keep annotated Firestore models and serialization fields if minification is enabled
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.model.** { *; }

# Keep Firebase Auth & Firestore reflection metadata
-keepattributes Signature
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Preserve coroutine cancellation/debugger hooks and avoid R8 stripping Credential Manager classes
-dontwarn kotlinx.coroutines.**
-keepnames class androidx.credentials.** { *; }
