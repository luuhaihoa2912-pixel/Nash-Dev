cmake_minimum_required(VERSION 3.22.1)
project("nash_engine")

add_library(
    nash_engine
    SHARED
    nash_engine.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    nash_engine
    ${log-lib}
)
