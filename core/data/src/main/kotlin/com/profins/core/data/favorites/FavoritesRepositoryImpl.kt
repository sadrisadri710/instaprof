package com.profins.core.data.favorites

import com.profins.core.data.TimeSource
import com.profins.core.database.FavoriteAccountDao
import com.profins.core.database.FavoriteAccountEntity
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.repository.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class FavoritesRepositoryImpl @Inject constructor(
    private val dao: FavoriteAccountDao,
    private val time: TimeSource,
) : FavoritesRepository {
    override val favorites: Flow<List<FavoriteAccount>> = dao.observeAll().map { list ->
        list.map {
            FavoriteAccount(
                username = it.username,
                displayName = it.displayName,
                profilePictureUrl = it.profilePictureUrl,
                notificationsEnabled = it.notificationsEnabled,
                autoSaveEnabled = it.autoSaveEnabled,
                sortOrder = it.sortOrder,
                lastSeenMediaId = it.lastSeenMediaId,
                lastCheckedAtEpochMillis = it.lastCheckedAtEpochMillis,
            )
        }
    }

    override fun isFavorite(username: String): Flow<Boolean> = dao.observeExists(username.lowercase())

    override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) {
        val key = username.lowercase()
        val existing = dao.find(key)
        // Zaten favoriyse yalnızca görünen bilgiler güncellenir; ayarlar ve sıra korunur.
        val entity = existing?.copy(displayName = displayName, profilePictureUrl = profilePictureUrl)
            ?: FavoriteAccountEntity(
                username = key,
                displayName = displayName,
                profilePictureUrl = profilePictureUrl,
                sortOrder = dao.maxSortOrder() + 1,
                addedAtEpochMillis = time.nowEpochSeconds() * 1000,
            )
        dao.upsert(entity)
    }

    override suspend fun setNotificationsEnabled(username: String, enabled: Boolean) =
        dao.setNotifications(username.lowercase(), enabled)

    override suspend fun setAutoSaveEnabled(username: String, enabled: Boolean) =
        dao.setAutoSave(username.lowercase(), enabled)

    override suspend fun move(username: String, offset: Int) {
        val list = dao.getAll().toMutableList()
        val from = list.indexOfFirst { it.username == username.lowercase() }
        if (from < 0) return
        val to = (from + offset).coerceIn(0, list.lastIndex)
        if (to == from) return
        list.add(to, list.removeAt(from))
        // Sıra numaraları baştan yazılır; böylece eşit sort_order değerleri de düzelir.
        dao.upsertAll(list.mapIndexed { index, entity -> entity.copy(sortOrder = index) })
    }

    override suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long) =
        dao.markChecked(username.lowercase(), lastSeenMediaId, checkedAtEpochMillis)

    override suspend fun remove(username: String) = dao.delete(username.lowercase())

    override suspend fun clear() = dao.deleteAll()
}
