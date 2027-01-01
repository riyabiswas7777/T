// JNI bridge to tinyasr (dkaraush/tinyasr, Apache-2.0): on-device
// voice-note transcription, no API key. The static library
// libtinyasr.a is built by CI (Rust, aarch64-linux-android) and
// placed next to this file before the CMake build; without it the
// bridge compiles as a stub that reports "not available" so local
// builds never break.
#include <jni.h>
#include <string>
#include <vector>
#ifdef AYX_HAVE_TINYASR
#include "tinyasr.h"
#endif

extern "C" JNIEXPORT jstring JNICALL
Java_ayx_whatsapp_TinyAsr_nativeTranscribe(JNIEnv* env, jobject /*thiz*/,
        jstring modelPath, jstring vadPath, jstring lang, jfloatArray pcm) {
#ifdef AYX_HAVE_TINYASR
    const char* mp = env->GetStringUTFChars(modelPath, nullptr);
    const char* vp = env->GetStringUTFChars(vadPath, nullptr);
    const char* lg = env->GetStringUTFChars(lang, nullptr);
    char err[512] = {0};
    tinyasr_models* m = tinyasr_load_file(mp, vp, err, sizeof(err));
    if (!m) {
        std::string e = std::string("ERR:") + err;
        env->ReleaseStringUTFChars(modelPath, mp);
        env->ReleaseStringUTFChars(vadPath, vp);
        env->ReleaseStringUTFChars(lang, lg);
        return env->NewStringUTF(e.c_str());
    }
    tinyasr_set_threads(m, 2);
    tinyasr_file* f = tinyasr_file_new(m, lg, 0, err, sizeof(err));
    env->ReleaseStringUTFChars(modelPath, mp);
    env->ReleaseStringUTFChars(vadPath, vp);
    env->ReleaseStringUTFChars(lang, lg);
    if (!f) {
        std::string e = std::string("ERR:") + err;
        tinyasr_free(m);
        return env->NewStringUTF(e.c_str());
    }
    jsize n = env->GetArrayLength(pcm);
    std::vector<float> buf(16000);  // 1s chunks
    for (jsize off = 0; off < n; off += (jsize)buf.size()) {
        jsize len = std::min<jsize>((jsize)buf.size(), n - off);
        env->GetFloatArrayRegion(pcm, off, len, buf.data());
        tinyasr_file_push(f, buf.data(), (size_t)len);
    }
    tinyasr_file_finish(f);
    std::string out;
    while (const char* piece = tinyasr_file_next(f)) {
        if (!out.empty()) out += "\n";
        out += piece;  // JSON array of {text,start,end}
    }
    tinyasr_file_free(f);
    tinyasr_free(m);
    return env->NewStringUTF(out.c_str());
#else
    (void)env; (void)modelPath; (void)vadPath; (void)lang; (void)pcm;
    return env->NewStringUTF("ERR:tinyasr library not in this build");
#endif
}

extern "C" JNIEXPORT jboolean JNICALL
Java_ayx_whatsapp_TinyAsr_nativeAvailable(JNIEnv* /*env*/, jobject /*thiz*/) {
#ifdef AYX_HAVE_TINYASR
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}
