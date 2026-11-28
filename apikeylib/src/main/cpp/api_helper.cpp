#include <algorithm>
#include <cstdint>
#include <jni.h>
#include <sstream>
#include <string>
#include <vector>

#include "api_helper.h"
#include "encrypt/md5.h"
#include "string_helper.h"

/**
 * 使用 JNI 动态注册绑定 Kotlin/JVM 类与本地方法，
 * 避免符号名暴露在动态符号表中，同时便于后续扩展与类名迁移。
 */
#define JNI_REG_CLASS "com/jack/apikeylib/SignHelper"

namespace {

    /** 签名密钥（仅驻留在 Native 层） */
    constexpr const char *kAppKeyChars = "123456";

    /**
     * request_body 按照 key 升序排序后对 value 做 URL 编码并拼接（格式：key1=value1&key2=value2）
     * 对拼接串求 MD5 后，再依次拼接 user_token、appKey、timestamp（非 0 时）求最终 MD5（32 位小写）。
     */
    jstring JNICALL get_1Authorization(JNIEnv *env,
                                       jclass,
                                       jstring request_body,
                                       jstring user_token,
                                       jlong timestamp) {
        std::ostringstream ss;
        if (request_body != nullptr) {
            const std::string request_body_str = jack::jstring_to_str(env, request_body);
            std::vector<std::string> string_param_vector;
            jack::split_string(request_body_str, string_param_vector, "&");

            std::vector<jack::Api_Param> param_vector;
            jack::string_vector_2_param_vector(string_param_vector, param_vector);
            std::sort(param_vector.begin(), param_vector.end(), jack::lessApiParam);

            const std::string sorted_values = jack::param_vector_2_string(param_vector);
            LOGI("=======jni-api-params-sorted==========\n%s", sorted_values.c_str());
            ss << sorted_values;
        }

        const std::string raw_values = ss.str();
        LOGI("=======temp before==========\n%s", raw_values.c_str());

        const std::string first_md5 = MD5(raw_values).toStr();
        LOGI("=======temp==========\n%s", first_md5.c_str());

        std::ostringstream final_ss;
        final_ss << first_md5;
        if (user_token != nullptr) {
            final_ss << jack::jstring_to_str(env, user_token);
        }
        final_ss << kAppKeyChars;
        if (timestamp != 0) {
            // 使用固定 64 位整型，修复 32 位 ABI (armeabi-v7a/x86) 下强制转 long 导致的高位截断问题
            final_ss << static_cast<int64_t>(timestamp);
        }

        const std::string final_payload = final_ss.str();
        LOGI("=======ss.str() final==========\n%s", final_payload.c_str());

        return env->NewStringUTF(MD5(final_payload).toStr().c_str());
    }

    /**
     * 原有数据源字符串直接拼接 appKey 后求 MD5（32 位小写）
     */
    jstring JNICALL get_1JniEncryptBytes(JNIEnv *env, jclass, jstring sign) {
        std::ostringstream ss;
        if (sign != nullptr) {
            ss << jack::jstring_to_str(env, sign);
        }
        ss << kAppKeyChars;
        return env->NewStringUTF(MD5(ss.str()).toStr().c_str());
    }

    /**
     * 先对源数据求 MD5，再拼接 appKey 后再求 MD5（32 位小写）
     */
    jstring JNICALL get_1JniEncrptyBytesByMd5(JNIEnv *env, jclass, jstring sign) {
        std::ostringstream ss;
        if (sign != nullptr) {
            const std::string sign_string = jack::jstring_to_str(env, sign);
            ss << MD5(sign_string).toStr();
        }
        ss << kAppKeyChars;
        return env->NewStringUTF(MD5(ss.str()).toStr().c_str());
    }

    const JNINativeMethod kMethodTable[] = {
            {
                    const_cast<char *>("get_Authorization"),
                    const_cast<char *>("(Ljava/lang/String;Ljava/lang/String;J)Ljava/lang/String;"),
                    reinterpret_cast<void *>(get_1Authorization)
            },
            {
                    const_cast<char *>("get_JniEncryptBytes"),
                    const_cast<char *>("(Ljava/lang/String;)Ljava/lang/String;"),
                    reinterpret_cast<void *>(get_1JniEncryptBytes)
            },
            {
                    const_cast<char *>("get_JniEncrptyBytesByMd5"),
                    const_cast<char *>("(Ljava/lang/String;)Ljava/lang/String;"),
                    reinterpret_cast<void *>(get_1JniEncrptyBytesByMd5)
            }
    };

    int register_ndk_load(JNIEnv *env) {
        return registerNativeMethods(env, JNI_REG_CLASS, kMethodTable, NELEM(kMethodTable));
    }
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *) {
    JNIEnv *env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }
    if (register_ndk_load(env) != JNI_TRUE) {
        return JNI_ERR;
    }
    return JNI_VERSION_1_6;
}
