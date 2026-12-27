# Preserve JNI bridge class and native method signatures for libtapride_core.so
-keep class id.ac.umy.tapride.bridge.TapRideNativeBridge { *; }
-keepclassmembers class id.ac.umy.tapride.bridge.TapRideNativeBridge {
    native <methods>;
}
