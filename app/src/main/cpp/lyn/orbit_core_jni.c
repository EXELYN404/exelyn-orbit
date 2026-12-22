// JNI bridge for the Lyn browser core.
//
// The Lyn compiler emits a single C99 translation unit whose functions are
// file-local. Including it here keeps the contract-checked functions in the
// same translation unit as the JNI entry points, so no symbol rewriting or
// code generation post-processing is required.

#define main lyn_generated_entry
#include "generated/orbit_core.c"
#undef main

#include <jni.h>

static LynStr *orbit_jstr_to_lyn(JNIEnv *env, jstring value) {
    if (value == NULL) return lyn_str_empty();
    const char *chars = (*env)->GetStringUTFChars(env, value, NULL);
    if (chars == NULL) return lyn_str_empty();
    LynStr *out = lyn_str_new(chars);
    (*env)->ReleaseStringUTFChars(env, value, chars);
    return out;
}

static jstring orbit_lyn_to_jstr(JNIEnv *env, LynStr *value) {
    if (value == NULL) return NULL;
    return (*env)->NewStringUTF(env, value->data);
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm;
    (void)reserved;
    lyn_rt_init(0, NULL);
    return JNI_VERSION_1_6;
}

JNIEXPORT jint JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeAbiVersion(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)lyn_fn_abi_version();
}

JNIEXPORT jstring JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeNormalizeUrl(
        JNIEnv *env, jclass clazz, jstring input, jstring searchUrl) {
    (void)clazz;
    LynStr *raw = orbit_jstr_to_lyn(env, input);
    LynStr *search = orbit_jstr_to_lyn(env, searchUrl);
    if (raw->len == 0 || search->len == 0) {
        jstring fallback = orbit_lyn_to_jstr(env, search);
        lyn_release_(raw);
        lyn_release_(search);
        return fallback;
    }
    LynStr *result = lyn_fn_normalize_url(raw, search);
    jstring out = orbit_lyn_to_jstr(env, result);
    lyn_release_(result);
    lyn_release_(raw);
    lyn_release_(search);
    return out;
}

JNIEXPORT jstring JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeResolveUserAgent(
        JNIEnv *env, jclass clazz, jstring defaultUserAgent, jboolean desktop) {
    (void)clazz;
    LynStr *raw = orbit_jstr_to_lyn(env, defaultUserAgent);
    if (raw->len == 0) {
        lyn_release_(raw);
        return NULL;
    }
    LynStr *result = lyn_fn_resolve_user_agent(raw, desktop == JNI_TRUE);
    jstring out = orbit_lyn_to_jstr(env, result);
    lyn_release_(result);
    lyn_release_(raw);
    return out;
}

JNIEXPORT jlong JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeComputeContentInsets(
        JNIEnv *env, jclass clazz,
        jint status, jint topBar, jboolean topCollapsed, jint banner,
        jint bottomBar, jboolean bottomCollapsed, jint systemNav, jint ime,
        jint findTop, jint findBottom, jboolean fullscreen) {
    (void)env;
    (void)clazz;
    if (status < 0 || topBar < 0 || banner < 0 || bottomBar < 0 ||
        systemNav < 0 || ime < 0 || findTop < 0 || findBottom < 0) {
        return 0;
    }
    Lyn_Viewport *viewport = Lyn_Viewport__new();
    viewport->status = status;
    viewport->top_bar = topBar;
    viewport->banner = banner;
    viewport->bottom_bar = bottomBar;
    viewport->system_nav = systemNav;
    viewport->ime = ime;
    Lyn_Insets *insets = lyn_fn_compute_insets(
            viewport,
            topCollapsed == JNI_TRUE,
            bottomCollapsed == JNI_TRUE,
            fullscreen == JNI_TRUE,
            findTop,
            findBottom);
    jlong packed = ((jlong)(insets->top & 0xffffffffLL) << 32) |
                   (jlong)(insets->bottom & 0xffffffffLL);
    lyn_release_(insets);
    lyn_release_(viewport);
    return packed;
}

JNIEXPORT jint JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeNextActiveIndex(
        JNIEnv *env, jclass clazz, jint closed, jint count, jint active) {
    (void)env;
    (void)clazz;
    if (count <= 0 || closed < 0 || closed >= count || active < 0 || active >= count) {
        return 0;
    }
    return (jint)lyn_fn_next_active_index(closed, count, active);
}

JNIEXPORT jboolean JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeShouldRetry(
        JNIEnv *env, jclass clazz, jint errorCode, jint attempts) {
    (void)env;
    (void)clazz;
    if (attempts < 0) return JNI_FALSE;
    return lyn_fn_should_retry(errorCode, attempts) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeShouldUpgradeHttps(
        JNIEnv *env, jclass clazz, jstring url, jboolean httpsOnly, jboolean hostAllowed) {
    (void)clazz;
    LynStr *raw = orbit_jstr_to_lyn(env, url);
    if (raw->len == 0) {
        lyn_release_(raw);
        return JNI_FALSE;
    }
    bool upgrade = lyn_fn_should_upgrade_https(raw, httpsOnly == JNI_TRUE, hostAllowed == JNI_TRUE);
    lyn_release_(raw);
    return upgrade ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_ai_exelyn_orbit_browser_lyn_LynCore_nativeIsSecureUrl(JNIEnv *env, jclass clazz, jstring url) {
    (void)clazz;
    LynStr *raw = orbit_jstr_to_lyn(env, url);
    if (raw->len == 0) {
        lyn_release_(raw);
        return JNI_FALSE;
    }
    bool secure = lyn_fn_is_secure(raw);
    lyn_release_(raw);
    return secure ? JNI_TRUE : JNI_FALSE;
}
