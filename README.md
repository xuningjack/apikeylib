# apikeylib

Android 网络请求签名与密钥防逆向保护库（**Kotlin + JNI + C++17**）。  
核心 `appKey` 与签名拼接逻辑下沉至 Native C++ 动态库 (`libapi_helper.so`)，通过 **JNI 动态注册** 对外提供统一、线程安全且兼容 Kotlin / Java 的签名能力。

---

## 1. 系统整体实现架构

### 1.1 分层架构图

```mermaid
flowchart TB
    subgraph HostApp["宿主应用层 (:app 示例模块)"]
        MA["MainActivity.kt<br/>Edge-to-Edge / 深色模式 / 实时一致性校验"]
        EU["EncryptUtil.kt<br/>纯 Kotlin UTF-8 MD5 对照实现"]
    end

    subgraph LibAPI["Kotlin 接口层 (:apikeylib)"]
        SH["SignHelper (Kotlin object)<br/>@JvmStatic / @JvmOverloads<br/>System.loadLibrary('api_helper')"]
        PG["consumer-rules.pro<br/>R8/ProGuard 防混淆规则"]
    end

    subgraph JNIBridge["JNI 桥接与安全层 (libapi_helper.so)"]
        ONLOAD["JNI_OnLoad<br/>校验并动态注册 kMethodTable"]
        STR["string_helper.h<br/>UTF-8 安全转换 / LocalRef 释放 / Debug-Only 日志"]
    end

    subgraph NativeCore["C++17 核心算法与密钥保护层"]
        AH["api_helper.cpp / api_helper.h<br/>隐藏 kAppKeyChars / 64位时间戳安全拼接"]
        UE["encrypt/urlEncode.h<br/>参数键值对 URL 编码"]
        MD5["encrypt/md5.cpp / md5.h<br/>固定位宽(uint32_t) MD5 摘要实现"]
    end

    subgraph RuntimeABI["Android 多架构原生运行层 (16 KB Page Size 对齐)"]
        ABI1["arm64-v8a (64-bit 主流真机, 16KB 对齐)"]
        ABI2["armeabi-v7a (32-bit 存量真机)"]
        ABI3["x86_64 (64-bit 模拟器/桌面设备, 16KB 对齐)"]
        ABI4["x86 (32-bit 模拟器)"]
    end

    MA --> SH
    MA -.-> EU
    SH -->|"JNI RegisterNatives 动态绑定"| ONLOAD
    PG -.->|"保护类名与 native 签名"| SH
    ONLOAD --> AH
    AH --> STR
    AH --> UE
    AH --> MD5
    NativeCore --> RuntimeABI
```

### 1.2 核心调用与签名时序图

```mermaid
sequenceDiagram
    autonumber
    participant Caller as 调用方 (Kotlin / Java)
    participant Helper as SignHelper (Kotlin object)
    participant ART as ART / JNI 运行时
    participant Native as libapi_helper.so (C++17)

    Note over Helper,Native: 首次访问 SignHelper 时触发类初始化
    Helper->>ART: System.loadLibrary("api_helper")
    ART->>Native: JNI_OnLoad(JavaVM*)
    Native->>ART: FindClass("com/jack/apikeylib/SignHelper") + RegisterNatives(kMethodTable)
    ART-->>Helper: 动态绑定成功

    Caller->>Helper: getAuthorization(requestBody, userToken, timestamp)
    Helper->>Native: get_Authorization(jstring, jstring, jlong)
    Native->>Native: 1. jstring_to_str (UTF-8 安全转换并释放 LocalRef)
    Native->>Native: 2. 按 '&' 拆分参数，按 '=' 分离 key/value 并 UrlEncode
    Native->>Native: 3. 按 key 字典序升序排序并拼接全部 value
    Native->>Native: 4. firstMd5 = MD5(sortedValues)
    Native->>Native: 5. payload = firstMd5 + userToken + kAppKeyChars + int64(timestamp)
    Native->>Native: 6. finalSign = MD5(payload) (32位小写十六进制)
    Native-->>Helper: NewStringUTF(finalSign)
    Helper-->>Caller: 返回最终签名字符串
```

---

## 2. 项目模块与目录结构

```text
apikeylib/
├── build.gradle.kts                     # 根项目 Gradle Kotlin DSL 配置 (AGP 9.0.1 Built-in Kotlin)
├── settings.gradle.kts                  # 多模块仓库与依赖集中管理
├── gradle.properties                    # Gradle / AndroidX / Kotlin 风格全局配置
├── gradle/
│   ├── libs.versions.toml               # Version Catalog 依赖版本目录
│   └── wrapper/                         # Gradle 9.1.0 Wrapper
├── apikeylib/                           # 核心签名库模块 (Android Library / AAR)
│   ├── build.gradle.kts                 # NDK r29 / CMake 3.31.6 / 16KB 页对齐 / 多 ABI 配置
│   ├── CMakeLists.txt                   # C++17 构建脚本、符号隐藏、Debug 日志宏、16KB 链接参数
│   ├── consumer-rules.pro               # 宿主 R8/ProGuard 消费者混淆保护规则
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # 极简 Library Manifest（不污染宿主 Application）
│       │   ├── kotlin/com/jack/apikeylib/
│       │   │   └── SignHelper.kt        # 对外 Kotlin 单例 API（兼容 Java 静态调用）
│       │   └── cpp/
│       │       ├── api_helper.h         # 参数模型 Api_Param、排序拼接与动态注册工具
│       │       ├── api_helper.cpp       # JNI_OnLoad 动态注册与 3 种签名核心实现
│       │       ├── string_helper.h      # 安全 UTF-8 jstring 转换（防空指针/防 LocalRef 泄漏）
│       │       └── encrypt/
│       │           ├── md5.h / md5.cpp  # 独立编译的跨架构固定位宽 MD5 实现
│       │           ├── urlEncode.h      # 与系统 Locale 无关的 ASCII/UTF-8 URL 编码实现
│       │           └── base64.h         # 辅助 Base64 编解码工具（已修复空串越界）
│       └── test/java/com/jack/apikeylib/
│           └── SignHelperContractTest.kt # JNI 静态 native 方法字节码契约单测
└── app/                                 # 示例与验证应用模块
    ├── build.gradle.kts                 # targetSdk 36 / useLegacyPackaging = false
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml      # 显式 android:exported="true" 与 DayNight 主题
        │   ├── kotlin/cn/jack/apikeynativelib/
        │   │   ├── MainActivity.kt      # Edge-to-Edge 全面屏适配 + Native/Kotlin 实时校验界面
        │   │   └── EncryptUtil.kt       # 纯 Kotlin UTF-8 MD5 与算法对照实现
        │   └── res/                     # 滚动布局与 DayNight 主题资源
        └── test/java/cn/jack/apikeynativelib/
            └── EncryptUtilTest.kt       # 算法逻辑与边界条件单元测试
```

---

## 3. Android 设备兼容性与安全加固设计

结合当前主流 Android 系统市场分布与 Google Play 政策（Android 16 占主导、Android 15/14 构筑核心存量、API 21+ 覆盖全球约 **99.9%** 活跃原生设备），项目从构建链到 Native 层进行了全面现代化适配：

| 设计维度 | 升级后方案 | 解决的兼容性与安全问题 |
| :--- | :--- | :--- |
| **SDK 版本矩阵** | `minSdk = 21` / `compileSdk = 36` / `targetSdk = 36` | 覆盖 Android 5.0 ~ Android 16/17 全部主流原生设备，满足 Google Play 最新 targetSdk 要求 |
| **16 KB 内存页大小** | NDK `r29` + `-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON` + `-Wl,-z,max-page-size=16384` + `useLegacyPackaging = false` | 满足 Android 15/16+ 新一代 64 位设备（16 KB Page Size）强制要求，避免 `dlopen` 崩溃 |
| **ABI 架构矩阵** | `arm64-v8a`、`armeabi-v7a`、`x86_64`、`x86` | 移除已废弃的 `armeabi`/`mips`/`mips64`，全面覆盖真机、平板与模拟器 |
| **C++ 运行时** | `c++_static` + C++17 | 替换已被 NDK 移除的 `stlport_static`，无需额外分发 `libc++_shared.so` |
| **32/64 位与区域设置一致** | `timestamp` 使用 `static_cast<int64_t>`；`UrlEncode` 改用纯 ASCII 字符判定 | 修复 32 位 ARM/x86 设备时间戳高位截断，以及 `std::isalnum` 受进程 Locale 影响导致非 ASCII 中文漏编码的跨平台隐患 |
| **JNI 稳定性** | `nullptr` 防御 + 全量 `DeleteLocalRef` + 异常清理 | 消除空输入 `SIGSEGV` 与批量调用时的 ART LocalRef 表溢出崩溃 |
| **逆向与混淆防护** | `-fvisibility=hidden` + `--gc-sections` + `--exclude-libs,ALL` + `JNI_OnLoad` 动态注册 + Release 关闭敏感日志 + `consumer-rules.pro` | 动态符号表仅导出 `JNI_OnLoad`、原生库体积大幅瘦身、Release 包绝不泄露 `appKey`、宿主 R8 混淆不破坏 JNI 绑定 |
| **系统行为适配** | `android:exported="true"`、`enableEdgeToEdge()` + `WindowInsets`、DayNight 主题 | 适配 Android 12+ 导出组件校验、Android 15/16+ 强制 Edge-to-Edge 全面屏与深色模式 |

---

## 4. 提供的签名算法与使用方式

### 4.1 三种签名算法

1. **`SignHelper.getAuthorization(requestBody, userToken = null, timestamp = 0L)`**
   - 将 `requestBody`（形如 `key1=value1&key2=value2`）按 `&` 拆分、按 `=` 分离键值并做 URL 编码；
   - 按 `key` 字典序升序排序，依次拼接全部 `value` 得到 `sortedValues`；
   - 计算 `firstMd5 = MD5(sortedValues)`；
   - 依次拼接 `firstMd5 + (userToken ?: "") + appKey + (if (timestamp != 0L) timestamp else "")` 后再做一次 MD5，输出 32 位小写十六进制字符串。

2. **`SignHelper.getJniEncryptBytes(sign)`**
   - 直接拼接 `(sign ?: "") + appKey` 后做 MD5，输出 32 位小写十六进制字符串。

3. **`SignHelper.getJniEncryptBytesByMd5(sign)`**（旧方法名 `getJniEncrptyBytesByMd5` 已保留 `@Deprecated` 向后兼容）
   - 先对非空 `sign` 计算 MD5，再拼接 `appKey`，最后再做一次 MD5，输出 32 位小写十六进制字符串。

### 4.2 调用示例

**Kotlin：**
```kotlin
import com.jack.apikeylib.SignHelper

val auth1 = SignHelper.getAuthorization("d=4&b=2&a=1&c=3")
val auth2 = SignHelper.getAuthorization(
    requestBody = "d=4&b=2&a=1&c=3",
    userToken = "user_token_xyz",
    timestamp = System.currentTimeMillis(),
)
val sign1 = SignHelper.getJniEncryptBytes("raw_payload")
val sign2 = SignHelper.getJniEncryptBytesByMd5("raw_payload")
```

**Java：**
```java
import com.jack.apikeylib.SignHelper;

String auth = SignHelper.getAuthorization("d=4&b=2&a=1&c=3", "user_token_xyz", System.currentTimeMillis());
String sign1 = SignHelper.getJniEncryptBytes("raw_payload");
String sign2 = SignHelper.getJniEncryptBytesByMd5("raw_payload");
```

---

## 5. 环境要求与构建验证

### 环境要求
- **JDK**: 17 或 21
- **Gradle**: 9.1.0（已通过 Wrapper 锁定）
- **Android Gradle Plugin**: 9.0.1（Built-in Kotlin 2.2.10）
- **Android SDK**: Platform 36 (`compileSdk 36`)
- **NDK / CMake**: NDK `29.0.14206865` (r29 LTS) + CMake `3.31.6`

### 常用命令

```bash
# 编译 Debug / Release APK 与 AAR（包含 4 大 ABI 的 libapi_helper.so）
./gradlew assembleDebug assembleRelease

# 运行全部 JVM 单元测试（包含 JNI 字节码契约与算法对照校验）
./gradlew testDebugUnitTest

# 检查 64 位 .so 是否满足 Android 15/16+ 16 KB (0x4000) 内存页对齐
$ANDROID_HOME/ndk/29.0.14206865/toolchains/llvm/prebuilt/*/bin/llvm-readelf -l \
  apikeylib/build/intermediates/stripped_native_libs/release/stripReleaseDebugSymbols/out/lib/arm64-v8a/libapi_helper.so \
  | grep LOAD

# 检查 Release .so 动态符号表（预期仅导出 JNI_OnLoad）
$ANDROID_HOME/ndk/29.0.14206865/toolchains/llvm/prebuilt/*/bin/llvm-nm -D --defined-only \
  apikeylib/build/intermediates/stripped_native_libs/release/stripReleaseDebugSymbols/out/lib/arm64-v8a/libapi_helper.so

# 检查 APK 16 KB 页对齐打包
$ANDROID_HOME/build-tools/36.1.0/zipalign -c -P 16 -v 4 app/build/outputs/apk/debug/app-debug.apk
```

> **提示**：生产接入前，请修改 [api_helper.cpp](apikeylib/src/main/cpp/api_helper.cpp) 中的 `kAppKeyChars` 为业务自有密钥，并结合签名校验/混淆策略保护原生库。
