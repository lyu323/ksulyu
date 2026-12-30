
# For more information about using CMake with Android Studio, read the
# documentation: https://d.android.com/studio/projects/add-native-code.html

# Sets the minimum version of CMake required to build the native library.
cmake_minimum_required(VERSION 3.18.1)

project("kernelsu")

find_package(cxx REQUIRED CONFIG)
link_libraries(cxx::cxx)

add_library(kernelsu
        SHARED
        jni.cc
        ksu.cc
        )

target_include_directories(kernelsu PRIVATE .)

find_library(log-lib log)

# ---- Aurora Rust core（新架构引擎层） ----
# 由 .github/workflows/aurora-rustcore.yml 按 ABI 预编译成 staticlib，链进既有
# libkernelsu.so：不新增 so、不新增 System.loadLibrary、冷启动零额外加载开销。
# 库不存在时自动降级（普通 build-manager CI / 本地源码构建不受影响）。
set(AURORA_CORE_LIB
        "${CMAKE_CURRENT_SOURCE_DIR}/../../../rust-prebuilt/${CMAKE_ANDROID_ARCH_ABI}/libaurora_core.a")
if(EXISTS "${AURORA_CORE_LIB}")
    add_library(aurora_core STATIC IMPORTED)
    set_target_properties(aurora_core PROPERTIES IMPORTED_LOCATION "${AURORA_CORE_LIB}")
    target_compile_definitions(kernelsu PRIVATE AURORA_CORE=1)
    target_link_libraries(kernelsu aurora_core)
    message(STATUS "Aurora Rust core: ${AURORA_CORE_LIB}")
endif()

target_link_libraries(kernelsu ${log-lib})

add_library(adbroot SHARED adbroot.cc)
target_link_libraries(adbroot ${log-lib})
