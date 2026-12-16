package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.model.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch

/**
 * Once per app start, syncs the catalog and prepares the starter pack sounds that are not on
 * the device yet (a fresh install, or sounds an update brought). A failed run is tried again on the
 * next [install]; one that succeeded is not repeated. [scope] outlives any screen.
 */
class StarterPackInstaller(
    private val soundRepository: SoundRepository,
    private val appSetupRepository: AppSetupRepository,
    private val scope: CoroutineScope,
) {
    private val job = MutableStateFlow<Job?>(null)

    /** Whether the latest finished run prepared everything. */
    var succeeded: Boolean = false
        private set

    /** Starts a run unless one is active or already succeeded; returns the run to wait for. */
    fun install(): Job {
        while (true) {
            val current = job.value
            if (current != null && (!current.isCompleted || succeeded)) return current
            val fresh = scope.launch(start = CoroutineStart.LAZY) {
                succeeded = false
                succeeded = soundRepository.downloadStarterPack().last() == DownloadStatus.Completed
                if (succeeded) appSetupRepository.setStarterPackInstalled(true)
            }
            if (job.compareAndSet(current, fresh)) {
                fresh.start()
                return fresh
            }
            fresh.cancel()
        }
    }
}
