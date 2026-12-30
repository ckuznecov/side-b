package app.sideb.player.ui.library

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sideb.player.R
import app.sideb.player.data.AppUpdateCheckResult
import app.sideb.player.data.AppUpdateDownloadResult
import app.sideb.player.data.AppUpdateInfo
import app.sideb.player.data.AppUpdateManager
import app.sideb.player.data.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AppUpdateDialogStage {
    IDLE,
    AVAILABLE,
    DOWNLOADING,
    NEEDS_INSTALL_PERMISSION,
    READY_TO_INSTALL,
    ERROR
}

data class AppUpdateUiState(
    val installedVersionName: String = "1.2.0",
    val installedVersionCode: Long = 1L,
    val isChecking: Boolean = false,
    val showDialog: Boolean = false,
    val stage: AppUpdateDialogStage = AppUpdateDialogStage.IDLE,
    val availableUpdate: AppUpdateInfo? = null,
    val downloadProgress: Float = -1f,
    val errorMessage: String? = null
)

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val manager = AppUpdateManager(application)
    private val preferences = PreferencesRepository(application)

    private val installedVersion = manager.getInstalledVersion()

    private val _uiState = MutableStateFlow(
        AppUpdateUiState(
            installedVersionName = installedVersion.versionName,
            installedVersionCode = installedVersion.versionCode
        )
    )
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val _messageEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messageEvents: SharedFlow<String> = _messageEvents.asSharedFlow()

    private var hasTriggeredAutoCheck = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var downloadedApkFile: File? = null
    private var waitingForInstallPermission = false

    init {
        viewModelScope.launch {
            manager.cleanupOldUpdates()
        }
    }

    fun autoCheckIfNeeded() {
        if (hasTriggeredAutoCheck) return
        hasTriggeredAutoCheck = true

        viewModelScope.launch {
            val lastCheckMs = runCatching { preferences.readLastUpdateCheckMs() }.getOrDefault(0L)
            val nowMs = System.currentTimeMillis()
            if (nowMs >= lastCheckMs && nowMs - lastCheckMs < AUTO_CHECK_INTERVAL_MS) {
                return@launch
            }
            runCheck(isManual = false)
        }
    }

    fun onManualCheckClick() {
        val current = _uiState.value
        val existingUpdate = current.availableUpdate
        if (existingUpdate != null &&
            (current.stage == AppUpdateDialogStage.AVAILABLE ||
                current.stage == AppUpdateDialogStage.DOWNLOADING ||
                current.stage == AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION ||
                current.stage == AppUpdateDialogStage.READY_TO_INSTALL)
        ) {
            _uiState.update { it.copy(showDialog = true) }
            return
        }
        runCheck(isManual = true)
    }

    private fun runCheck(isManual: Boolean) {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) {
            return
        }

        checkJob = viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true) }
            try {
                when (val result = manager.checkForUpdate()) {
                    is AppUpdateCheckResult.UpdateAvailable -> {
                        preferences.setLastUpdateCheckMs(System.currentTimeMillis())
                        val info = result.info
                        val skippedCode = runCatching {
                            preferences.readSkippedUpdateVersionCode()
                        }.getOrDefault(0L)

                        val cachedApk = manager.getCachedApkIfValid(info)
                        val initialStage = if (cachedApk != null) {
                            downloadedApkFile = cachedApk
                            if (manager.canRequestPackageInstalls()) {
                                AppUpdateDialogStage.READY_TO_INSTALL
                            } else {
                                AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION
                            }
                        } else {
                            AppUpdateDialogStage.AVAILABLE
                        }

                        val shouldShowDialog = isManual || info.versionCode > skippedCode
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                availableUpdate = info,
                                stage = initialStage,
                                errorMessage = null,
                                downloadProgress = if (cachedApk != null) 1f else -1f,
                                showDialog = shouldShowDialog
                            )
                        }
                    }

                    AppUpdateCheckResult.UpToDate -> {
                        preferences.setLastUpdateCheckMs(System.currentTimeMillis())
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                availableUpdate = null,
                                stage = AppUpdateDialogStage.IDLE,
                                errorMessage = null,
                                showDialog = false
                            )
                        }
                        if (isManual) {
                            _messageEvents.tryEmit(
                                getApplication<Application>().getString(
                                    R.string.update_up_to_date,
                                    installedVersion.versionName
                                )
                            )
                        }
                    }

                    AppUpdateCheckResult.NotPublishedYet -> {
                        preferences.setLastUpdateCheckMs(System.currentTimeMillis())
                        _uiState.update { it.copy(isChecking = false) }
                        if (isManual) {
                            _messageEvents.tryEmit(
                                getApplication<Application>().getString(R.string.update_not_published)
                            )
                        }
                    }

                    is AppUpdateCheckResult.Error -> {
                        _uiState.update { it.copy(isChecking = false) }
                        if (isManual) {
                            _messageEvents.tryEmit(result.message)
                        }
                    }
                }
            } finally {
                checkJob = null
            }
        }
    }

    fun startDownloadAndInstall(context: Context) {
        val info = _uiState.value.availableUpdate ?: return
        if (downloadJob?.isActive == true) return

        val existingApk = downloadedApkFile?.takeIf { it.exists() && it.length() > 0L }
            ?: manager.getCachedApkIfValid(info)
        if (existingApk != null) {
            downloadedApkFile = existingApk
            proceedToInstall(context)
            return
        }

        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    stage = AppUpdateDialogStage.DOWNLOADING,
                    downloadProgress = -1f,
                    errorMessage = null,
                    showDialog = true
                )
            }

            try {
                when (val result = manager.downloadUpdateApk(info) { progress ->
                    _uiState.update { state ->
                        if (state.stage == AppUpdateDialogStage.DOWNLOADING) {
                            state.copy(downloadProgress = progress)
                        } else {
                            state
                        }
                    }
                }) {
                    is AppUpdateDownloadResult.Success -> {
                        downloadedApkFile = result.apkFile
                        proceedToInstall(context)
                    }

                    is AppUpdateDownloadResult.Error -> {
                        _uiState.update {
                            it.copy(
                                stage = AppUpdateDialogStage.ERROR,
                                errorMessage = result.message,
                                showDialog = true
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        stage = AppUpdateDialogStage.AVAILABLE,
                        downloadProgress = -1f
                    )
                }
                throw e
            } finally {
                downloadJob = null
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update {
            it.copy(
                stage = AppUpdateDialogStage.AVAILABLE,
                downloadProgress = -1f,
                errorMessage = null
            )
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        waitingForInstallPermission = true
        val opened = manager.openInstallPermissionSettings(context)
        if (!opened) {
            waitingForInstallPermission = false
            _messageEvents.tryEmit(
                getApplication<Application>().getString(R.string.update_installer_open_error)
            )
        }
    }

    fun onResume(context: Context) {
        if (!waitingForInstallPermission) return
        waitingForInstallPermission = false

        val apk = downloadedApkFile?.takeIf { it.exists() && it.length() > 0L } ?: return
        if (manager.canRequestPackageInstalls()) {
            _uiState.update {
                it.copy(
                    stage = AppUpdateDialogStage.READY_TO_INSTALL,
                    showDialog = true
                )
            }
            launchInstallerOrError(context, apk)
        }
    }

    fun installDownloadedUpdate(context: Context) {
        val info = _uiState.value.availableUpdate ?: return
        val apk = downloadedApkFile?.takeIf { it.exists() && it.length() > 0L }
            ?: manager.getCachedApkIfValid(info)
        if (apk == null) {
            downloadedApkFile = null
            startDownloadAndInstall(context)
            return
        }
        downloadedApkFile = apk
        proceedToInstall(context)
    }

    fun dismissDialog() {
        if (_uiState.value.stage == AppUpdateDialogStage.DOWNLOADING) {
            return
        }
        _uiState.update { it.copy(showDialog = false) }
    }

    fun skipCurrentUpdate() {
        val info = _uiState.value.availableUpdate
        _uiState.update { it.copy(showDialog = false) }
        if (info != null) {
            viewModelScope.launch {
                preferences.setSkippedUpdateVersionCode(info.versionCode)
            }
        }
    }

    private fun proceedToInstall(context: Context) {
        val apk = downloadedApkFile ?: return
        if (manager.canRequestPackageInstalls()) {
            _uiState.update {
                it.copy(
                    stage = AppUpdateDialogStage.READY_TO_INSTALL,
                    downloadProgress = 1f,
                    errorMessage = null,
                    showDialog = true
                )
            }
            launchInstallerOrError(context, apk)
        } else {
            _uiState.update {
                it.copy(
                    stage = AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION,
                    downloadProgress = 1f,
                    errorMessage = null,
                    showDialog = true
                )
            }
        }
    }

    private fun launchInstallerOrError(context: Context, apk: File) {
        val launched = manager.launchApkInstaller(context, apk)
        if (!launched) {
            _uiState.update {
                it.copy(
                    stage = AppUpdateDialogStage.ERROR,
                    errorMessage = getApplication<Application>().getString(R.string.update_installer_open_error),
                    showDialog = true
                )
            }
        }
    }

    override fun onCleared() {
        checkJob?.cancel()
        downloadJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}
