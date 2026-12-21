#include <jni.h>
#include <string>
#include <thread>
#include <algorithm>
#include "whisper.h"

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_sudip_caption_Whisper_run(JNIEnv* env, jobject, jstring model, jfloatArray audio, jstring lang) {
    const char* m = env->GetStringUTFChars(model, nullptr);
    whisper_context* ctx = whisper_init_from_file_with_params(m, whisper_context_default_params());
    env->ReleaseStringUTFChars(model, m);
    if (!ctx) return nullptr;
    const char* l = env->GetStringUTFChars(lang, nullptr);
    auto p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.language = l;
    p.n_threads = std::max(2u, std::min(6u, std::thread::hardware_concurrency()));
    p.token_timestamps = true;
    p.max_len = 40;
    p.split_on_word = true;
    jsize n = env->GetArrayLength(audio);
    jfloat* data = env->GetFloatArrayElements(audio, nullptr);
    int rc = whisper_full(ctx, p, data, n);
    env->ReleaseFloatArrayElements(audio, data, JNI_ABORT);
    env->ReleaseStringUTFChars(lang, l);
    std::string out;
    for (int i = 0; rc == 0 && i < whisper_full_n_segments(ctx); i++) {
        out += std::to_string(whisper_full_get_segment_t0(ctx, i) * 10) + "\t"
             + std::to_string(whisper_full_get_segment_t1(ctx, i) * 10) + "\t"
             + whisper_full_get_segment_text(ctx, i) + "\n";
    }
    whisper_free(ctx);
    if (rc != 0) return nullptr;
    jbyteArray result = env->NewByteArray(out.size());
    env->SetByteArrayRegion(result, 0, out.size(), (const jbyte*) out.data());
    return result;
}
