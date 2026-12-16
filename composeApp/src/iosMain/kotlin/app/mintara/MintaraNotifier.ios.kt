package app.mintara

import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

actual object MintaraNotifier {
    private var authorizationRequested = false

    actual fun notify(
        id: Int,
        channel: MintaraNotificationChannel,
        title: String,
        body: String,
    ) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        if (!authorizationRequested) {
            authorizationRequested = true
            center.requestAuthorizationWithOptions(
                options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
            ) { _, _ -> }
        }
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(body)
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, repeats = false)
        val req = UNNotificationRequest.requestWithIdentifier(
            identifier = "${channel.id}_$id",
            content = content,
            trigger = trigger,
        )
        center.addNotificationRequest(req, withCompletionHandler = null)
    }
}
