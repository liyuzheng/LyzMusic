package yz.li.data.track

import androidx.annotation.Keep
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 曲目列表响应模型。
 *
 * 字段按接口 JSON 原样映射；结构不固定或接口仅返回 `{}` 的对象统一用 [JsonObject] 承载，
 * 这样后续接口补充字段时无需同步修改模型。
 */
@Keep
@Serializable
data class TrackResponse(
    val data: List<TrackItem> = emptyList()
)


/** 曲目封套图，按接口返回的尺寸原样映射。 */
@Keep
@Serializable
data class TrackArtwork(
    @SerialName("150x150")
    val px150: String? = null,
    @SerialName("480x480")
    val px480: String? = null,
    @SerialName("1000x1000")
    val px1000: String? = null,
    val mirrors: List<String> = emptyList()
)

/** 单条曲目模型。 */
@Keep
@Serializable
data class TrackItem(
    @SerialName("track_id")
    val trackId: Long = 0L,
    val artwork: TrackArtwork? = null,
    val description: String = "",
    val genre: String = "",
    val id: String = "",
    @SerialName("track_cid")
    val trackCid: String = "",
    @SerialName("preview_cid")
    val previewCid: String? = null,
    @SerialName("orig_file_cid")
    val origFileCid: String = "",
    @SerialName("orig_filename")
    val origFilename: String = "",
    @SerialName("is_original_available")
    val isOriginalAvailable: Boolean = false,
    val mood: String = "",
    @SerialName("release_date")
    val releaseDate: String = "",
    @SerialName("remix_of")
    val remixOf: JsonObject? = null,
    @SerialName("repost_count")
    val repostCount: Int = 0,
    @SerialName("favorite_count")
    val favoriteCount: Int = 0,
    @SerialName("comment_count")
    val commentCount: Int = 0,
    val tags: String = "",
    val title: String = "",
    val slug: String = "",
    val user: JsonObject? = null,
    val duration: Int = 0,
    @SerialName("is_downloadable")
    val isDownloadable: Boolean = false,
    @SerialName("play_count")
    val playCount: Int = 0,
    val permalink: String = "",
    @SerialName("is_streamable")
    val isStreamable: Boolean = false,
    @SerialName("ddex_app")
    val ddexApp: String? = null,
    @SerialName("playlists_containing_track")
    val playlistsContainingTrack: List<Long> = emptyList(),
    @SerialName("playlists_previously_containing_track")
    val playlistsPreviouslyContainingTrack: JsonObject = JsonObject(emptyMap()),
    @SerialName("pinned_comment_id")
    val pinnedCommentId: Long? = null,
    @SerialName("album_backlink")
    val albumBacklink: JsonObject? = null,
    val access: JsonObject = JsonObject(emptyMap()),
    val blocknumber: Long = 0L,
    @SerialName("create_date")
    val createDate: String? = null,
    @SerialName("cover_art_sizes")
    val coverArtSizes: String = "",
    @SerialName("cover_art_cids")
    val coverArtCids: JsonObject? = null,
    @SerialName("created_at")
    val createdAt: String = "",
    @SerialName("credits_splits")
    val creditsSplits: String? = null,
    val isrc: String? = null,
    val license: String? = null,
    val iswc: String? = null,
    @SerialName("field_visibility")
    val fieldVisibility: JsonObject? = null,
    @SerialName("followee_reposts")
    val followeeReposts: List<JsonObject> = emptyList(),
    @SerialName("has_current_user_reposted")
    val hasCurrentUserReposted: Boolean = false,
    @SerialName("is_scheduled_release")
    val isScheduledRelease: Boolean = false,
    @SerialName("is_unlisted")
    val isUnlisted: Boolean = false,
    @SerialName("has_current_user_saved")
    val hasCurrentUserSaved: Boolean = false,
    @SerialName("followee_favorites")
    val followeeFavorites: List<JsonObject> = emptyList(),
    @SerialName("route_id")
    val routeId: String = "",
    @SerialName("stem_of")
    val stemOf: JsonObject? = null,
    @SerialName("track_segments")
    val trackSegments: List<JsonObject> = emptyList(),
    @SerialName("updated_at")
    val updatedAt: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("is_delete")
    val isDelete: Boolean = false,
    @SerialName("cover_art")
    val coverArt: String? = null,
    @SerialName("is_available")
    val isAvailable: Boolean = false,
    @SerialName("ai_attribution_user_id")
    val aiAttributionUserId: Long? = null,
    @SerialName("allowed_api_keys")
    val allowedApiKeys: List<String>? = null,
    @SerialName("audio_upload_id")
    val audioUploadId: String = "",
    @SerialName("preview_start_seconds")
    val previewStartSeconds: Int? = null,
    val bpm: Int = 0,
    @SerialName("is_custom_bpm")
    val isCustomBpm: Boolean = false,
    @SerialName("musical_key")
    val musicalKey: String = "",
    @SerialName("is_custom_musical_key")
    val isCustomMusicalKey: Boolean = false,
    @SerialName("audio_analysis_error_count")
    val audioAnalysisErrorCount: Int = 0,
    @SerialName("comments_disabled")
    val commentsDisabled: Boolean = false,
    @SerialName("ddex_release_ids")
    val ddexReleaseIds: JsonObject? = null,
    val artists: List<JsonObject>? = null,
    @SerialName("resource_contributors")
    val resourceContributors: List<JsonObject>? = null,
    @SerialName("indirect_resource_contributors")
    val indirectResourceContributors: List<JsonObject>? = null,
    @SerialName("rights_controller")
    val rightsController: JsonObject? = null,
    @SerialName("copyright_line")
    val copyrightLine: JsonObject? = null,
    @SerialName("producer_copyright_line")
    val producerCopyrightLine: JsonObject? = null,
    @SerialName("parental_warning_type")
    val parentalWarningType: String? = null,
    @SerialName("is_stream_gated")
    val isStreamGated: Boolean = false,
    @SerialName("access_authorities")
    val accessAuthorities: List<String>? = null,
    @SerialName("stream_conditions")
    val streamConditions: JsonObject? = null,
    @SerialName("is_download_gated")
    val isDownloadGated: Boolean = false,
    @SerialName("download_conditions")
    val downloadConditions: JsonObject? = null,
    @SerialName("cover_original_song_title")
    val coverOriginalSongTitle: String? = null,
    @SerialName("cover_original_artist")
    val coverOriginalArtist: String? = null,
    @SerialName("is_owned_by_user")
    val isOwnedByUser: Boolean = false,
    @SerialName("feedback_requested_at")
    val feedbackRequestedAt: String? = null,
    @SerialName("feedback_requested")
    val feedbackRequested: Boolean = false,
    val collaborators: List<JsonObject> = emptyList(),
    @SerialName("pending_collaborators")
    val pendingCollaborators: List<JsonObject> = emptyList(),
    val stream: JsonObject? = null,
    val download: JsonObject? = null,
    val preview: JsonObject? = null
)
