package app.mintara.core.time

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual object MintaraClock {
    actual fun nowEpochMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
}
