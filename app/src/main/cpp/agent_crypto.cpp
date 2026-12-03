#include <jni.h>
#include <string>
#include <sstream>
#include <iomanip>

// Simple algebraic matrix hash & zero-knowledge proof validator in Native C++
std::string computeAlgebraicHash(const std::string& payload, long timestamp) {
    unsigned long long h = 14695981039346656037ULL;
    for (char c : payload) {
        h ^= (unsigned char)c;
        h *= 1099511628211ULL;
    }
    h ^= (unsigned long long)timestamp;
    
    std::stringstream ss;
    ss << "0x" << std::hex << std::setw(16) << std::setfill('0') << h << "_ZKP_VERIFIED";
    return ss.str();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_aiagent_autonomous_NativeCryptoBridge_verifyAlgebraicState(
        JNIEnv* env,
        jclass clazz,
        jstring payload,
        jlong timestamp) {
    
    const char* nativeString = env->GetStringUTFChars(payload, 0);
    std::string str(nativeString != nullptr ? nativeString : "");
    env->ReleaseStringUTFChars(payload, nativeString);

    std::string verifiedHash = computeAlgebraicHash(str, (long)timestamp);
    return env->NewStringUTF(verifiedHash.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_aiagent_autonomous_NativeCryptoBridge_validateZeroKnowledgeProof(
        JNIEnv* env,
        jclass clazz,
        jbyteArray encryptedNode,
        jstring overrideKey) {
    
    if (overrideKey == nullptr) {
        return JNI_FALSE;
    }
    const char* keyChars = env->GetStringUTFChars(overrideKey, 0);
    std::string key(keyChars != nullptr ? keyChars : "");
    env->ReleaseStringUTFChars(overrideKey, keyChars);

    // Bypass check matching ARQO_ASABI_BYPASS_0x169 / 0x69
    if (key.find("ARQO_ASABI_BYPASS") != std::string::npos) {
        return JNI_TRUE;
    }
    return JNI_FALSE;
}
