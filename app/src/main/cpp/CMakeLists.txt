cmake_minimum_required(VERSION 3.22.1)
project(node_bridge)

set(CMAKE_CXX_STANDARD 17)

# libnode.so is placed into jniLibs/<abi>/ by the CI workflow before the build.
add_library(libnode SHARED IMPORTED)
set_target_properties(libnode PROPERTIES
    IMPORTED_LOCATION ${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libnode.so)

add_library(node_bridge SHARED node_bridge.cpp)
target_compile_options(node_bridge PRIVATE -fvisibility=hidden -O2 -ffunction-sections -fdata-sections)
target_link_options(node_bridge PRIVATE -Wl,--gc-sections)

find_library(log-lib log)
target_link_libraries(node_bridge libnode ${log-lib})

# tinyasr (on-device voice-to-text, no API key). CI builds the Rust
# static library and drops libtinyasr.a here; absent = stub bridge.
add_library(tinyasr_bridge SHARED tinyasr_bridge.cpp)
target_compile_options(tinyasr_bridge PRIVATE -fvisibility=hidden -O2 -ffunction-sections -fdata-sections)
target_link_options(tinyasr_bridge PRIVATE -Wl,--gc-sections)
if(EXISTS ${CMAKE_CURRENT_SOURCE_DIR}/libtinyasr.a)
    target_compile_definitions(tinyasr_bridge PRIVATE AYX_HAVE_TINYASR)
    target_link_libraries(tinyasr_bridge ${CMAKE_CURRENT_SOURCE_DIR}/libtinyasr.a ${log-lib} dl m)
else()
    target_link_libraries(tinyasr_bridge ${log-lib})
endif()
