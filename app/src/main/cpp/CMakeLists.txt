cmake_minimum_required(VERSION 3.22.1)
project(test_native)

# Disable OpenMP
set(GGML_OPENMP OFF CACHE BOOL "Disable OpenMP" FORCE)
set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -fno-openmp")
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -fno-openmp")

# Enable OpenCL
set(GGML_OPENCL ON CACHE BOOL "Enable OpenCL" FORCE)
set(GGML_OPENCL_USE_ADRENO_KERNELS ON CACHE BOOL "Use Adreno kernels" FORCE)

# Tell CMake where libOpenCL.so is (the one we copied into the NDK)
find_library(OpenCL-lib OpenCL)
# Build llama.cpp
add_subdirectory(llama.cpp)

add_library(
    test_native
    SHARED
    test_jni.cpp
    llama_android.cpp
)

find_library(log-lib log)

target_link_libraries(
    test_native
    llama
    OpenCL
    ${log-lib}
)

target_include_directories(test_native PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/src
    ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/include
    ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/ggml/include
)