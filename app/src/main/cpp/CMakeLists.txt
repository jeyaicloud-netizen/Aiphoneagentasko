cmake_minimum_required(VERSION 3.22.1)
project("agent_crypto_jni")

add_library(
    agent_crypto_jni
    SHARED
    agent_crypto.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    agent_crypto_jni
    ${log-lib}
)
