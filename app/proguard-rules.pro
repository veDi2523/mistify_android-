# Keep JNI bridge methods called from native Rust code
-keep class com.mystify.android.core.RustBridge { *; }
-keep interface com.mystify.android.core.RustBridge$StateCallback { *; }
