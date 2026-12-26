# ----------------------------------------------------------------------------
# BANNERIN: the controller-input transport (ported from Bannerlator, GPL-3.0).
#
#   libbannerin_guest.a  linked into libfakeinput.so (the guest evdev layer)
#   libbannerin.so       JNI writer behind com.zhao.pocketdeck.inputcontrols.BannerinWriter
#
# Built with cargo from the Android Gradle/CMake build, the same way ludashi-steam-client is.
# The workspace has no external crates, so the build needs no network.
# ----------------------------------------------------------------------------

cmake_minimum_required(VERSION 3.22.1)

find_program(CARGO_EXECUTABLE cargo REQUIRED)

if(NOT CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
    message(FATAL_ERROR "bannerin supports arm64-v8a only; got ${CMAKE_ANDROID_ARCH_ABI}")
endif()
if(NOT DEFINED ANDROID_NDK)
    message(FATAL_ERROR "ANDROID_NDK not defined; bannerin must be built via Android Gradle/CMake")
endif()

set(BANNERIN_RUST_TARGET "aarch64-linux-android")
if(DEFINED ANDROID_PLATFORM)
    string(REGEX REPLACE "^android-" "" BANNERIN_ANDROID_API "${ANDROID_PLATFORM}")
elseif(DEFINED CMAKE_SYSTEM_VERSION)
    set(BANNERIN_ANDROID_API "${CMAKE_SYSTEM_VERSION}")
else()
    set(BANNERIN_ANDROID_API "26")
endif()

if(CMAKE_HOST_WIN32)
    set(BANNERIN_NDK_HOST_TAG "windows-x86_64")
    set(BANNERIN_LINKER_SUFFIX ".cmd")
    set(BANNERIN_AR_SUFFIX ".exe")
elseif(CMAKE_HOST_APPLE)
    set(BANNERIN_NDK_HOST_TAG "darwin-x86_64")
    set(BANNERIN_LINKER_SUFFIX "")
    set(BANNERIN_AR_SUFFIX "")
else()
    set(BANNERIN_NDK_HOST_TAG "linux-x86_64")
    set(BANNERIN_LINKER_SUFFIX "")
    set(BANNERIN_AR_SUFFIX "")
endif()

set(BANNERIN_DIR "${CMAKE_CURRENT_SOURCE_DIR}")
set(BANNERIN_NDK_BIN "${ANDROID_NDK}/toolchains/llvm/prebuilt/${BANNERIN_NDK_HOST_TAG}/bin")
set(BANNERIN_LINKER "${BANNERIN_NDK_BIN}/${BANNERIN_RUST_TARGET}${BANNERIN_ANDROID_API}-clang${BANNERIN_LINKER_SUFFIX}")
set(BANNERIN_AR "${BANNERIN_NDK_BIN}/llvm-ar${BANNERIN_AR_SUFFIX}")

file(GLOB_RECURSE BANNERIN_RUST_SOURCES CONFIGURE_DEPENDS
    "${BANNERIN_DIR}/core/src/*.rs"
    "${BANNERIN_DIR}/guest/src/*.rs"
    "${BANNERIN_DIR}/jni/src/*.rs")
set(BANNERIN_BUILD_INPUTS
    "${BANNERIN_DIR}/Cargo.toml"
    "${BANNERIN_DIR}/Cargo.lock"
    "${BANNERIN_DIR}/core/Cargo.toml"
    "${BANNERIN_DIR}/guest/Cargo.toml"
    "${BANNERIN_DIR}/jni/Cargo.toml"
    "${BANNERIN_DIR}/strip_builtins.cmake"
    ${BANNERIN_RUST_SOURCES})

set(BANNERIN_RELEASE_DIR "${BANNERIN_DIR}/target/${BANNERIN_RUST_TARGET}/release")
set(BANNERIN_GUEST_LIB "${BANNERIN_RELEASE_DIR}/libbannerin_guest.a")
set(BANNERIN_JNI_LIB "${BANNERIN_RELEASE_DIR}/libbannerin.so")
set(BANNERIN_JNI_OUT "${CMAKE_LIBRARY_OUTPUT_DIRECTORY}/libbannerin.so")

add_custom_command(
    OUTPUT "${BANNERIN_GUEST_LIB}" "${BANNERIN_JNI_OUT}"
    COMMAND "${CMAKE_COMMAND}" -E env
        "CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=${BANNERIN_LINKER}"
        "CC_aarch64_linux_android=${BANNERIN_LINKER}"
        "AR_aarch64_linux_android=${BANNERIN_AR}"
        "${CARGO_EXECUTABLE}" build --locked --release --target "${BANNERIN_RUST_TARGET}"
        -p bannerin-guest -p bannerin-jni
    # Drop the staticlib's own copy of Rust's compiler builtins, so libfakeinput.so resolves those
    # helpers from the NDK runtime and the archive contributes nothing but the transport.
    COMMAND "${CMAKE_COMMAND}" "-DAR=${BANNERIN_AR}" "-DARCHIVE=${BANNERIN_GUEST_LIB}"
        -P "${BANNERIN_DIR}/strip_builtins.cmake"
    COMMAND "${CMAKE_COMMAND}" -E copy_if_different "${BANNERIN_JNI_LIB}" "${BANNERIN_JNI_OUT}"
    WORKING_DIRECTORY "${BANNERIN_DIR}"
    DEPENDS ${BANNERIN_BUILD_INPUTS}
    COMMENT "Building BANNERIN (guest static library + JNI writer) for ${BANNERIN_RUST_TARGET}"
    VERBATIM
)

add_custom_target(bannerin_rust_build DEPENDS "${BANNERIN_GUEST_LIB}" "${BANNERIN_JNI_OUT}")

add_library(bannerin_guest STATIC IMPORTED GLOBAL)
set_target_properties(bannerin_guest PROPERTIES
    IMPORTED_LOCATION "${BANNERIN_GUEST_LIB}"
    INTERFACE_INCLUDE_DIRECTORIES "${BANNERIN_DIR}/include")
add_dependencies(bannerin_guest bannerin_rust_build)
