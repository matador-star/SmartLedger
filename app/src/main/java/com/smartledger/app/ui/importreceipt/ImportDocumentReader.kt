package com.smartledger.app.ui.importreceipt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import org.w3c.dom.Element
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.DataFormatter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.sqrt

/**
 * 导入文件类型。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
enum class ImportDocumentKind(val label: String) {
    IMAGE("图片"),
    PDF("PDF"),
    CSV("CSV"),
    XLS("XLS"),
    XLSX("XLSX"),
    UNKNOWN("未知文件")
}

/**
 * 用户选中的文件元数据，仅持有 Content URI，不复制原始文件。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class SelectedImportDocument(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long?,
    val kind: ImportDocumentKind
)

/**
 * 设备本地提取出的文本和待识图页面。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class ImportedDocumentContent(
    val text: String,
    val images: List<Bitmap>,
    val warnings: List<String> = emptyList()
)

/**
 * 从 ContentResolver 安全读取图片、PDF、CSV 和 XLSX。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@Singleton
class ImportDocumentReader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun describe(uri: Uri): SelectedImportDocument {
        var name = "未命名文件"
        var size: Long? = null
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val mime = context.contentResolver.getType(uri).orEmpty()
        val kind = detectKind(name, mime)
        return SelectedImportDocument(uri, name, mime, size, kind)
    }

    fun read(document: SelectedImportDocument): ImportedDocumentContent {
        return when (document.kind) {
            ImportDocumentKind.IMAGE -> ImportedDocumentContent(
                text = "",
                images = listOf(decodeScaledBitmap(document.uri))
            )
            ImportDocumentKind.PDF -> renderPdf(document.uri)
            ImportDocumentKind.CSV -> ImportedDocumentContent(
                text = decodeText(readLimited(document.uri, MAX_TEXT_FILE_BYTES)),
                images = emptyList()
            )
            ImportDocumentKind.XLSX -> ImportedDocumentContent(
                text = extractSpreadsheet(readLimited(document.uri, MAX_XLSX_BYTES)),
                images = emptyList()
            )
            ImportDocumentKind.XLS -> ImportedDocumentContent(
                text = extractSpreadsheet(readLimited(document.uri, MAX_XLS_BYTES)),
                images = emptyList()
            )
            ImportDocumentKind.UNKNOWN -> error("暂不支持该文件类型，请选择图片、PDF、CSV、XLS 或 XLSX")
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val longest = maxOf(width, height)
                if (longest > MAX_IMAGE_SIDE) {
                    val scale = MAX_IMAGE_SIDE.toFloat() / longest
                    decoder.setTargetSize((width * scale).toInt(), (height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            @Suppress("DEPRECATION")
            context.contentResolver.openInputStream(uri).use { input ->
                BitmapFactory.decodeStream(input) ?: error("无法读取图片")
            }
        }
    }

    private fun renderPdf(uri: Uri): ImportedDocumentContent {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("无法打开 PDF")
        val images = mutableListOf<Bitmap>()
        var pageCount = 0
        PdfRenderer(descriptor).use { renderer ->
            pageCount = renderer.pageCount
            val count = minOf(renderer.pageCount, MAX_PDF_PAGES)
            for (index in 0 until count) {
                renderer.openPage(index).use { page ->
                    val perPagePixelBudget = MAX_PDF_TOTAL_PIXELS / count.coerceAtLeast(1)
                    val pixelScale = sqrt(
                        perPagePixelBudget.toDouble() / (page.width.toLong() * page.height).coerceAtLeast(1L)
                    ).toFloat()
                    val scale = minOf(
                        MAX_PDF_WIDTH.toFloat() / page.width,
                        MAX_PDF_HEIGHT.toFloat() / page.height,
                        pixelScale,
                        2f
                    )
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    images += bitmap
                }
            }
        }
        return ImportedDocumentContent(
            text = "",
            images = images,
            warnings = if (pageCount > MAX_PDF_PAGES) {
                listOf("PDF 共 ${pageCount} 页，本次先解析前 ${MAX_PDF_PAGES} 页")
            } else {
                emptyList()
            }
        )
    }

    private fun readLimited(uri: Uri, limit: Int): ByteArray {
        val input = context.contentResolver.openInputStream(uri) ?: error("无法读取文件")
        input.use {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                total += read
                require(total <= limit) { "文件过大，最大支持 ${limit / 1024 / 1024}MB" }
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val withoutBom = if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) bytes.copyOfRange(3, bytes.size) else bytes
        val utf8 = String(withoutBom, Charsets.UTF_8)
        return if ('\uFFFD' !in utf8) utf8 else String(withoutBom, Charset.forName("GB18030"))
    }

    private fun extractXlsx(bytes: ByteArray): String {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && (
                        entry.name == "xl/sharedStrings.xml" ||
                            entry.name.matches(Regex("xl/worksheets/sheet\\d+\\.xml"))
                        )
                ) {
                    entries[entry.name] = readZipEntryLimited(zip, MAX_UNCOMPRESSED_ENTRY_BYTES)
                }
                zip.closeEntry()
            }
        }
        val shared = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheets = entries.entries
            .filter { it.key.startsWith("xl/worksheets/sheet") }
            .sortedBy { it.key }
        require(sheets.isNotEmpty()) { "XLSX 中没有可读取的工作表" }
        return buildString {
            sheets.forEachIndexed { index, (_, xml) ->
                if (index > 0) appendLine()
                appendLine("# Sheet ${index + 1}")
                append(parseSheet(xml, shared))
            }
        }.take(MAX_EXTRACTED_CHARS)
    }

    /** 微信部分“Excel”下载实际是 UTF-8 表格文本；按文件魔数而非扩展名选择读取器。 @author liujunjie */
    private fun extractSpreadsheet(bytes: ByteArray): String = when {
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() -> extractXlsx(bytes)
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(OLE_SIGNATURE) -> extractXls(bytes)
        else -> decodeText(bytes)
    }

    /** 读取 Excel 97–2003 BIFF8 工作簿，并保留空列位置。 @author liujunjie */
    private fun extractXls(bytes: ByteArray): String {
        val formatter = DataFormatter(Locale.CHINA)
        return HSSFWorkbook(ByteArrayInputStream(bytes)).use { workbook ->
            buildString {
                for (sheetIndex in 0 until workbook.numberOfSheets) {
                    if (sheetIndex > 0) appendLine()
                    appendLine("# Sheet ${sheetIndex + 1}")
                    val sheet = workbook.getSheetAt(sheetIndex)
                    for (row in sheet) {
                        val lastCell = row.lastCellNum.toInt().coerceAtLeast(0)
                        val values = (0 until lastCell).map { column ->
                            formatter.formatCellValue(row.getCell(column))
                                .replace('\t', ' ').replace('\n', ' ')
                        }
                        if (values.any { it.isNotBlank() }) appendLine(values.joinToString("\t"))
                        if (length >= MAX_EXTRACTED_CHARS) break
                    }
                    if (length >= MAX_EXTRACTED_CHARS) break
                }
            }.take(MAX_EXTRACTED_CHARS)
        }
    }

    private fun parseSharedStrings(xml: ByteArray): List<String> {
        val doc = newDocumentBuilder().parse(ByteArrayInputStream(xml))
        val items = doc.getElementsByTagName("si")
        return buildList {
            for (index in 0 until items.length) {
                val item = items.item(index) as? Element ?: continue
                val texts = item.getElementsByTagName("t")
                add(buildString {
                    for (textIndex in 0 until texts.length) append(texts.item(textIndex).textContent)
                })
            }
        }
    }

    private fun parseSheet(xml: ByteArray, shared: List<String>): String {
        val doc = newDocumentBuilder().parse(ByteArrayInputStream(xml))
        val rows = doc.getElementsByTagName("row")
        return buildString {
            for (rowIndex in 0 until rows.length) {
                val row = rows.item(rowIndex) as? Element ?: continue
                val cells = row.getElementsByTagName("c")
                val values = mutableListOf<String>()
                for (cellIndex in 0 until cells.length) {
                    val cell = cells.item(cellIndex) as? Element ?: continue
                    val columnIndex = xlsxColumnIndex(cell.getAttribute("r"))
                    while (values.size < columnIndex) values += ""
                    val type = cell.getAttribute("t")
                    val raw = when (type) {
                        "inlineStr" -> cell.getElementsByTagName("t").item(0)?.textContent.orEmpty()
                        else -> cell.getElementsByTagName("v").item(0)?.textContent.orEmpty()
                    }
                    val value = if (type == "s") raw.toIntOrNull()?.let(shared::getOrNull).orEmpty() else raw
                    values += value.replace('\t', ' ').replace('\n', ' ')
                }
                if (values.any { it.isNotBlank() }) appendLine(values.joinToString("\t"))
                if (length >= MAX_EXTRACTED_CHARS) return@buildString
            }
        }.take(MAX_EXTRACTED_CHARS)
    }

    private fun xlsxColumnIndex(reference: String): Int {
        val letters = reference.takeWhile(Char::isLetter).uppercase()
        if (letters.isBlank()) return 0
        return letters.fold(0) { value, char -> value * 26 + (char - 'A' + 1) } - 1
    }

    private fun newDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        // Android 的内置 JAXP 实现不支持 setXIncludeAware，即使传 false 也会抛 UnsupportedOperationException。
        isExpandEntityReferences = false
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature("http://xml.org/sax/features/external-general-entities", false)
        setFeature("http://xml.org/sax/features/external-parameter-entities", false)
    }.newDocumentBuilder()

    private fun readZipEntryLimited(zip: ZipInputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            total += read
            require(total <= limit) { "XLSX 内部数据异常过大" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun detectKind(name: String, mime: String): ImportDocumentKind {
        val lower = name.lowercase()
        return when {
            mime.startsWith("image/") -> ImportDocumentKind.IMAGE
            mime == "application/pdf" || lower.endsWith(".pdf") -> ImportDocumentKind.PDF
            mime in CSV_MIME_TYPES || lower.endsWith(".csv") -> ImportDocumentKind.CSV
            mime == XLS_MIME || lower.endsWith(".xls") -> ImportDocumentKind.XLS
            mime == XLSX_MIME || lower.endsWith(".xlsx") -> ImportDocumentKind.XLSX
            else -> ImportDocumentKind.UNKNOWN
        }
    }

    private companion object {
        const val MAX_TEXT_FILE_BYTES = 5 * 1024 * 1024
        const val MAX_XLSX_BYTES = 20 * 1024 * 1024
        const val MAX_XLS_BYTES = 20 * 1024 * 1024
        const val MAX_EXTRACTED_CHARS = 100_000
        const val MAX_UNCOMPRESSED_ENTRY_BYTES = 20 * 1024 * 1024
        const val MAX_IMAGE_SIDE = 2_048
        const val MAX_PDF_WIDTH = 1_600
        const val MAX_PDF_HEIGHT = 2_200
        const val MAX_PDF_PAGES = 12
        const val MAX_PDF_TOTAL_PIXELS = 16_000_000L
        const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        const val XLS_MIME = "application/vnd.ms-excel"
        val OLE_SIGNATURE = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
        )
        val CSV_MIME_TYPES = setOf("text/csv", "text/comma-separated-values", "application/csv")
    }
}
