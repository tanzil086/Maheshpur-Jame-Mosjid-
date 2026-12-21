package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.model.DonationEntity
import com.example.data.model.ExpenseRecordEntity
import com.example.data.model.IncomeRecordEntity
import com.example.data.model.MusalliEntity
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.math.BigDecimal
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportMusalliRow(
    val rowIndex: Int,
    val name: String,
    val fatherName: String,
    val address: String,
    val phone: String,
    val isDuplicate: Boolean = false,
    val isInvalid: Boolean = false,
    val errorNote: String = ""
)

sealed class SpreadsheetParseResult {
    data class Success(val rows: List<ImportMusalliRow>, val fileTypeLabel: String) : SpreadsheetParseResult()
    data class Error(val messageBn: String) : SpreadsheetParseResult()
}

object CsvExcelHelper {
    private const val UTF8_BOM = "\uFEFF"
    private const val MAX_ZIP_ENTRY_BYTES = 15L * 1024L * 1024L // 15 MB per XML entry guard
    private const val MAX_TOTAL_BYTES = 25L * 1024L * 1024L // 25 MB total input guard

    private fun escapeCsv(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    /**
     * Reads any picked spreadsheet (.xlsx, .xlxs typo, .csv, .tsv, .txt) safely from a SAF Uri.
     * Detects ZIP magic bytes for .xlsx and OLE2 magic bytes for legacy binary .xls regardless of extension.
     */
    fun parseSpreadsheetMusallis(
        context: Context,
        uri: Uri,
        existingPhones: Set<String>
    ): SpreadsheetParseResult {
        return try {
            val fileName = getDisplayName(context, uri).lowercase()
            val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_TOTAL_BYTES) }
                ?: return SpreadsheetParseResult.Error("ফাইলটি পড়া যায়নি। আবার চেষ্টা করুন।")

            if (bytes.isEmpty()) {
                return SpreadsheetParseResult.Error("নির্বাচিত ফাইলটি খালি।")
            }

            // Detect ZIP/OpenXML magic header (PK\x03\x04) — covers .xlsx and misnamed .xlxs files
            val isZip = bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

            // Detect legacy binary Excel (.xls OLE2 Compound Document: D0 CF 11 E0)
            val isLegacyXls = bytes.size >= 4 &&
                bytes[0] == 0xD0.toByte() &&
                bytes[1] == 0xCF.toByte() &&
                bytes[2] == 0x11.toByte() &&
                bytes[3] == 0xE0.toByte()

            when {
                isLegacyXls || (fileName.endsWith(".xls") && !isZip) -> {
                    SpreadsheetParseResult.Error(
                        "পুরাতন .xls ফরম্যাট সরাসরি সমর্থিত নয়। অনুগ্রহ করে Excel বা Google Sheets থেকে Save As → .xlsx অথবা CSV (UTF-8) করে আপলোড করুন।"
                    )
                }
                isZip || fileName.endsWith(".xlsx") || fileName.endsWith(".xlxs") -> {
                    val grid = parseXlsxGrid(bytes)
                    if (grid.isEmpty()) {
                        SpreadsheetParseResult.Error("Excel (.xlsx) ফাইলের প্রথম শিটে কোনো তথ্য পাওয়া যায়নি।")
                    } else {
                        val rows = mapGridToMusalliRows(grid, existingPhones)
                        SpreadsheetParseResult.Success(rows, "Excel (.xlsx)")
                    }
                }
                else -> {
                    val text = decodeTextSmart(bytes)
                    val rows = parseCsvMusallis(text, existingPhones)
                    if (rows.isEmpty()) {
                        SpreadsheetParseResult.Error("CSV ফাইলে কোনো বৈধ সারি পাওয়া যায়নি।")
                    } else {
                        SpreadsheetParseResult.Success(rows, "CSV/Text")
                    }
                }
            }
        } catch (e: IllegalArgumentException) {
            SpreadsheetParseResult.Error(e.message ?: "ফাইলের আকার বা ফরম্যাট গ্রহণযোগ্য নয়।")
        } catch (e: Exception) {
            SpreadsheetParseResult.Error("ফাইল পড়া যায়নি: ${e.localizedMessage ?: "অজানা ত্রুটি"}। ফাইলটি .xlsx বা CSV (UTF-8) কি না যাচাই করুন।")
        }
    }

    /**
     * Re-validates an edited list of preview rows for invalid fields and duplicate phone numbers.
     */
    fun revalidateRows(rows: List<ImportMusalliRow>, existingPhones: Set<String>): List<ImportMusalliRow> {
        val seenInBatch = mutableSetOf<String>()
        return rows.mapIndexed { idx, r ->
            val name = r.name.trim()
            val father = r.fatherName.trim()
            val address = r.address.trim()
            val phone = normalizeCellPhone(r.phone)
            buildValidatedRow(idx + 1, name, father, address, phone, existingPhones, seenInBatch)
        }
    }

    fun parseCsvMusallis(rawText: String, existingPhones: Set<String>): List<ImportMusalliRow> {
        val cleanText = rawText.removePrefix(UTF8_BOM)
        val lines = cleanText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines.first())
        val grid = lines.map { splitCsvLine(it, delimiter) }
        return mapGridToMusalliRows(grid, existingPhones)
    }

    private fun detectDelimiter(headerOrFirstLine: String): Char = when {
        headerOrFirstLine.contains('\t') -> '\t'
        headerOrFirstLine.contains(';') && !headerOrFirstLine.contains(',') -> ';'
        else -> ','
    }

    private data class ColumnMap(
        val nameIdx: Int,
        val fatherIdx: Int,
        val addressIdx: Int,
        val phoneIdx: Int,
        val hasHeaderRow: Boolean
    )

    private fun detectColumnMap(firstRow: List<String>): ColumnMap {
        val normalized = firstRow.map { it.trim().lowercase() }
        var nameIdx = -1
        var fatherIdx = -1
        var addressIdx = -1
        var phoneIdx = -1

        normalized.forEachIndexed { idx, cell ->
            if (cell.isEmpty()) return@forEachIndexed
            when {
                fatherIdx == -1 && (
                    cell.contains("পিতা") || cell.contains("বাবা") || cell.contains("father") ||
                        cell.contains("s/o") || cell.contains("care of")
                    ) -> fatherIdx = idx
                phoneIdx == -1 && (
                    cell.contains("মোবাইল") || cell.contains("ফোন") || cell.contains("নাম্বার") ||
                        cell.contains("নম্বর") || cell.contains("phone") || cell.contains("mobile") ||
                        cell.contains("contact") || cell.contains("cell") || cell.contains("number") ||
                        cell.contains("tel")
                    ) -> phoneIdx = idx
                addressIdx == -1 && (
                    cell.contains("ঠিকানা") || cell.contains("গ্রাম") || cell.contains("পাড়া") ||
                        cell.contains("address") || cell.contains("village") || cell.contains("area")
                    ) -> addressIdx = idx
                nameIdx == -1 && (
                    cell.contains("মুসল্লি") || cell.contains("নাম") || cell.contains("name")
                    ) && !cell.contains("পিতা") && !cell.contains("father") -> nameIdx = idx
            }
        }

        val hasHeader = (nameIdx != -1 || phoneIdx != -1 || fatherIdx != -1 || addressIdx != -1)
        return if (hasHeader) {
            ColumnMap(
                nameIdx = if (nameIdx != -1) nameIdx else 0,
                fatherIdx = fatherIdx,
                addressIdx = addressIdx,
                phoneIdx = if (phoneIdx != -1) phoneIdx else 3,
                hasHeaderRow = true
            )
        } else {
            // Default positional order: Name, Father's Name, Address, Phone
            ColumnMap(nameIdx = 0, fatherIdx = 1, addressIdx = 2, phoneIdx = 3, hasHeaderRow = false)
        }
    }

    private fun mapGridToMusalliRows(
        grid: List<List<String>>,
        existingPhones: Set<String>
    ): List<ImportMusalliRow> {
        val nonEmptyRows = grid.filter { row -> row.any { it.isNotBlank() } }
        if (nonEmptyRows.isEmpty()) return emptyList()

        val colMap = detectColumnMap(nonEmptyRows.first())
        val startIndex = if (colMap.hasHeaderRow) 1 else 0
        val seenInBatch = mutableSetOf<String>()
        val result = mutableListOf<ImportMusalliRow>()

        for (i in startIndex until nonEmptyRows.size) {
            val cols = nonEmptyRows[i]
            val name = cols.getOrNull(colMap.nameIdx)?.trim().orEmpty()
            val father = if (colMap.fatherIdx >= 0) cols.getOrNull(colMap.fatherIdx)?.trim().orEmpty() else ""
            val address = if (colMap.addressIdx >= 0) cols.getOrNull(colMap.addressIdx)?.trim().orEmpty() else ""
            val rawPhone = cols.getOrNull(colMap.phoneIdx)?.trim().orEmpty()
            val phone = normalizeCellPhone(rawPhone)

            if (name.isBlank() && father.isBlank() && address.isBlank() && phone.isBlank()) continue
            result.add(buildValidatedRow(i + 1, name, father, address, phone, existingPhones, seenInBatch))
        }
        return result
    }

    private fun buildValidatedRow(
        rowIndex: Int,
        name: String,
        father: String,
        address: String,
        phone: String,
        existingPhones: Set<String>,
        seenInBatch: MutableSet<String>
    ): ImportMusalliRow {
        val missingName = name.isBlank()
        val badPhone = phone.length < 6
        val dupExisting = !badPhone && existingPhones.contains(phone)
        val dupInBatch = !badPhone && !seenInBatch.add(phone)

        val error = when {
            missingName && badPhone -> "নাম ও মোবাইল নম্বর অনুপস্থিত"
            missingName -> "নাম অনুপস্থিত"
            badPhone -> "সঠিক মোবাইল নম্বর নেই"
            dupExisting -> "ডেটাবেসে আগেই আছে (Duplicate)"
            dupInBatch -> "এই ফাইলেই পুনরায় আছে (Duplicate)"
            else -> ""
        }

        return ImportMusalliRow(
            rowIndex = rowIndex,
            name = name,
            fatherName = father,
            address = address,
            phone = phone,
            isDuplicate = dupExisting || dupInBatch,
            isInvalid = missingName || badPhone,
            errorNote = error
        )
    }

    private fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '০'..'৯') sb.append(('0'.code + (ch - '০')).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Converts Excel numeric/scientific strings (e.g., "1.712345678E9" or "1712345678.0")
     * and Bengali digits into clean normalized phone numbers.
     */
    private fun normalizeCellPhone(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val english = toAsciiDigits(trimmed)
        val cleaned = if (english.contains('E', ignoreCase = true) || english.endsWith(".0")) {
            try {
                BigDecimal(english).toPlainString().substringBefore('.')
            } catch (_: Exception) {
                english
            }
        } else {
            english
        }
        return BanglaUtils.normalizePhone(cleaned)
    }

    /**
     * Native lightweight .xlsx reader using ZipInputStream + XmlPullParser.
     * Supports sharedStrings.xml, inlineStr, str, numeric cells, and sparse cell coordinates (A1, C3, etc.).
     */
    private fun parseXlsxGrid(zipBytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name.replace('\\', '/')
                if (!entry.isDirectory && (
                        entryName.equals("xl/sharedStrings.xml", ignoreCase = true) ||
                            entryName.equals("xl/workbook.xml", ignoreCase = true) ||
                            entryName.startsWith("xl/worksheets/sheet", ignoreCase = true) && entryName.endsWith(".xml", ignoreCase = true) ||
                            entryName.equals("xl/_rels/workbook.xml.rels", ignoreCase = true)
                        )
                ) {
                    entries[entryName] = readBounded(zis, MAX_ZIP_ENTRY_BYTES)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStringsBytes = entries.entries.firstOrNull { it.key.equals("xl/sharedStrings.xml", ignoreCase = true) }?.value
        val sharedStrings = if (sharedStringsBytes != null) parseSharedStrings(sharedStringsBytes) else emptyList()

        // Pick sheet1.xml first, otherwise the lowest-numbered worksheet present
        val sheetEntry = entries.entries
            .filter { it.key.startsWith("xl/worksheets/sheet", ignoreCase = true) && it.key.endsWith(".xml", ignoreCase = true) }
            .minByOrNull { e ->
                val num = e.key.substringAfterLast("sheet").substringBefore(".").toIntOrNull() ?: Int.MAX_VALUE
                num
            }
            ?: throw IllegalArgumentException("Excel ফাইলে কোনো worksheet (sheet1.xml) পাওয়া যায়নি।")

        return parseWorksheetXml(sheetEntry.value, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var insideSi = false
        var insideT = false
        var insidePhonetic = false
        val buffer = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "si" -> {
                            insideSi = true
                            buffer.setLength(0)
                        }
                        "rPh" -> insidePhonetic = true
                        "t" -> if (insideSi && !insidePhonetic) insideT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideT && !insidePhonetic) {
                        buffer.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "t" -> insideT = false
                        "rPh" -> insidePhonetic = false
                        "si" -> {
                            list.add(buffer.toString())
                            insideSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow: MutableList<String>? = null
        var currentColIdx = 0
        var currentCellType = ""
        var insideValue = false
        var insideInlineT = false
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "row" -> {
                            currentRow = mutableListOf()
                            currentColIdx = 0
                        }
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            if (!ref.isNullOrBlank()) {
                                currentColIdx = columnLettersToIndex(ref)
                            }
                            currentCellType = parser.getAttributeValue(null, "t").orEmpty()
                            cellText.setLength(0)
                        }
                        "v" -> insideValue = true
                        "t" -> if (currentCellType == "inlineStr") insideInlineT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideValue || insideInlineT) {
                        cellText.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "v" -> insideValue = false
                        "t" -> insideInlineT = false
                        "c" -> {
                            val raw = cellText.toString().trim()
                            val value = when (currentCellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw == "1") "হ্যাঁ" else "না"
                                else -> raw
                            }.trim()

                            currentRow?.let { row ->
                                while (row.size <= currentColIdx) row.add("")
                                row[currentColIdx] = value
                            }
                            currentColIdx++
                            currentCellType = ""
                        }
                        "row" -> {
                            currentRow?.let { row ->
                                if (row.any { it.isNotBlank() }) rows.add(row)
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun localTagName(name: String?): String =
        name?.substringAfterLast(':')?.lowercase().orEmpty()

    private fun columnLettersToIndex(cellRef: String): Int {
        var result = 0
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                result = result * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                result = result * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (result - 1).coerceAtLeast(0)
    }

    private fun indexToColumnLetters(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun decodeTextSmart(bytes: ByteArray): String {
        return when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16LE"))
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16BE"))
            else -> String(bytes, Charsets.UTF_8)
        }
    }

    private fun readBounded(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalArgumentException("ফাইলটি অত্যন্ত বড়। অনুগ্রহ করে ছোট ফাইল আপলোড করুন।")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun getDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }.orEmpty()
        } catch (_: Exception) {
            uri.lastPathSegment.orEmpty()
        }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    tokens.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        tokens.add(current.toString())
        return tokens
    }

    fun exportMusallisCsv(items: List<MusalliEntity>): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("নাম,পিতার নাম,ঠিকানা,মোবাইল নম্বর")
        items.forEach { m ->
            sb.appendLine("${escapeCsv(m.name)},${escapeCsv(m.fatherName)},${escapeCsv(m.address)},${escapeCsv(m.phone)}")
        }
        return sb.toString()
    }

    /**
     * Generates a genuine OpenXML (.xlsx) workbook with UTF-8 Bengali support using inline strings.
     */
    fun exportMusallisXlsxFile(file: File, items: List<MusalliEntity>): File {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("নাম", "পিতার নাম", "ঠিকানা", "মোবাইল নম্বর"))
        items.forEach { m ->
            rows.add(listOf(m.name, m.fatherName, m.address, m.phone))
        }
        writeSimpleXlsx(file, "মুসল্লি তালিকা", rows)
        return file
    }

    private fun writeSimpleXlsx(file: File, sheetName: String, rows: List<List<String>>) {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        val workbook = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                      xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="${escapeXml(sheetName.take(31))}" sheetId="1" r:id="rId1"/>
              </sheets>
            </workbook>
        """.trimIndent()

        val workbookRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            </Relationships>
        """.trimIndent()

        val sheetBuilder = StringBuilder()
        sheetBuilder.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sheetBuilder.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, cols ->
            val excelRow = rIdx + 1
            sheetBuilder.append("""<row r="$excelRow">""")
            cols.forEachIndexed { cIdx, value ->
                val ref = "${indexToColumnLetters(cIdx)}$excelRow"
                sheetBuilder.append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>""")
            }
            sheetBuilder.append("</row>")
        }
        sheetBuilder.append("</sheetData></worksheet>")

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun put(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rootRels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", workbookRels)
            put("xl/worksheets/sheet1.xml", sheetBuilder.toString())
        }
    }

    fun exportFinancialReportCsv(
        donations: List<DonationEntity>,
        incomes: List<IncomeRecordEntity>,
        expenses: List<ExpenseRecordEntity>
    ): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("ধরন,তারিখ,রসিদ নম্বর,বিবরণ / দাতার নাম,খাত,পরিমাণ (টাকা),অবস্থা,গ্রহণকারী / অনুমোদনকারী")
        incomes.forEach { i ->
            sb.appendLine("আয়,${escapeCsv(i.dateText)},${escapeCsv(i.receiptNumber)},${escapeCsv(i.description)},${escapeCsv(i.category)},${i.amount},${escapeCsv(i.recordStatus)},${escapeCsv(i.receiverName)}")
        }
        expenses.forEach { e ->
            sb.appendLine("ব্যয়,${escapeCsv(e.dateText)},,${escapeCsv(e.description)},${escapeCsv(e.category)},${e.amount},${escapeCsv(e.approvalStatus)},${escapeCsv(e.approvedByName.ifBlank { e.enteredByName })}")
        }
        donations.filter { it.receiptStatus != "ACTIVE" }.forEach { d ->
            sb.appendLine("রসিদ (${d.receiptStatus}),${escapeCsv(d.dateText)},${escapeCsv(d.receiptNumber)},${escapeCsv(d.donorName)},${escapeCsv(d.category)},${d.amount},${escapeCsv(d.receiptStatus)},${escapeCsv(d.cancelReason)}")
        }
        return sb.toString()
    }
}
