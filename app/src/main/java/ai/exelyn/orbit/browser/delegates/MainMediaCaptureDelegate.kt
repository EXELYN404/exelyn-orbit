package ai.exelyn.orbit.browser.delegates

import android.os.Build
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.R
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.downloads.OrbitDownloadManager
import ai.exelyn.orbit.downloads.DownloadConflictDialogRequest
import ai.exelyn.orbit.downloads.DownloadFileHelper
import ai.exelyn.orbit.downloads.DownloadItem
import ai.exelyn.orbit.downloads.DownloadRequestSubmission
import ai.exelyn.orbit.downloads.DownloadStatus
import ai.exelyn.orbit.downloads.DownloadsActivity
import ai.exelyn.orbit.mediacapture.DetectedMedia
import ai.exelyn.orbit.mediacapture.MediaCaptureDialog
import ai.exelyn.orbit.mediacapture.MediaCaptureEntry
import ai.exelyn.orbit.mediacapture.MediaKind
import ai.exelyn.orbit.mediacapture.MediaScanBridge
import ai.exelyn.orbit.browser.webview.loadJsAsset
import ai.exelyn.orbit.mediacapture.download.HlsSubtitleResolver
import ai.exelyn.orbit.mediacapture.download.StreamContainerFormat
import ai.exelyn.orbit.mediacapture.download.StreamDownloadRequest
import ai.exelyn.orbit.mediacapture.download.StreamOutputNaming
import ai.exelyn.orbit.mediacapture.isMediaCaptureManifestBased
import ai.exelyn.orbit.mediacapture.audioTrackName
import ai.exelyn.orbit.mediacapture.compatibleAudioTracks
import ai.exelyn.orbit.mediacapture.mediaCaptureEntryBytes
import ai.exelyn.orbit.mediacapture.pickSoleSubtitle
import ai.exelyn.orbit.mediacapture.suggestMediaCaptureFilename
import ai.exelyn.orbit.settings.downloads.DownloadSettingsKeys
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.ui.showOrbitSnackbar
import ai.exelyn.orbit.ui.theme.OrbitComposeTheme
import ai.exelyn.orbit.util.formatFileSize
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.webkit.WebSettings
import ai.exelyn.orbit.browser.webview.TabMediaControl
import ai.exelyn.orbit.downloads.resolveDownloadConflict
import ai.exelyn.orbit.lucky.LuckyHandoff
import ai.exelyn.orbit.profiles.WebProfiles
import ai.exelyn.orbit.util.get
import ai.exelyn.orbit.util.copyToClipboard
import ai.exelyn.orbit.mediacapture.MediaCapturePrefs

internal fun MainActivity.mountMediaCaptureDialog() {
    val tabId = tabManager.activeTab?.id ?: return
    val pageUrl = tabManager.activeTab?.webView?.url ?: ""
    val isYouTube = isYouTubeUrl(pageUrl)
    if (isYouTube && openInYtdlnis(pageUrl)) return
    val pageTitle = tabManager.activeTab?.title?.takeIf { it.isNotBlank() } ?: pageUrl
    tabManager.activeTab?.webView?.evaluateJavascript(
        "if(!window.__orbitMediaScan){${loadJsAsset(MediaScanBridge.ASSET)}}${MediaScanBridge.RESCAN_SCRIPT}",
        null
    )

    overlayContent = {
        OrbitComposeTheme {
            MediaCaptureDialog(
                tabId = tabId,
                onDismiss = { overlayContent = null },
                onCopyLink = { text -> copyMediaCaptureLink(text) },
                onPreviewMediaStarted = {
                    tabManager.activeTab?.webView?.evaluateJavascript(TabMediaControl.PAUSE_SCRIPT, null)
                },
                onDownload = { media, audio, allItems, estimatedBytes, containerExtension ->
                    val proceed = { showMediaCaptureDownloadDialog(media, audio, pageUrl, pageTitle, allItems, estimatedBytes, containerExtension) }
                    if (!offerMediaRefreshLinkUpdate(media, audio, pageUrl, proceed)) proceed()
                },
                onDownloadSelected = { entries, allItems ->
                    downloadMediaCaptureSelection(entries, allItems, pageUrl, pageTitle)
                },
                isYouTube = isYouTube,
                onPlayWithLucky = { media, audio ->
                    tabManager.activeTab?.webView?.evaluateJavascript(TabMediaControl.PAUSE_SCRIPT, null)
                    LuckyHandoff.playMedia(this, media, audio, pageTitle)
                },
                onGetYtdlnis = {
                    overlayContent = null
                    handleLinkOpenInNewTab(YTDLNIS_DOWNLOAD_URL)
                }
            )
        }
    }
}

private const val YTDLNIS_PACKAGE = "com.deniscerri.ytdl"

private const val YTDLNIS_DOWNLOAD_URL = "https://github.com/deniscerri/ytdlnis/releases/latest"

private val YOUTUBE_DOMAINS = listOf("youtube.com", "youtu.be", "youtube-nocookie.com")

private fun isYouTubeUrl(url: String): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (uri.scheme?.lowercase() !in setOf("http", "https")) return false
    val host = uri.host?.lowercase() ?: return false
    return YOUTUBE_DOMAINS.any { host == it || host.endsWith(".$it") }
}

private fun MainActivity.openInYtdlnis(url: String): Boolean {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
        setPackage(YTDLNIS_PACKAGE)
    }
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

private fun MainActivity.offerMediaRefreshLinkUpdate(
    media: DetectedMedia,
    audio: DetectedMedia?,
    pageUrl: String,
    onAddNew: () -> Unit
): Boolean {
    val target = refreshLinkTargetFor(media.url, pageUrl) ?: return false
    val existing = OrbitDownloadManager.downloadsFlow.value.firstOrNull { it.id == target.downloadId } ?: return false
    if (existing.isStream != isMediaCaptureManifestBased(media)) return false
    offerRefreshLinkUpdate(
        target,
        onUpdate = {
            if (existing.isStream) {
                OrbitDownloadManager.updateStreamUrls(existing.id, media.url, audio?.takeIf { media.kind != MediaKind.AUDIO }?.url)
            } else {
                OrbitDownloadManager.updateDownloadUrl(
                    existing.id,
                    media.url,
                    mediaCaptureRequestHeader(media, "Referer"),
                    mediaCaptureCookies(media),
                    pageUrl
                )
            }
            overlayContent = null
        },
        onAddNew = onAddNew
    )
    return true
}

private fun MainActivity.copyMediaCaptureLink(text: String) {
    copyToClipboard(getString(R.string.media_capture_link_clip_label), text, getString(R.string.media_capture_link_copied))
}

private fun MainActivity.downloadMediaCaptureSelection(
    entries: List<MediaCaptureEntry>,
    allItems: List<DetectedMedia>,
    pageUrl: String,
    pageTitle: String
) {
    val single = entries.singleOrNull()
    if (single != null) {
        showMediaCaptureDownloadDialog(single.media, single.audio, pageUrl, pageTitle, allItems, single.estimatedBytes, single.containerExtension)
        return
    }
    if (entries.isEmpty()) return
    showMediaCaptureBatchDialog(entries, allItems, pageUrl, pageTitle)
}

private data class MediaCaptureBatch(
    val entries: List<MediaCaptureEntry>,
    val allItems: List<DetectedMedia>,
    val pageUrl: String,
    val pageTitle: String,
    val userAgent: String,
    val convertTsToMp4: Boolean,
    val submission: DownloadRequestSubmission,
    val skipMeteredPrompt: Boolean = false,
    val usedNames: MutableSet<String> = HashSet()
)

private fun MainActivity.showMediaCaptureBatchDialog(
    entries: List<MediaCaptureEntry>,
    allItems: List<DetectedMedia>,
    pageUrl: String,
    pageTitle: String
) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val userAgent = WebSettings.getDefaultUserAgent(this)
    val convertTsToMp4 = prefs[MediaCapturePrefs.CONVERT_TS_TO_MP4]
    val sizes = entries.map { mediaCaptureEntryBytes(it) ?: 0L }
    val totalBytes = sizes.sum()
    val hasManifestJobs = entries.any { isMediaCaptureManifestBased(it.media) }
    val hasFileJobs = entries.any { !isMediaCaptureManifestBased(it.media) }

    mountDownloadRequestDialog(
        url = entries.first().media.url,
        onCopyLink = {},
        initialFilename = "",
        contentLengthBytes = totalBytes.takeIf { it > 0L } ?: -1L,
        fileSizeDisplayOverride = totalBytes.takeIf { it > 0L }
            ?.let { getString(R.string.download_dialog_file_size_estimated, formatFileSize(it)) },
        fetchUrl = null,
        fetchUserAgent = userAgent,
        checkStorage = true,
        showOptions = true,
        showStorageInfo = true,
        showSplitAndMultithreading = hasFileJobs,
        showConcurrentSegments = hasManifestJobs,
        initialConcurrentSegments = prefs[DownloadSettingsKeys.STREAM_CONCURRENT_SEGMENTS],
        initialLocationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE],
        initialCustomUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)?.let { Uri.parse(it) },
        initialRetryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED],
        initialUnmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY],
        initialSplitParts = prefs[DownloadSettingsKeys.SPLIT_PARTS],
        initialMultithreadingParts = prefs[DownloadSettingsKeys.MULTITHREADING_PARTS],
        initialSpeedLimitAmount = prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT],
        initialSpeedLimitUnit = prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT],
        batchCount = entries.size,
        largestFileBytes = sizes.max(),
        onSubmit = { submission, dismissDialog, _ ->
            dismissDialog()
            startMediaCaptureBatch(
                MediaCaptureBatch(
                    entries = entries,
                    allItems = allItems,
                    pageUrl = pageUrl,
                    pageTitle = pageTitle,
                    userAgent = userAgent,
                    convertTsToMp4 = convertTsToMp4,
                    submission = submission
                ),
                hasFileJobs
            )
        }
    )
}

private fun MainActivity.startMediaCaptureBatch(batch: MediaCaptureBatch, hasFileJobs: Boolean) {
    if (hasFileJobs && Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
        !isSystemPermissionGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    ) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.download_storage_permission_title),
            message = getString(R.string.download_storage_permission_message),
            positiveLabel = getString(R.string.action_allow),
            onPositive = {
                requestSystemPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) { granted ->
                    if (granted) resolveMediaCaptureBatchNetwork(batch, hasFileJobs)
                }
            },
            negativeLabel = getString(R.string.action_cancel)
        )
        return
    }
    resolveMediaCaptureBatchNetwork(batch, hasFileJobs)
}

private fun MainActivity.resolveMediaCaptureBatchNetwork(batch: MediaCaptureBatch, hasFileJobs: Boolean) {
    val submission = batch.submission
    if (!submission.startPaused && submission.unmeteredOnly && hasFileJobs && isNetworkMetered()) {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.download_metered_warning_title),
            message = getString(R.string.download_metered_warning_message),
            positiveLabel = getString(R.string.action_yes),
            onPositive = {
                runMediaCaptureBatch(batch.copy(submission = submission.copy(unmeteredOnly = false), skipMeteredPrompt = true), 0)
            },
            negativeLabel = getString(R.string.action_no),
            onNegative = { runMediaCaptureBatch(batch.copy(skipMeteredPrompt = true), 0) },
            neutralLabel = getString(R.string.action_cancel)
        )
        return
    }
    runMediaCaptureBatch(batch, 0)
}

private fun MainActivity.runMediaCaptureBatch(batch: MediaCaptureBatch, index: Int) {
    val entry = batch.entries.getOrNull(index)
    if (entry == null) {
        announceMediaCaptureBatch(batch)
        return
    }
    var advanced = false
    val next = {
        if (!advanced) {
            advanced = true
            window.decorView.post { runMediaCaptureBatch(batch, index + 1) }
        }
    }
    resolveMediaCaptureSubtitle(entry.media, batch.pageUrl) { media ->
        val isAudioPrimary = media.kind == MediaKind.AUDIO
        val pairedAudio = if (isMediaCaptureManifestBased(media) && !isAudioPrimary) entry.audio else null
        val filename = batch.uniqueFilename(
            mediaCaptureTargetFilename(media, pairedAudio, batch.allItems, batch.pageTitle, entry.containerExtension, batch.convertTsToMp4),
            media
        )
        submitMediaCaptureDownload(
            media = media,
            pairedAudio = pairedAudio,
            allItems = batch.allItems,
            pageUrl = batch.pageUrl,
            userAgent = batch.userAgent,
            submission = batch.submission.copy(filename = filename),
            knownLengthBytes = media.sizeBytes?.takeIf { it > 0L },
            estimatedBytes = entry.estimatedBytes,
            convertTsToMp4 = batch.convertTsToMp4,
            silent = true,
            skipMeteredPrompt = batch.skipMeteredPrompt,
            dismiss = next,
            onRename = {
                showMediaCaptureDownloadDialog(
                    media, entry.audio, batch.pageUrl, batch.pageTitle, batch.allItems,
                    entry.estimatedBytes, entry.containerExtension, allowQuick = false, onDone = next
                )
            }
        )
    }
}

private fun MainActivity.announceMediaCaptureBatch(batch: MediaCaptureBatch) {
    val submission = batch.submission
    if (!DownloadFileHelper.isCustomLocationAccessible(this, submission.locationMode, submission.customLocationUri)) return
    val count = batch.entries.size
    if (submission.startPaused) {
        showOrbitSnackbar(
            message = getString(R.string.media_capture_batch_added, count),
            actionLabel = getString(R.string.download_started_view_action),
            onAction = { DownloadsActivity.open(this) }
        )
    } else {
        showOrbitSnackbar(
            message = getString(R.string.media_capture_batch_started, count),
            actionLabel = getString(R.string.download_started_view_action),
            onAction = { DownloadsActivity.open(this) }
        )
    }
}

private fun MediaCaptureBatch.uniqueFilename(filename: String, media: DetectedMedia): String {
    if (usedNames.add(filename.lowercase(Locale.ROOT))) return filename
    val base = media.height?.takeIf { it > 0 }?.let { withFilenameSuffix(filename, "${it}p") } ?: filename
    if (usedNames.add(base.lowercase(Locale.ROOT))) return base
    var counter = 2
    while (true) {
        val candidate = withFilenameSuffix(base, counter.toString())
        if (usedNames.add(candidate.lowercase(Locale.ROOT))) return candidate
        counter++
    }
}

private fun withFilenameSuffix(filename: String, suffix: String): String {
    val dot = filename.lastIndexOf('.')
    return if (dot > 0) "${filename.substring(0, dot)} ($suffix)${filename.substring(dot)}" else "$filename ($suffix)"
}

private fun MainActivity.resolveMediaCaptureSubtitle(
    media: DetectedMedia,
    pageUrl: String,
    onResolved: (DetectedMedia) -> Unit
) {
    if (media.kind == MediaKind.SUBTITLE && !media.isHlsPlaylist && media.cueCount == null) {
        val userAgent = WebSettings.getDefaultUserAgent(this)
        lifecycleScope.launch {
            val isPlaylist = withContext(Dispatchers.IO) {
                HlsSubtitleResolver.sniffPlaylist(media.url, pageUrl, userAgent, media.requestHeaders)
            }
            onResolved(media.copy(isHlsPlaylist = isPlaylist))
        }
        return
    }
    onResolved(media)
}

private fun MainActivity.showMediaCaptureDownloadDialog(
    media: DetectedMedia,
    audio: DetectedMedia?,
    pageUrl: String,
    pageTitle: String,
    allItems: List<DetectedMedia>,
    estimatedBytes: Long?,
    containerExtension: String?,
    allowQuick: Boolean = true,
    onDone: () -> Unit = {}
) {
    resolveMediaCaptureSubtitle(media, pageUrl) { resolved ->
        showMediaCaptureDownloadDialogReady(resolved, audio, pageUrl, pageTitle, allItems, estimatedBytes, containerExtension, allowQuick, onDone)
    }
}

private fun mediaCaptureTargetFilename(
    media: DetectedMedia,
    pairedAudio: DetectedMedia?,
    allItems: List<DetectedMedia>,
    pageTitle: String,
    containerExtension: String?,
    convertTsToMp4: Boolean
): String {
    val realExtension = if (isMediaCaptureManifestBased(media)) {
        StreamOutputNaming.suggestedExtension(
            containerExtension, media.format.equals("DASH", true), pairedAudio != null, media.kind == MediaKind.AUDIO, convertTsToMp4
        )
    } else null
    val baseFilename = suggestMediaCaptureFilename(media, pageTitle, realExtension)
    return if (pairedAudio != null && compatibleAudioTracks(media, allItems).size > 1) {
        val audioSuffix = audioTrackName(pairedAudio)?.replace(Regex("[/\\\\:*?\"<>|]"), "_")?.trim()
        if (audioSuffix.isNullOrBlank()) baseFilename else withFilenameSuffix(baseFilename, audioSuffix)
    } else baseFilename
}

private fun MainActivity.showMediaCaptureDownloadDialogReady(
    media: DetectedMedia,
    audio: DetectedMedia?,
    pageUrl: String,
    pageTitle: String,
    allItems: List<DetectedMedia>,
    estimatedBytes: Long?,
    containerExtension: String?,
    allowQuick: Boolean,
    onDone: () -> Unit
) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val userAgent = WebSettings.getDefaultUserAgent(this)
    val isManifestBased = isMediaCaptureManifestBased(media)
    val isHlsSubtitle = media.kind == MediaKind.SUBTITLE && media.isHlsPlaylist
    val isStreamJob = isManifestBased || isHlsSubtitle
    val isAudioPrimary = media.kind == MediaKind.AUDIO
    val convertTsToMp4 = prefs[MediaCapturePrefs.CONVERT_TS_TO_MP4]
    val pairedAudio = if (isManifestBased && !isAudioPrimary) audio else null
    val filename = mediaCaptureTargetFilename(media, pairedAudio, allItems, pageTitle, containerExtension, convertTsToMp4)
    val knownLengthBytes = media.sizeBytes?.takeIf { it > 0L }
    val fileSizeDisplayOverride = if (isManifestBased && knownLengthBytes == null) {
        estimatedBytes?.takeIf { it > 0L }?.let { getString(R.string.download_dialog_file_size_estimated, formatFileSize(it)) }
    } else null

    mountDownloadRequestDialog(
        allowQuick = allowQuick,
        url = media.url,
        onCopyLink = { copyMediaCaptureLink(media.url) },
        initialFilename = filename,
        contentLengthBytes = knownLengthBytes ?: estimatedBytes ?: -1L,
        fileSizeDisplayOverride = fileSizeDisplayOverride,
        fetchUrl = if (!isStreamJob && knownLengthBytes == null) media.url else null,
        fetchUserAgent = userAgent,
        checkStorage = true,
        showOptions = true,
        showStorageInfo = true,
        showSplitAndMultithreading = !isStreamJob,
        showConcurrentSegments = isManifestBased,
        initialConcurrentSegments = prefs[DownloadSettingsKeys.STREAM_CONCURRENT_SEGMENTS],
        initialLocationMode = prefs[DownloadSettingsKeys.DOWNLOAD_LOCATION_MODE],
        initialCustomUri = prefs.getString(DownloadSettingsKeys.PREF_DOWNLOAD_CUSTOM_URI, null)?.let { Uri.parse(it) },
        initialRetryEnabled = prefs[DownloadSettingsKeys.RETRY_ENABLED],
        initialUnmeteredOnly = prefs[DownloadSettingsKeys.UNMETERED_ONLY],
        initialSplitParts = prefs[DownloadSettingsKeys.SPLIT_PARTS],
        initialMultithreadingParts = prefs[DownloadSettingsKeys.MULTITHREADING_PARTS],
        initialSpeedLimitAmount = prefs[DownloadSettingsKeys.SPEED_LIMIT_AMOUNT],
        initialSpeedLimitUnit = prefs[DownloadSettingsKeys.SPEED_LIMIT_UNIT],
        onSubmit = { submission, dismissDialog, onRename ->
            var finished = false
            val dismiss = {
                dismissDialog()
                if (!finished) {
                    finished = true
                    onDone()
                }
            }
            submitMediaCaptureDownload(
                media = media,
                pairedAudio = pairedAudio,
                allItems = allItems,
                pageUrl = pageUrl,
                userAgent = userAgent,
                submission = submission,
                knownLengthBytes = knownLengthBytes,
                estimatedBytes = estimatedBytes,
                convertTsToMp4 = convertTsToMp4,
                silent = false,
                skipMeteredPrompt = false,
                dismiss = dismiss,
                onRename = onRename
            )
        }
    )
}

private fun MainActivity.submitMediaCaptureDownload(
    media: DetectedMedia,
    pairedAudio: DetectedMedia?,
    allItems: List<DetectedMedia>,
    pageUrl: String,
    userAgent: String,
    submission: DownloadRequestSubmission,
    knownLengthBytes: Long?,
    estimatedBytes: Long?,
    convertTsToMp4: Boolean,
    silent: Boolean,
    skipMeteredPrompt: Boolean,
    dismiss: () -> Unit,
    onRename: () -> Unit
) {
    val isHlsSubtitle = media.kind == MediaKind.SUBTITLE && media.isHlsPlaylist
    val isStreamJob = isMediaCaptureManifestBased(media) || isHlsSubtitle

    fun proceed() {
        if (isStreamJob) {
            if (!silent && DownloadFileHelper.isCustomLocationAccessible(this, submission.locationMode, submission.customLocationUri)) {
                if (submission.startPaused) {
                    showDownloadAddedSnackbar(submission.filename)
                } else {
                    showOrbitSnackbar(
                        message = getString(R.string.toast_downloading, submission.filename),
                        actionLabel = getString(R.string.download_started_view_action),
                        onAction = { DownloadsActivity.open(this) }
                    )
                }
            }
            dismiss()
            if (isHlsSubtitle) {
                enqueueMediaCaptureHlsSubtitle(media, pageUrl, userAgent, submission)
            } else {
                enqueueMediaCaptureStream(media, pairedAudio, allItems, pageUrl, userAgent, submission, knownLengthBytes ?: estimatedBytes ?: 0L, convertTsToMp4)
            }
        } else {
            initiateDownload(
                media.url, submission.filename,
                mediaCaptureRequestHeader(media, "User-Agent") ?: userAgent,
                mediaCaptureRequestHeader(media, "Referer") ?: pageUrl,
                mediaCaptureCookies(media),
                submission.retryEnabled, submission.unmeteredOnly, submission.splitParts, submission.multithreadingParts, submission.speedLimitBytesPerSec,
                submission.locationMode, submission.customLocationUri, submission.categorizeEnabled, submission.scheduledStartAtMillis,
                onDismiss = dismiss,
                onRename = onRename,
                onStarted = {
                    if (!silent) {
                        if (submission.startPaused) showDownloadAddedSnackbar(submission.filename)
                        else showDownloadStartedSnackbar(submission.filename, submission.locationMode, submission.customLocationUri)
                    }
                },
                pageUrl = pageUrl,
                startPaused = submission.startPaused,
                skipMeteredPrompt = skipMeteredPrompt
            )
        }
    }

    val existing = findExistingMediaCaptureDownload(media, pairedAudio)
    if (existing != null) {
        val isPending = existing.status in DownloadStatus.NOT_FINISHED
        uiState.conflictDialogRequest = resolveDownloadConflict(this, !isPending, DownloadConflictDialogRequest(
            onAddDuplicate = { proceed() },
            onOverride = {
                OrbitDownloadManager.remove(this, existing.id, deleteFile = true)
                proceed()
            },
            onRename = onRename,
            onUpdateLink = if (isPending) {
                {
                    if (existing.isStream) OrbitDownloadManager.updateStreamUrls(existing.id, media.url, pairedAudio?.url)
                    else OrbitDownloadManager.updateDownloadUrl(existing.id, media.url, pageUrl = pageUrl)
                    dismiss()
                    showOrbitSnackbar(message = getString(R.string.media_capture_duplicate_link_updated))
                }
            } else null
        ))
    } else {
        proceed()
    }
}

private fun MainActivity.findExistingMediaCaptureDownload(media: DetectedMedia, audio: DetectedMedia?): DownloadItem? =
    OrbitDownloadManager.downloadsFlow.value.firstOrNull { item ->
        if (item.status == DownloadStatus.FAILED) return@firstOrNull false
        if (!item.isStream) return@firstOrNull item.url == media.url
        val primaryRepresentation = if (media.kind == MediaKind.AUDIO) item.streamVideoRepresentationId ?: item.streamAudioRepresentationId else item.streamVideoRepresentationId
        item.streamVideoUrl == media.url &&
            primaryRepresentation == media.representationId &&
            item.streamAudioUrl == audio?.url &&
            (audio == null || item.streamAudioRepresentationId == audio.representationId)
    }

private fun MainActivity.enqueueMediaCaptureStream(
    media: DetectedMedia,
    pairedAudio: DetectedMedia?,
    allItems: List<DetectedMedia>,
    pageUrl: String,
    userAgent: String,
    submission: DownloadRequestSubmission,
    estimatedTotalBytes: Long,
    convertTsToMp4: Boolean
) {
    val isDash = media.format.equals("DASH", true)
    val isAudioPrimary = media.kind == MediaKind.AUDIO
    val audio = if (!isAudioPrimary) pairedAudio else null
    val subtitle = pickSoleSubtitle(media, allItems)
    val headers = media.requestHeaders.ifEmpty { audio?.requestHeaders ?: emptyMap() }

    val request = StreamDownloadRequest(
        format = if (isDash) StreamContainerFormat.DASH else StreamContainerFormat.HLS,
        videoUrl = if (!isAudioPrimary) media.url else null,
        audioUrl = audio?.url ?: (if (isAudioPrimary) media.url else null),
        subtitleUrl = subtitle?.url,
        pageUrl = pageUrl,
        referer = pageUrl,
        cookies = "",
        userAgent = userAgent,
        filename = submission.filename,
        headers = headers,
        estimatedTotalBytes = estimatedTotalBytes,
        speedLimitBytesPerSec = submission.speedLimitBytesPerSec,
        concurrentSegments = submission.concurrentSegments,
        isLive = media.isLive,
        convertTsToMp4 = convertTsToMp4
    )
    OrbitDownloadManager.enqueueStream(
        context = this,
        request = request,
        videoWidth = if (!isAudioPrimary) media.width else null,
        videoHeight = if (!isAudioPrimary) media.height else null,
        videoBandwidth = media.bandwidthBitsPerSec,
        audioBandwidth = audio?.bandwidthBitsPerSec ?: (if (isAudioPrimary) media.bandwidthBitsPerSec else null),
        primaryIsAudio = isAudioPrimary,
        locationMode = submission.locationMode,
        customLocationUri = submission.customLocationUri,
        categorizeEnabled = submission.categorizeEnabled,
        videoRepresentationId = media.representationId,
        audioRepresentationId = audio?.representationId ?: (if (isAudioPrimary) media.representationId else null),
        audioLanguage = (audio ?: media.takeIf { isAudioPrimary })?.language,
        audioLabel = audio?.let { audioTrackName(it) },
        retryEnabled = submission.retryEnabled,
        unmeteredOnly = submission.unmeteredOnly,
        scheduledStartAtMillis = submission.scheduledStartAtMillis,
        startPaused = submission.startPaused
    )
}

private fun MainActivity.enqueueMediaCaptureHlsSubtitle(
    media: DetectedMedia,
    pageUrl: String,
    userAgent: String,
    submission: DownloadRequestSubmission
) {
    val request = StreamDownloadRequest(
        format = StreamContainerFormat.HLS,
        videoUrl = media.url,
        audioUrl = null,
        subtitleUrl = null,
        pageUrl = pageUrl,
        referer = pageUrl,
        cookies = "",
        userAgent = userAgent,
        filename = submission.filename,
        headers = media.requestHeaders,
        speedLimitBytesPerSec = submission.speedLimitBytesPerSec,
        concurrentSegments = submission.concurrentSegments,
        subtitleOnly = true
    )
    OrbitDownloadManager.enqueueStream(
        context = this,
        request = request,
        videoWidth = null,
        videoHeight = null,
        videoBandwidth = null,
        audioBandwidth = null,
        locationMode = submission.locationMode,
        customLocationUri = submission.customLocationUri,
        categorizeEnabled = submission.categorizeEnabled,
        retryEnabled = submission.retryEnabled,
        unmeteredOnly = submission.unmeteredOnly,
        scheduledStartAtMillis = submission.scheduledStartAtMillis,
        startPaused = submission.startPaused
    )
}

private fun mediaCaptureRequestHeader(media: DetectedMedia, name: String): String? =
    media.requestHeaders.entries
        .firstOrNull { it.key.equals(name, ignoreCase = true) }
        ?.value
        ?.takeIf { it.isNotBlank() }

private fun mediaCaptureCookies(media: DetectedMedia): String =
    WebProfiles.cookieForHeaders(media.requestHeaders, media.url)
