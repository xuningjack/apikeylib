package com.jack.apikeylib

/**
 * 网络请求签名工具类（Kotlin 重写，底层通过 JNI 动态注册调用 C++ 原生实现）。
 *
 * 所有对外方法均标注 [@JvmStatic]，同时兼容 Kotlin 与 Java 调用方式。
 */
object SignHelper {

    init {
        System.loadLibrary("api_helper")
    }

    /**
     * 对 `requestBody`（格式如 `key1=value1&key2=value2`）按 key 字典序升序排序，
     * 对键值做 URL 编码后拼接全部 value，先做一次 MD5，
     * 再依次拼接 `userToken`、Native 层隐藏的 `appKey`、`timestamp`（非 0 时）后做第二次 MD5。
     *
     * @param requestBody 请求参数字符串（格式：`key1=value1&key2=value2`），可为 null
     * @param userToken   用户 token，无则传 null
     * @param timestamp   64 位请求时间戳，无则传 0L
     * @return 32 位小写十六进制 MD5 签名
     */
    @JvmStatic
    @JvmOverloads
    fun getAuthorization(
        requestBody: String?,
        userToken: String? = null,
        timestamp: Long = 0L,
    ): String = get_Authorization(requestBody, userToken, timestamp)

    /**
     * 原有签名字符串直接拼接 Native 层 `appKey` 后求 MD5。
     *
     * @param sign 待加盐签名的字符串，可为 null
     * @return 32 位小写十六进制 MD5 签名
     */
    @JvmStatic
    fun getJniEncryptBytes(sign: String?): String = get_JniEncryptBytes(sign)

    /**
     * 先对源字符串求 MD5，再拼接 Native 层 `appKey`，再求一次 MD5 生成最终签名。
     *
     * @param sign 源数据字符串，可为 null
     * @return 32 位小写十六进制 MD5 签名
     */
    @JvmStatic
    fun getJniEncryptBytesByMd5(sign: String?): String = get_JniEncrptyBytesByMd5(sign)

    /**
     * 向后兼容旧版方法名，功能与 [getJniEncryptBytesByMd5] 完全一致。
     */
    @JvmStatic
    @Deprecated(
        message = "方法名存在历史拼写错误，请迁移至 getJniEncryptBytesByMd5",
        replaceWith = ReplaceWith("getJniEncryptBytesByMd5(sign)"),
    )
    fun getJniEncrptyBytesByMd5(sign: String?): String = get_JniEncrptyBytesByMd5(sign)

    @JvmStatic
    private external fun get_Authorization(
        requestBody: String?,
        userToken: String?,
        timestamp: Long,
    ): String

    @JvmStatic
    private external fun get_JniEncryptBytes(sign: String?): String

    @JvmStatic
    private external fun get_JniEncrptyBytesByMd5(sign: String?): String
}
