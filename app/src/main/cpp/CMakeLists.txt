cmake_minimum_required(VERSION 3.22.1)
project(retrowin LANGUAGES CXX)

add_library(retrowin SHARED native_engine.cpp)

find_library(log-lib log)
target_link_libraries(retrowin ${log-lib})
target_compile_features(retrowin PRIVATE cxx_std_17)
