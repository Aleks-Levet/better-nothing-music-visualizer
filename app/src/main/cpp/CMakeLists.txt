cmake_minimum_required(VERSION 3.18.1)

project("projectm_visualizer")

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(BUILD_TESTING OFF CACHE BOOL "" FORCE)
set(BUILD_DOCS OFF CACHE BOOL "" FORCE)
set(ENABLE_GLES ON CACHE BOOL "" FORCE)
set(ENABLE_PLAYLIST OFF CACHE BOOL "" FORCE)
set(ENABLE_SDL_UI OFF CACHE BOOL "" FORCE)
set(ENABLE_SYSTEM_GLM OFF CACHE BOOL "" FORCE)
set(ENABLE_SYSTEM_PROJECTM_EVAL OFF CACHE BOOL "" FORCE)

add_subdirectory(third_party/projectm)

add_library(
    projectm-jni
    SHARED
    projectm-jni.cpp
)

set_target_properties(projectm-jni PROPERTIES DEBUG_POSTFIX "")

find_library(log-lib log)

target_link_libraries(
    projectm-jni
    projectM
    ${log-lib}
)
