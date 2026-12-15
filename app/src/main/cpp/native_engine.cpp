#include <jni.h>

extern "C"
JNIEXPORT jstring JNICALL
Java_com_retrowin_app_MainActivity_nativeEngineStatus(JNIEnv* env, jclass) {
    return env->NewStringUTF(
        "RetroWin ARM32 native bridge loaded. Windows API support is provided separately by Wine."
    );
}
