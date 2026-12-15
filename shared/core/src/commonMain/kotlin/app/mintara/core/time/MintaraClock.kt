package app.mintara.core.time

expect object MintaraClock {
    fun nowEpochMillis(): Long
}
