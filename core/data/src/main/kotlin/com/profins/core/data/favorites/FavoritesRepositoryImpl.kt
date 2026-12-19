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

    override suspend fun remove(username: String) = dao.delete(username.lowercase())

    override suspend fun clear() = dao.deleteAll()
}
