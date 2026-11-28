package com.jack.apikeylib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * 校验 SignHelper 的 JVM 字节码契约与 C++ JNI_OnLoad 动态注册表完全一致。
 *
 * 使用 Class.forName(..., initialize = false, ...) 检查字节码签名，
 * 避免在宿主 JVM 单元测试阶段触发 System.loadLibrary("api_helper")。
 */
class SignHelperContractTest {

    @Test
    fun verifyNativeMethodSignaturesMatchJniMethodTable() {
        val clazz = Class.forName(
            "com.jack.apikeylib.SignHelper",
            false,
            this::class.java.classLoader,
        )

        val getAuth = clazz.getDeclaredMethod(
            "get_Authorization",
            String::class.java,
            String::class.java,
            Long::class.javaPrimitiveType,
        )
        assertTrue("get_Authorization must be static", Modifier.isStatic(getAuth.modifiers))
        assertTrue("get_Authorization must be native", Modifier.isNative(getAuth.modifiers))
        assertEquals(String::class.java, getAuth.returnType)

        val getEncrypt = clazz.getDeclaredMethod("get_JniEncryptBytes", String::class.java)
        assertTrue("get_JniEncryptBytes must be static", Modifier.isStatic(getEncrypt.modifiers))
        assertTrue("get_JniEncryptBytes must be native", Modifier.isNative(getEncrypt.modifiers))
        assertEquals(String::class.java, getEncrypt.returnType)

        val getEncryptByMd5 = clazz.getDeclaredMethod("get_JniEncrptyBytesByMd5", String::class.java)
        assertTrue("get_JniEncrptyBytesByMd5 must be static", Modifier.isStatic(getEncryptByMd5.modifiers))
        assertTrue("get_JniEncrptyBytesByMd5 must be native", Modifier.isNative(getEncryptByMd5.modifiers))
        assertEquals(String::class.java, getEncryptByMd5.returnType)
    }

    @Test
    fun verifyPublicStaticJvmApiCompatibility() {
        val clazz = Class.forName(
            "com.jack.apikeylib.SignHelper",
            false,
            this::class.java.classLoader,
        )

        val publicAuth = clazz.getMethod(
            "getAuthorization",
            String::class.java,
            String::class.java,
            Long::class.javaPrimitiveType,
        )
        assertTrue(Modifier.isStatic(publicAuth.modifiers))

        val publicEncrypt = clazz.getMethod("getJniEncryptBytes", String::class.java)
        assertTrue(Modifier.isStatic(publicEncrypt.modifiers))

        val publicEncryptByMd5 = clazz.getMethod("getJniEncryptBytesByMd5", String::class.java)
        assertTrue(Modifier.isStatic(publicEncryptByMd5.modifiers))

        val legacyEncryptByMd5 = clazz.getMethod("getJniEncrptyBytesByMd5", String::class.java)
        assertTrue(Modifier.isStatic(legacyEncryptByMd5.modifiers))
    }
}
