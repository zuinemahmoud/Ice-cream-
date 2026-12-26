package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.example.data.local.useCompat
import com.example.ui.AppDestination
import com.example.ui.IceController
import com.example.ui.LibraryController
import com.example.ui.components.IceUiKit
import com.example.ui.components.SmartPopups
import com.example.ui.components.VlcVideoDialog
import com.example.ui.components.setBackgroundDrawableCompat
import com.example.ui.screens.ChatAndHistoryViews
import com.example.ui.screens.HomeScreenView
import com.example.ui.screens.LibraryScreenView
import com.example.ui.screens.LocalModulesDiagSettingsViews
import com.example.ui.screens.MediaScreenView
import com.example.ui.screens.ProvidersAndDiscoveryViews
import com.example.ui.theme.IcePalette
import com.example.ui.theme.IceThemePalettes

class MainActivity : Activity() {

    private lateinit var ice: IceController
    private lateinit var library: LibraryController

    private lateinit var rootShell: LinearLayout
    private lateinit var topBarHost: LinearLayout
    private lateinit var bodyRow: LinearLayout
    private lateinit var railScrollHost: ScrollView
    private lateinit var railHost: LinearLayout
    private lateinit var contentScroll: ScrollView
    private lateinit var contentContainer: FrameLayout
    private lateinit var miniPlayerHost: LinearLayout
    private lateinit var bottomNavScrollHost: HorizontalScrollView
    private lateinit var bottomNavHost: LinearLayout

    private val unsubscribers = mutableListOf<() -> Unit>()
    private val uiHandler = Handler(Looper.getMainLooper())
    private var contentRenderQueued = false
    private var chromeRenderQueued = false
    private var lastDestination: AppDestination? = null
    private var shownVideoId: String? = null
    private var pendingVoiceCallback: ((String) -> Unit)? = null

    private val contentRenderRunnable = Runnable {
        contentRenderQueued = false
        renderChrome()
        renderContent()
    }

    private val chromeRenderRunnable = Runnable {
        chromeRenderQueued = false
        renderChrome()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ice = IceController(applicationContext)
        library = LibraryController(applicationContext)

        buildShellHierarchy()
        setContentView(rootShell)
        bindStateObservers()
        if (Build.VERSION.SDK_INT >= 33) {
            Api33BackCompat.register(this) {
                if (!handleBackAction()) {
                    finish()
                }
            }
        }
        renderChrome()
        renderContent()
    }

    private fun buildShellHierarchy() {
        rootShell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        if (Build.VERSION.SDK_INT >= 20) {
            Api20InsetsCompat.apply(rootShell)
        }

        topBarHost = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val padH = IceUiKit.dp(this@MainActivity, 12)
            val padV = IceUiKit.dp(this@MainActivity, 8)
            setPadding(padH, padV, padH, padV)
        }
        rootShell.addView(topBarHost)

        bodyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        railHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(this@MainActivity, 8)
            setPadding(p, p, p, p)
        }
        railScrollHost = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                IceUiKit.dp(this@MainActivity, 152),
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(railHost)
        }
        bodyRow.addView(railScrollHost)

        contentContainer = FrameLayout(this)
        contentScroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1f
            )
            addView(contentContainer)
        }
        bodyRow.addView(contentScroll)
        rootShell.addView(bodyRow)

        miniPlayerHost = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
        rootShell.addView(miniPlayerHost)

        bottomNavHost = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val p = IceUiKit.dp(this@MainActivity, 6)
            setPadding(p, p, p, p)
        }
        bottomNavScrollHost = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(bottomNavHost)
        }
        rootShell.addView(bottomNavScrollHost)
    }

    private fun bindStateObservers() {
        val contentStates = listOf(
            ice.currentDestination,
            ice.conversations,
            ice.activeMessages,
            ice.isGenerating,
            ice.lastUsedEngine,
            ice.chatNotice,
            ice.pendingFallback,
            ice.pendingLocalOffer,
            ice.discoveryState,
            ice.translatorState,
            ice.writingState,
            ice.offlineSearchResults,
            ice.diagnosticReport,
            ice.isRunningDiagnostic,
            ice.settings,
            ice.providers,
            ice.allModels,
            ice.conversationCount,
            ice.ttsManager.state,
            ice.sttManager.state,
            library.selectedSurah,
            library.selectedSurahAyahs,
            library.selectedCollectionHadiths,
            library.hadithSearchResults,
            library.status,
            library.bookReader,
            library.selectedMediaTab,
            library.selectedLibraryTab,
            library.podcastSearchResults,
            library.surahs,
            library.books,
            library.downloadedBooks,
            library.audioItems
        )
        contentStates.forEach { state ->
            unsubscribers += state.subscribe(emitInitial = false) { queueContentRender() }
        }

        // Background 8s memory/network & 1s playback ticks only refresh chrome (never steal EditText focus)
        unsubscribers += ice.memorySnapshot.subscribe(emitInitial = false) { queueChromeRender() }
        unsubscribers += ice.isOnline.subscribe(emitInitial = false) { queueChromeRender() }
        unsubscribers += library.playbackState.subscribe(emitInitial = false) { queueChromeRender() }

        unsubscribers += ice.toastEvent.subscribe(emitInitial = false) { msg ->
            if (!msg.isNullOrBlank()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                ice.consumeToast()
            }
        }
        unsubscribers += library.toast.subscribe(emitInitial = false) { msg ->
            if (!msg.isNullOrBlank()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                library.consumeToast()
            }
        }
        unsubscribers += library.activeVideoItem.subscribe(emitInitial = false) { item ->
            if (item == null) {
                shownVideoId = null
            } else if (shownVideoId != item.id && !isFinishing) {
                shownVideoId = item.id
                val palette = currentPalette()
                VlcVideoDialog.show(
                    activity = this,
                    palette = palette,
                    item = item,
                    onDismiss = {
                        shownVideoId = null
                        library.closeVideoPlayer()
                    },
                    onPrevItem = { library.playAdjacentVideo(-1) },
                    onNextItem = { library.playAdjacentVideo(1) },
                    onAskAiAboutVideo = { vid ->
                        library.closeVideoPlayer()
                        ice.askAiPrompt("Résume ou explique le thème éducatif/islamique de cette vidéo : « ${vid.title} » (${vid.subtitle}).")
                    }
                )
            }
        }
    }

    private fun queueContentRender() {
        if (contentRenderQueued) return
        contentRenderQueued = true
        uiHandler.post(contentRenderRunnable)
    }

    private fun queueChromeRender() {
        if (chromeRenderQueued || contentRenderQueued) return
        chromeRenderQueued = true
        uiHandler.post(chromeRenderRunnable)
    }

    private fun currentPalette(): IcePalette =
        IceThemePalettes.resolve(this, ice.settings.value.themeMode)

    private fun isTabletWide(): Boolean {
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        return widthDp >= 680f
    }

    private fun renderChrome() {
        val palette = currentPalette()
        val settings = ice.settings.value
        val mem = ice.memorySnapshot.value
        val online = ice.isOnline.value
        val dest = ice.currentDestination.value
        val wide = isTabletWide()

        rootShell.setBackgroundColor(palette.background)
        if (Build.VERSION.SDK_INT >= 21) {
            Api21BarColorCompat.apply(this, palette.surface)
        }

        // Top Bar
        topBarHost.removeAllViews()
        topBarHost.setBackgroundColor(palette.surface)

        if (dest != AppDestination.HOME) {
            topBarHost.addView(IceUiKit.outlinedButton(this, "←", palette) { handleBackAction() })
            topBarHost.addView(IceUiKit.hSpace(this, 8))
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(IceUiKit.titleText(this@MainActivity, dest.label, palette, 16.5f))
            addView(
                IceUiKit.bodyText(
                    this@MainActivity,
                    "ICE AI Hybrid · ${settings.themeMode.shortLabel}",
                    palette,
                    muted = true,
                    sp = 11.5f
                )
            )
        }
        topBarHost.addView(titleCol)
        topBarHost.addView(IceUiKit.ramPill(this, mem, palette))
        topBarHost.addView(IceUiKit.hSpace(this, 6))
        topBarHost.addView(
            IceUiKit.badge(
                this,
                if (online) "En ligne" else "Hors ligne",
                IceUiKit.blendAlpha(if (online) palette.cloudAccent else palette.localAccent, 0.16f),
                if (online) palette.cloudAccent else palette.localAccent
            )
        )
        topBarHost.addView(IceUiKit.hSpace(this, 6))
        topBarHost.addView(
            IceUiKit.primaryButton(this, "⚡", palette, testTag = "top_quick_actions_btn") {
                openQuickActionsPopup()
            }
        )

        // Navigation Rail (Wide Tablets like GT-P7500 10.1") OR Bottom Bar (Phones)
        val navItems = listOf(
            AppDestination.HOME to "Accueil",
            AppDestination.LIBRARY to "Livres",
            AppDestination.AUDIO to "Médias",
            AppDestination.CHAT to "Chat",
            AppDestination.HISTORY to "Historique",
            AppDestination.PROVIDERS to "Cloud",
            AppDestination.DISCOVERY to "Modèles",
            AppDestination.LOCAL to "Local",
            AppDestination.MODULES to "Modules",
            AppDestination.DIAGNOSTIC to "Diag",
            AppDestination.SETTINGS to "Réglages"
        )

        if (wide) {
            railScrollHost.visibility = View.VISIBLE
            railScrollHost.setBackgroundColor(palette.surfaceLow)
            bottomNavScrollHost.visibility = View.GONE
            railHost.removeAllViews()
            navItems.forEach { (d, lbl) ->
                val active = d == dest
                val btn = TextView(this).apply {
                    text = lbl
                    setTextColor(if (active) palette.onPrimaryContainer else palette.onSurfaceVariant)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    if (active) setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                    gravity = Gravity.CENTER_VERTICAL
                    minHeight = IceUiKit.dp(this@MainActivity, 48)
                    setPadding(
                        IceUiKit.dp(this@MainActivity, 12),
                        IceUiKit.dp(this@MainActivity, 10),
                        IceUiKit.dp(this@MainActivity, 12),
                        IceUiKit.dp(this@MainActivity, 10)
                    )
                    setBackgroundDrawableCompat(
                        IceUiKit.interactiveBg(
                            if (active) palette.primaryContainer else palette.surfaceLow,
                            palette.surfaceHigh,
                            IceUiKit.dp(this@MainActivity, 12)
                        )
                    )
                    isClickable = true
                    isFocusable = true
                    contentDescription = d.label
                    setOnClickListener { ice.navigate(d) }
                }
                railHost.addView(btn)
                railHost.addView(IceUiKit.space(this, 4))
            }
        } else {
            railScrollHost.visibility = View.GONE
            bottomNavScrollHost.visibility = View.VISIBLE
            bottomNavScrollHost.setBackgroundColor(palette.surface)
            bottomNavHost.removeAllViews()
            navItems.forEach { (d, lbl) ->
                bottomNavHost.addView(IceUiKit.chipButton(this, lbl, d == dest, palette) {
                    ice.navigate(d)
                })
                bottomNavHost.addView(IceUiKit.hSpace(this, 6))
            }
        }

        // Persistent Mini-Player
        val playback = library.playbackState.value
        val cur = playback.currentItem
        if (cur == null) {
            miniPlayerHost.visibility = View.GONE
            miniPlayerHost.removeAllViews()
        } else {
            miniPlayerHost.visibility = View.VISIBLE
            miniPlayerHost.setBackgroundColor(palette.surfaceContainer)
            val p = IceUiKit.dp(this, 8)
            miniPlayerHost.setPadding(p, p, p, p)
            miniPlayerHost.removeAllViews()

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                isClickable = true
                isFocusable = true
                contentDescription = "Ouvrir contrôles audio"
                setOnClickListener {
                    SmartPopups.showAudioQuickControlsPopup(
                        this@MainActivity, palette, playback,
                        onTogglePlayPause = { library.audioManager.togglePlayPause() },
                        onSkipBy = { library.audioManager.skipBy(it) },
                        onSeek = { library.audioManager.seekTo(it) },
                        onRetry = { library.audioManager.retryCurrent() },
                        onSetSleepTimer = { library.audioManager.setSleepTimerMinutes(it) },
                        onStop = { library.audioManager.stop() }
                    )
                }
                addView(IceUiKit.titleText(this@MainActivity, cur.title, palette, 13.5f).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                val statusTxt = playback.errorMessage ?: if (playback.isPreparing) "Connexion au flux…"
                else if (playback.isOfflineFile) "Hors ligne · ${cur.sourceName}"
                else "Streaming · ${cur.sourceName}"
                addView(IceUiKit.bodyText(this@MainActivity, statusTxt, palette, muted = playback.errorMessage == null, sp = 11.5f).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
            }
            miniPlayerHost.addView(infoCol)
            miniPlayerHost.addView(IceUiKit.hSpace(this, 6))
            miniPlayerHost.addView(IceUiKit.primaryButton(this, if (playback.isPlaying) "⏸" else "▶", palette) {
                library.audioManager.togglePlayPause()
            })
            miniPlayerHost.addView(IceUiKit.hSpace(this, 4))
            miniPlayerHost.addView(IceUiKit.outlinedButton(this, "✕", palette, accentColor = palette.error) {
                library.audioManager.stop()
            })
        }
    }

    private fun renderContent() {
        val palette = currentPalette()
        val dest = ice.currentDestination.value
        val previousScrollY = if (dest == lastDestination) contentScroll.scrollY else 0
        lastDestination = dest

        val screenView = when (dest) {
            AppDestination.HOME -> HomeScreenView.build(
                this, palette, ice, library,
                onQuickActions = { openQuickActionsPopup() },
                onOpenLocalPicker = { launchLocalMediaPicker() }
            )
            AppDestination.LIBRARY -> LibraryScreenView.build(this, palette, ice, library)
            AppDestination.AUDIO -> MediaScreenView.build(this, palette, ice, library) { launchLocalMediaPicker() }
            AppDestination.CHAT -> ChatAndHistoryViews.buildChat(this, palette, ice) { onText ->
                requestVoiceDictation(onText)
            }
            AppDestination.HISTORY -> ChatAndHistoryViews.buildHistory(this, palette, ice)
            AppDestination.PROVIDERS -> ProvidersAndDiscoveryViews.buildProviders(this, palette, ice)
            AppDestination.DISCOVERY -> ProvidersAndDiscoveryViews.buildDiscovery(this, palette, ice)
            AppDestination.LOCAL -> LocalModulesDiagSettingsViews.buildLocalEngine(this, palette, ice)
            AppDestination.MODULES -> LocalModulesDiagSettingsViews.buildModules(this, palette, ice)
            AppDestination.DIAGNOSTIC -> LocalModulesDiagSettingsViews.buildDiagnostic(this, palette, ice)
            AppDestination.SETTINGS -> LocalModulesDiagSettingsViews.buildSettings(this, palette, ice)
        }

        contentContainer.removeAllViews()
        contentContainer.addView(
            screenView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        contentScroll.post {
            contentScroll.scrollTo(0, previousScrollY)
        }
    }

    private fun openQuickActionsPopup() {
        val s = ice.settings.value
        SmartPopups.showQuickActionsPopup(
            activity = this,
            palette = currentPalette(),
            currentDest = ice.currentDestination.value,
            memorySnapshot = ice.memorySnapshot.value,
            isOnline = ice.isOnline.value,
            themeMode = s.themeMode,
            routingMode = s.routingMode,
            readerFontSizeSp = s.readerFontSizeSp,
            downloadedBooksCount = library.downloadedBooks.value.size,
            downloadedAudioCount = library.audioItems.value.count { it.isDownloaded },
            lastReadSurahNumber = s.lastReadSurahNumber,
            onNavigate = { ice.navigate(it) },
            onNewChat = { ice.startNewChat() },
            onCleanupRam = { ice.triggerMemoryCleanup() },
            onSelectTheme = { ice.updateThemeMode(it) },
            onSelectRouting = { ice.updateRoutingMode(it) },
            onFontSizeChange = { ice.updateReaderFontSize(it) },
            onOpenLastSurah = { num ->
                ice.navigate(AppDestination.LIBRARY)
                library.openSurahByNumber(num)
            },
            onOpenLocalMediaFile = { launchLocalMediaPicker() }
        )
    }

    private fun launchLocalMediaPicker() {
        val intent = if (Build.VERSION.SDK_INT >= 19) {
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/*", "audio/*"))
            }
        } else {
            Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent.createChooser(intent, "Ouvrir vidéo ou audio local"), REQ_PICK_MEDIA)
        }.onFailure {
            Toast.makeText(this, "Aucun sélecteur de fichiers compatible trouvé.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestVoiceDictation(onText: (String) -> Unit) {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingVoiceCallback = onText
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_RECORD_AUDIO)
            return
        }
        ice.sttManager.startListening(ice.settings.value.sttLanguage, onText)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_MEDIA && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val name = resolveDisplayName(uri)
            library.openLocalMediaUri(uri.toString(), name)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_RECORD_AUDIO) {
            val cb = pendingVoiceCallback
            pendingVoiceCallback = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED && cb != null) {
                ice.sttManager.startListening(ice.settings.value.sttLanguage, cb)
            } else {
                Toast.makeText(this, "Permission microphone refusée.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.useCompat { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val n = c.getString(idx)
                        if (!n.isNullOrBlank()) return n
                    }
                }
            }
        }
        return uri.lastPathSegment ?: "Média local"
    }

    private fun handleBackAction(): Boolean {
        if (library.bookReader.value.book != null) {
            library.closeBookReader()
            return true
        }
        if (library.selectedSurah.value != null) {
            library.closeSurah()
            return true
        }
        if (ice.currentDestination.value != AppDestination.HOME) {
            ice.navigate(AppDestination.HOME)
            return true
        }
        return false
    }

    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Android 13+; handled by Api33BackCompat on API 33+")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (!handleBackAction()) {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        uiHandler.removeCallbacksAndMessages(null)
        unsubscribers.forEach { it.invoke() }
        unsubscribers.clear()
        library.release()
        ice.release()
        super.onDestroy()
    }

    companion object {
        private const val REQ_PICK_MEDIA = 1001
        private const val REQ_RECORD_AUDIO = 1002
    }
}

private object Api33BackCompat {
    fun register(activity: Activity, onBack: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                OnBackInvokedCallback { onBack() }
            )
        }
    }
}

private object Api20InsetsCompat {
    fun apply(view: View) {
        if (Build.VERSION.SDK_INT >= 20) {
            view.setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
                insets
            }
        }
    }
}

private object Api21BarColorCompat {
    @Suppress("DEPRECATION")
    fun apply(activity: Activity, color: Int) {
        if (Build.VERSION.SDK_INT >= 21) {
            activity.window.statusBarColor = color
            activity.window.navigationBarColor = color
        }
    }
}
