package com.mylauncher.ui.preferences.about

import java.io.File

/**
 * Sealed interface representing the state of the update checker.
 *
 * This interface defines the different states the update checker can be in,
 * from hidden to downloaded, including intermediate states like checking and downloading.
 */
sealed interface UpdateState {
    /** The update checker is hidden, typically because it's not a nightly build or update checking is disabled. */
    data object Hidden : UpdateState

    /** The update checker is currently checking for updates. */
    data object Checking : UpdateState

    /** The application is up to date, no new updates available. */
    data object UpToDate : UpdateState

    /**
     * A new update is available. Contains the name and URL of the update.
     * @param name The name of the available update (used in `Available` state).
     * @param url The URL to download the update from (used in `Available` state).
     */
    data class Available(val name: String, val url: String, val changelogState: ChangelogState?) : UpdateState

    /**
     * An update is currently being downloaded. Contains the download progress.
     * @param progress The progress of the download, as a float between 0.0 and 1.0 (used in `Downloading` state).
     */
    data class Downloading(val progress: Float) : UpdateState

    /**
     * An update has been successfully downloaded. Contains the downloaded file.
     * @param file The [File] object representing the downloaded update package (used in `Downloaded` state).
     */
    data class Downloaded(val file: File) : UpdateState

    /** An update download has failed. */
    data object Failed : UpdateState
}

data class ChangelogState(
    val commits: List<GitHubCommit> = emptyList(),
    val currentBuildNumber: Int = 0,
    val latestBuildNumber: Int = 0,
)
