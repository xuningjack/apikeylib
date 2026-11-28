# Preserve SignHelper and its dynamically registered JNI native methods under R8/ProGuard.
-keep class com.jack.apikeylib.SignHelper {
    public static *;
    native <methods>;
}
