cmake_minimum_required(VERSION 3.10)
project(tspty C CXX)
add_library(tspty SHARED pty.c)

# Bộ giải nén 7z (AndroidUn7zip + LZMA SDK) cho bootstrap Termux, xem un7zip/README.md.
file(GLOB UN7ZIP_SOURCES un7zip/lzma/*.c un7zip/jni/*.cpp)
add_library(un7zip SHARED ${UN7ZIP_SOURCES})
target_include_directories(un7zip PRIVATE un7zip/lzma un7zip/jni)
target_compile_options(un7zip PRIVATE -O2 -ffunction-sections -fdata-sections)
target_link_options(un7zip PRIVATE -Wl,--gc-sections -Wl,-z,max-page-size=16384)
target_link_libraries(un7zip android log)
