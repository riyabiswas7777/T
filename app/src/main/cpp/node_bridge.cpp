// Native JNI bridge + protected endpoint/key vault + release anti-tamper.
// Forward-declares node::Start to avoid heavy node.h/v8.h dependencies.

#include <jni.h>
#include <string>
#include <vector>
#include <cstdlib>
#include <cstring>
#include <cstdio>
#include <cctype>
#include <dirent.h>
#include <unistd.h>
#include <pthread.h>
#include <android/log.h>

#define TAG "NODEJS"

namespace node { int Start(int argc, char** argv); }

namespace {

static int s_pfd[2];
static bool s_logging = false;
static jobject g_app_ctx = nullptr;
static pthread_mutex_t g_ctx_mu = PTHREAD_MUTEX_INITIALIZER;

static void* log_pump(void*) {
    ssize_t rdsz;
    char buf[2048];
    while ((rdsz = read(s_pfd[0], buf, sizeof(buf) - 1)) > 0) {
        if (buf[rdsz - 1] == '\n') rdsz--;
        buf[rdsz] = '\0';
        __android_log_write(ANDROID_LOG_INFO, TAG, buf);
    }
    return nullptr;
}

static void start_logging() {
    if (s_logging) return;
    s_logging = true;
    setvbuf(stdout, nullptr, _IOLBF, 0);
    setvbuf(stderr, nullptr, _IONBF, 0);
    pipe(s_pfd);
    dup2(s_pfd[1], STDOUT_FILENO);
    dup2(s_pfd[1], STDERR_FILENO);
    pthread_t t;
    pthread_create(&t, nullptr, log_pump, nullptr);
    pthread_detach(t);
}

static void wipe_mem(void* p, size_t n) {
    volatile unsigned char* vp = reinterpret_cast<volatile unsigned char*>(p);
    while (n--) *vp++ = 0;
}

static std::string decode_bytes(const unsigned char* enc, size_t len, unsigned char salt) {
    std::string out(len, '\0');
    for (size_t i = 0; i < len; ++i) {
        unsigned char k = static_cast<unsigned char>((salt + i * 0x5D) & 0xFF)
                        ^ static_cast<unsigned char>((i * 0x1F) & 0xFF);
        out[i] = static_cast<char>(enc[i] ^ k);
    }
    return out;
}

static void clear_exc(JNIEnv* env) {
    if (env->ExceptionCheck()) env->ExceptionClear();
}

static jobject resolve_ctx(JNIEnv* env, jobject ctx) {
    if (ctx != nullptr) return env->NewLocalRef(ctx);
    pthread_mutex_lock(&g_ctx_mu);
    jobject cached = g_app_ctx ? env->NewLocalRef(g_app_ctx) : nullptr;
    pthread_mutex_unlock(&g_ctx_mu);
    if (cached != nullptr) return cached;

    jclass at_cls = env->FindClass("android/app/ActivityThread");
    if (!at_cls) { clear_exc(env); return nullptr; }
    jmethodID cur_app = env->GetStaticMethodID(at_cls, "currentApplication", "()Landroid/app/Application;");
    jobject app = cur_app ? env->CallStaticObjectMethod(at_cls, cur_app) : nullptr;
    clear_exc(env);
    env->DeleteLocalRef(at_cls);
    return app;
}

static bool has_tracer() {
    FILE* f = std::fopen("/proc/self/status", "r");
    if (!f) return false;
    char line[256];
    bool traced = false;
    while (std::fgets(line, sizeof(line), f)) {
        if (std::strncmp(line, "TracerPid:", 10) == 0) {
            int pid = std::atoi(line + 10);
            if (pid != 0) traced = true;
            break;
        }
    }
    std::fclose(f);
    return traced;
}

static bool str_contains_ci(const char* hay, const char* needle) {
    if (!hay || !needle || !*needle) return false;
    size_t nlen = std::strlen(needle);
    for (const char* p = hay; *p; ++p) {
        size_t i = 0;
        while (i < nlen && p[i] &&
               std::tolower(static_cast<unsigned char>(p[i])) == needle[i]) {
            ++i;
        }
        if (i == nlen) return true;
    }
    return false;
}

// Detects active in-process hooking/instrumentation libraries mapped into this
// app's address space (Frida / Xposed / LSPosed / Substrate). Does not flag
// unrelated root tools not injected into this process.
static bool has_hook_artifact() {
    FILE* f = std::fopen("/proc/self/maps", "r");
    if (!f) return false;
    static const char* kMarkers[] = {
        "frida-agent",
        "frida-gadget",
        "libfrida",
        "gum-js-loop",
        "linjector",
        "xposedbridge",
        "libxposed",
        "edxposed",
        "lsposed",
        "libsubstrate",
    };
    char line[1024];
    bool found = false;
    while (std::fgets(line, sizeof(line), f)) {
        for (const char* marker : kMarkers) {
            if (str_contains_ci(line, marker)) {
                found = true;
                break;
            }
        }
        if (found) break;
    }
    std::fclose(f);
    if (found) return true;

    // Also detect active Frida runtime threads in /proc/self/task/*/comm.
    DIR* dir = ::opendir("/proc/self/task");
    if (!dir) return false;
    struct dirent* ent;
    while ((ent = ::readdir(dir)) != nullptr) {
        if (ent->d_name[0] == '.') continue;
        char path[128];
        std::snprintf(path, sizeof(path), "/proc/self/task/%s/comm", ent->d_name);
        FILE* cf = std::fopen(path, "r");
        if (!cf) continue;
        char comm[64] = {0};
        if (std::fgets(comm, sizeof(comm), cf)) {
            if (str_contains_ci(comm, "gum-js-loop") ||
                str_contains_ci(comm, "pool-frida") ||
                str_contains_ci(comm, "gmain-frida")) {
                found = true;
            }
        }
        std::fclose(cf);
        if (found) break;
    }
    ::closedir(dir);
    return found;
}

// Release-only native integrity check: debuggable builds (AndroidIDE local dev)
// always pass; release builds verify no active ptrace debugger AND match the
// obfuscated signing certificate SHA-256 directly via Android PackageManager.
static bool is_env_safe(JNIEnv* env, jobject ctx_in) {
    jobject ctx = resolve_ctx(env, ctx_in);
    if (!ctx) return false;

    bool safe = false;
    jclass ctx_cls = env->GetObjectClass(ctx);
    jmethodID get_app_info = env->GetMethodID(ctx_cls, "getApplicationInfo", "()Landroid/content/pm/ApplicationInfo;");
    jobject app_info = get_app_info ? env->CallObjectMethod(ctx, get_app_info) : nullptr;
    if (env->ExceptionCheck() || !app_info) {
        clear_exc(env);
        if (app_info) env->DeleteLocalRef(app_info);
        env->DeleteLocalRef(ctx_cls);
        env->DeleteLocalRef(ctx);
        return false;
    }

    jclass ai_cls = env->GetObjectClass(app_info);
    jfieldID flags_fid = env->GetFieldID(ai_cls, "flags", "I");
    jint flags = flags_fid ? env->GetIntField(app_info, flags_fid) : 0;
    clear_exc(env);
    env->DeleteLocalRef(ai_cls);
    env->DeleteLocalRef(app_info);

    // FLAG_DEBUGGABLE (0x2): dev/AndroidIDE test builds pass
    if ((flags & 2) != 0) {
        env->DeleteLocalRef(ctx_cls);
        env->DeleteLocalRef(ctx);
        return true;
    }

    // Release build: block active ptrace attach and in-process hook frameworks.
    if (has_tracer() || has_hook_artifact()) {
        env->DeleteLocalRef(ctx_cls);
        env->DeleteLocalRef(ctx);
        return false;
    }

    jmethodID get_pm = env->GetMethodID(ctx_cls, "getPackageManager", "()Landroid/content/pm/PackageManager;");
    jmethodID get_pkg = env->GetMethodID(ctx_cls, "getPackageName", "()Ljava/lang/String;");
    jobject pm = get_pm ? env->CallObjectMethod(ctx, get_pm) : nullptr;
    jstring pkg = get_pkg ? static_cast<jstring>(env->CallObjectMethod(ctx, get_pkg)) : nullptr;
    if (env->ExceptionCheck() || !pm || !pkg) {
        clear_exc(env);
        if (pm) env->DeleteLocalRef(pm);
        if (pkg) env->DeleteLocalRef(pkg);
        env->DeleteLocalRef(ctx_cls);
        env->DeleteLocalRef(ctx);
        return false;
    }

    // Verify exact package name (blocks package-rename clone/repackage mods).
    jboolean pkg_ok = JNI_FALSE;
    {
        const char* pkg_utf = env->GetStringUTFChars(pkg, nullptr);
        if (pkg_utf) {
            static const unsigned char kPkg[12] = {
                0xd6, 0x72, 0x37, 0xbd, 0x20, 0x7b, 0x3e, 0xef,
                0x14, 0x8a, 0x1f, 0x93
            };
            std::string expected_pkg = decode_bytes(kPkg, sizeof(kPkg), 0xB7);
            if (std::strlen(pkg_utf) == expected_pkg.size()) {
                unsigned char diff = 0;
                for (size_t i = 0; i < expected_pkg.size(); ++i) {
                    diff |= static_cast<unsigned char>(pkg_utf[i])
                          ^ static_cast<unsigned char>(expected_pkg[i]);
                }
                pkg_ok = (diff == 0) ? JNI_TRUE : JNI_FALSE;
            }
            wipe_mem(&expected_pkg[0], expected_pkg.size());
            env->ReleaseStringUTFChars(pkg, pkg_utf);
        }
    }
    if (!pkg_ok) {
        env->DeleteLocalRef(pm);
        env->DeleteLocalRef(pkg);
        env->DeleteLocalRef(ctx_cls);
        env->DeleteLocalRef(ctx);
        return false;
    }

    jclass ver_cls = env->FindClass("android/os/Build$VERSION");
    jfieldID sdk_fid = ver_cls ? env->GetStaticFieldID(ver_cls, "SDK_INT", "I") : nullptr;
    jint sdk = sdk_fid ? env->GetStaticIntField(ver_cls, sdk_fid) : 0;
    clear_exc(env);
    if (ver_cls) env->DeleteLocalRef(ver_cls);

    jclass pm_cls = env->GetObjectClass(pm);
    jmethodID get_pi = env->GetMethodID(pm_cls, "getPackageInfo", "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;");
    jint pi_flags = (sdk >= 28) ? 0x08000000 : 0x00000040;
    jobject pi = get_pi ? env->CallObjectMethod(pm, get_pi, pkg, pi_flags) : nullptr;
    if (env->ExceptionCheck() || !pi) {
        clear_exc(env);
        if (pi) env->DeleteLocalRef(pi);
        env->DeleteLocalRef(pm_cls);
        env->DeleteLocalRef(pm);
        env->DeleteLocalRef(pkg);
        env->DeleteLocalRef(ctx_cls);
        env->DeleteLocalRef(ctx);
        return false;
    }

    jclass pi_cls = env->GetObjectClass(pi);
    jobjectArray sigs = nullptr;
    if (sdk >= 28) {
        jfieldID si_fid = env->GetFieldID(pi_cls, "signingInfo", "Landroid/content/pm/SigningInfo;");
        jobject si = si_fid ? env->GetObjectField(pi, si_fid) : nullptr;
        if (si && !env->ExceptionCheck()) {
            jclass si_cls = env->GetObjectClass(si);
            jmethodID get_acs = env->GetMethodID(si_cls, "getApkContentsSigners", "()[Landroid/content/pm/Signature;");
            sigs = get_acs ? static_cast<jobjectArray>(env->CallObjectMethod(si, get_acs)) : nullptr;
            env->DeleteLocalRef(si_cls);
            env->DeleteLocalRef(si);
        }
    } else {
        jfieldID sig_fid = env->GetFieldID(pi_cls, "signatures", "[Landroid/content/pm/Signature;");
        sigs = sig_fid ? static_cast<jobjectArray>(env->GetObjectField(pi, sig_fid)) : nullptr;
    }
    clear_exc(env);

    // Require strictly one signer (blocks multi-signer APK injection).
    if (sigs && env->GetArrayLength(sigs) == 1) {
        jobject sig0 = env->GetObjectArrayElement(sigs, 0);
        if (sig0) {
            jclass sig_cls = env->GetObjectClass(sig0);
            jmethodID to_ba = env->GetMethodID(sig_cls, "toByteArray", "()[B");
            jbyteArray raw_cert = to_ba ? static_cast<jbyteArray>(env->CallObjectMethod(sig0, to_ba)) : nullptr;
            if (raw_cert && !env->ExceptionCheck()) {
                jclass md_cls = env->FindClass("java/security/MessageDigest");
                jmethodID get_inst = md_cls ? env->GetStaticMethodID(md_cls, "getInstance", "(Ljava/lang/String;)Ljava/security/MessageDigest;") : nullptr;
                jstring alg = env->NewStringUTF("SHA-256");
                jobject md = (get_inst && alg) ? env->CallStaticObjectMethod(md_cls, get_inst, alg) : nullptr;
                if (md && !env->ExceptionCheck()) {
                    jmethodID digest_m = env->GetMethodID(md_cls, "digest", "([B)[B");
                    jbyteArray dig = digest_m ? static_cast<jbyteArray>(env->CallObjectMethod(md, digest_m, raw_cert)) : nullptr;
                    if (dig && !env->ExceptionCheck() && env->GetArrayLength(dig) == 32) {
                        jbyte buf[32];
                        env->GetByteArrayRegion(dig, 0, 32, buf);
                        static const unsigned char kCert[32] = {
                            0x96, 0x8c, 0xa5, 0xa1, 0xc5, 0x0b, 0x55, 0x1e,
                            0x12, 0xc2, 0x84, 0x2e, 0x95, 0x4f, 0x56, 0xf1,
                            0xc2, 0x88, 0x56, 0x67, 0x33, 0x4a, 0x18, 0x31,
                            0x0b, 0xd7, 0xa6, 0xaf, 0x8e, 0x5a, 0x3a, 0xed
                        };
                        std::string expected = decode_bytes(kCert, 32, 0xD5);
                        unsigned char diff = 0;
                        for (int i = 0; i < 32; ++i) {
                            diff |= static_cast<unsigned char>(buf[i]) ^ static_cast<unsigned char>(expected[i]);
                        }
                        safe = (diff == 0);
                        wipe_mem(&expected[0], expected.size());
                        wipe_mem(buf, sizeof(buf));
                    }
                    if (dig) env->DeleteLocalRef(dig);
                    env->DeleteLocalRef(md);
                }
                if (alg) env->DeleteLocalRef(alg);
                if (md_cls) env->DeleteLocalRef(md_cls);
            }
            if (raw_cert) env->DeleteLocalRef(raw_cert);
            env->DeleteLocalRef(sig_cls);
            env->DeleteLocalRef(sig0);
        }
    }
    clear_exc(env);
    if (sigs) env->DeleteLocalRef(sigs);
    env->DeleteLocalRef(pi_cls);
    env->DeleteLocalRef(pi);
    env->DeleteLocalRef(pm_cls);
    env->DeleteLocalRef(pm);
    env->DeleteLocalRef(pkg);
    env->DeleteLocalRef(ctx_cls);
    env->DeleteLocalRef(ctx);
    return safe;
}

} // namespace

extern "C" JNIEXPORT void JNICALL
Java_ayx_whatsapp_NodeBridge_nativeInit(JNIEnv* env, jclass, jobject ctx) {
    if (!ctx) return;
    jclass cls = env->GetObjectClass(ctx);
    jmethodID get_app = env->GetMethodID(cls, "getApplicationContext", "()Landroid/content/Context;");
    jobject app = get_app ? env->CallObjectMethod(ctx, get_app) : nullptr;
    clear_exc(env);
    env->DeleteLocalRef(cls);
    jobject target = app ? app : ctx;
    pthread_mutex_lock(&g_ctx_mu);
    if (!g_app_ctx) {
        g_app_ctx = env->NewGlobalRef(target);
    }
    pthread_mutex_unlock(&g_ctx_mu);
    if (app) env->DeleteLocalRef(app);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_ayx_whatsapp_NodeBridge_nativeVerify(JNIEnv* env, jclass, jobject ctx) {
    return is_env_safe(env, ctx) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_ayx_whatsapp_NodeBridge_nativeVault(JNIEnv* env, jclass, jobject ctx, jint id) {
    if (!is_env_safe(env, ctx)) {
        return env->NewStringUTF("");
    }
    static const unsigned char kV0[20] = {
        0xcb, 0x6b, 0x17, 0x97, 0x18, 0xd5, 0x44, 0xd8, 0x12, 0x8f,
        0x1a, 0xd9, 0xe2, 0xa2, 0x6a, 0xbe, 0xfb, 0xf1, 0x6a, 0xa9
    };
    static const unsigned char kV1[33] = {
        0x2a, 0xef, 0x53, 0x08, 0xee, 0xd5, 0x82, 0x65, 0x9e, 0xaa, 0xb2,
        0x72, 0xb2, 0xee, 0xab, 0x42, 0x9d, 0x41, 0xd6, 0x1e, 0x9a, 0x1f,
        0x8b, 0x0a, 0x99, 0x02, 0xb6, 0x2c, 0x76, 0x34, 0xe6, 0x3d, 0x6e
    };
    static const unsigned char kV2[16] = {
        0x16, 0xb0, 0x72, 0xb8, 0xfd, 0xee, 0x39, 0xff,
        0xf7, 0xb9, 0x77, 0x51, 0xd6, 0x8a, 0x4f, 0x4e
    };
    static const unsigned char kV3[5] = {
        0x08, 0xcc, 0x44, 0x5c, 0xd1
    };

    std::string val;
    switch (id) {
        case 0: val = decode_bytes(kV0, sizeof(kV0), 0xA3); break;
        case 1: val = decode_bytes(kV1, sizeof(kV1), 0x4B); break;
        case 2: val = decode_bytes(kV2, sizeof(kV2), 0x7E); break;
        case 3: val = decode_bytes(kV3, sizeof(kV3), 0x61); break;
        default: return env->NewStringUTF("");
    }
    jstring res = env->NewStringUTF(val.c_str());
    wipe_mem(&val[0], val.size());
    return res;
}

extern "C" JNIEXPORT void JNICALL
Java_ayx_whatsapp_NodeBridge_nativeSetenv(JNIEnv* env, jclass, jstring key, jstring val) {
    const char* k = env->GetStringUTFChars(key, nullptr);
    const char* v = env->GetStringUTFChars(val, nullptr);
    setenv(k, v, 1);
    env->ReleaseStringUTFChars(key, k);
    env->ReleaseStringUTFChars(val, v);
}

extern "C" JNIEXPORT jint JNICALL
Java_ayx_whatsapp_NodeBridge_nativeStart(JNIEnv* env, jclass, jobjectArray args, jstring workdir) {
    if (!is_env_safe(env, nullptr)) {
        return -1;
    }
    start_logging();

    const char* wd = env->GetStringUTFChars(workdir, nullptr);
    chdir(wd);
    env->ReleaseStringUTFChars(workdir, wd);

    int argc = env->GetArrayLength(args);
    std::vector<std::string> store;
    store.reserve(argc);
    for (int i = 0; i < argc; i++) {
        auto s = (jstring) env->GetObjectArrayElement(args, i);
        const char* c = env->GetStringUTFChars(s, nullptr);
        store.emplace_back(c);
        env->ReleaseStringUTFChars(s, c);
        env->DeleteLocalRef(s);
    }
    std::vector<char*> argv;
    argv.reserve(argc + 1);
    for (auto& s : store) argv.push_back(const_cast<char*>(s.c_str()));
    argv.push_back(nullptr);

    return (jint) node::Start(argc, argv.data());
}
