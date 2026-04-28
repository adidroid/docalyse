#include <jni.h>

extern "C"
JNIEXPORT jstring JNICALL
Java_vectorDatabase_LlamaBridge_test(JNIEnv* env, jobject) {
    return env->NewStringUTF("JNI WORKS");
}