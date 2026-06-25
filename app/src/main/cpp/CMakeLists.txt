cmake_minimum_required(VERSION 3.22.1)
project("llama_npu")

set(LLAMA_BUILD_COMMON ON CACHE BOOL "")
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "")
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "")
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "")
set(LLAMA_STATIC ON CACHE BOOL "")
set(BUILD_SHARED_LIBS OFF CACHE BOOL "")
set(LLAMA_CUDA OFF CACHE BOOL "")
set(LLAMA_METAL OFF CACHE BOOL "")
set(LLAMA_VULKAN ON CACHE BOOL "")

add_subdirectory(../../../../llama.cpp-src build-llama)

add_library(${CMAKE_PROJECT_NAME} SHARED
    llama_bridge.cpp
)

target_include_directories(${CMAKE_PROJECT_NAME} PRIVATE
    ../../../../llama.cpp-src/include
    ../../../../llama.cpp-src/common
    ../../../../llama.cpp-src/ggml/include
)

target_link_libraries(${CMAKE_PROJECT_NAME}
    llama
    llama-common
    android
    log
    ggml
)
