cmake_minimum_required(VERSION 3.22.1)

project(api_helper LANGUAGES CXX)

add_library(
        api_helper
        SHARED
        src/main/cpp/api_helper.cpp
        src/main/cpp/encrypt/md5.cpp
)

target_compile_features(api_helper PRIVATE cxx_std_17)

target_compile_options(
        api_helper
        PRIVATE
        -Wall
        -Wextra
        -fvisibility=hidden
        -fvisibility-inlines-hidden
        -ffunction-sections
        -fdata-sections
)

# Only enable sensitive JNI debug logs in Debug builds; strip completely in Release.
target_compile_definitions(
        api_helper
        PRIVATE
        $<$<CONFIG:Debug>:APIKEY_DEBUG_LOG=1>
)

# Strip unused sections and hide static STL symbols so only JNI_OnLoad is exported.
target_link_options(
        api_helper
        PRIVATE
        "-Wl,--gc-sections"
        "-Wl,--exclude-libs,ALL"
)

# Enforce 16 KB ELF LOAD segment alignment for 64-bit ABIs (Android 15/16+ requirement).
if(CMAKE_SIZEOF_VOID_P EQUAL 8)
    target_link_options(api_helper PRIVATE "-Wl,-z,max-page-size=16384")
endif()

find_library(log-lib log)

target_link_libraries(
        api_helper
        PRIVATE
        ${log-lib}
)
