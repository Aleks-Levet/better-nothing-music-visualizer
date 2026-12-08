package com.better.nothing.music.vizualizer.logic

inline fun <reified T : Enum<T>> safeValueOf(value: String?, default: T): T {
    return try {
        if (value == null) default else enumValueOf<T>(value)
    } catch (e: Exception) {
        default
    }
}
