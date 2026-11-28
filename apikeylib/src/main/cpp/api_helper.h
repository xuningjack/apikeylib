#ifndef APIKEYNATIVELIB_API_HELPER_H
#define APIKEYNATIVELIB_API_HELPER_H

#include <cstring>
#include <jni.h>
#include <sstream>
#include <string>
#include <utility>
#include <vector>

#include "encrypt/urlEncode.h"
#include "string_helper.h"

/**
 * 动态注册 native 方法到指定 JVM 类中
 */
inline int registerNativeMethods(JNIEnv *env,
                                 const char *className,
                                 const JNINativeMethod *gMethods,
                                 int numMethods) {
    jclass clazz = env->FindClass(className);
    if (clazz == nullptr) {
        LOGE("FindClass failed for %s", className);
        return JNI_FALSE;
    }
    const jint ret = env->RegisterNatives(clazz, gMethods, numMethods);
    env->DeleteLocalRef(clazz);
    if (ret < 0) {
        LOGE("RegisterNatives failed for %s (code=%d)", className, ret);
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

namespace jack {

    class Api_Param {
    public:
        Api_Param(std::string _key, std::string _value)
                : key(std::move(_key)), value(std::move(_value)) {}

        /**
         * 返回键值对中的值
         */
        const std::string &to_string() const {
            return value;
        }

        std::string key;
        std::string value;
    };

    /**
     * Api_Param 按照 key 的字典序升序排序
     */
    inline bool lessApiParam(const Api_Param &param1, const Api_Param &param2) {
        return std::strcmp(param1.key.c_str(), param2.key.c_str()) < 0;
    }

    /**
     * 把排序后的键值对 value 依次拼接成字符串
     */
    inline std::string param_vector_2_string(const std::vector<Api_Param> &v) {
        std::ostringstream oss;
        for (const auto &param : v) {
            oss << param.to_string();
        }
        return oss.str();
    }

    /**
     * 将 key=value 字符串列表解析并 URL 编码为 Api_Param 集合
     */
    inline size_t string_vector_2_param_vector(const std::vector<std::string> &params_entry,
                                               std::vector<Api_Param> &param_vector) {
        param_vector.reserve(params_entry.size());
        for (const auto &entry : params_entry) {
            std::vector<std::string> entry_vector;
            split_string(entry, entry_vector, "=");

            if (!entry_vector.empty()) {
                param_vector.emplace_back(
                        UrlEncode(entry_vector[0]),
                        (entry_vector.size() > 1) ? UrlEncode(entry_vector[1]) : ""
                );
            }
        }
        return params_entry.size();
    }
}

#endif // APIKEYNATIVELIB_API_HELPER_H
