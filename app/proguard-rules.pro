# ErdibanApp R8 configuration
#
# R8 is used to remove unused code, which makes the APK much smaller.
# Names are not obfuscated: the app is free software, and keeping the original names
# avoids breaking code that relies on class or field names (serialization, reflection)
# and keeps stack traces readable in bug reports.
-dontobfuscate

-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Nextcloud Single Sign-On: requests are serialized and sent to the Nextcloud Files app,
# which deserializes them with the same class and field names.
-keep class com.nextcloud.android.sso.** { *; }
-keep interface com.nextcloud.android.sso.** { *; }

# App models: passed between screens as Serializable / Parcelable extras.
-keep class net.eneiluj.moneybuster.model.** { *; }

# Serializable classes: keep the members used by Java serialization.
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# Reproducible builds: some R8 optimizations of these coroutine classes are not
# deterministic (see https://f-droid.org/docs/Reproducible_Builds/).
-keep class kotlinx.coroutines.CoroutineExceptionHandler
-keep class kotlinx.coroutines.internal.MainDispatcherFactory

# Optional dependencies referenced by libraries but not used by the app.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn java.beans.**
-dontwarn org.slf4j.**
