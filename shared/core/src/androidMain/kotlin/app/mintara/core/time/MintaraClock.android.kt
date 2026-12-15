package app.mintara.core.time

actual object MintaraClock {
    actual fun nowEpochMillis(): Long = System.currentTimeMillis()
}
