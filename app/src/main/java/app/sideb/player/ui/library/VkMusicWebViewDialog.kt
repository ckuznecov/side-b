package app.sideb.player.ui.library

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.sideb.player.R
import app.sideb.player.data.ImportedTrackEntry
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VkMusicWebViewDialog(
    initialInput: String,
    onTracksCollected: (playlistTitle: String, tracks: List<ImportedTrackEntry>) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val hasExplicitInput = remember(initialInput) { initialInput.trim().isNotEmpty() }
    val initialLoggedIn = remember { hasVkSessionCookie() }
    val initialRootDomain = remember { detectVkCookieRootDomain() }
    val initialUrl = remember(initialInput, initialLoggedIn, initialRootDomain) {
        if (hasExplicitInput) {
            normalizeVkMobileUrl(initialInput, rootDomain = initialRootDomain)
        } else if (initialLoggedIn) {
            "https://m.$initialRootDomain/audio?section=all"
        } else {
            // Без авторизации открываем сразу форму входа, чтобы не попадать на гостевую витрину с 18 треками
            "https://m.$initialRootDomain/login"
        }
    }

    var activeVkRootDomain by remember { mutableStateOf(initialRootDomain) }
    var isLoggedIn by remember { mutableStateOf(initialLoggedIn) }
    var detectedUid by remember { mutableStateOf<String?>(null) }
    var pendingPostLoginRedirect by remember { mutableStateOf(!initialLoggedIn) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var currentHost by remember { mutableStateOf("m.$initialRootDomain") }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var currentPageTitle by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }

    var collectedCount by remember { mutableIntStateOf(0) }
    var isCollecting by remember { mutableStateOf(false) }
    var collectionFinished by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val isAuthPage = remember(currentUrl) { isVkAuthUrl(currentUrl) }

    fun navigateToVkUrl(targetUrl: String, resetList: Boolean = true) {
        isCollecting = false
        collectionFinished = false
        statusNotice = null
        if (resetList) {
            collectedCount = 0
            if (!isVkAuthUrl(currentUrl)) {
                webViewRef?.evaluateJavascript(VK_RESET_COLLECTED_JS, null)
            }
        }
        webViewRef?.loadUrl(targetUrl)
    }

    fun openMyAudioSection(section: String) {
        val wv = webViewRef ?: return
        val domain = activeVkRootDomain
        val loggedInNow = isLoggedIn || hasVkSessionCookie()
        isLoggedIn = loggedInNow

        if (!loggedInNow) {
            pendingPostLoginRedirect = true
            navigateToVkUrl("https://m.$domain/login", resetList = true)
            return
        }

        val loadForUid: (String?) -> Unit = { uid ->
            val target = when {
                section == "playlists" && !uid.isNullOrBlank() -> "https://m.$domain/audios$uid?section=playlists"
                section == "playlists" -> "https://m.$domain/audio?section=playlists"
                !uid.isNullOrBlank() -> "https://m.$domain/audios$uid?section=all"
                else -> "https://m.$domain/audio?section=all"
            }
            navigateToVkUrl(target, resetList = true)
        }

        val knownUid = detectedUid
        if (!knownUid.isNullOrBlank()) {
            loadForUid(knownUid)
            return
        }

        if (isVkAuthUrl(currentUrl)) {
            loadForUid(null)
            return
        }

        wv.evaluateJavascript(VK_DETECT_LOGGED_IN_UID_JS) { raw ->
            val found = decodeJsEvalString(raw)?.takeIf { it.all(Char::isDigit) && it != "0" }
            if (found != null) {
                detectedUid = found
            }
            loadForUid(found)
        }
    }

    LaunchedEffect(webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        while (isActive) {
            delay(700L)
            val cookieLoggedIn = hasVkSessionCookie()
            if (cookieLoggedIn && !isLoggedIn) {
                isLoggedIn = true
            }
            if (isVkAuthUrl(currentUrl)) continue
            wv.evaluateJavascript(VK_POLL_STATE_JS) { raw ->
                val stateJson = decodeJsEvalJsonObject(raw) ?: return@evaluateJavascript
                val count = stateJson.optInt("count", 0)
                val scrolling = stateJson.optBoolean("scrolling", false)
                val done = stateJson.optBoolean("done", false)
                val title = stateJson.optString("pageTitle").trim()
                val uid = stateJson.optString("uid").trim()

                if (uid.isNotEmpty() && uid != "0" && uid.all(Char::isDigit)) {
                    detectedUid = uid
                    isLoggedIn = true
                }
                collectedCount = count
                if (isCollecting && !scrolling && done) {
                    isCollecting = false
                    collectionFinished = true
                }
                if (title.isNotEmpty()) {
                    currentPageTitle = title
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching { wv.evaluateJavascript(VK_STOP_SCROLL_JS, null) }
                runCatching { wv.stopLoading() }
                runCatching { wv.webChromeClient = null }
                runCatching { wv.destroy() }
            }
            webViewRef = null
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onDismiss()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(SideBColors.Background)
            .imePadding(),
        color = SideBColors.Background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Шапка встроенного мобильного браузера VK
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SideBColors.SurfaceCard)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) {
                            wv.goBack()
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (canGoBack) SideBIcons.ArrowBack else SideBIcons.Close,
                        contentDescription = null,
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vk_import_browser_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusNotice ?: currentHost,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (statusNotice != null) SideBColors.Accent else SideBColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        statusNotice = null
                        isCollecting = false
                        collectionFinished = false
                        webViewRef?.reload()
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Refresh,
                        contentDescription = stringResource(R.string.online_action_retry),
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        isCollecting = false
                        collectionFinished = false
                        collectedCount = 0
                        detectedUid = null
                        isLoggedIn = false
                        pendingPostLoginRedirect = true
                        clearVkSessionAndReload(webViewRef, "https://m.vk.com/login")
                        statusNotice = "Сессия VK очищена"
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.DeleteOutline,
                        contentDescription = stringResource(R.string.vk_import_clear_session),
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Быстрая навигация (только мобильная версия VK)
            if (!isImeVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SideBColors.SurfaceCard)
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isLoggedIn) {
                        VkQuickNavChip(
                            label = stringResource(R.string.vk_import_nav_login),
                            accent = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pendingPostLoginRedirect = true
                                navigateToVkUrl("https://m.$activeVkRootDomain/login", resetList = true)
                            }
                        )
                    }

                    VkQuickNavChip(
                        label = stringResource(R.string.vk_import_nav_my_music),
                        accent = isLoggedIn,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openMyAudioSection("all")
                        }
                    )

                    VkQuickNavChip(
                        label = stringResource(R.string.vk_import_nav_playlists),
                        accent = false,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openMyAudioSection("playlists")
                        }
                    )
                }
            }

            if (pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    color = SideBColors.Accent,
                    trackColor = SideBColors.Outline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            } else {
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = SideBColors.Outline.copy(alpha = 0.7f)
                )
            }

            // Мобильный WebView VK (родной User-Agent Android WebView, без ПК-версии)
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(0xFF19191A.toInt())
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowContentAccess = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.mediaPlaybackRequiresUserGesture = true
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = true

                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()

                                if (scheme in EXTERNAL_APP_SCHEMES) {
                                    if (!isVkAuthUrl(currentUrl)) {
                                        statusNotice = "Переход в приложение VK заблокирован"
                                    }
                                    return true
                                }
                                if (scheme != "http" && scheme != "https") {
                                    return false
                                }

                                val isMainFrame = request.isForMainFrame
                                val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
                                if (isMainFrame && isBlockedAppRedirectHost(host)) {
                                    statusNotice = "Переход в магазин приложений заблокирован"
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                statusNotice = null
                                canGoBack = view?.canGoBack() == true
                                val safeUrl = url.orEmpty()
                                currentUrl = safeUrl
                                val host = runCatching { Uri.parse(safeUrl).host.orEmpty() }.getOrDefault("")
                                if (host.isNotBlank()) {
                                    currentHost = host
                                    activeVkRootDomain = resolveVkRootDomain(host, activeVkRootDomain)
                                }
                                if (!isVkAuthUrl(safeUrl)) {
                                    view?.evaluateJavascript(VK_COLLECTOR_BOOTSTRAP_JS, null)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                runCatching { CookieManager.getInstance().flush() }
                                canGoBack = view?.canGoBack() == true
                                val safeUrl = url.orEmpty()
                                currentUrl = safeUrl
                                val host = runCatching { Uri.parse(safeUrl).host.orEmpty() }.getOrDefault("")
                                if (host.isNotBlank()) {
                                    currentHost = host
                                    activeVkRootDomain = resolveVkRootDomain(host, activeVkRootDomain)
                                }

                                val cookieAuth = hasVkSessionCookie()
                                if (cookieAuth) {
                                    isLoggedIn = true
                                }

                                if (isVkAuthUrl(safeUrl)) {
                                    return
                                }

                                view?.evaluateJavascript(VK_COLLECTOR_BOOTSTRAP_JS, null)
                                view?.evaluateJavascript(VK_SCAN_ONCE_JS, null)

                                // Сразу после успешного входа (когда VK перекинул на ленту /feed или главную /)
                                // автоматически открываем раздел «Моя музыка» в мобильной версии.
                                if (pendingPostLoginRedirect && cookieAuth && view != null) {
                                    val pathLower = runCatching { Uri.parse(safeUrl).path.orEmpty() }
                                        .getOrDefault("")
                                        .lowercase(Locale.ROOT)
                                        .trimEnd('/')
                                    val isAlreadyAudio = pathLower.startsWith("/audio") || pathLower.startsWith("/music")
                                    if (!isAlreadyAudio) {
                                        pendingPostLoginRedirect = false
                                        val domain = resolveVkRootDomain(host, activeVkRootDomain)
                                        view.evaluateJavascript(VK_DETECT_LOGGED_IN_UID_JS) { raw ->
                                            val uid = decodeJsEvalString(raw)
                                                ?.takeIf { it.all(Char::isDigit) && it != "0" }
                                            if (uid != null) {
                                                detectedUid = uid
                                            }
                                            val target = if (hasExplicitInput) {
                                                normalizeVkMobileUrl(initialInput, rootDomain = domain)
                                            } else if (uid != null) {
                                                "https://m.$domain/audios$uid?section=all"
                                            } else {
                                                "https://m.$domain/audio?section=all"
                                            }
                                            collectedCount = 0
                                            view.loadUrl(target)
                                        }
                                    }
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    statusNotice = "Ошибка загрузки — нажми Обновить"
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val clean = title.orEmpty().trim()
                                if (clean.isNotEmpty()) {
                                    currentPageTitle = clean
                                }
                            }
                        }

                        webViewRef = this
                        loadUrl(initialUrl)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // Нижнюю панель скрываем при открытой клавиатуре, чтобы не сжимать форму входа VK
            if (!isImeVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SideBColors.SurfaceCard)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = SideBColors.Outline.copy(alpha = 0.8f)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isCollecting || isExporting) {
                                CircularProgressIndicator(
                                    color = SideBColors.Accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (collectedCount > 0 && (isLoggedIn || hasExplicitInput)) {
                                                SideBColors.Accent
                                            } else {
                                                SideBColors.TextMuted
                                            }
                                        )
                                )
                            }

                            val tracksLabel = pluralStringResource(
                                R.plurals.tracks_count,
                                collectedCount,
                                collectedCount
                            )
                            val showGuestWarning = !isLoggedIn && !hasExplicitInput && !isAuthPage
                            val statusText = when {
                                isExporting -> stringResource(R.string.vk_import_preparing)
                                isAuthPage -> stringResource(R.string.vk_import_auth_guide)
                                showGuestWarning -> stringResource(R.string.vk_import_need_login_guide)
                                isCollecting -> stringResource(R.string.vk_import_collecting_count, tracksLabel)
                                collectionFinished && collectedCount > 0 -> {
                                    stringResource(R.string.vk_import_collected_ready, tracksLabel)
                                }
                                collectedCount > 0 -> {
                                    stringResource(R.string.vk_import_detected_count, tracksLabel)
                                }
                                else -> stringResource(R.string.vk_import_browser_guide)
                            }

                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (collectedCount > 0 || isCollecting) {
                                    SideBColors.TextPrimary
                                } else {
                                    SideBColors.TextSecondary
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!isLoggedIn && !hasExplicitInput && !isAuthPage) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pendingPostLoginRedirect = true
                                    navigateToVkUrl("https://m.$activeVkRootDomain/login", resetList = true)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SideBColors.Accent,
                                    contentColor = SideBColors.OnAccent
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.vk_import_action_login),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        } else if (!isAuthPage) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCollecting) {
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isCollecting = false
                                            webViewRef?.evaluateJavascript(VK_STOP_SCROLL_JS, null)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp),
                                        shape = CircleShape,
                                        border = BorderStroke(0.75.dp, SideBColors.Outline)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.vk_import_action_pause),
                                            color = SideBColors.TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    val startLabel = if (collectedCount > 0) {
                                        stringResource(R.string.vk_import_action_collect_more)
                                    } else {
                                        stringResource(R.string.vk_import_action_collect)
                                    }
                                    val usePrimaryStyle = collectedCount == 0
                                    if (usePrimaryStyle) {
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                statusNotice = null
                                                collectionFinished = false
                                                isCollecting = true
                                                webViewRef?.evaluateJavascript(VK_COLLECTOR_BOOTSTRAP_JS, null)
                                                webViewRef?.evaluateJavascript(VK_START_SCROLL_JS, null)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp),
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SideBColors.Accent,
                                                contentColor = SideBColors.OnAccent
                                            )
                                        ) {
                                            Text(
                                                text = startLabel,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                statusNotice = null
                                                collectionFinished = false
                                                isCollecting = true
                                                webViewRef?.evaluateJavascript(VK_COLLECTOR_BOOTSTRAP_JS, null)
                                                webViewRef?.evaluateJavascript(VK_START_SCROLL_JS, null)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp),
                                            shape = CircleShape,
                                            border = BorderStroke(0.75.dp, SideBColors.Outline)
                                        ) {
                                            Text(
                                                text = startLabel,
                                                color = SideBColors.TextPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                if (collectedCount > 0) {
                                    Button(
                                        onClick = {
                                            if (isExporting) return@Button
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isCollecting = false
                                            isExporting = true
                                            val wv = webViewRef
                                            if (wv == null) {
                                                isExporting = false
                                                return@Button
                                            }
                                            wv.evaluateJavascript(VK_STOP_SCROLL_JS, null)
                                            wv.evaluateJavascript(VK_EXPORT_TRACKS_JS) { raw ->
                                                val exported = parseExportedVkPayload(
                                                    rawEval = raw,
                                                    fallbackTitle = currentPageTitle
                                                )
                                                isExporting = false
                                                if (exported.second.isNotEmpty()) {
                                                    onTracksCollected(exported.first, exported.second)
                                                } else {
                                                    statusNotice = "Не удалось прочитать список треков"
                                                }
                                            }
                                        },
                                        enabled = !isExporting,
                                        modifier = Modifier
                                            .weight(1.15f)
                                            .height(46.dp),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SideBColors.Accent,
                                            contentColor = SideBColors.OnAccent
                                        )
                                    ) {
                                        Text(
                                            text = stringResource(R.string.vk_import_action_transfer, collectedCount),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VkQuickNavChip(
    label: String,
    accent: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (accent) SideBColors.AccentDim else SideBColors.Background)
            .border(
                0.75.dp,
                if (accent) SideBColors.Accent.copy(alpha = 0.45f) else SideBColors.Outline,
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Medium,
            color = if (accent) SideBColors.Accent else SideBColors.TextSecondary,
            maxLines = 1
        )
    }
}

private fun hasVkSessionCookie(): Boolean {
    return runCatching {
        val cm = CookieManager.getInstance()
        val urls = listOf(
            "https://m.vk.com",
            "https://vk.com",
            "https://m.vk.ru",
            "https://vk.ru"
        )
        urls.any { url ->
            val ck = cm.getCookie(url).orEmpty()
            hasAuthCookieValue(ck, "remixsid") || hasAuthCookieValue(ck, "remixnsid")
        }
    }.getOrDefault(false)
}

private fun detectVkCookieRootDomain(): String {
    return runCatching {
        val cm = CookieManager.getInstance()
        val ruCk = cm.getCookie("https://m.vk.ru").orEmpty() + ";" + cm.getCookie("https://vk.ru").orEmpty()
        if (hasAuthCookieValue(ruCk, "remixsid") || hasAuthCookieValue(ruCk, "remixnsid")) {
            "vk.ru"
        } else {
            "vk.com"
        }
    }.getOrDefault("vk.com")
}

private fun hasAuthCookieValue(cookieHeader: String, name: String): Boolean {
    if (cookieHeader.isBlank()) return false
    val parts = cookieHeader.split(';')
    for (part in parts) {
        val trimmed = part.trim()
        if (trimmed.startsWith("$name=", ignoreCase = true)) {
            val value = trimmed.substringAfter('=').trim()
            if (value.isNotEmpty() && !value.equals("DELETED", ignoreCase = true)) {
                return true
            }
        }
    }
    return false
}

private fun clearVkSessionAndReload(webView: WebView?, targetUrl: String) {
    runCatching {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }
    runCatching {
        WebStorage.getInstance().deleteAllData()
    }
    webView?.let { wv ->
        runCatching { wv.clearCache(true) }
        runCatching { wv.clearHistory() }
        wv.loadUrl(targetUrl)
    }
}

private fun isVkDomain(host: String): Boolean {
    val h = host.lowercase(Locale.ROOT)
    return h == "vk.com" || h.endsWith(".vk.com") || h == "vk.ru" || h.endsWith(".vk.ru")
}

private fun resolveVkRootDomain(host: String, fallback: String): String {
    val h = host.lowercase(Locale.ROOT)
    return when {
        h == "vk.ru" || h.endsWith(".vk.ru") -> "vk.ru"
        h == "vk.com" || h.endsWith(".vk.com") -> "vk.com"
        else -> fallback
    }
}

private fun isVkAuthUrl(url: String): Boolean {
    if (url.isBlank()) return false
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
    if (host.startsWith("id.") || host.startsWith("login.") || host.startsWith("oauth.")) {
        return true
    }
    val path = uri.path.orEmpty().lowercase(Locale.ROOT)
    return path.startsWith("/login") || path.startsWith("/auth") || path.startsWith("/restore")
}

private fun isBlockedAppRedirectHost(host: String): Boolean {
    val h = host.lowercase(Locale.ROOT)
    return h.contains("play.google.com") ||
        h.contains("rustore.ru") ||
        h.contains("appgallery.huawei.com") ||
        h.contains("apps.apple.com") ||
        h.contains("redirect.appmetrica") ||
        h.contains("trk.mail.ru")
}

internal fun normalizeVkMobileUrl(
    rawInput: String,
    rootDomain: String = "vk.com"
): String {
    val defaultUrl = "https://m.$rootDomain/audio?section=all"
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return defaultUrl

    val extracted = VK_URL_REGEX.find(trimmed)?.value?.trimEnd('.', ',', ')', ']', ';')
        ?: if (trimmed.contains("vk.com", ignoreCase = true) || trimmed.contains("vk.ru", ignoreCase = true)) {
            val token = trimmed.substringBefore(' ').trim()
            if (token.startsWith("http://", ignoreCase = true) || token.startsWith("https://", ignoreCase = true)) {
                token
            } else {
                "https://$token"
            }
        } else {
            return defaultUrl
        }

    val uri = runCatching { Uri.parse(extracted) }.getOrNull() ?: return defaultUrl
    val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
    if (!isVkDomain(host)) return defaultUrl

    val resolvedRoot = resolveVkRootDomain(host, rootDomain)
    val targetHost = when {
        host.startsWith("id.") || host.startsWith("login.") || host.startsWith("oauth.") -> host
        else -> "m.$resolvedRoot"
    }

    return uri.buildUpon()
        .scheme("https")
        .authority(targetHost)
        .build()
        .toString()
}

private fun decodeJsEvalString(rawEval: String?): String? {
    if (rawEval.isNullOrBlank() || rawEval == "null") return null
    return runCatching {
        JSONArray("[$rawEval]").getString(0).trim()
    }.getOrNull()
}

private fun decodeJsEvalJsonObject(rawEval: String?): JSONObject? {
    val decoded = decodeJsEvalString(rawEval) ?: return null
    if (decoded.isBlank() || decoded == "null") return null
    return runCatching { JSONObject(decoded) }.getOrNull()
}

private fun parseExportedVkPayload(
    rawEval: String?,
    fallbackTitle: String
): Pair<String, List<ImportedTrackEntry>> {
    val obj = decodeJsEvalJsonObject(rawEval) ?: return ("VK Музыка" to emptyList())
    val rawTitle = obj.optString("pageTitle").trim()
        .ifEmpty { fallbackTitle.trim() }
        .replace(Regex("\\s*[|·—-]\\s*(ВКонтакте|VK).*$", RegexOption.IGNORE_CASE), "")
        .trim()
        .ifEmpty { "VK Музыка" }

    val arr = obj.optJSONArray("tracks") ?: return (rawTitle to emptyList())
    val result = ArrayList<ImportedTrackEntry>(arr.length())
    val seenIds = HashSet<String>(arr.length())

    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val title = item.optString("title").trim()
        val artist = item.optString("artist").trim().ifEmpty { "Неизвестный исполнитель" }
        if (title.isEmpty()) continue
        val id = item.optString("id").trim().ifEmpty { "vk_${artist.hashCode()}_${title.hashCode()}_$i" }
        if (!seenIds.add(id)) continue
        val durationSec = item.optLong("durationSec", 0L).coerceAtLeast(0L)
        val rawCover = item.optString("coverUrl").trim()
        val coverUrl = rawCover.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
        result.add(
            ImportedTrackEntry(
                id = id,
                title = title,
                artist = artist,
                durationSec = durationSec,
                coverUrl = coverUrl
            )
        )
    }

    return rawTitle to result
}

private val EXTERNAL_APP_SCHEMES = setOf("vk", "vkid", "vkontakte", "intent", "market", "tel", "mailto")
private val VK_URL_REGEX = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)

private const val VK_DETECT_LOGGED_IN_UID_JS = """
(function() {
  try {
    if (window.vk && Number(window.vk.id) > 0) return String(window.vk.id);
    var p = (window.location.pathname || '').split('?')[0].split('#')[0];
    while (p.length > 1 && p.charAt(p.length - 1) === '/') { p = p.slice(0, -1); }
    if (p.indexOf('/audios') === 0) {
      var tail = p.slice(7);
      if (tail.length >= 3 && tail.length <= 12 && tail.replace(/[0-9]/g, '') === '' && tail !== '0') return tail;
    }
    var ck = document.cookie || '';
    var mCk = ck.match(/(?:^|;\s*)remixuid=(\d{3,12})/);
    if (mCk && mCk[1] && mCk[1] !== '0') return mCk[1];
  } catch (e) {}
  return '';
})();
"""

private const val VK_POLL_STATE_JS =
    "(function(){return window.__sidebVk ? window.__sidebVk.readState() : '{\"count\":0,\"scrolling\":false,\"done\":false,\"pageTitle\":\"\",\"uid\":\"\"}';})();"

private const val VK_SCAN_ONCE_JS =
    "(function(){if(window.__sidebVk){window.__sidebVk.scanDom();}})();"

private const val VK_START_SCROLL_JS =
    "(function(){if(window.__sidebVk){window.__sidebVk.startScroll();}})();"

private const val VK_STOP_SCROLL_JS =
    "(function(){if(window.__sidebVk){window.__sidebVk.stopScroll();}})();"

private const val VK_RESET_COLLECTED_JS =
    "(function(){if(window.__sidebVk){window.__sidebVk.reset();}})();"

private const val VK_EXPORT_TRACKS_JS =
    "(function(){return window.__sidebVk ? window.__sidebVk.exportTracks() : '{\"pageTitle\":\"VK Музыка\",\"tracks\":[]}';})();"

private const val VK_COLLECTOR_BOOTSTRAP_JS = """
(function() {
  try {
    var h = (window.location.hostname || '').toLowerCase();
    if (h.indexOf('id.') === 0 || h.indexOf('login.') === 0 || h.indexOf('oauth.') === 0) {
      return;
    }
  } catch (e) {}

  if (window.__sidebVk && window.__sidebVk.v === 5) {
    window.__sidebVk.scanDom();
    return;
  }

  var map = new Map();
  var timer = null;
  var idleTicks = 0;
  var lastCount = 0;
  var isDone = false;
  var decoder = null;
  var lastRouteKey = '';

  function detectLoggedInUid() {
    try {
      if (window.vk && Number(window.vk.id) > 0) return String(window.vk.id);
      var p = (window.location.pathname || '').split('?')[0].split('#')[0];
      while (p.length > 1 && p.charAt(p.length - 1) === '/') { p = p.slice(0, -1); }
      if (p.indexOf('/audios') === 0) {
        var tail = p.slice(7);
        if (tail.length >= 3 && tail.length <= 12 && tail.replace(/[0-9]/g, '') === '' && tail !== '0') return tail;
      }
      var ck = document.cookie || '';
      var mCk = ck.match(/(?:^|;\s*)remixuid=(\d{3,12})/);
      if (mCk && mCk[1] && mCk[1] !== '0') return mCk[1];
    } catch (e) {}
    return '';
  }

  function computeRouteKey() {
    try {
      var u = new URL(window.location.href);
      var sec = u.searchParams.get('section') || '';
      var act = u.searchParams.get('act') || '';
      return u.pathname + '|' + sec + '|' + act;
    } catch (e) {
      return window.location.pathname || '';
    }
  }

  lastRouteKey = computeRouteKey();

  function checkRouteChange() {
    var rk = computeRouteKey();
    if (rk !== lastRouteKey) {
      lastRouteKey = rk;
      map.clear();
      idleTicks = 0;
      lastCount = 0;
      isDone = false;
    }
  }

  function decodeHtml(str) {
    if (!str || typeof str !== 'string') return '';
    if (str.indexOf('&') === -1) return str.replace(/\s+/g, ' ').trim();
    try {
      if (!decoder) decoder = document.createElement('textarea');
      decoder.innerHTML = str;
      return (decoder.value || str).replace(/\s+/g, ' ').trim();
    } catch (e) {
      return str.replace(/\s+/g, ' ').trim();
    }
  }

  function parseDurText(text) {
    if (!text) return 0;
    var m = String(text).trim().match(/(\d{1,2}):(\d{2})(?::(\d{2}))?/);
    if (!m) return 0;
    if (m[3] !== undefined) {
      return parseInt(m[1], 10) * 3600 + parseInt(m[2], 10) * 60 + parseInt(m[3], 10);
    }
    return parseInt(m[1], 10) * 60 + parseInt(m[2], 10);
  }

  function pickCover(raw) {
    if (!raw || typeof raw !== 'string') return null;
    var parts = raw.split(',');
    for (var i = parts.length - 1; i >= 0; i--) {
      var u = parts[i].trim();
      if (u.indexOf('https://') === 0 || u.indexOf('http://') === 0) return u;
    }
    return null;
  }

  function addTrack(id, artist, title, durationSec, coverUrl) {
    var cleanTitle = decodeHtml(title);
    var cleanArtist = decodeHtml(artist);
    if (!cleanTitle || cleanTitle.length < 1) return;
    if (!cleanArtist) cleanArtist = 'Неизвестный исполнитель';
    var dur = (typeof durationSec === 'number' && isFinite(durationSec) && durationSec > 0 && durationSec < 14400)
      ? Math.round(durationSec)
      : 0;
    var normKey = (cleanArtist + '|' + cleanTitle).toLowerCase().replace(/\s+/g, ' ').trim();
    var finalId = id ? String(id) : ('vk_' + normKey);
    if (map.has(normKey)) {
      var prev = map.get(normKey);
      if (!prev.coverUrl && coverUrl) prev.coverUrl = coverUrl;
      if (!prev.durationSec && dur) prev.durationSec = dur;
      return;
    }
    map.set(normKey, {
      id: finalId,
      artist: cleanArtist,
      title: cleanTitle,
      durationSec: dur,
      coverUrl: coverUrl || null
    });
  }

  function tryAudioTuple(arr) {
    if (!Array.isArray(arr) || arr.length < 6) return false;
    var idNum = arr[0];
    var ownerNum = arr[1];
    var title = arr[3];
    var artist = arr[4];
    var dur = arr[5];
    if (typeof idNum !== 'number' || typeof ownerNum !== 'number') return false;
    if (typeof title !== 'string' || typeof artist !== 'string') return false;
    if (typeof dur !== 'number' || dur <= 0 || dur > 14400) return false;
    var fullTitle = title;
    if (typeof arr[16] === 'string' && arr[16].trim().length > 0 && fullTitle.toLowerCase().indexOf(arr[16].trim().toLowerCase()) === -1) {
      fullTitle = fullTitle + ' (' + arr[16].trim() + ')';
    }
    var cover = (typeof arr[14] === 'string') ? pickCover(arr[14]) : null;
    addTrack(ownerNum + '_' + idNum, artist, fullTitle, dur, cover);
    return true;
  }

  function tryAudioObj(obj) {
    if (!obj || typeof obj !== 'object' || Array.isArray(obj)) return false;
    if (typeof obj.title !== 'string' || typeof obj.artist !== 'string') return false;
    if (typeof obj.duration !== 'number' || obj.duration <= 0 || obj.duration > 14400) return false;
    if (obj.id === undefined && obj.owner_id === undefined && obj.audio_id === undefined) return false;
    var fullTitle = obj.title;
    if (typeof obj.subtitle === 'string' && obj.subtitle.trim().length > 0 && fullTitle.toLowerCase().indexOf(obj.subtitle.trim().toLowerCase()) === -1) {
      fullTitle = fullTitle + ' (' + obj.subtitle.trim() + ')';
    }
    var cover = null;
    if (obj.album && obj.album.thumb) {
      cover = obj.album.thumb.photo_300 || obj.album.thumb.photo_270 || obj.album.thumb.photo_600 || obj.album.thumb.photo_135 || null;
    } else if (typeof obj.coverUrl === 'string') {
      cover = obj.coverUrl;
    }
    var tid = (obj.owner_id !== undefined ? obj.owner_id : '') + '_' + (obj.id !== undefined ? obj.id : (obj.audio_id || ''));
    addTrack(tid, obj.artist, fullTitle, obj.duration, cover);
    return true;
  }

  function scanHtmlStringForDataAudio(htmlStr) {
    if (!htmlStr || typeof htmlStr !== 'string' || htmlStr.indexOf('data-audio=') === -1) return;
    try {
      var re = /data-audio=(?:"([^"]+)"|'([^']+)')/g;
      var m;
      var count = 0;
      while ((m = re.exec(htmlStr)) !== null && count < 600) {
        count++;
        var raw = decodeHtml(m[1] || m[2] || '');
        if (!raw || raw.charAt(0) !== '[') continue;
        try {
          var arr = JSON.parse(raw);
          tryAudioTuple(arr);
        } catch (e) {}
      }
    } catch (e) {}
  }

  function walkJson(node, depth, budget) {
    if (!node || depth > 18 || budget.steps <= 0) return;
    budget.steps--;
    if (typeof node === 'string') {
      if (node.length > 40 && node.indexOf('data-audio=') !== -1) {
        scanHtmlStringForDataAudio(node);
      }
      return;
    }
    if (Array.isArray(node)) {
      if (tryAudioTuple(node)) return;
      for (var i = 0; i < node.length && budget.steps > 0; i++) {
        walkJson(node[i], depth + 1, budget);
      }
      return;
    }
    if (typeof node === 'object') {
      if (tryAudioObj(node)) return;
      var keys = Object.keys(node);
      for (var k = 0; k < keys.length && budget.steps > 0; k++) {
        var val = node[keys[k]];
        if (val && (typeof val === 'object' || (typeof val === 'string' && val.length > 40))) {
          walkJson(val, depth + 1, budget);
        }
      }
    }
  }

  function inspectResponseText(text) {
    if (!text || typeof text !== 'string' || text.length < 16) return;
    checkRouteChange();
    var trimmed = text.trim();
    if (trimmed.indexOf('<!--') === 0) {
      trimmed = trimmed.slice(4).trim();
    }
    var firstChar = trimmed.charAt(0);
    if (firstChar === '{' || firstChar === '[') {
      try {
        var parsed = JSON.parse(trimmed);
        walkJson(parsed, 0, { steps: 60000 });
        return;
      } catch (e) {}
    }
    if (trimmed.indexOf('data-audio=') !== -1) {
      scanHtmlStringForDataAudio(trimmed);
    }
  }

  function isAudioUrl(url) {
    if (!url) return false;
    var u = String(url).toLowerCase();
    if (u.indexOf('id.vk.') !== -1 || u.indexOf('login.vk.') !== -1 || u.indexOf('oauth.vk.') !== -1) {
      return false;
    }
    return u.indexOf('al_audio') !== -1 ||
      u.indexOf('/audio') !== -1 ||
      u.indexOf('audio.get') !== -1 ||
      u.indexOf('catalog.get') !== -1 ||
      u.indexOf('music') !== -1;
  }

  try {
    var origOpen = XMLHttpRequest.prototype.open;
    var origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function(method, url) {
      this.__sidebUrl = url;
      return origOpen.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function() {
      var xhr = this;
      if (isAudioUrl(xhr.__sidebUrl)) {
        xhr.addEventListener('load', function() {
          try { inspectResponseText(xhr.responseText); } catch (e) {}
        });
      }
      return origSend.apply(this, arguments);
    };
  } catch (e) {}

  try {
    if (typeof window.fetch === 'function') {
      var origFetch = window.fetch;
      window.fetch = function(input) {
        var url = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
        var p = origFetch.apply(this, arguments);
        if (isAudioUrl(url)) {
          p.then(function(resp) {
            try {
              resp.clone().text().then(inspectResponseText).catch(function() {});
            } catch (e) {}
          }).catch(function() {});
        }
        return p;
      };
    }
  } catch (e) {}

  function extractCoverFromEl(el) {
    try {
      var img = el.querySelector('img');
      if (img && img.src && img.src.indexOf('http') === 0) return img.src;
      var bgEl = el.querySelector('[style*="background-image"]');
      if (bgEl) {
        var m = bgEl.style.backgroundImage.match(/url\(["']?(https?:\/\/[^"')]+)["']?\)/i);
        if (m && m[1]) return m[1];
      }
    } catch (e) {}
    return null;
  }

  function scanDom() {
    checkRouteChange();
    try {
      var dataAudioEls = document.querySelectorAll('[data-audio]');
      for (var i = 0; i < dataAudioEls.length; i++) {
        var raw = dataAudioEls[i].getAttribute('data-audio');
        if (!raw) continue;
        try {
          var arr = JSON.parse(raw);
          if (!tryAudioTuple(arr)) {
            walkJson(arr, 0, { steps: 300 });
          }
        } catch (e) {}
      }

      var rows = document.querySelectorAll('.audio_item, .audio_row, [class*="AudioRow"], [data-testid*="audio"]');
      for (var r = 0; r < rows.length; r++) {
        var row = rows[r];
        var titleEl = row.querySelector('.ai_title, .audio_row__title_inner_text, .audio_row__title_inner, .audio_row__title, [class*="AudioRow__title"], [class*="audio_title"]');
        var artistEl = row.querySelector('.ai_artist, .audio_row__performers, .audio_row__artist, [class*="AudioRow__artist"], [class*="AudioRow__subtitle"], [class*="audio_artist"]');
        if (!titleEl || !artistEl) continue;
        var tText = (titleEl.textContent || '').trim();
        var aText = (artistEl.textContent || '').trim();
        if (!tText || !aText) continue;
        var durEl = row.querySelector('.ai_dur, .audio_row__duration, [class*="duration"]');
        var durSec = durEl ? parseDurText(durEl.textContent) : 0;
        var cover = extractCoverFromEl(row);
        var domId = row.getAttribute('data-full-id') || row.getAttribute('data-id') || '';
        addTrack(domId, aText, tText, durSec, cover);
      }
    } catch (e) {}
  }

  function scrollStep() {
    scanDom();
    var beforeY = window.scrollY || document.documentElement.scrollTop || document.body.scrollTop || 0;
    var stepPx = Math.max(460, Math.round(window.innerHeight * 1.1));
    try {
      window.scrollBy(0, stepPx);
      if (document.documentElement) document.documentElement.scrollTop += stepPx;
      window.dispatchEvent(new Event('scroll'));
    } catch (e) {}

    var movedInner = false;
    try {
      var scrollables = document.querySelectorAll('div, main, section');
      for (var i = 0; i < scrollables.length; i++) {
        var el = scrollables[i];
        if (el.scrollHeight > el.clientHeight + 120 && el.clientHeight > 220) {
          var prevTop = el.scrollTop;
          el.scrollTop = prevTop + stepPx;
          if (el.scrollTop > prevTop) movedInner = true;
        }
      }
    } catch (e) {}

    try {
      var btns = document.querySelectorAll('a, button');
      for (var b = 0; b < btns.length; b++) {
        var txt = (btns[b].textContent || '').trim().toLowerCase();
        if (txt === 'показать ещё' || txt === 'показать еще' || txt === 'загрузить ещё' || txt === 'show more') {
          var rect = btns[b].getBoundingClientRect();
          if (rect.width > 0 && rect.height > 0 && rect.top < window.innerHeight + 350) {
            btns[b].click();
            break;
          }
        }
      }
    } catch (e) {}

    var afterY = window.scrollY || document.documentElement.scrollTop || document.body.scrollTop || 0;
    var countNow = map.size;

    if (countNow === lastCount && afterY <= beforeY + 2 && !movedInner) {
      idleTicks++;
    } else {
      idleTicks = 0;
    }
    lastCount = countNow;

    if (idleTicks >= 12) {
      isDone = true;
      stopScroll();
    }
  }

  function startScroll() {
    isDone = false;
    idleTicks = 0;
    lastCount = map.size;
    scanDom();
    if (timer) clearInterval(timer);
    timer = setInterval(scrollStep, 650);
  }

  function stopScroll() {
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
    scanDom();
  }

  function reset() {
    stopScroll();
    map.clear();
    idleTicks = 0;
    lastCount = 0;
    isDone = false;
    lastRouteKey = computeRouteKey();
  }

  window.__sidebVk = {
    v: 5,
    scanDom: scanDom,
    startScroll: startScroll,
    stopScroll: stopScroll,
    reset: reset,
    readState: function() {
      scanDom();
      return JSON.stringify({
        count: map.size,
        scrolling: timer !== null,
        done: isDone,
        pageTitle: document.title || '',
        uid: detectLoggedInUid()
      });
    },
    exportTracks: function() {
      scanDom();
      return JSON.stringify({
        pageTitle: document.title || 'VK Музыка',
        tracks: Array.from(map.values())
      });
    }
  };

  scanDom();
})();
"""
