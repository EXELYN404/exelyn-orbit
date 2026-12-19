package ai.exelyn.orbit.util

inline fun ignoreErrors(block: () -> Unit) {
    try {
        block()
    } catch (_: Throwable) {
    }
}
