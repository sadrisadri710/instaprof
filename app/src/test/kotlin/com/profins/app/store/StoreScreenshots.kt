package com.profins.app.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.profins.core.designsystem.theme.ProfinsTheme
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.UserPreferences
import com.profins.feature.downloads.DownloadsScreen
import com.profins.feature.downloads.DownloadsUiState
import com.profins.feature.favorites.FavoriteActions
import com.profins.feature.favorites.FavoritesScreen
import com.profins.feature.home.HomeScreen
import com.profins.feature.home.HomeUiState
import com.profins.feature.profile.ProfileActions
import com.profins.feature.profile.ProfileScreen
import com.profins.feature.profile.ProfileUiState
import com.profins.feature.settings.SettingsScreen
import com.profins.feature.settings.SettingsUiState
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Play Store ekran görüntüleri: uygulamanın gerçek ekranları, uydurma örnek verilerle (gerçek hesap veya
 * Instagram içeriği yok). Yalnızca istendiğinde çalışır:
 *   ./gradlew :app:testDebugUnitTest --tests '*StoreScreenshots*' -Pprofins.screenshots=<klasör>
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "tr-w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class StoreScreenshots {
    @get:Rule val compose = createComposeRule()

    private val outDir: File? = System.getProperty("profins.screenshots")?.takeIf { it.isNotBlank() }?.let(::File)

    private val palette = listOf(
        0xFFF9A8D4 to 0xFF7C3AED, 0xFFFDE68A to 0xFFF97316, 0xFF93C5FD to 0xFF1D4ED8,
        0xFF86EFAC to 0xFF047857, 0xFFFCA5A5 to 0xFFB91C1C, 0xFFC4B5FD to 0xFF4338CA,
    )

    /** Ağ yerine her adres için renkli bir degrade görsel. */
    @OptIn(ExperimentalCoilApi::class)
    private val previews = AsyncImagePreviewHandler { request ->
        val key = request.data.toString()
        val (from, to) = palette[(key.hashCode() and 0x7fffffff) % palette.size]
        val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawRect(
            0f, 0f, 240f, 240f,
            Paint().apply { shader = LinearGradient(0f, 0f, 240f, 240f, from.toInt(), to.toInt(), Shader.TileMode.CLAMP) },
        )
        bitmap.asImage()
    }

    private val account = ConnectedAccount("1", "atolye.seramik", "Atölye Seramik", "img://me", "Atölye Seramik")
    private val favorites = listOf(
        FavoriteAccount("kahve.duragi", "Kahve Durağı", "img://f1", true, true, 0, lastCheckedAtEpochMillis = NOW - 40 * MIN),
        FavoriteAccount("gezgin.lens", "Gezgin Lens", "img://f2", true, false, 1, lastCheckedAtEpochMillis = NOW - 3 * 60 * MIN),
        FavoriteAccount("yesil.bahce", "Yeşil Bahçe", "img://f3", false, true, 2, lastCheckedAtEpochMillis = NOW - 26 * 60 * MIN),
    )

    private fun download(id: Long, category: MediaCategory, type: MediaType = MediaType.IMAGE) = DownloadItem(
        id, "m$id", "original", type, category, DownloadStatus.COMPLETED, "profins_$id.jpg", "kahve.duragi",
        1, 1, "img://d$id", null, NOW - id * MIN, NOW - id * MIN,
    )

    private fun media(i: Int, kind: MediaKind = MediaKind.IMAGE, product: MediaProductType = MediaProductType.FEED) =
        InstagramMedia("p$i", kind, product, "img://p$i", null, null, null, null, "kahve.duragi")

    @OptIn(ExperimentalCoilApi::class)
    private fun shoot(name: String, content: @Composable () -> Unit) {
        assumeTrue("Ekran görüntüsü klasörü verilmedi", outDir != null)
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalAsyncImagePreviewHandler provides previews) {
                ProfinsTheme(darkTheme = false, dynamicColor = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        outDir!!.mkdirs()
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun home() = shoot("1-ana-sayfa") {
        HomeScreen(
            state = HomeUiState(
                loading = false,
                account = account,
                favorites = favorites,
                recentDownloads = (1L..6L).map { download(it, MediaCategory.PHOTOS) },
                recentProfiles = listOf(RecentProfile("sehir.notlari", null, "img://r1", NOW), RecentProfile("mutfak.atlasi", null, "img://r2", NOW)),
            ),
            onSearchClick = {}, onConnectClick = {}, onFavoritesClick = {},
            contentPadding = PaddingValues(),
        )
    }

    @Test
    fun profile() = shoot("2-profil") {
        ProfileScreen(
            state = ProfileUiState(
                username = "kahve.duragi",
                loading = false,
                profile = InstagramProfile(
                    "9", "kahve.duragi", "Kahve Durağı", "Üçüncü dalga kahve · Kadıköy\nHer sabah taze kavrum ☕", "kahveduragi.example",
                    "img://f1", 48_200, 312, 864, false,
                ),
                media = (1..15).map { i ->
                    when (i % 5) {
                        0 -> media(i, MediaKind.VIDEO, MediaProductType.REELS)
                        3 -> media(i, MediaKind.CAROUSEL)
                        else -> media(i)
                    }
                },
            ),
            isFavorite = true,
            actions = ProfileActions(),
        )
    }

    @Test
    fun downloads() = shoot("3-indirilenler") {
        val photos = (1L..12L).map { download(it, MediaCategory.PHOTOS) }
        DownloadsScreen(
            state = DownloadsUiState(
                loading = false,
                selected = MediaCategory.PHOTOS,
                completed = mapOf(
                    MediaCategory.PHOTOS to photos,
                    MediaCategory.REELS to (20L..24L).map { download(it, MediaCategory.REELS, MediaType.VIDEO) },
                    MediaCategory.STORIES to (30L..37L).map { download(it, MediaCategory.STORIES) },
                ),
            ),
            contentPadding = PaddingValues(),
            onSelect = {}, onOpenMedia = {}, onCancel = {}, onRetry = {}, onRemove = {},
        )
    }

    @Test
    fun favorites() = shoot("4-favoriler") {
        FavoritesScreen(favorites = favorites, actions = FavoriteActions(), nowEpochMillis = NOW)
    }

    @Test
    fun settings() = shoot("5-ayarlar") {
        SettingsScreen(
            state = SettingsUiState(
                preferences = UserPreferences(onboardingCompleted = true, magnetInterval = MagnetInterval.HOURS_6, storyArchiveEnabled = true),
                session = SessionState.SignedIn(account),
            ),
            appVersion = "1.0.0",
            contentPadding = PaddingValues(),
            onThemeChange = {}, onDynamicColorChange = {}, onConnectClick = {}, onSignOut = {}, onDeleteAll = {}, onOpenLegal = {},
        )
    }

    /** Play Store yüksek çözünürlüklü simgesi (512x512, tam kare; Play köşeleri kendisi yuvarlar). */
    @Test
    fun icon() {
        assumeTrue("Ekran görüntüsü klasörü verilmedi", outDir != null)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val adaptive = androidx.core.content.ContextCompat.getDrawable(context, com.profins.app.R.mipmap.ic_launcher)
            as android.graphics.drawable.AdaptiveIconDrawable
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // Katmanlar 108 birim, görünen alan ortadaki 72 birim: 72 birim = 512 px olacak şekilde ölçekle.
        val layer = size * 108 / 72
        val offset = (layer - size) / 2
        listOfNotNull(adaptive.background, adaptive.foreground).forEach {
            it.setBounds(-offset, -offset, size + offset, size + offset)
            it.draw(canvas)
        }
        outDir!!.mkdirs()
        File(outDir, "icon-512.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val MIN = 60_000L
        const val NOW = 1_766_150_000_000L
    }
}
