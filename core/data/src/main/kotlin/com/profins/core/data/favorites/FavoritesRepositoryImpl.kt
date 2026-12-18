package com.profins.core.data.favorites

import com.profins.core.database.FavoriteAccountDao
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.repository.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class FavoritesRepositoryImpl @Inject constructor(
    private val dao: FavoriteAccountDao,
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

    override suspend fun remove(username: String) = dao.delete(username)

    override suspend fun clear() = dao.deleteAll()
}
