package cn.jack.apikeynativelib

import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.jack.apikeylib.SignHelper

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rootView = findViewById<android.view.View>(R.id.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val deviceInfoText = findViewById<TextView>(R.id.device_info)
        deviceInfoText.text = buildString {
            append("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            append(" | ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        }

        // 乱序请求参数，用于验证 Native 按 key 排序、拼接 value、双层 MD5 的正确性
        val requestBody = "d=4&b=2&a=1&c=3"
        val userToken = "demo_token"
        val timestamp = 1764342485000L // 64 位毫秒时间戳，用于验证 32/64 位 ABI 无截断

        val sampleText = findViewById<TextView>(R.id.sample_text)
        val encryptBytesText = findViewById<TextView>(R.id.getJniEncryptBytes)
        val encryptBytesByMd5Text = findViewById<TextView>(R.id.getJniEncrptyBytesByMd5)

        try {
            val nativeAuthBasic = SignHelper.getAuthorization(requestBody)
            val kotlinAuthBasic = EncryptUtil.expectedAuthorization(requestBody, null, 0L, APP_KEY)

            val nativeAuthFull = SignHelper.getAuthorization(requestBody, userToken, timestamp)
            val kotlinAuthFull = EncryptUtil.expectedAuthorization(requestBody, userToken, timestamp, APP_KEY)

            Log.d(TAG, "Basic Auth match=${nativeAuthBasic == kotlinAuthBasic}, Full Auth match=${nativeAuthFull == kotlinAuthFull}")

            sampleText.text = buildString {
                appendLine("【1. getAuthorization（按 key 排序 + 双层 MD5）】")
                appendLine("origin: $requestBody")
                appendLine("Native (无 token/ts): $nativeAuthBasic")
                appendLine("Kotlin 对照校验: ${if (nativeAuthBasic == kotlinAuthBasic) "PASS" else "FAIL"}")
                appendLine("Native (含 token + 64位 ts): $nativeAuthFull")
                append("Kotlin 对照校验: ${if (nativeAuthFull == kotlinAuthFull) "PASS" else "FAIL"}")
            }

            val nativeEncrypt = SignHelper.getJniEncryptBytes(requestBody)
            val kotlinEncrypt = EncryptUtil.expectedEncryptBytes(requestBody, APP_KEY)
            encryptBytesText.text = buildString {
                appendLine("【2. getJniEncryptBytes（源串 + appKey -> MD5）】")
                appendLine("Native: $nativeEncrypt")
                append("Kotlin 对照校验: ${if (nativeEncrypt == kotlinEncrypt) "PASS" else "FAIL"}")
            }

            val nativeEncryptByMd5 = SignHelper.getJniEncryptBytesByMd5(requestBody)
            val kotlinEncryptByMd5 = EncryptUtil.expectedEncryptBytesByMd5(requestBody, APP_KEY)
            encryptBytesByMd5Text.text = buildString {
                appendLine("【3. getJniEncryptBytesByMd5（MD5(源串) + appKey -> MD5）】")
                appendLine("Native: $nativeEncryptByMd5")
                append("Kotlin 对照校验: ${if (nativeEncryptByMd5 == kotlinEncryptByMd5) "PASS" else "FAIL"}")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "JNI execution error", t)
            sampleText.text = "JNI error: ${t.message}"
        }
    }

    companion object {
        private const val TAG = "ApiKeyNativeLib"
        const val APP_KEY = "123456"
    }
}
