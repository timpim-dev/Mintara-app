package app.mintara

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.intl.Locale
import app.mintara.core.money.CurrencyCode
import app.mintara.designsystem.components.MintaraExpressiveDropdown

enum class AppLanguage(val label: String, val code: String) {
    AUTO("Auto", "auto"),
    ENGLISH("English", "en"),
    FRENCH("Français", "fr"),
    SPANISH("Español", "es"),
    GERMAN("Deutsch", "de"),
    CHINESE("中文", "zh"),
    JAPANESE("日本語", "ja"),
    PORTUGUESE("Português", "pt"),
}

interface MintaraStrings {
    val navHome: String
    val navMoney: String
    val navWork: String
    val navTools: String
    val navSettings: String
    val activeAccounts: String
    val totalSpent: String
    val entries: String
    val budgets: String
    val commissions: String
    val activityPulse: String
    val openLedgerCta: String
    val moneyTitle: String
    val tabAccounts: String
    val tabLedger: String
    val tabBudgets: String
    val tabRecurring: String
    val workTitle: String
    val tabRequestLinks: String
    val toolsTitle: String
    val tabPrint3d: String
    val tabTrade: String
    val tabOwed: String
    val settingsTitle: String
    val languageTitle: String
    val languageSubtitle: String
    val privacyMode: String
    val dynamicColor: String
    val reducedMotion: String
    val planAndUsage: String
    val aboutMintara: String
    val proLabel: String
    val visualUsageLabel: String
    val paymentsComingSoon: String
    val budgetStartDateLabel: String
    val budgetStartsOnPrefix: String
    val createBudgetCta: String
    val addAccountCta: String
    val recordTxCta: String
    val newCommissionCta: String
    val createLinkCta: String
    val signInBtn: String
    val signOutBtn: String
    val balancesLabel: String
    val transfersExcluded: String
    val addFirstAccountCta: String
    val recurringSuffix: String
    val linksChatStatus: String
    val localCommissions: String
    val last7DaysLabel: String
    val ambientShapesTitle: String
    val ambientShapesSubtitle: String
    val privacySubtitle: String
    val dynamicColorSubtitle: String
    val reducedMotionSubtitle: String
    val activeLabel: String
    val tapLabel: String
    val perMessageLimit: String
    val charsPerMsg: String
    val ordersLabel: String
    val ordersPerLink: String
    val viewProUpgrade: String
    val storageLabel: String
    val acceptOffer: String
    val paymentLabel: String
    val changeStatus: String
    val messagePlaceholder: String
    val sendAsYou: String
    val orderTotal: String
    val paidLabel: String
    val dueLabel: String
    val syncInbox: String
    val cancelLabel: String
    val saveLabel: String
    val createLabel: String
    val closeLabel: String
    val deleteLabel: String
    // Common & Actions
    val confirmLabel: String
    val dismissLabel: String
    val retryLabel: String
    val copyLabel: String
    val openLabel: String
    val revokeLabel: String
    val selectLabel: String
    val currentLabel: String
    val todayLabel: String
    val firstOfMonthLabel: String
    val cancelEditing: String
    val nameRequiredError: String
    val validPositiveAmountError: String
    // Onboarding
    val skipNotNow: String
    val onboardingCrashTitle: String
    val onboardingCrashSubtitle: String
    val onboardingContinentLabel: String
    val notificationsTitle: String
    val onboardingNotificationsDesc: String
    val enableNotifications: String
    val onboardingCloudTitle: String
    val onboardingCloudDesc: String
    val signInOrCreateAccount: String
    val onboardingAppearanceTitle: String
    val onboardingAppearanceDesc: String
    val themeModeLabel: String
    val homeAmbientShapes: String
    val onboardingReadyTitle: String
    val onboardingReadyDesc: String
    val startUsingMintara: String
    // Home, Settings, About & Privacy
    val logFirstEntry: String
    val replayWelcomeIntro: String
    val replayWelcomeSubtitle: String
    val sendCrashReport: String
    val privacyPolicy: String
    val exportLocalData: String
    val reportBug: String
    val requestFeature: String
    val starOnGithub: String
    val enjoyingMintara: String
    val enjoyingMintaraBody: String
    val starNow: String
    val alreadyDone: String
    val dontRemind: String
    val remindIn30Days: String
    val privacyDataSafetyTitle: String
    val openFullPrivacyPolicy: String
    val recoverLabel: String
    val contactSupport: String
    val localFirstTitle: String
    val localFirstSubtitle: String
    val androidIosTitle: String
    val zeroAdTrackers: String
    val checkForUpdates: String
    val checkingGithubReleases: String
    val upToDatePrefix: String
    val checkAgain: String
    val updatePrefix: String
    val mintaraAppRepo: String
    val mintaraBackendRepo: String
    val reportABug: String
    // Cloud Account & Pro
    val offlineLocalOnly: String
    val upgradeLabel: String
    val editAccount: String
    val deleteAccount: String
    val twoFaOnEveryLogin: String
    val sixDigitCode: String
    val useDifferentEmail: String
    val selfHostedServerLabel: String
    val emailLabel: String
    val passwordLabel: String
    val forgotPasswordRecover: String
    val openVisualUsage: String
    val exportAccountData: String
    val switchAccountServer: String
    val deleteCloudAccountTitle: String
    val validHttpsError: String
    val proExclusive: String
    val tradePricing: String
    val ordersPerLinkLabel: String
    val imagesAndSync: String
    val signInToMintaraAccount: String
    // Money, Ledger, Budgets, Subscriptions, Scheduled Income
    val activeBalance: String
    val noAccountsYet: String
    val noAccountsDesc: String
    val totalIn: String
    val incomeAndRefunds: String
    val totalOut: String
    val noLedgerEntriesYet: String
    val addAccountFirstLedger: String
    val recordFirstTxHint: String
    val noBudgetsYet: String
    val noBudgetsDesc: String
    val deleteAccountTitle: String
    val editAccountTitle: String
    val newLocalAccountTitle: String
    val accountNameLabel: String
    val openingBalanceLabel: String
    val amountLabel: String
    val payeeMerchantLabel: String
    val budgetNameLabel: String
    val repeatEveryXDays: String
    val periodLimitLabel: String
    val budgetValidationError: String
    val editTransactionTitle: String
    val editBudgetTitle: String
    val monthlyBills: String
    val noRecurringBills: String
    val noRecurringBillsDesc: String
    val addSubscriptionCta: String
    val scanLedgerBillsCta: String
    val addRecurringBillTitle: String
    val editRecurringBillTitle: String
    val billProviderLabel: String
    val billValidationError: String
    val monthlyInflow: String
    val scheduledRecurring: String
    val noScheduledIncomes: String
    val addScheduledIncomeCta: String
    val collectNow: String
    val incomeTitleLabel: String
    val nextPayoutDaysLabel: String
    val autoDepositOnDueDate: String
    val incomeValidationError: String
    // Work, Commissions, Chat & Request Links
    val signInForPublicLinks: String
    val collectedLabel: String
    val outstandingLabel: String
    val remainingDueLabel: String
    val noCommissionsInView: String
    val noCommissionsDesc: String
    val openChat: String
    val clientNameLabel: String
    val clientContactLabel: String
    val projectTitleLabel: String
    val quotedPriceLabel: String
    val commissionValidationError: String
    val recordPayment: String
    val noRequestLinksYet: String
    val noRequestLinksDesc: String
    val newCommissionLinkTitle: String
    val pageTitleLabel: String
    val categoriesCommaLabel: String
    val enabledLabel: String
    val blockClientTitle: String
    val blockClient: String
    val reportUserTitle: String
    val reportReasonLabel: String
    val alsoBlockClient: String
    val submitReport: String
    val quickReplies: String
    val budgetLabel: String
    val refIdLabel: String
    // Tools, 3D Print, Trade Evaluator & Owed
    val savedEstimates: String
    val spool1KgLabel: String
    val gramsLabel: String
    val durationMinutesLabel: String
    val filamentLabel: String
    val wearAndRiskLabel: String
    val suggestedPrice: String
    val savedTrades: String
    val tradeTitleLabel: String
    val youOffer: String
    val youReceive: String
    val offerPrice: String
    val receivePrice: String
    val estimatingLabel: String
    val updateSavedTrade: String
    val saveTradeEvaluation: String
    val owedToYou: String
    val principalPlusInterest: String
    val youOwe: String
    val toRepay: String
    val noOwedRecordsYet: String
    val noOwedRecordsDesc: String
    val addOwedScheduleCta: String
    val recordRepayment: String
    val newOwedRecordTitle: String
    val editOwedRecordTitle: String
    val personOrgLabel: String
    val principalLabel: String
    val addPeriodicInterestFee: String
    val owedValidationError: String
    val rateDisclosureError: String
    val ratePctChip: String
    val fixedChip: String
    val simpleChip: String
    val compoundChip: String
    val principalRepaidLabel: String
    val owedDisclosureText: String
}

private object EnStrings : MintaraStrings {
    override val navHome = "Home"
    override val navMoney = "Money"
    override val navWork = "Work"
    override val navTools = "Tools"
    override val navSettings = "Settings"
    override val activeAccounts = "active account(s)"
    override val totalSpent = "Total Spent"
    override val entries = "Entries"
    override val budgets = "Budgets"
    override val commissions = "Commissions"
    override val activityPulse = "Activity pulse"
    override val openLedgerCta = "Open Ledger & Accounts"
    override val moneyTitle = "Money"
    override val tabAccounts = "Accounts"
    override val tabLedger = "Ledger"
    override val tabBudgets = "Budgets"
    override val tabRecurring = "Recurring"
    override val workTitle = "Work"
    override val tabRequestLinks = "Request Links"
    override val toolsTitle = "Tools"
    override val tabPrint3d = "3D Print"
    override val tabTrade = "Trade"
    override val tabOwed = "Owed & %"
    override val settingsTitle = "Settings"
    override val languageTitle = "Language"
    override val languageSubtitle = "App interface language"
    override val privacyMode = "Privacy mode"
    override val dynamicColor = "Dynamic color"
    override val reducedMotion = "Reduced motion"
    override val planAndUsage = "Plan & Usage"
    override val aboutMintara = "About Mintara"
    override val proLabel = "Pro"
    override val visualUsageLabel = "Visual Usage"
    override val paymentsComingSoon = "Payments Coming Soon"
    override val budgetStartDateLabel = "Start date (YYYY-MM-DD)"
    override val budgetStartsOnPrefix = "Starts"
    override val createBudgetCta = "Create Recurring Budget"
    override val addAccountCta = "Add Account"
    override val recordTxCta = "Record Transaction"
    override val newCommissionCta = "New Commission"
    override val createLinkCta = "Create Link"
    override val signInBtn = "Sign In"
    override val signOutBtn = "Sign Out"
    override val balancesLabel = "Balances"
    override val transfersExcluded = "Transfers excluded"
    override val addFirstAccountCta = "Add First Account"
    override val recurringSuffix = "recurring"
    override val linksChatStatus = "Links & chat"
    override val localCommissions = "Local commissions"
    override val last7DaysLabel = "Last 7 days"
    override val ambientShapesTitle = "Ambient background shapes"
    override val ambientShapesSubtitle = "Discreet layered blobs behind Home"
    override val privacySubtitle = "Blur sensitive balances across screens"
    override val dynamicColorSubtitle = "Wallpaper-based adaptive palette"
    override val reducedMotionSubtitle = "Minimize spring animations"
    override val activeLabel = "Active"
    override val tapLabel = "Tap"
    override val perMessageLimit = "Per message limit"
    override val charsPerMsg = "chars/msg"
    override val ordersLabel = "Orders"
    override val ordersPerLink = "Per link"
    override val viewProUpgrade = "View Pro"
    override val storageLabel = "Storage"
    override val acceptOffer = "Accept"
    override val paymentLabel = "Payment"
    override val changeStatus = "Status"
    override val messagePlaceholder = "Message…"
    override val sendAsYou = "Send (You)"
    override val orderTotal = "Order Total"
    override val paidLabel = "Paid"
    override val dueLabel = "Due"
    override val syncInbox = "Sync"
    override val cancelLabel = "Cancel"
    override val saveLabel = "Save"
    override val createLabel = "Create"
    override val closeLabel = "Close"
    override val deleteLabel = "Delete"
    override val confirmLabel = "Confirm"
    override val dismissLabel = "Dismiss"
    override val retryLabel = "Retry"
    override val copyLabel = "Copy"
    override val openLabel = "Open"
    override val revokeLabel = "Revoke"
    override val selectLabel = "Select"
    override val currentLabel = "Current"
    override val todayLabel = "Today"
    override val firstOfMonthLabel = "1st of Month"
    override val cancelEditing = "Cancel Editing"
    override val nameRequiredError = "Name is required"
    override val validPositiveAmountError = "Enter a valid positive amount"
    override val skipNotNow = "Skip / Not now"
    override val onboardingCrashTitle = "Anonymous Crash Reports"
    override val onboardingCrashSubtitle = "Off by default • Zero personal or ledger data"
    override val onboardingContinentLabel = "Your Continent (coarse region only)"
    override val notificationsTitle = "Notifications"
    override val onboardingNotificationsDesc =
        "Enable notifications for commission messages, budget alerts, and scheduled income deposits."
    override val enableNotifications = "Enable Notifications"
    override val onboardingCloudTitle = "Offline or Cloud?"
    override val onboardingCloudDesc =
        "Use Mintara 100% locally with encrypted SQLite, or connect an account for public commission links & live chat."
    override val signInOrCreateAccount = "Sign In or Create Account"
    override val onboardingAppearanceTitle = "App Appearance"
    override val onboardingAppearanceDesc =
        "Choose your theme mode and discreet ambient background shapes. You can customize palettes anytime in Settings."
    override val themeModeLabel = "Theme Mode"
    override val homeAmbientShapes = "Home Ambient Shapes"
    override val onboardingReadyTitle = "You're All Set"
    override val onboardingReadyDesc =
        "Your offline ledger, recurring budgets, 3D print costing, trade evaluator, and commission tools are ready."
    override val startUsingMintara = "Start Using Mintara"
    override val logFirstEntry = "Log First Entry"
    override val replayWelcomeIntro = "Replay Welcome Intro"
    override val replayWelcomeSubtitle = "Run the first-time setup walkthrough again"
    override val sendCrashReport = "Send Crash Report"
    override val privacyPolicy = "Privacy Policy"
    override val exportLocalData = "Export Local Data (JSON File)"
    override val reportBug = "Report Bug"
    override val requestFeature = "Request Feature"
    override val starOnGithub = "Star Mintara on GitHub ★"
    override val enjoyingMintara = "Enjoying Mintara? ★"
    override val enjoyingMintaraBody = "Starring the repository helps others discover it and supports future updates!"
    override val starNow = "Star on GitHub ★"
    override val alreadyDone = "Already Done"
    override val dontRemind = "Don't Remind"
    override val remindIn30Days = "Remind in 30 days"
    override val privacyDataSafetyTitle = "Privacy & Google Play Data Safety"
    override val openFullPrivacyPolicy = "Open Full Privacy Policy"
    override val recoverLabel = "Recover"
    override val contactSupport = "Contact Support"
    override val localFirstTitle = "Local-First"
    override val localFirstSubtitle = "100% offline capable"
    override val androidIosTitle = "Android + iOS"
    override val zeroAdTrackers = "Zero ad trackers"
    override val checkForUpdates = "Check for Updates"
    override val checkingGithubReleases = "Checking GitHub Releases…"
    override val upToDatePrefix = "Up to date"
    override val checkAgain = "Check Again"
    override val updatePrefix = "Update"
    override val mintaraAppRepo = "Mintara App Repository"
    override val mintaraBackendRepo = "Mintara Backend & Self-Hosting"
    override val reportABug = "Report a Bug"
    override val offlineLocalOnly = "Offline • Local-Only"
    override val upgradeLabel = "UPGRADE"
    override val editAccount = "Edit Account"
    override val deleteAccount = "Delete Account"
    override val twoFaOnEveryLogin = "2FA on every login"
    override val sixDigitCode = "6-Digit Code"
    override val useDifferentEmail = "Use Different Email"
    override val selfHostedServerLabel = "Self-Hosted HTTPS Domain or /api URL"
    override val emailLabel = "Email"
    override val passwordLabel = "Password (8+ chars)"
    override val forgotPasswordRecover = "Forgot password? Recover account"
    override val openVisualUsage = "Open Visual Usage"
    override val exportAccountData = "Export Account Data (JSON File)"
    override val switchAccountServer = "Switch Account / Server"
    override val deleteCloudAccountTitle = "Delete Cloud Account?"
    override val validHttpsError = "Enter a valid HTTPS server URL"
    override val proExclusive = "Pro Exclusive"
    override val tradePricing = "Trade Pricing"
    override val ordersPerLinkLabel = "Orders / Link"
    override val imagesAndSync = "Images & Sync"
    override val signInToMintaraAccount = "Sign In to Mintara Account"
    override val activeBalance = "Active Balance"
    override val noAccountsYet = "No accounts yet"
    override val noAccountsDesc = "Create Cash, Bank, Savings, or Custom accounts. Balances reconcile directly from ledger entries."
    override val totalIn = "Total In"
    override val incomeAndRefunds = "Income & refunds"
    override val totalOut = "Total Out"
    override val noLedgerEntriesYet = "No ledger entries yet"
    override val addAccountFirstLedger = "Add an account first, then record income, expenses, or atomic transfers."
    override val recordFirstTxHint = "Record your first transaction below. Everything stays local and offline."
    override val noBudgetsYet = "No recurring budgets yet"
    override val noBudgetsDesc = "Create Weekly, Monthly, or Every-X-Days budgets (like groceries or dining) with wavy live limits."
    override val deleteAccountTitle = "Delete Account?"
    override val editAccountTitle = "Edit Account"
    override val newLocalAccountTitle = "New Local Account"
    override val accountNameLabel = "Account name"
    override val openingBalanceLabel = "Opening balance"
    override val amountLabel = "Amount"
    override val payeeMerchantLabel = "Payee / Merchant"
    override val budgetNameLabel = "Budget name"
    override val repeatEveryXDays = "Repeat every X days"
    override val periodLimitLabel = "Period Limit"
    override val budgetValidationError = "Enter a valid name, limit, and YYYY-MM-DD start date"
    override val editTransactionTitle = "Edit Transaction"
    override val editBudgetTitle = "Edit Recurring Budget"
    override val monthlyBills = "Monthly Bills"
    override val noRecurringBills = "No recurring bills tracked"
    override val noRecurringBillsDesc = "Add recurring bills manually or scan your local ledger for repeating charges."
    override val addSubscriptionCta = "Add Subscription"
    override val scanLedgerBillsCta = "Scan Local Ledger for Bills"
    override val addRecurringBillTitle = "Add Recurring Bill"
    override val editRecurringBillTitle = "Edit Recurring Bill"
    override val billProviderLabel = "Bill / Provider"
    override val billValidationError = "Enter a valid name, amount, and interval"
    override val monthlyInflow = "Monthly Inflow"
    override val scheduledRecurring = "Scheduled recurring"
    override val noScheduledIncomes = "No scheduled incomes yet"
    override val addScheduledIncomeCta = "Add Scheduled Income"
    override val collectNow = "Collect Now"
    override val incomeTitleLabel = "Income title"
    override val nextPayoutDaysLabel = "Next payout in days (0 = today)"
    override val autoDepositOnDueDate = "Auto-deposit on due date"
    override val incomeValidationError = "Enter a valid title, positive amount, and interval"
    override val signInForPublicLinks = "Sign in to Mintara Cloud or Self-Hosted to publish public commission web pages"
    override val collectedLabel = "Collected"
    override val outstandingLabel = "Outstanding"
    override val remainingDueLabel = "Remaining due"
    override val noCommissionsInView = "No commissions in this view"
    override val noCommissionsDesc = "Create a commission or publish a Request Link so clients can message & commission you."
    override val openChat = "Open Chat"
    override val clientNameLabel = "Client name"
    override val clientContactLabel = "Client contact (email, Discord, @handle)"
    override val projectTitleLabel = "Project title"
    override val quotedPriceLabel = "Quoted price"
    override val commissionValidationError = "Enter client, title, and valid price"
    override val recordPayment = "Record Payment"
    override val noRequestLinksYet = "No request links yet"
    override val noRequestLinksDesc = "Publish a live link for clients to request & chat."
    override val newCommissionLinkTitle = "New Commission Link"
    override val pageTitleLabel = "Page title"
    override val categoriesCommaLabel = "Categories (comma-separated)"
    override val enabledLabel = "Enabled"
    override val blockClientTitle = "Block Client?"
    override val blockClient = "Block Client"
    override val reportUserTitle = "Report User or Content"
    override val reportReasonLabel = "Reason (e.g. spam, harassment)"
    override val alsoBlockClient = "Also block this client"
    override val submitReport = "Submit Report"
    override val quickReplies = "Quick Replies"
    override val budgetLabel = "Budget"
    override val refIdLabel = "Ref ID"
    override val savedEstimates = "Saved Estimates"
    override val spool1KgLabel = "1kg Spool"
    override val gramsLabel = "Grams"
    override val durationMinutesLabel = "Duration (minutes)"
    override val filamentLabel = "Filament"
    override val wearAndRiskLabel = "Wear & Risk"
    override val suggestedPrice = "Suggested Price"
    override val savedTrades = "Saved Trades"
    override val tradeTitleLabel = "Trade title"
    override val youOffer = "You offer"
    override val youReceive = "You receive"
    override val offerPrice = "Offer Price"
    override val receivePrice = "Receive Price"
    override val estimatingLabel = "Estimating…"
    override val updateSavedTrade = "Update Saved Trade"
    override val saveTradeEvaluation = "Save Trade Evaluation"
    override val owedToYou = "Owed to You"
    override val principalPlusInterest = "Principal + interest"
    override val youOwe = "You Owe"
    override val toRepay = "To repay"
    override val noOwedRecordsYet = "No money owed records yet"
    override val noOwedRecordsDesc = "Track who owes you money (or what you owe) with optional simple/compound interest or periodic fees."
    override val addOwedScheduleCta = "Add Owed / Interest Schedule"
    override val recordRepayment = "Record Repayment"
    override val newOwedRecordTitle = "New Owed / Interest Record"
    override val editOwedRecordTitle = "Edit Owed Record"
    override val personOrgLabel = "Person / Organization"
    override val principalLabel = "Principal"
    override val addPeriodicInterestFee = "Add periodic interest / fee"
    override val owedValidationError = "Enter name and positive principal"
    override val rateDisclosureError = "Enter a valid rate and accept the disclosure checkbox"
    override val ratePctChip = "% Rate"
    override val fixedChip = "Fixed"
    override val simpleChip = "Simple"
    override val compoundChip = "Compound"
    override val principalRepaidLabel = "Principal repaid"
    override val owedDisclosureText = "I understand Mintara does not give legal advice or verify local rate legality."
}

private object FrStrings : MintaraStrings {
    override val navHome = "Accueil"
    override val navMoney = "Argent"
    override val navWork = "Travail"
    override val navTools = "Outils"
    override val navSettings = "Paramètres"
    override val activeAccounts = "compte(s) actif(s)"
    override val totalSpent = "Total dépensé"
    override val entries = "Écritures"
    override val budgets = "Budgets"
    override val commissions = "Commandes"
    override val activityPulse = "Activité"
    override val openLedgerCta = "Ouvrir le grand livre"
    override val moneyTitle = "Argent"
    override val tabAccounts = "Comptes"
    override val tabLedger = "Journal"
    override val tabBudgets = "Budgets"
    override val tabRecurring = "Récurrent"
    override val workTitle = "Travail"
    override val tabRequestLinks = "Liens de demande"
    override val toolsTitle = "Outils"
    override val tabPrint3d = "Impression 3D"
    override val tabTrade = "Échange"
    override val tabOwed = "Dettes & %"
    override val settingsTitle = "Paramètres"
    override val languageTitle = "Langue"
    override val languageSubtitle = "Langue de l'interface"
    override val privacyMode = "Mode confidentialité"
    override val dynamicColor = "Couleurs dynamiques"
    override val reducedMotion = "Mouvement réduit"
    override val planAndUsage = "Forfait & Utilisation"
    override val aboutMintara = "À propos de Mintara"
    override val proLabel = "Pro"
    override val visualUsageLabel = "Utilisation visuelle"
    override val paymentsComingSoon = "Paiements bientôt disponibles"
    override val budgetStartDateLabel = "Date de début (AAAA-MM-JJ)"
    override val budgetStartsOnPrefix = "Débute le"
    override val createBudgetCta = "Créer un budget récurrent"
    override val addAccountCta = "Ajouter un compte"
    override val recordTxCta = "Enregistrer une opération"
    override val newCommissionCta = "Nouvelle commande"
    override val createLinkCta = "Créer un lien"
    override val signInBtn = "Connexion"
    override val signOutBtn = "Déconnexion"
    override val balancesLabel = "Soldes"
    override val transfersExcluded = "Virements exclus"
    override val addFirstAccountCta = "Ajouter le premier compte"
    override val recurringSuffix = "récurrent(s)"
    override val linksChatStatus = "Liens & messagerie"
    override val localCommissions = "Commandes locales"
    override val last7DaysLabel = "7 derniers jours"
    override val ambientShapesTitle = "Formes d'arrière-plan"
    override val ambientShapesSubtitle = "Formes discrètes derrière l'accueil"
    override val privacySubtitle = "Flouter les montants sensibles"
    override val dynamicColorSubtitle = "Palette adaptée au fond d'écran"
    override val reducedMotionSubtitle = "Réduire les animations"
    override val activeLabel = "Actif"
    override val tapLabel = "Toucher"
    override val perMessageLimit = "Limite par message"
    override val charsPerMsg = "car./msg"
    override val ordersLabel = "Commandes"
    override val ordersPerLink = "Par lien"
    override val viewProUpgrade = "Voir Pro"
    override val storageLabel = "Stockage"
    override val acceptOffer = "Accepter"
    override val paymentLabel = "Paiement"
    override val changeStatus = "Statut"
    override val messagePlaceholder = "Message…"
    override val sendAsYou = "Envoyer (Vous)"
    override val orderTotal = "Total commande"
    override val paidLabel = "Payé"
    override val dueLabel = "Reste dû"
    override val syncInbox = "Synchroniser"
    override val cancelLabel = "Annuler"
    override val saveLabel = "Enregistrer"
    override val createLabel = "Créer"
    override val closeLabel = "Fermer"
    override val deleteLabel = "Supprimer"
    override val confirmLabel = "Confirmer"
    override val dismissLabel = "Ignorer"
    override val retryLabel = "Réessayer"
    override val copyLabel = "Copier"
    override val openLabel = "Ouvrir"
    override val revokeLabel = "Révoquer"
    override val selectLabel = "Sélectionner"
    override val currentLabel = "Actuel"
    override val todayLabel = "Aujourd'hui"
    override val firstOfMonthLabel = "1er du mois"
    override val cancelEditing = "Annuler la modification"
    override val nameRequiredError = "Le nom est requis"
    override val validPositiveAmountError = "Entrez un montant positif valide"
    override val skipNotNow = "Passer / Plus tard"
    override val onboardingCrashTitle = "Rapports de plantage anonymes"
    override val onboardingCrashSubtitle = "Désactivé par défaut • Aucune donnée personnelle"
    override val onboardingContinentLabel = "Votre continent (région approximative)"
    override val notificationsTitle = "Notifications"
    override val onboardingNotificationsDesc =
        "Activez les notifications pour les messages de commande, alertes de budget et revenus programmés."
    override val enableNotifications = "Activer les notifications"
    override val onboardingCloudTitle = "Hors ligne ou Cloud ?"
    override val onboardingCloudDesc =
        "Utilisez Mintara 100% en local avec SQLite chiffré, ou connectez un compte pour les liens publics et le chat."
    override val signInOrCreateAccount = "Connexion ou création de compte"
    override val onboardingAppearanceTitle = "Apparence"
    override val onboardingAppearanceDesc =
        "Choisissez votre thème et les formes d'arrière-plan. Modifiable à tout moment dans les paramètres."
    override val themeModeLabel = "Thème"
    override val homeAmbientShapes = "Formes de l'accueil"
    override val onboardingReadyTitle = "Tout est prêt"
    override val onboardingReadyDesc =
        "Votre grand livre local, budgets récurrents, coût d'impression 3D, évaluateur d'échange et commandes sont prêts."
    override val startUsingMintara = "Commencer à utiliser Mintara"
    override val logFirstEntry = "Première écriture"
    override val replayWelcomeIntro = "Revoir l'introduction"
    override val replayWelcomeSubtitle = "Relancer l'assistant de premier démarrage"
    override val sendCrashReport = "Envoyer un rapport"
    override val privacyPolicy = "Politique de confidentialité"
    override val exportLocalData = "Exporter les données locales (JSON)"
    override val reportBug = "Signaler un bug"
    override val requestFeature = "Suggérer une idée"
    override val starOnGithub = "Mettre une étoile sur GitHub ★"
    override val enjoyingMintara = "Vous aimez Mintara ? ★"
    override val enjoyingMintaraBody = "Mettre une étoile aide les autres à découvrir l'app et soutient les mises à jour !"
    override val starNow = "Étoile sur GitHub ★"
    override val alreadyDone = "Déjà fait"
    override val dontRemind = "Ne plus rappeler"
    override val remindIn30Days = "Rappeler dans 30 jours"
    override val privacyDataSafetyTitle = "Confidentialité & Sécurité des données"
    override val openFullPrivacyPolicy = "Ouvrir la politique complète"
    override val recoverLabel = "Récupérer"
    override val contactSupport = "Contacter le support"
    override val localFirstTitle = "Local d'abord"
    override val localFirstSubtitle = "100% utilisable hors ligne"
    override val androidIosTitle = "Android + iOS"
    override val zeroAdTrackers = "Zéro traceur publicitaire"
    override val checkForUpdates = "Vérifier les mises à jour"
    override val checkingGithubReleases = "Vérification sur GitHub…"
    override val upToDatePrefix = "À jour"
    override val checkAgain = "Revérifier"
    override val updatePrefix = "Mise à jour"
    override val mintaraAppRepo = "Dépôt Mintara App"
    override val mintaraBackendRepo = "Mintara Backend & Auto-hébergement"
    override val reportABug = "Signaler un bug"
    override val offlineLocalOnly = "Hors ligne • Local uniquement"
    override val upgradeLabel = "PASSER PRO"
    override val editAccount = "Modifier le compte"
    override val deleteAccount = "Supprimer le compte"
    override val twoFaOnEveryLogin = "2FA à chaque connexion"
    override val sixDigitCode = "Code à 6 chiffres"
    override val useDifferentEmail = "Utiliser un autre e-mail"
    override val selfHostedServerLabel = "Domaine HTTPS auto-hébergé ou URL /api"
    override val emailLabel = "E-mail"
    override val passwordLabel = "Mot de passe (8+ car.)"
    override val forgotPasswordRecover = "Mot de passe oublié ? Récupérer"
    override val openVisualUsage = "Ouvrir l'utilisation visuelle"
    override val exportAccountData = "Exporter les données du compte (JSON)"
    override val switchAccountServer = "Changer de compte / serveur"
    override val deleteCloudAccountTitle = "Supprimer le compte Cloud ?"
    override val validHttpsError = "Entrez une URL de serveur HTTPS valide"
    override val proExclusive = "Exclusivité Pro"
    override val tradePricing = "Estimation d'échange"
    override val ordersPerLinkLabel = "Commandes / Lien"
    override val imagesAndSync = "Images & Synchro"
    override val signInToMintaraAccount = "Se connecter à Mintara"
    override val activeBalance = "Solde actif"
    override val noAccountsYet = "Aucun compte pour l'instant"
    override val noAccountsDesc = "Créez des comptes Espèces, Banque, Épargne ou Personnalisés. Les soldes suivent le journal."
    override val totalIn = "Total entrées"
    override val incomeAndRefunds = "Revenus & remboursements"
    override val totalOut = "Total sorties"
    override val noLedgerEntriesYet = "Aucune écriture pour l'instant"
    override val addAccountFirstLedger = "Ajoutez d'abord un compte, puis enregistrez revenus, dépenses ou virements."
    override val recordFirstTxHint = "Enregistrez votre première opération ci-dessous. Tout reste local et hors ligne."
    override val noBudgetsYet = "Aucun budget récurrent"
    override val noBudgetsDesc = "Créez des budgets hebdomadaires, mensuels ou personnalisés avec suivi visuel."
    override val deleteAccountTitle = "Supprimer le compte ?"
    override val editAccountTitle = "Modifier le compte"
    override val newLocalAccountTitle = "Nouveau compte local"
    override val accountNameLabel = "Nom du compte"
    override val openingBalanceLabel = "Solde initial"
    override val amountLabel = "Montant"
    override val payeeMerchantLabel = "Bénéficiaire / Marchand"
    override val budgetNameLabel = "Nom du budget"
    override val repeatEveryXDays = "Répéter tous les X jours"
    override val periodLimitLabel = "Plafond de la période"
    override val budgetValidationError = "Entrez un nom, un plafond et une date AAAA-MM-JJ valides"
    override val editTransactionTitle = "Modifier l'opération"
    override val editBudgetTitle = "Modifier le budget"
    override val monthlyBills = "Factures mensuelles"
    override val noRecurringBills = "Aucune facture récurrente"
    override val noRecurringBillsDesc = "Ajoutez vos factures manuellement ou analysez votre journal local."
    override val addSubscriptionCta = "Ajouter un abonnement"
    override val scanLedgerBillsCta = "Analyser le journal local"
    override val addRecurringBillTitle = "Ajouter une facture récurrente"
    override val editRecurringBillTitle = "Modifier la facture récurrente"
    override val billProviderLabel = "Facture / Fournisseur"
    override val billValidationError = "Entrez un nom, un montant et un intervalle valides"
    override val monthlyInflow = "Revenus mensuels"
    override val scheduledRecurring = "Récurrent programmé"
    override val noScheduledIncomes = "Aucun revenu programmé"
    override val addScheduledIncomeCta = "Ajouter un revenu programmé"
    override val collectNow = "Encaisser"
    override val incomeTitleLabel = "Libellé du revenu"
    override val nextPayoutDaysLabel = "Prochain versement dans (0 = aujourd'hui)"
    override val autoDepositOnDueDate = "Dépôt automatique à l'échéance"
    override val incomeValidationError = "Entrez un libellé, un montant positif et un intervalle valides"
    override val signInForPublicLinks = "Connectez-vous à Mintara Cloud ou auto-hébergé pour publier des pages de commande"
    override val collectedLabel = "Encaissé"
    override val outstandingLabel = "En attente"
    override val remainingDueLabel = "Reste à payer"
    override val noCommissionsInView = "Aucune commande dans cette vue"
    override val noCommissionsDesc = "Créez une commande ou publiez un lien de demande pour discuter avec vos clients."
    override val openChat = "Ouvrir le chat"
    override val clientNameLabel = "Nom du client"
    override val clientContactLabel = "Contact client (e-mail, Discord, @pseudo)"
    override val projectTitleLabel = "Titre du projet"
    override val quotedPriceLabel = "Prix proposé"
    override val commissionValidationError = "Entrez le client, le titre et un prix valide"
    override val recordPayment = "Enregistrer un paiement"
    override val noRequestLinksYet = "Aucun lien de demande"
    override val noRequestLinksDesc = "Publiez un lien pour que les clients demandent et discutent."
    override val newCommissionLinkTitle = "Nouveau lien de commande"
    override val pageTitleLabel = "Titre de la page"
    override val categoriesCommaLabel = "Catégories (séparées par des virgules)"
    override val enabledLabel = "Activé"
    override val blockClientTitle = "Bloquer le client ?"
    override val blockClient = "Bloquer"
    override val reportUserTitle = "Signaler un utilisateur ou contenu"
    override val reportReasonLabel = "Motif (ex. spam, harcèlement)"
    override val alsoBlockClient = "Bloquer aussi ce client"
    override val submitReport = "Envoyer le signalement"
    override val quickReplies = "Réponses rapides"
    override val budgetLabel = "Budget"
    override val refIdLabel = "Réf."
    override val savedEstimates = "Estimations enregistrées"
    override val spool1KgLabel = "Bobine 1 kg"
    override val gramsLabel = "Grammes"
    override val durationMinutesLabel = "Durée (minutes)"
    override val filamentLabel = "Filament"
    override val wearAndRiskLabel = "Usure & Risque"
    override val suggestedPrice = "Prix conseillé"
    override val savedTrades = "Échanges enregistrés"
    override val tradeTitleLabel = "Titre de l'échange"
    override val youOffer = "Vous offrez"
    override val youReceive = "Vous recevez"
    override val offerPrice = "Estimer offre"
    override val receivePrice = "Estimer reçu"
    override val estimatingLabel = "Estimation…"
    override val updateSavedTrade = "Mettre à jour l'échange"
    override val saveTradeEvaluation = "Enregistrer l'échange"
    override val owedToYou = "On vous doit"
    override val principalPlusInterest = "Capital + intérêts"
    override val youOwe = "Vous devez"
    override val toRepay = "À rembourser"
    override val noOwedRecordsYet = "Aucune dette enregistrée"
    override val noOwedRecordsDesc = "Suivez ce qu'on vous doit (ou ce que vous devez) avec intérêts simples/composés ou frais."
    override val addOwedScheduleCta = "Ajouter une dette / intérêt"
    override val recordRepayment = "Enregistrer un remboursement"
    override val newOwedRecordTitle = "Nouvelle dette / intérêt"
    override val editOwedRecordTitle = "Modifier la dette"
    override val personOrgLabel = "Personne / Organisation"
    override val principalLabel = "Capital"
    override val addPeriodicInterestFee = "Ajouter un intérêt / frais périodique"
    override val owedValidationError = "Entrez un nom et un capital positif"
    override val rateDisclosureError = "Entrez un taux valide et cochez la confirmation"
    override val ratePctChip = "Taux %"
    override val fixedChip = "Fixe"
    override val simpleChip = "Simple"
    override val compoundChip = "Composé"
    override val principalRepaidLabel = "Capital remboursé"
    override val owedDisclosureText = "Je comprends que Mintara ne fournit pas de conseil juridique."
}

private object EsStrings : MintaraStrings {
    override val navHome = "Inicio"
    override val navMoney = "Dinero"
    override val navWork = "Trabajo"
    override val navTools = "Herramientas"
    override val navSettings = "Ajustes"
    override val activeAccounts = "cuenta(s) activa(s)"
    override val totalSpent = "Total gastado"
    override val entries = "Movimientos"
    override val budgets = "Presupuestos"
    override val commissions = "Encargos"
    override val activityPulse = "Actividad"
    override val openLedgerCta = "Abrir libro y cuentas"
    override val moneyTitle = "Dinero"
    override val tabAccounts = "Cuentas"
    override val tabLedger = "Libro"
    override val tabBudgets = "Presupuestos"
    override val tabRecurring = "Recurrentes"
    override val workTitle = "Trabajo"
    override val tabRequestLinks = "Enlaces de pedido"
    override val toolsTitle = "Herramientas"
    override val tabPrint3d = "Impresión 3D"
    override val tabTrade = "Intercambio"
    override val tabOwed = "Deudas y %"
    override val settingsTitle = "Ajustes"
    override val languageTitle = "Idioma"
    override val languageSubtitle = "Idioma de la interfaz"
    override val privacyMode = "Modo privacidad"
    override val dynamicColor = "Color dinámico"
    override val reducedMotion = "Movimiento reducido"
    override val planAndUsage = "Plan y uso"
    override val aboutMintara = "Acerca de Mintara"
    override val proLabel = "Pro"
    override val visualUsageLabel = "Uso visual"
    override val paymentsComingSoon = "Pagos próximamente"
    override val budgetStartDateLabel = "Fecha de inicio (AAAA-MM-DD)"
    override val budgetStartsOnPrefix = "Inicia"
    override val createBudgetCta = "Crear presupuesto recurrente"
    override val addAccountCta = "Añadir cuenta"
    override val recordTxCta = "Registrar movimiento"
    override val newCommissionCta = "Nuevo encargo"
    override val createLinkCta = "Crear enlace"
    override val signInBtn = "Iniciar sesión"
    override val signOutBtn = "Cerrar sesión"
    override val balancesLabel = "Saldos"
    override val transfersExcluded = "Transferencias excluidas"
    override val addFirstAccountCta = "Añadir primera cuenta"
    override val recurringSuffix = "recurrentes"
    override val linksChatStatus = "Enlaces y chat"
    override val localCommissions = "Encargos locales"
    override val last7DaysLabel = "Últimos 7 días"
    override val ambientShapesTitle = "Formas ambientales"
    override val ambientShapesSubtitle = "Formas suaves detrás del inicio"
    override val privacySubtitle = "Ocultar saldos sensibles"
    override val dynamicColorSubtitle = "Paleta adaptada al fondo"
    override val reducedMotionSubtitle = "Minimizar animaciones"
    override val activeLabel = "Activo"
    override val tapLabel = "Tocar"
    override val perMessageLimit = "Límite por mensaje"
    override val charsPerMsg = "car./msg"
    override val ordersLabel = "Pedidos"
    override val ordersPerLink = "Por enlace"
    override val viewProUpgrade = "Ver Pro"
    override val storageLabel = "Almacenamiento"
    override val acceptOffer = "Aceptar"
    override val paymentLabel = "Pago"
    override val changeStatus = "Estado"
    override val messagePlaceholder = "Mensaje…"
    override val sendAsYou = "Enviar (Tú)"
    override val orderTotal = "Total pedido"
    override val paidLabel = "Pagado"
    override val dueLabel = "Pendiente"
    override val syncInbox = "Sincronizar"
    override val cancelLabel = "Cancelar"
    override val saveLabel = "Guardar"
    override val createLabel = "Crear"
    override val closeLabel = "Cerrar"
    override val deleteLabel = "Eliminar"
    override val confirmLabel = "Confirmar"
    override val dismissLabel = "Descartar"
    override val retryLabel = "Reintentar"
    override val copyLabel = "Copiar"
    override val openLabel = "Abrir"
    override val revokeLabel = "Revocar"
    override val selectLabel = "Seleccionar"
    override val currentLabel = "Actual"
    override val todayLabel = "Hoy"
    override val firstOfMonthLabel = "1.º del mes"
    override val cancelEditing = "Cancelar edición"
    override val nameRequiredError = "El nombre es obligatorio"
    override val validPositiveAmountError = "Introduce un importe positivo válido"
    override val skipNotNow = "Omitir / Ahora no"
    override val onboardingCrashTitle = "Informes de fallos anónimos"
    override val onboardingCrashSubtitle = "Desactivado por defecto • Sin datos personales"
    override val onboardingContinentLabel = "Tu continente (solo región general)"
    override val notificationsTitle = "Notificaciones"
    override val onboardingNotificationsDesc =
        "Activa las notificaciones para mensajes de encargos, alertas de presupuesto e ingresos programados."
    override val enableNotifications = "Activar notificaciones"
    override val onboardingCloudTitle = "¿Local o Nube?"
    override val onboardingCloudDesc =
        "Usa Mintara 100% local con SQLite cifrado, o conecta una cuenta para enlaces públicos y chat en vivo."
    override val signInOrCreateAccount = "Iniciar sesión o crear cuenta"
    override val onboardingAppearanceTitle = "Apariencia"
    override val onboardingAppearanceDesc =
        "Elige tu tema y formas de fondo. Puedes personalizar las paletas en Ajustes en cualquier momento."
    override val themeModeLabel = "Modo de tema"
    override val homeAmbientShapes = "Formas de inicio"
    override val onboardingReadyTitle = "Todo listo"
    override val onboardingReadyDesc =
        "Tu libro local, presupuestos recurrentes, cálculo 3D, evaluador de intercambios y encargos están listos."
    override val startUsingMintara = "Empezar a usar Mintara"
    override val logFirstEntry = "Primer movimiento"
    override val replayWelcomeIntro = "Repetir introducción"
    override val replayWelcomeSubtitle = "Volver a ejecutar la guía inicial"
    override val sendCrashReport = "Enviar informe de fallo"
    override val privacyPolicy = "Política de privacidad"
    override val exportLocalData = "Exportar datos locales (JSON)"
    override val reportBug = "Reportar error"
    override val requestFeature = "Solicitar función"
    override val starOnGithub = "Dar estrella en GitHub ★"
    override val enjoyingMintara = "¿Te gusta Mintara? ★"
    override val enjoyingMintaraBody = "¡Dar una estrella ayuda a otros a descubrir la app y apoya futuras mejoras!"
    override val starNow = "Estrella en GitHub ★"
    override val alreadyDone = "Ya hecho"
    override val dontRemind = "No recordar"
    override val remindIn30Days = "Recordar en 30 días"
    override val privacyDataSafetyTitle = "Privacidad y seguridad de datos"
    override val openFullPrivacyPolicy = "Abrir política completa"
    override val recoverLabel = "Recuperar"
    override val contactSupport = "Contactar soporte"
    override val localFirstTitle = "Local primero"
    override val localFirstSubtitle = "100% funcional sin conexión"
    override val androidIosTitle = "Android + iOS"
    override val zeroAdTrackers = "Cero rastreadores"
    override val checkForUpdates = "Buscar actualizaciones"
    override val checkingGithubReleases = "Consultando GitHub…"
    override val upToDatePrefix = "Al día"
    override val checkAgain = "Comprobar otra vez"
    override val updatePrefix = "Actualizar"
    override val mintaraAppRepo = "Repositorio Mintara App"
    override val mintaraBackendRepo = "Mintara Backend y autoalojamiento"
    override val reportABug = "Reportar un error"
    override val offlineLocalOnly = "Sin conexión • Solo local"
    override val upgradeLabel = "MEJORAR"
    override val editAccount = "Editar cuenta"
    override val deleteAccount = "Eliminar cuenta"
    override val twoFaOnEveryLogin = "2FA en cada inicio"
    override val sixDigitCode = "Código de 6 dígitos"
    override val useDifferentEmail = "Usar otro correo"
    override val selfHostedServerLabel = "Dominio HTTPS propio o URL /api"
    override val emailLabel = "Correo electrónico"
    override val passwordLabel = "Contraseña (8+ car.)"
    override val forgotPasswordRecover = "¿Olvidaste tu contraseña? Recuperar"
    override val openVisualUsage = "Abrir uso visual"
    override val exportAccountData = "Exportar datos de cuenta (JSON)"
    override val switchAccountServer = "Cambiar cuenta / servidor"
    override val deleteCloudAccountTitle = "¿Eliminar cuenta en la nube?"
    override val validHttpsError = "Introduce una URL HTTPS válida"
    override val proExclusive = "Exclusivo Pro"
    override val tradePricing = "Precio de intercambio"
    override val ordersPerLinkLabel = "Pedidos / Enlace"
    override val imagesAndSync = "Imágenes y sincronización"
    override val signInToMintaraAccount = "Inicia sesión en Mintara"
    override val activeBalance = "Saldo activo"
    override val noAccountsYet = "Sin cuentas todavía"
    override val noAccountsDesc = "Crea cuentas de Efectivo, Banco, Ahorro o Personalizadas. Los saldos se concilian desde el libro."
    override val totalIn = "Total entradas"
    override val incomeAndRefunds = "Ingresos y reembolsos"
    override val totalOut = "Total salidas"
    override val noLedgerEntriesYet = "Sin movimientos todavía"
    override val addAccountFirstLedger = "Añade primero una cuenta y luego registra ingresos, gastos o transferencias."
    override val recordFirstTxHint = "Registra tu primer movimiento abajo. Todo permanece local y sin conexión."
    override val noBudgetsYet = "Sin presupuestos recurrentes"
    override val noBudgetsDesc = "Crea presupuestos semanales, mensuales o personalizados con límites en vivo."
    override val deleteAccountTitle = "¿Eliminar cuenta?"
    override val editAccountTitle = "Editar cuenta"
    override val newLocalAccountTitle = "Nueva cuenta local"
    override val accountNameLabel = "Nombre de la cuenta"
    override val openingBalanceLabel = "Saldo inicial"
    override val amountLabel = "Importe"
    override val payeeMerchantLabel = "Beneficiario / Comercio"
    override val budgetNameLabel = "Nombre del presupuesto"
    override val repeatEveryXDays = "Repetir cada X días"
    override val periodLimitLabel = "Límite del periodo"
    override val budgetValidationError = "Introduce un nombre, límite y fecha AAAA-MM-DD válidos"
    override val editTransactionTitle = "Editar movimiento"
    override val editBudgetTitle = "Editar presupuesto"
    override val monthlyBills = "Facturas mensuales"
    override val noRecurringBills = "Sin facturas recurrentes"
    override val noRecurringBillsDesc = "Añade facturas manualmente o escanea tu libro local."
    override val addSubscriptionCta = "Añadir suscripción"
    override val scanLedgerBillsCta = "Escanear libro local"
    override val addRecurringBillTitle = "Añadir factura recurrente"
    override val editRecurringBillTitle = "Editar factura recurrente"
    override val billProviderLabel = "Factura / Proveedor"
    override val billValidationError = "Introduce un nombre, importe e intervalo válidos"
    override val monthlyInflow = "Ingresos mensuales"
    override val scheduledRecurring = "Recurrente programado"
    override val noScheduledIncomes = "Sin ingresos programados"
    override val addScheduledIncomeCta = "Añadir ingreso programado"
    override val collectNow = "Cobrar ahora"
    override val incomeTitleLabel = "Título del ingreso"
    override val nextPayoutDaysLabel = "Próximo pago en días (0 = hoy)"
    override val autoDepositOnDueDate = "Depósito automático al vencer"
    override val incomeValidationError = "Introduce un título, importe positivo e intervalo válidos"
    override val signInForPublicLinks = "Inicia sesión en Mintara Cloud o servidor propio para publicar páginas de encargos"
    override val collectedLabel = "Cobrado"
    override val outstandingLabel = "Pendiente"
    override val remainingDueLabel = "Saldo restante"
    override val noCommissionsInView = "Sin encargos en esta vista"
    override val noCommissionsDesc = "Crea un encargo o publica un enlace de pedido para que los clientes te contacten."
    override val openChat = "Abrir chat"
    override val clientNameLabel = "Nombre del cliente"
    override val clientContactLabel = "Contacto (correo, Discord, @usuario)"
    override val projectTitleLabel = "Título del proyecto"
    override val quotedPriceLabel = "Precio cotizado"
    override val commissionValidationError = "Introduce cliente, título y precio válido"
    override val recordPayment = "Registrar pago"
    override val noRequestLinksYet = "Sin enlaces de pedido"
    override val noRequestLinksDesc = "Publica un enlace en vivo para recibir solicitudes y chatear."
    override val newCommissionLinkTitle = "Nuevo enlace de encargo"
    override val pageTitleLabel = "Título de la página"
    override val categoriesCommaLabel = "Categorías (separadas por comas)"
    override val enabledLabel = "Activado"
    override val blockClientTitle = "¿Bloquear cliente?"
    override val blockClient = "Bloquear"
    override val reportUserTitle = "Reportar usuario o contenido"
    override val reportReasonLabel = "Motivo (ej. spam, acoso)"
    override val alsoBlockClient = "Bloquear también a este cliente"
    override val submitReport = "Enviar reporte"
    override val quickReplies = "Respuestas rápidas"
    override val budgetLabel = "Presupuesto"
    override val refIdLabel = "ID Ref."
    override val savedEstimates = "Estimaciones guardadas"
    override val spool1KgLabel = "Bobina 1 kg"
    override val gramsLabel = "Gramos"
    override val durationMinutesLabel = "Duración (minutos)"
    override val filamentLabel = "Filamento"
    override val wearAndRiskLabel = "Desgaste y riesgo"
    override val suggestedPrice = "Precio sugerido"
    override val savedTrades = "Intercambios guardados"
    override val tradeTitleLabel = "Título del intercambio"
    override val youOffer = "Ofreces"
    override val youReceive = "Recibes"
    override val offerPrice = "Estimar oferta"
    override val receivePrice = "Estimar recibido"
    override val estimatingLabel = "Estimando…"
    override val updateSavedTrade = "Actualizar intercambio"
    override val saveTradeEvaluation = "Guardar intercambio"
    override val owedToYou = "Te deben"
    override val principalPlusInterest = "Capital + intereses"
    override val youOwe = "Debes"
    override val toRepay = "Por pagar"
    override val noOwedRecordsYet = "Sin registros de deudas"
    override val noOwedRecordsDesc = "Controla lo que te deben (o lo que debes) con interés simple/compuesto o comisiones."
    override val addOwedScheduleCta = "Añadir deuda / interés"
    override val recordRepayment = "Registrar abono"
    override val newOwedRecordTitle = "Nuevo registro de deuda"
    override val editOwedRecordTitle = "Editar deuda"
    override val personOrgLabel = "Persona / Organización"
    override val principalLabel = "Capital"
    override val addPeriodicInterestFee = "Añadir interés / comisión periódica"
    override val owedValidationError = "Introduce nombre y capital positivo"
    override val rateDisclosureError = "Introduce una tasa válida y acepta la casilla"
    override val ratePctChip = "Tasa %"
    override val fixedChip = "Fijo"
    override val simpleChip = "Simple"
    override val compoundChip = "Compuesto"
    override val principalRepaidLabel = "Capital pagado"
    override val owedDisclosureText = "Entiendo que Mintara no ofrece asesoría legal."
}

private val LanguageStringsMap: Map<AppLanguage, MintaraStrings> = mapOf(
    AppLanguage.ENGLISH to EnStrings,
    AppLanguage.FRENCH to FrStrings,
    AppLanguage.SPANISH to EsStrings,
    AppLanguage.GERMAN to DeStrings,
    AppLanguage.CHINESE to ZhStrings,
    AppLanguage.JAPANESE to JaStrings,
    AppLanguage.PORTUGUESE to PtStrings,
)

private val PrefixToLanguage: List<Pair<String, AppLanguage>> = listOf(
    "fr" to AppLanguage.FRENCH,
    "es" to AppLanguage.SPANISH,
    "de" to AppLanguage.GERMAN,
    "zh" to AppLanguage.CHINESE,
    "ja" to AppLanguage.JAPANESE,
    "pt" to AppLanguage.PORTUGUESE,
)

fun resolveStrings(language: AppLanguage): MintaraStrings {
    val resolved = if (language == AppLanguage.AUTO) {
        val sys = Locale.current.language.lowercase()
        PrefixToLanguage.firstOrNull { (prefix, _) -> sys.startsWith(prefix) }?.second ?: AppLanguage.ENGLISH
    } else {
        language
    }
    return LanguageStringsMap[resolved] ?: EnStrings
}

val LocalStrings = compositionLocalOf<MintaraStrings> { EnStrings }

@Composable
fun LanguageDropdownSelector(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val entries = AppLanguage.entries
    MintaraExpressiveDropdown(
        options = entries.map { it.label },
        selectedIndex = entries.indexOf(selected).coerceAtLeast(0),
        onSelect = { idx -> onSelect(entries[idx]) },
        modifier = modifier,
        leadingIcon = Icons.Outlined.Language,
        compact = compact,
    )
}

@Composable
fun CurrencyDropdownSelector(
    selected: CurrencyCode,
    onSelect: (CurrencyCode) -> Unit,
    modifier: Modifier = Modifier,
    currencies: List<CurrencyCode> = CurrencyCode.SUPPORTED,
    label: String? = null,
) {
    MintaraExpressiveDropdown(
        options = currencies.map { it.dropdownLabel },
        selectedIndex = currencies.indexOf(selected).coerceAtLeast(0),
        onSelect = { idx -> onSelect(currencies[idx]) },
        modifier = modifier,
        label = label,
        leadingIcon = Icons.Outlined.Payments,
    )
}

fun adjustAmountForCurrency(current: String, target: CurrencyCode): String {
    val trimmed = current.trim()
    if (trimmed.isEmpty()) return current
    return if (target.minorUnitDigits == 0) {
        trimmed.substringBefore('.')
    } else if ('.' !in trimmed && trimmed.all { it.isDigit() }) {
        "$trimmed.${"0".repeat(target.minorUnitDigits)}"
    } else {
        trimmed
    }
}
