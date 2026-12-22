package com.patriziopezzilli.mypantry.core.export

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

data class XLSXWorkbook(
    val sheets: List<Sheet>,
    val title: String = "MyPantry"
) {
    data class Column(val header: String, val width: Double = 16.0)

    sealed class Cell {
        data class Text(val value: String) : Cell()
        data class Number(val value: Double) : Cell()
        data class Date(val millis: Long) : Cell()
        data class DateTime(val millis: Long) : Cell()
        data class Bool(val value: Boolean) : Cell()
        data object Empty : Cell()
    }

    data class Sheet(
        val name: String,
        val columns: List<Column>,
        val rows: List<List<Cell>>
    )
}

class XLSXWriter(
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: Long = System.currentTimeMillis()
) {
    private enum class Style(val index: Int) {
        NORMAL(0),
        DATE(1),
        DATE_TIME(2),
        HEADER(3)
    }

    fun data(workbook: XLSXWorkbook): ByteArray {
        val names = uniqueSheetNames(workbook.sheets.map { it.name })
        val zip = ZipWriter(nowMillis, zone)
        zip.addFile("[Content_Types].xml", contentTypes(workbook.sheets.size).toByteArray(Charsets.UTF_8))
        zip.addFile("_rels/.rels", ROOT_RELS.toByteArray(Charsets.UTF_8))
        zip.addFile("docProps/core.xml", coreProperties(workbook.title).toByteArray(Charsets.UTF_8))
        zip.addFile("docProps/app.xml", APP_PROPS.toByteArray(Charsets.UTF_8))
        zip.addFile("xl/workbook.xml", workbookXML(names).toByteArray(Charsets.UTF_8))
        zip.addFile("xl/_rels/workbook.xml.rels", workbookRels(workbook.sheets.size).toByteArray(Charsets.UTF_8))
        zip.addFile("xl/styles.xml", STYLES_XML.toByteArray(Charsets.UTF_8))
        workbook.sheets.forEachIndexed { index, sheet ->
            zip.addFile("xl/worksheets/sheet${index + 1}.xml", sheetXML(sheet).toByteArray(Charsets.UTF_8))
        }
        return zip.finalizeArchive()
    }

    fun excelSerial(millis: Long): Double {
        val local = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
        val utcMillis = local.atZone(ZoneOffset.UTC)
        val epoch = ZonedDateTime.of(1899, 12, 30, 0, 0, 0, 0, ZoneOffset.UTC)
        val seconds = Duration.between(epoch, utcMillis).seconds.toDouble()
        return seconds / 86_400.0
    }

    private fun sheetXML(sheet: XLSXWorkbook.Sheet): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        if (sheet.columns.isNotEmpty()) {
            sb.append("<cols>")
            sheet.columns.forEachIndexed { idx, col ->
                sb.append("""<col min="${idx + 1}" max="${idx + 1}" width="${col.width}" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")
        val header = sheet.columns.map { XLSXWorkbook.Cell.Text(it.header) }
        (listOf(header) + sheet.rows).forEachIndexed { rowIdx, row ->
            sb.append("""<row r="${rowIdx + 1}">""")
            row.forEachIndexed { colIdx, cell ->
                val ref = columnLetters(colIdx) + (rowIdx + 1)
                sb.append(cellXML(cell, ref, rowIdx == 0))
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        if (sheet.columns.isNotEmpty()) {
            val last = columnLetters(sheet.columns.size - 1) + (sheet.rows.size + 1)
            sb.append("""<autoFilter ref="A1:$last"/>""")
        }
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun cellXML(cell: XLSXWorkbook.Cell, ref: String, isHeader: Boolean): String {
        val style = if (isHeader) """ s="${Style.HEADER.index}"""" else ""
        return when (cell) {
            is XLSXWorkbook.Cell.Text -> """<c r="$ref" t="inlineStr"$style><is><t xml:space="preserve">${escapeXML(cell.value)}</t></is></c>"""
            is XLSXWorkbook.Cell.Number -> """<c r="$ref"$style><v>${formatNumber(cell.value)}</v></c>"""
            is XLSXWorkbook.Cell.Date -> """<c r="$ref" s="${Style.DATE.index}"><v>${formatNumber(floor(excelSerial(cell.millis)))}</v></c>"""
            is XLSXWorkbook.Cell.DateTime -> """<c r="$ref" s="${Style.DATE_TIME.index}"><v>${excelSerial(cell.millis)}</v></c>"""
            is XLSXWorkbook.Cell.Bool -> """<c r="$ref" t="b"$style><v>${if (cell.value) 1 else 0}</v></c>"""
            XLSXWorkbook.Cell.Empty -> """<c r="$ref"$style/>"""
        }
    }

    private fun contentTypes(sheetCount: Int): String {
        val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        sb.append("""<Default Extension="xml" ContentType="application/xml"/>""")
        sb.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        sb.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        sb.append("""<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>""")
        sb.append("""<Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>""")
        for (i in 1..maxOf(sheetCount, 1)) {
            if (i <= sheetCount) {
                sb.append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
        }
        sb.append("</Types>")
        return sb.toString()
    }

    private fun coreProperties(title: String): String {
        val created = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(nowMillis))
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>${escapeXML(title)}</dc:title><dc:creator>MyPantry</dc:creator><dcterms:created xsi:type="dcterms:W3CDTF">$created</dcterms:created></cp:coreProperties>"""
    }

    private fun workbookXML(names: List<String>): String {
        val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        names.forEachIndexed { idx, name ->
            sb.append("""<sheet name="${escapeXML(name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        sb.append("</sheets>")
        if (names.isNotEmpty()) {
            sb.append("<definedNames>")
            names.forEachIndexed { idx, name ->
                val quoted = "'${name.replace("'", "''")}'"
                sb.append("""<definedName name="_xlnm._FilterDatabase" localSheetId="$idx" hidden="1">${escapeXML(quoted)}!${'$'}A${'$'}1</definedName>""")
            }
            sb.append("</definedNames>")
        }
        sb.append("</workbook>")
        return sb.toString()
    }

    private fun workbookRels(sheetCount: Int): String {
        val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 0 until sheetCount) {
            sb.append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
        }
        sb.append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        sb.append("</Relationships>")
        return sb.toString()
    }

    companion object {
        fun columnLetters(index: Int): String {
            var num = index + 1
            val sb = StringBuilder()
            while (num > 0) {
                val rem = (num - 1) % 26
                sb.insert(0, ('A'.code + rem).toChar())
                num = (num - 1) / 26
            }
            return sb.toString()
        }

        fun escapeXML(text: String): String {
            val sb = StringBuilder(text.length)
            var i = 0
            while (i < text.length) {
                val cp = text.codePointAt(i)
                when (cp) {
                    '&'.code -> sb.append("&amp;")
                    '<'.code -> sb.append("&lt;")
                    '>'.code -> sb.append("&gt;")
                    '"'.code -> sb.append("&quot;")
                    '\''.code -> sb.append("&apos;")
                    else -> {
                        val legal = cp == 0x9 || cp == 0xA || cp == 0xD ||
                            (cp in 0x20..0xD7FF) || (cp in 0xE000..0xFFFD) || cp >= 0x10000
                        if (legal) sb.appendCodePoint(cp)
                    }
                }
                i += Character.charCount(cp)
            }
            return sb.toString()
        }

        fun uniqueSheetNames(names: List<String>): List<String> {
            val used = mutableSetOf<String>()
            val forbidden = setOf('[', ']', ':', '*', '?', '/', '\\')
            return names.map { name ->
                var base = name.filter { it !in forbidden }.take(31)
                if (base.isBlank()) base = "Sheet"
                var candidate = base
                var counter = 2
                while (!used.add(candidate.lowercase())) {
                    val suffix = " ($counter)"
                    candidate = base.take(31 - suffix.length) + suffix
                    counter++
                }
                candidate
            }
        }

        fun formatNumber(value: Double): String =
            if (round(value) == value && abs(value) < 1e15) value.toLong().toString() else value.toString()

        private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/package/2006/relationships/extended-properties" Target="docProps/app.xml"/></Relationships>"""
        private const val APP_PROPS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"><Application>MyPantry</Application></Properties>"""
        private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="2"><numFmt numFmtId="164" formatCode="dd/mm/yyyy"/><numFmt numFmtId="165" formatCode="dd/mm/yyyy hh:mm"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFE3EFE5"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="4"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
    }
}
