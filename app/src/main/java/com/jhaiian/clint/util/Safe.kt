package com.jhaiian.clint.util

inline fun ignoreErrors(block: () -> Unit) {
    try {
        block()
    } catch (_: Throwable) {
    }
}
