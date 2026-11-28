package xdm.app.ui.screens

import xdm.app.AppContext
import xdm.app.AppContext.app
import xdm.app.I8N.text
import xdm.app.ListSelectionMode
import xdm.app.OS
import xdm.app.APP_NAME
import xdm.app.ui.components.AppMenuHandler
import xdm.app.ui.components.AppTheme
import xdm.app.ui.components.AppToolBar
import xdm.app.ui.components.canPause
import xdm.app.ui.components.canResume
import xdm.app.ui.components.AutoStartPanel
import xdm.app.ui.components.FilterListPanel
import xdm.app.ui.components.ClassicListView
import xdm.app.ui.components.DownloadListView
import xdm.app.ui.components.ExtensionUpdatePanel
import xdm.app.ui.components.FilterState
import xdm.app.ui.components.MainListViewFilter
import xdm.app.ui.components.ModernListView
import xdm.app.ui.components.UpdatePanel
import xdm.app.update.UpdateChecker
import xdm.app.utils.Browser
import xdm.app.utils.WindowGeometry
import xdm.app.utils.applyMacOSWindowCustomizations
import xdm.app.utils.detectOS
import xdm.app.utils.px
import xdm.app.utils.showTrayNotification
import xdm.app.utils.windowIconImages
import java.awt.*
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import javax.swing.*

/**
 * [startHidden]: XDM started minimized (at login). The update check then waits [HIDDEN_UPDATE_CHECK_DELAY_MS],
 * or until the window is first shown, and a found update is announced with a system notification.
 */
class AppWindow(image: Image, startHidden: Boolean = false) : JFrame() {
    private var listView: DownloadListView = createListView(MainListViewFilter(FilterState.All, null, ""))
    private lateinit var listContainer: JPanel
    private lateinit var toolbar: AppToolBar
    private lateinit var filterPanel: FilterListPanel
    private val updatePanel = UpdatePanel()
    private val autoStartPanel = AutoStartPanel()
    /** The banners at the bottom of the window, stacked. */
    private val bannerStack = JPanel()
    /** EDT only. One "extension out of date" banner per browser, made when first needed. */
    private val extensionUpdatePanels = mutableMapOf<Browser, ExtensionUpdatePanel>()
    /** EDT only. The delayed update check of a hidden start, until it runs. */
    private var pendingUpdateCheck: Timer? = null

    init {
        title = APP_NAME
        iconImages = windowIconImages
        val os = detectOS()
        if (os == OS.Windows) {
            getRootPane().putClientProperty("JRootPane.titleBarBackground", AppTheme.sidebarBackground)
        } else if (os == OS.MacOS) {
            applyMacOSWindowCustomizations(image)
        }

        setWindowSizeAndPosition()
        initWindow()
        if (startHidden) {
            scheduleUpdateCheck()
        } else {
            checkForUpdates()
        }
    }

    /**
     * A start at login stays off the network for a while: a process that starts with the session
     * and goes online at once is what behaviour-based antivirus heuristics look hardest at, and the
     * machine is busy logging in anyway. Showing the window cuts the wait short.
     */
    private fun scheduleUpdateCheck() {
        pendingUpdateCheck = Timer(HIDDEN_UPDATE_CHECK_DELAY_MS) { runPendingUpdateCheck() }.apply {
            isRepeats = false
            start()
        }
        addComponentListener(object : ComponentAdapter() {
            override fun componentShown(e: ComponentEvent) = runPendingUpdateCheck()
        })
    }

    private fun runPendingUpdateCheck() {
        val timer = pendingUpdateCheck ?: return
        timer.stop()
        pendingUpdateCheck = null
        checkForUpdates()
    }

    /**
     * Kicks off a background update check; if a newer release (pre-releases included) is found,
     * reveals the update banner at the bottom of the window (on the EDT), and when the window is
     * not on screen also announces it with a system notification.
     */
    private fun checkForUpdates() {
        // GitHub only supplies the latest version number; the button always opens our download page
        // (downloadUrl in app-version.json), never the GitHub release.
        UpdateChecker.checkForUpdate { info ->
            if (info != null) {
                SwingUtilities.invokeLater {
                    updatePanel.showUpdate(info.latestVersion, info.downloadUrl, info.isPreRelease)
                    if (!isVisible) {
                        notifyUpdate(info.latestVersion)
                    }
                }
            }
        }
    }

    /**
     * The banner is in a window nobody sees, so post a notification instead - once per version, or
     * every start at login would repeat it. A click brings up the window, banner included.
     */
    private fun notifyUpdate(version: String) {
        val config = AppContext.config
        if (config.notifiedUpdateVersion == version) {
            return
        }
        config.notifiedUpdateVersion = version
        config.save()
        showTrayNotification(text("UPDATE_NOTIFY_TITLE"), String.format(text("UPDATE_NOTIFY_MSG"), version))
    }

    /**
     * Shows the "extension out of date" banner for [browser], and when the window is not on screen
     * also posts a notification; a click on it brings up the window, banner included. EDT only.
     */
    fun showExtensionUpdate(browser: Browser) {
        val panel = extensionUpdatePanels.getOrPut(browser) {
            ExtensionUpdatePanel(browser).also { bannerStack.add(it) }
        }
        panel.showBanner()
        if (!isVisible) {
            showTrayNotification(
                text("EXT_UPDATE_NOTIFY_TITLE"),
                String.format(text("EXT_UPDATE_NOTIFY_MSG"), browser.displayName)
            )
        }
    }

    private fun initWindow() {
        filterPanel = FilterListPanel(
            stateChanged = { listView.filterStateChanged(it) },
            categoryChanged = { listView.filterCategoryChanged(it) }
        )
        toolbar = AppToolBar(
            searchCallback = { listView.searchTextChanged(it) },
            sortCallback = { key, asc -> listView.sort(key, asc) },
            settingsSavedCallback = ::applyListSelectionMode,
            resume = { listView.selectedItems.filter { it.canResume }.forEach(AppMenuHandler::resumeDownload) },
            pause = { listView.selectedItems.filter { it.canPause }.forEach(AppMenuHandler::pauseDownload) },
            pauseAll = { listView.records.filter { it.canPause }.forEach(AppMenuHandler::pauseDownload) },
            delete = { AppMenuHandler.deleteSelectedDownloads(listView.selectedItems, this) },
            clear = { listView.clear() },
            schedule = { listView.selectedItems.singleOrNull()?.let { app.showSchedulerWindow(it.id) } }
        )
        refreshActions()
        filterPanel.countsFrom { listView.records }
        wireListView()

        listContainer = JPanel(BorderLayout()).apply {
            background = AppTheme.listBackground
            add(listView.component)
        }
        val splitPane = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, filterPanel.component, listContainer).apply {
            border = BorderFactory.createEmptyBorder()
            dividerLocation = 165.px
            dividerSize = 5.px
            background = AppTheme.sidebarBackground
        }
        add(toolbar.component, BorderLayout.NORTH)
        add(splitPane, BorderLayout.CENTER)
        add(bannerStack.apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(autoStartPanel)
            add(updatePanel)
        }, BorderLayout.SOUTH)
        // Picks up a change made in the settings or in Task Manager while XDM was in the background.
        addWindowListener(object : WindowAdapter() {
            override fun windowActivated(e: WindowEvent) = autoStartPanel.refresh()
        })

        ToolTipManager.sharedInstance().initialDelay = 500
    }

    private fun createListView(filter: MainListViewFilter): DownloadListView =
        when (AppContext.config.listSelectionMode) {
            ListSelectionMode.CLASSIC -> ClassicListView(filter)
            ListSelectionMode.MODERN -> ModernListView(filter)
        }

    private fun wireListView() {
        listView.addRowsChangedListener {
            filterPanel.scheduleRecount()
            refreshActions()
        }
        listView.onSelectionChanged = { refreshActions() }
    }

    /**
     * After Settings is saved: swaps in the other list if the selection mode changed. The new list
     * keeps the filter and search text; the selection and scroll position start fresh.
     */
    private fun applyListSelectionMode() {
        val wanted = when (AppContext.config.listSelectionMode) {
            ListSelectionMode.CLASSIC -> ClassicListView::class
            ListSelectionMode.MODERN -> ModernListView::class
        }
        if (wanted.isInstance(listView)) return
        val old = listView.filter
        listView = createListView(MainListViewFilter(old.filterState, old.filterCategory, old.searchText))
        wireListView()
        refreshActions()
        listContainer.removeAll()
        listContainer.add(listView.component)
        listContainer.revalidate()
        listContainer.repaint()
        filterPanel.scheduleRecount()
    }

    fun updateDownloadInView(index: Int) {
        listView.rowUpdated(index)
    }

    fun deleteDownloadInView(index: Int) {
        listView.rowDeleted(index)
    }

    fun downloadsRemovedInView() {
        listView.rowsRemoved()
    }

    fun addDownloadInView(index: Int) {
        listView.rowAdded(index)
    }


    private fun refreshActions() {
        val selection = listView.selectedItems
        toolbar.updateActions(
            canResume = selection.any { it.canResume },
            canPause = selection.any { it.canPause },
            canPauseAll = AppContext.db.any { it.canPause },
            canDelete = selection.isNotEmpty(),
            canSchedule = selection.singleOrNull()?.status?.isStopped == true
        )
    }

    private fun setWindowSizeAndPosition() {
        minimumSize = Dimension(630.px, 350.px)
        WindowGeometry.restore(this, "main", 950, 565)
    }
}

private const val HIDDEN_UPDATE_CHECK_DELAY_MS = 5 * 60 * 1000
