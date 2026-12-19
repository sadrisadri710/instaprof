package com.profins.core.download

import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/** Galeri yerine belleğe yazan sahte kaydedici. */
class FakeSaver : MediaSaver {
    val files = linkedMapOf<String, ByteArray>()
    val targets = mutableListOf<SaveTarget>()
    var failWith: Throwable? = null
    private var next = 1

    override suspend fun save(target: SaveTarget, write: suspend (OutputStream) -> Long): SavedMedia {
        failWith?.let { throw it }
        val out = ByteArrayOutputStream()
        val bytes = write(out)
        val uri = "content://media/test/${next++}"
        files[uri] = out.toByteArray()
        targets += target
        return SavedMedia(uri, target.displayName, bytes)
    }

    override suspend fun delete(uri: String) = files.remove(uri) != null

    override suspend fun exists(uri: String) = uri in files
}

class FakeScheduler : DownloadScheduler {
    val scheduled = mutableListOf<Pair<Long, Boolean>>()
    val cancelled = mutableListOf<Long>()
    var cancelledAll = false
    override fun schedule(downloadId: Long, wifiOnly: Boolean) { scheduled += downloadId to wifiOnly }
    override fun cancel(downloadId: Long) { cancelled += downloadId }
    override fun cancelAll() { cancelledAll = true }
}

class FakeReader(private val items: Map<String, Pair<SharedContent, ByteArray>>) : SharedContentReader {
    override fun describe(uri: String) = items[uri]?.first
    override fun open(uri: String): InputStream? = items[uri]?.second?.inputStream()
}

class FakePrefs : UserPreferencesRepository {
    val state = MutableStateFlow(UserPreferences())
    override val preferences = state
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setDynamicColor(enabled: Boolean) = state.update { it.copy(dynamicColor = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean) = state.update { it.copy(onboardingCompleted = completed) }
    override suspend fun setDownloadOnWifiOnly(enabled: Boolean) = state.update { it.copy(downloadOnWifiOnly = enabled) }
    override suspend fun setMagnetInterval(interval: com.profins.core.domain.model.MagnetInterval) = state.update { it.copy(magnetInterval = interval) }
    override suspend fun setStoryArchiveEnabled(enabled: Boolean) = state.update { it.copy(storyArchiveEnabled = enabled) }
    override suspend fun clear() { state.value = UserPreferences() }
}
