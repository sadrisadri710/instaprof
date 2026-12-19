package com.profins.core.data.recent

import com.profins.core.data.TimeSource
import com.profins.core.database.RecentProfileDao
import com.profins.core.database.RecentProfileEntity
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.repository.RecentProfilesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RecentProfilesRepositoryImpl @Inject constructor(
    private val dao: RecentProfileDao,
    private val time: TimeSource,
) : RecentProfilesRepository {
    override val recent: Flow<List<RecentProfile>> = dao.observeRecent(MAX_ITEMS).map { list ->
        list.map { RecentProfile(it.username, it.name, it.profilePictureUrl, it.viewedAtEpochMillis) }
    }

    override suspend fun record(username: String, name: String?, profilePictureUrl: String?) {
        dao.upsert(RecentProfileEntity(username.lowercase(), name, profilePictureUrl, time.nowEpochSeconds() * 1000))
        dao.trim(MAX_ITEMS)
    }

    override suspend fun clear() = dao.deleteAll()

    companion object {
        const val MAX_ITEMS = 20
    }
}
