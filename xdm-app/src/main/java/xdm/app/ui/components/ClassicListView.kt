package xdm.app.ui.components

import xdm.app.I8N.text
import xdm.app.torrent.TorrentRowText
import xdm.app.ui.screens.moveText
import xdm.app.ui.screens.retryAtText
import xdm.app.utils.RemixIcon
import xdm.app.utils.ScaledEmptyBorder
import xdm.app.utils.categoryById
import xdm.app.utils.createIcon
import xdm.app.utils.px
import xdm.core.downloaders.DownloadType
import xdm.core.util.FormatHelper.formatDateShort
import xdm.core.util.FormatHelper.formatSize
import xdm.core.util.FormatHelper.toLongEta
import xdm.manager.DbRecord
import xdm.manager.RecordStatus
import java.awt.Component
import java.awt.Dimension
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.BorderFactory
import javax.swing.Icon
import javax.swing.JLabel
import javax.swing.JTable
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.table.DefaultTableCellRenderer

class ClassicListView(
    filter: MainListViewFilter = MainListViewFilter(FilterState.All, null, "")
) : DownloadListBase(filter, DownloadColumn.entries.map { text(it.label) }) {
    private val menu = DownloadRowMenu(withPrimaryActions = true)

    init {
        table.apply {
            rowHeight = 24.px
            showHorizontalLines = true
            gridColor = AppTheme.sidebarBorder
            selectionBackground = AppTheme.listSelectionBackground
            selectionForeground = AppTheme.sidebarSelectedForeground
            tableHeader.reorderingAllowed = false
            val renderHeader = tableHeader.defaultRenderer
            tableHeader.setDefaultRenderer { table, value, selected, focused, row, column ->
                renderHeader.getTableCellRendererComponent(table, value, selected, focused, row, column).apply {
                    if (this is JLabel) {
                        icon = null
                        horizontalAlignment = SwingConstants.LEADING
                    }
                }
            }
            tableHeader.preferredSize = Dimension(tableHeader.preferredSize.width, 30.px)
            columnModel.columnMargin = 0
            DownloadColumn.entries.forEachIndexed { index, column ->
                columnModel.getColumn(index).apply {
                    minWidth = column.minWidth.px
                    preferredWidth = column.width.px
                    cellRenderer = DownloadCellRenderer(column)
                }
            }

            selectionModel.addListSelectionListener {
                if (!it.valueIsAdjusting) onSelectionChanged?.invoke()
            }
            addMouseListener(object : MouseAdapter() {
                override fun mousePressed(e: MouseEvent) {
                    if (e.isPopupTrigger) {
                        showContextMenu(e)
                    } else if (SwingUtilities.isLeftMouseButton(e) && rowAtPoint(e.point) == -1) {
                        clearSelection()
                    }
                }

                override fun mouseReleased(e: MouseEvent) {
                    if (e.isPopupTrigger) showContextMenu(e)
                }

                override fun mouseClicked(e: MouseEvent) {
                    val row = rowAtPoint(e.point)
                    if (e.clickCount == 2 && SwingUtilities.isLeftMouseButton(e) && row >= 0) {
                        AppMenuHandler.openFile(this@ClassicListView.model.getItemAt(convertRowIndexToModel(row)), window)
                    }
                }
            })
        }
    }

    private fun showContextMenu(e: MouseEvent) {
        val row = table.rowAtPoint(e.point)
        if (row < 0) return
        if (!table.isRowSelected(row)) table.setRowSelectionInterval(row, row)
        menu.showAt(selectedItems, table, e.x, e.y)
    }
}

private enum class DownloadColumn(val label: String, val width: Int, val minWidth: Int) {
    NAME("PROP_NAME", 280, 125),
    SIZE("PROP_SIZE", 90, 64),
    STATUS("PROP_STATUS", 137, 110),
    ETA("TW_TIME_LEFT", 78, 65),
    SPEED("TW_SPEED", 82, 66),
    ADDED("TW_ADDED", 93, 68)
}

private class DownloadCellRenderer(private val column: DownloadColumn) : DefaultTableCellRenderer() {
    private val cellPadding = ScaledEmptyBorder(0, 8, 0, 8)
    private val icons = mutableMapOf<Pair<RemixIcon, Int>, Icon>()

    override fun getTableCellRendererComponent(
        table: JTable, value: Any?, selected: Boolean, focused: Boolean, row: Int, index: Int
    ): Component {
        super.getTableCellRendererComponent(table, "", selected, focused, row, index)
        border = if (focused) BorderFactory.createCompoundBorder(border, cellPadding) else cellPadding
        icon = null
        toolTipText = null
        horizontalAlignment = if (column == DownloadColumn.SIZE || column == DownloadColumn.SPEED) RIGHT else LEFT
        val record = value as? DbRecord ?: return this
        if (record.id == -1L) return this
        text = when (column) {
            DownloadColumn.NAME -> record.fileName
            DownloadColumn.SIZE -> if (record.size > 0) formatSize(record.size.toDouble()) else ""
            DownloadColumn.STATUS -> status(record)
            DownloadColumn.ETA -> if (record.eta > 0 && record.status == RecordStatus.DOWNLOADING) toLongEta(record.eta) else ""
            DownloadColumn.SPEED -> if (record.speed > 0 && record.status == RecordStatus.DOWNLOADING) {
                formatSize(record.speed.toDouble()) + "/s"
            } else ""
            DownloadColumn.ADDED -> if (record.date > 0) formatDateShort(record.date) else ""
        }
        toolTipText = text.takeIf(String::isNotEmpty)
        if (column == DownloadColumn.NAME) {
            val glyph = if (record.downloadType == DownloadType.Batch) {
                if (record.failedFiles > 0) RemixIcon.FOLDER_WARNING_FILL else RemixIcon.FOLDER_FILL
            } else CategoryStyle.glyphForFile(record.fileName)
            val color = AppTheme.tile(categoryById(record.categoryId)).glyph
            icon = icons.getOrPut(glyph to color.rgb) { createIcon(glyph, 14, color) }
        }
        return this
    }

    private fun status(record: DbRecord): String = when (record.status) {
        RecordStatus.DOWNLOADING -> when {
            record.retryAt > System.currentTimeMillis() -> retryAtText(record.retryAt)
            record.allocating >= 0 -> "${text("STAT_ALLOCATING")} ${record.allocating}%"
            record.progress > 0 -> "${text("STAT_DOWNLOADING")} ${record.progress}%"
            else -> text("STAT_DOWNLOADING")
        }
        RecordStatus.FINISHED -> if (TorrentRowText.isSeeding(record)) text("TORRENT_SEEDING") else text("STAT_FINISHED")
        RecordStatus.READY -> text("MAIN_QUEUED")
        RecordStatus.ERROR -> text("STAT_FAILED")
        RecordStatus.PAUSED -> text("STAT_PAUSED")
        RecordStatus.ASSEMBLING -> text("STAT_ASSEMBLING")
        RecordStatus.MOVING -> record.movePhase?.let { moveText(it, record.progress) } ?: text("STAT_PUBLISHING")
    }
}
