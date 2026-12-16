package app.mintara

enum class MintaraNotificationChannel(
    val id: String,
    val title: String,
    val description: String,
) {
    COMMISSIONS("mintara_commissions", "Commissions & Chat", "New commission requests and client messages"),
    FINANCE("mintara_finance", "Budgets & Incomes", "Budget period alerts and scheduled income deposits"),
}

expect object MintaraNotifier {
    fun notify(
        id: Int,
        channel: MintaraNotificationChannel,
        title: String,
        body: String,
    )
}
