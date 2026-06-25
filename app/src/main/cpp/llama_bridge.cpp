#include <android/log.h>
#include <jni.h>
#include <string>
#include <vector>
#include <cstring>
#include <unistd.h>
#include <sstream>
#include "llama.h"
#include "common.h"
#include "ggml-backend.h"

#define TAG "QwenNPU"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

struct InferenceState {
    llama_model *model = nullptr;
    llama_context *context = nullptr;
    llama_sampler *sampler = nullptr;
    std::string backend_info;
    bool initialized = false;
};

static void log_callback(ggml_log_level level, const char *fmt, void *data) {
    switch (level) {
        case GGML_LOG_LEVEL_ERROR:
            __android_log_print(ANDROID_LOG_ERROR, TAG, "%s", fmt);
            break;
        case GGML_LOG_LEVEL_WARN:
            __android_log_print(ANDROID_LOG_WARN, TAG, "%s", fmt);
            break;
        case GGML_LOG_LEVEL_INFO:
            __android_log_print(ANDROID_LOG_INFO, TAG, "%s", fmt);
            break;
        default:
            __android_log_print(ANDROID_LOG_DEBUG, TAG, "%s", fmt);
            break;
    }
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_qwennpu_InferenceEngine_nativeDetectBackends(
    JNIEnv *env, jobject) {

    llama_backend_init();

    std::stringstream ss;
    ss << "Backends: ";

    int n_dev = ggml_backend_dev_count();
    ss << n_dev << " devices: ";
    for (int i = 0; i < n_dev; i++) {
        auto *dev = ggml_backend_dev_get(i);
        ss << "[" << ggml_backend_dev_name(dev)
           << ": " << ggml_backend_dev_description(dev) << "] ";
    }

    if (n_dev == 0) ss << "CPU only";

    std::string result = ss.str();
    LOGI("%s", result.c_str());
    llama_backend_free();
    return env->NewStringUTF(result.c_str());
}

extern "C"
JNIEXPORT jlong JNICALL
Java_com_example_qwennpu_InferenceEngine_nativeInit(
    JNIEnv *env, jobject, jstring modelPath) {

    llama_backend_init();
    llama_log_set(log_callback, nullptr);

    const char *path = env->GetStringUTFChars(modelPath, nullptr);
    LOGI("Loading model: %s", path);

    int n_dev = ggml_backend_dev_count();
    LOGI("Available backends: %d", n_dev);
    for (int i = 0; i < n_dev; i++) {
        auto *dev = ggml_backend_dev_get(i);
        LOGI("  Device %d: %s — %s", i,
             ggml_backend_dev_name(dev),
             ggml_backend_dev_description(dev));
    }

    auto *state = new InferenceState();
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = n_dev > 1 ? -1 : 0;

    state->model = llama_model_load_from_file(path, model_params);
    env->ReleaseStringUTFChars(modelPath, path);

    if (!state->model) {
        LOGE("Failed to load model");
        delete state;
        return 0;
    }

    char model_desc[128];
    llama_model_desc(state->model, model_desc, sizeof(model_desc));
    bool gpu = llama_supports_gpu_offload();
    state->backend_info = std::string(model_desc) + " GPU=" + (gpu ? "yes" : "no");
    LOGI("Model: %s", state->backend_info.c_str());

    int n_threads = std::max(1, (int)sysconf(_SC_NPROCESSORS_ONLN) - 2);
    LOGI("Threads: %d", n_threads);

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = 4096;
    ctx_params.n_threads = n_threads;
    ctx_params.n_threads_batch = n_threads;

    state->context = llama_init_from_model(state->model, ctx_params);
    if (!state->context) {
        LOGE("Failed to create context");
        llama_model_free(state->model);
        delete state;
        return 0;
    }

    auto sparams = llama_sampler_chain_default_params();
    state->sampler = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(state->sampler, llama_sampler_init_greedy());

    state->initialized = true;
    LOGI("Ready. Backend: %s", state->backend_info.c_str());
    return reinterpret_cast<jlong>(state);
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_qwennpu_InferenceEngine_nativeGetBackendInfo(
    JNIEnv *env, jobject, jlong contextPtr) {

    auto *state = reinterpret_cast<InferenceState *>(contextPtr);
    if (!state) return env->NewStringUTF("not initialized");
    return env->NewStringUTF(state->backend_info.c_str());
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_qwennpu_InferenceEngine_nativeEvaluate(
    JNIEnv *env, jobject, jlong contextPtr, jstring prompt) {

    auto *state = reinterpret_cast<InferenceState *>(contextPtr);
    if (!state || !state->initialized)
        return env->NewStringUTF("Error: engine not initialized");

    const char *promptStr = env->GetStringUTFChars(prompt, nullptr);
    std::string promptStrCpp(promptStr);
    env->ReleaseStringUTFChars(prompt, promptStr);

    auto tokens = common_tokenize(state->context, promptStrCpp, true);
    if (tokens.empty()) return env->NewStringUTF("");

    auto vocab = llama_model_get_vocab(state->model);
    int n_ctx = llama_n_ctx(state->context);
    int n_len = 512;
    if ((int)tokens.size() + n_len > n_ctx) {
        n_len = n_ctx - (int)tokens.size() - 64;
        if (n_len < 1) n_len = 1;
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), tokens.size());
    if (llama_decode(state->context, batch) != 0)
        return env->NewStringUTF("Error: decode failed");

    std::string result;
    int n_decode = 0;

    while (n_decode < n_len) {
        auto token = llama_sampler_sample(state->sampler, state->context, -1);

        if (llama_vocab_is_eog(vocab, token))
            break;

        auto piece = common_token_to_piece(state->context, token);
        result += piece;

        std::vector<llama_token> next_token = {token};
        batch = llama_batch_get_one(next_token.data(), next_token.size());
        if (llama_decode(state->context, batch) != 0) break;
        n_decode++;
    }

    return env->NewStringUTF(result.c_str());
}

extern "C"
JNIEXPORT jintArray JNICALL
Java_com_example_qwennpu_InferenceEngine_nativeTokenize(
    JNIEnv *env, jobject, jlong contextPtr, jstring text) {

    auto *state = reinterpret_cast<InferenceState *>(contextPtr);
    if (!state || !state->initialized) return nullptr;

    const char *textStr = env->GetStringUTFChars(text, nullptr);
    std::string textCpp(textStr);
    auto tokens = common_tokenize(state->context, textCpp, false);
    env->ReleaseStringUTFChars(text, textStr);

    jintArray result = env->NewIntArray(tokens.size());
    env->SetIntArrayRegion(result, 0, tokens.size(), tokens.data());
    return result;
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_qwennpu_InferenceEngine_nativeRelease(
    JNIEnv *, jobject, jlong contextPtr) {

    auto *state = reinterpret_cast<InferenceState *>(contextPtr);
    if (state) {
        if (state->sampler) llama_sampler_free(state->sampler);
        if (state->context) llama_free(state->context);
        if (state->model) llama_model_free(state->model);
        delete state;
        LOGI("Engine released");
    }
    llama_backend_free();
}
