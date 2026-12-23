package app.mintara

/**
 * Distribution channel flags resolved at compile time.
 * When `isPlayStoreBuild` is true (`-PmintaraPlayStore=true`), self-updating GitHub APK
 * checks/downloads are omitted to comply with Google Play's Device and Network Abuse policy.
 */
expect object MintaraDistribution {
    val isPlayStoreBuild: Boolean
}
