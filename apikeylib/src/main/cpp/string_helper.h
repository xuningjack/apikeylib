#ifndef APIKEYNATIVELIB_STRING_HELPER_H
#define APIKEYNATIVELIB_STRING_HELPER_H

#include <android/log.h>
#include <jni.h>
#include <sstream>
#include <string>
#include <vector>

static const char *const TAG = "jack-jni";

#ifdef APIKEY_DEBUG_LOG
#define LOGI(...) ((void)__android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__))
#define LOGW(...) ((void)__android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__))
#define LOGE(...) ((void)__android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__))
#else
#define LOGI(...) ((void)0)
#define LOGW(...) ((void)0)
#define LOGE(...) ((void)__android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__))
#endif

// 获取数组的大小
#define NELEM(x) ((int)(sizeof(x) / sizeof((x)[0])))

namespace jack {

    inline void split_string(const std::string &s,
                             std::vector<std::string> &v,
                             const std::string &delimiter) {
        if (delimiter.empty()) {
            if (!s.empty()) {
                v.push_back(s);
            }
            return;
        }
        std::string::size_type pos1 = 0;
        std::string::size_type pos2 = s.find(delimiter);
        while (pos2 != std::string::npos) {
            v.push_back(s.substr(pos1, pos2 - pos1));
            pos1 = pos2 + delimiter.size();
            pos2 = s.find(delimiter, pos1);
        }
        if (pos1 != s.length()) {
            v.push_back(s.substr(pos1));
        }
    }

    /**
     * 安全地将 jstring 转为标准 UTF-8 std::string：
     * - 防御 nullptr，避免空指针导致 JNI 崩溃
     * - 通过 String.getBytes("UTF-8") 保持与 JVM 侧标准 UTF-8（含 4 字节 Emoji）字节级一致
     * - 完整释放所有 JNI LocalRef，避免高并发/批量调用时触发局部引用表溢出
     */
    inline std::string jstring_to_str(JNIEnv *env, jstring jstr) {
        if (env == nullptr || jstr == nullptr) {
            return "";
        }

        jclass clsString = env->FindClass("java/lang/String");
        if (clsString == nullptr) {
            if (env->ExceptionCheck()) env->ExceptionClear();
            return "";
        }

        jmethodID mid = env->GetMethodID(clsString, "getBytes", "(Ljava/lang/String;)[B");
        if (mid == nullptr) {
            if (env->ExceptionCheck()) env->ExceptionClear();
            env->DeleteLocalRef(clsString);
            return "";
        }

        jstring charset = env->NewStringUTF("UTF-8");
        if (charset == nullptr) {
            if (env->ExceptionCheck()) env->ExceptionClear();
            env->DeleteLocalRef(clsString);
            return "";
        }

        auto byteArray = static_cast<jbyteArray>(env->CallObjectMethod(jstr, mid, charset));
        env->DeleteLocalRef(charset);
        env->DeleteLocalRef(clsString);

        if (env->ExceptionCheck() || byteArray == nullptr) {
            if (env->ExceptionCheck()) env->ExceptionClear();
            if (byteArray != nullptr) env->DeleteLocalRef(byteArray);
            return "";
        }

        const jsize length = env->GetArrayLength(byteArray);
        std::string result;
        if (length > 0) {
            jbyte *bytes = env->GetByteArrayElements(byteArray, nullptr);
            if (bytes != nullptr) {
                result.assign(reinterpret_cast<const char *>(bytes), static_cast<size_t>(length));
                env->ReleaseByteArrayElements(byteArray, bytes, JNI_ABORT);
            }
        }
        env->DeleteLocalRef(byteArray);
        return result;
    }

    inline std::string string_vector_2_string(const std::vector<std::string> &v) {
        std::ostringstream oss;
        for (size_t i = 0; i < v.size(); ++i) {
            oss << v[i];
            if (i + 1 < v.size()) {
                oss << ", ";
            }
        }
        return oss.str();
    }
}

#endif // APIKEYNATIVELIB_STRING_HELPER_H
