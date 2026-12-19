package com.profins.core.domain.usecase

import com.profins.core.domain.download.MediaDownloadPlanner
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.repository.DownloadRepository
import javax.inject.Inject

data class DownloadSummary(
    val started: Int = 0,
    val alreadySaved: Int = 0,
    val inProgress: Int = 0,
    /** Telifli ses, telif ihlali veya indirmesi kapalı olduğu için API'nin dosya vermediği öğeler. */
    val unavailable: Int = 0,
) {
    operator fun plus(other: DownloadSummary) = DownloadSummary(
        started + other.started,
        alreadySaved + other.alreadySaved,
        inProgress + other.inProgress,
        unavailable + other.unavailable,
    )
}

class DownloadMediaUseCase @Inject constructor(private val downloads: DownloadRepository) {
    suspend operator fun invoke(media: List<InstagramMedia>): DownloadSummary =
        media.fold(DownloadSummary()) { acc, item -> acc + download(item) }

    private suspend fun download(media: InstagramMedia): DownloadSummary {
        val plan = MediaDownloadPlanner.plan(media)
        var summary = DownloadSummary(unavailable = plan.unavailable)
        for (request in plan.requests) {
            summary += when (downloads.enqueue(request)) {
                is EnqueueResult.Enqueued -> DownloadSummary(started = 1)
                is EnqueueResult.AlreadyDownloaded -> DownloadSummary(alreadySaved = 1)
                is EnqueueResult.AlreadyInProgress -> DownloadSummary(inProgress = 1)
            }
        }
        return summary
    }
}

class SaveProfilePictureUseCase @Inject constructor(private val downloads: DownloadRepository) {
    suspend operator fun invoke(username: String, url: String): EnqueueResult =
        downloads.enqueue(MediaDownloadPlanner.profilePicture(username, url))
}
