-keep class com.orbis.android.nativebridge.** { *; }
-keepclassmembers class com.orbis.android.nativebridge.ProgressListener {
    public void onProgress(java.lang.String, java.lang.String, long, long);
}
