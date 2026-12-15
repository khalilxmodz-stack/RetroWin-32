#include <jni.h>

extern "C"
JNIEXPORT jstring JNICALL
Java_com_retrowin_app_MainActivity_nativeEngineStatus(JNIEnv* env, jclass) {
    // The Android launcher is ready, but Wine/Box86 are intentionally not
    // reported as available until their ARM32 runtime is built and bundled.
    return env->NewStringUTF(
        "Launcher ready. Windows compatibility runtime is not bundled yet."
    );
}
