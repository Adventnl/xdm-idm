package xdm.app.ui.components

import com.formdev.flatlaf.FlatClientProperties
import xdm.app.AppContext
import xdm.app.I8N.text
import xdm.app.ui.screens.AboutDialog
import xdm.app.ui.screens.SettingsWindow
import xdm.app.utils.RemixIcon
import xdm.app.update.UpdateChecker
import xdm.app.utils.SingleWindows
import xdm.app.utils.UPDATE_CHECK_PAGE_URL
import xdm.app.utils.WEBSITE_HELP_URL
import xdm.app.utils.WEBSITE_URL
import xdm.app.utils.createIcon
import xdm.app.utils.openInDefaultBrowser
import xdm.app.utils.px
import xdm.app.utils.showMenu
import xdm.app.utils.shownWindow
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import javax.swing.ButtonGroup
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JMenu
import javax.swing.JMenuBar
import javax.swing.JMenuItem
import javax.swing.JPanel
import javax.swing.JPopupMenu
import javax.swing.JRadioButtonMenuItem
import javax.swing.JTextField
import javax.swing.JToolBar
import javax.swing.SwingUtilities
import javax.swing.BorderFactory
import javax.swing.JScrollPane
import javax.swing.ScrollPaneConstants
import javax.swing.SwingConstants
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

class AppToolBar(
    searchCallback: (String) -> Unit,
    private val sortCallback: (SortKey, Boolean) -> Unit,
    private val settingsSavedCallback: () -> Unit,
    resume: () -> Unit,
    pause: () -> Unit,
    pauseAll: () -> Unit,
    delete: () -> Unit,
    clear: () -> Unit,
    schedule: () -> Unit
) {
    private val toolbar = JToolBar()
    private val root = JPanel(BorderLayout())
    private val btnResume = toolButton(RemixIcon.PLAY_CIRCLE_LINE, "MENU_RESUME", resume)
    private val btnPause = toolButton(RemixIcon.PAUSE_CIRCLE_LINE, "MENU_PAUSE", pause)
    private val btnPauseAll = toolButton(RemixIcon.PAUSE_CIRCLE_LINE, "TOOL_PAUSE_ALL", pauseAll)
    private val btnDelete = toolButton(RemixIcon.DELETE_BIN_LINE, "TOOL_DELETE", delete)
    private val btnSchedule = toolButton(RemixIcon.PROGRESS_2_LINE, "MENU_SCHEDULE", schedule)
    private val sortMenu: JPopupMenu
    private val newMenu: JPopupMenu
    init {
        sortMenu = createSortMenu()
        newMenu = createNewMenu()
        val addUrl = { AppContext.app.addDownload(null) }
        val addVideo = { AppMenuHandler.showVideoDialog(SwingUtilities.windowForComponent(toolbar)) }
        val btnSort = toolButton(RemixIcon.SORT_DESC, "TOOL_SORT", {}).apply {
            addActionListener { showMenu(this, sortMenu) }
        }

        toolbar.apply {
            isFloatable = false
            background = AppTheme.sidebarBackground
            border = BorderFactory.createEmptyBorder(4.px, 6.px, 4.px, 6.px)
            add(toolButton(RemixIcon.ADD_LARGE_FILL, "TOOL_ADD_URL", addUrl, AppTheme.accent))
            add(toolButton(RemixIcon.MORE_2_FILL, "TOOL_DOWNLOAD", {}).apply {
                addActionListener { showMenu(this, newMenu, alignStart = true) }
            })
            addSeparator()
            add(btnResume)
            add(btnPause)
            add(btnPauseAll)
            add(btnDelete)
            addSeparator()
            add(toolButton(RemixIcon.MOVIE_LINE, "NEW_VIDEO_DOWNLOAD", addVideo))
            add(btnSchedule)
            add(btnSort)
            add(toolButton(RemixIcon.SETTINGS_4_LINE, "TOOL_SETTINGS", ::showSettings))
        }

        val search = JTextField(12).apply {
            toolTipText = text("SEARCH")
            accessibleContext.accessibleName = text("SEARCH")
            putClientProperty("JTextField.placeholderText", text("SEARCH"))
            putClientProperty("JTextField.trailingIcon", createIcon(RemixIcon.SEARCH_LINE, 14, CategoryStyle.neutralIcon()))
            putClientProperty(FlatClientProperties.STYLE, "arc: 6")
            document.addDocumentListener(object : DocumentListener {
                override fun insertUpdate(e: DocumentEvent) = searchCallback(this@apply.text)
                override fun removeUpdate(e: DocumentEvent) = searchCallback(this@apply.text)
                override fun changedUpdate(e: DocumentEvent) = searchCallback(this@apply.text)
            })
        }
        val menuBar = JMenuBar().apply {
            isOpaque = false
            isBorderPainted = false
            add(JMenu(text("MAIN_TASKS")).apply {
                newMenu.components.filterIsInstance<JMenuItem>().forEach { original ->
                    add(JMenuItem(original.text).apply { addActionListener { original.doClick() } })
                }
                addSeparator()
                add(menuItem("TOOL_CLEAR", clear))
                add(menuItem("MENU_EXIT", xdm.app.utils.AppExit::exit))
            })
            add(JMenu(text("MAIN_DOWNLOADS")).apply {
                listOf(btnResume, btnPause, btnPauseAll, btnDelete, btnSchedule).forEach { button ->
                    add(JMenuItem(button.text).apply {
                        isEnabled = button.isEnabled
                        button.addPropertyChangeListener("enabled") { isEnabled = button.isEnabled }
                        addActionListener { button.doClick() }
                    })
                }
            })
            add(JMenu(text("MAIN_VIEW")).apply {
                add(menuItem("TOOL_SORT") { showMenu(btnSort, sortMenu) })
                add(menuItem("TOOL_SETTINGS", ::showSettings))
            })
            add(JMenu(text("MAIN_HELP")).apply {
                add(menuItem("MENU_HELP_SUP") { openInDefaultBrowser(WEBSITE_HELP_URL) })
                add(menuItem("MENU_UPDATE") {
                    val version = UpdateChecker.loadConfig()?.currentVersion
                    openInDefaultBrowser(
                        if (version != null) "$UPDATE_CHECK_PAGE_URL?v=$version" else "$WEBSITE_URL/download/"
                    )
                })
                add(menuItem("MENU_ABOUT") { AboutDialog.open(SwingUtilities.windowForComponent(toolbar)) })
            })
        }
        root.add(JPanel(BorderLayout()).apply {
            add(menuBar, BorderLayout.WEST)
            add(JPanel().apply { add(search) }, BorderLayout.EAST)
        }, BorderLayout.NORTH)
        root.add(JScrollPane(toolbar, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED).apply {
            border = BorderFactory.createMatteBorder(1, 0, 1, 0, AppTheme.sidebarBorder)
            isWheelScrollingEnabled = false
        })
    }

    private fun menuItem(key: String, action: () -> Unit) = JMenuItem(text(key)).apply {
        addActionListener { action() }
    }

    private fun createNewMenu() = JPopupMenu().apply {
        val window = { SwingUtilities.windowForComponent(toolbar) }
        add(menuItem("NEW_HTTP_DOWNLOAD") { AppContext.app.addDownload(null) })
        add(menuItem("NEW_VIDEO_DOWNLOAD") { AppMenuHandler.showVideoDialog(window()) })
        add(menuItem("NEW_TORRENT_DOWNLOAD") { AppMenuHandler.showTorrentDialog(window()) })
        add(menuItem("MENU_STREAM_DOWNLOAD") { AppMenuHandler.showStreamDialog(window()) })
        add(menuItem("MENU_BATCH_DOWNLOAD") { AppMenuHandler.showBatchDialog(window()) })
    }

    private fun createSortMenu(): JPopupMenu {
        val a = createSortMenuListener()
        val ctx = JPopupMenu()
        val group = ButtonGroup()
        addSortMenuItem("SORT_NAME_ASC", SortKey.NAME, true, ctx, group, a)
        addSortMenuItem("SORT_NAME_DESC", SortKey.NAME, false, ctx, group, a)
        ctx.addSeparator()
        addSortMenuItem("SORT_SIZE_ASC", SortKey.SIZE, true, ctx, group, a)
        addSortMenuItem("SORT_SIZE_DESC", SortKey.SIZE, false, ctx, group, a)
        ctx.addSeparator()
        addSortMenuItem("SORT_DATE_ASC", SortKey.DATE, true, ctx, group, a)
        addSortMenuItem("SORT_DATE_DESC", SortKey.DATE, false, ctx, group, a)
        return ctx
    }

    /** A radio item checked when it is the saved sort order; the [group] moves the check on click. */
    private fun addSortMenuItem(
        id: String, key: SortKey, ascending: Boolean, menu: JComponent, group: ButtonGroup, a: ActionListener
    ): JMenuItem {
        val config = AppContext.config
        val mItem = JRadioButtonMenuItem(text(id)).apply {
            name = id
            isSelected = config.sortKey == key && config.sortAscending == ascending
            addActionListener(a)
        }
        group.add(mItem)
        menu.add(mItem)
        return mItem
    }

    private fun createSortMenuListener(): ActionListener {
        return ActionListener { e: ActionEvent ->
            val name = (e.source as? JComponent)?.name
            when (name) {
                "SORT_NAME_ASC" -> sortCallback(SortKey.NAME, true)
                "SORT_NAME_DESC" -> sortCallback(SortKey.NAME, false)
                "SORT_SIZE_ASC" -> sortCallback(SortKey.SIZE, true)
                "SORT_SIZE_DESC" -> sortCallback(SortKey.SIZE, false)
                "SORT_DATE_ASC" -> sortCallback(SortKey.DATE, true)
                "SORT_DATE_DESC" -> sortCallback(SortKey.DATE, false)
            }
        }
    }

    private fun showSettings() {
        SingleWindows.show(SettingsWindow::class) {
            SettingsWindow().apply {
                onSaved = settingsSavedCallback
                setLocationRelativeTo(shownWindow(toolbar))
                loadConfig()
            }
        }
    }

    val component: Component
        get() = root

    fun updateActions(canResume: Boolean, canPause: Boolean, canPauseAll: Boolean, canDelete: Boolean, canSchedule: Boolean) {
        btnResume.isEnabled = canResume
        btnPause.isEnabled = canPause
        btnPauseAll.isEnabled = canPauseAll
        btnDelete.isEnabled = canDelete
        btnSchedule.isEnabled = canSchedule
    }

    private fun toolButton(iconName: RemixIcon, key: String, action: () -> Unit, color: Color = CategoryStyle.neutralIcon()) =
        JButton(text(key)).apply {
            name = key
            iconTextGap = 5
            horizontalTextPosition = SwingConstants.RIGHT
            icon = createIcon(iconName, 19, color)
            addActionListener { action() }
        }
}
