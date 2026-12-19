package com.profins.core.domain.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val downloadOnWifiOnly: Boolean = false,
    /** Favori hesaplarda yeni gönderi kontrolü (Story Magnet) sıklığı. */
    val magnetInterval: MagnetInterval = MagnetInterval.OFF,
    /** Kendi aktif hikâyelerini 24 saat dolmadan otomatik arşivle. */
    val storyArchiveEnabled: Boolean = false,
)

/** WorkManager periyodik işlerin en az 15 dk aralık ister; Business Discovery hız sınırı için seyrek tutulur. */
enum class MagnetInterval(val hours: Int) { OFF(0), HOURS_6(6), HOURS_12(12), HOURS_24(24) }
