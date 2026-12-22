package com.patriziopezzilli.mypantry.core.export

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class XLSXWriterTest {
    @Test
    fun writesValidXlsxZipWithAllRequiredEntries() {
        val wb = XLSXWorkbook(
            title = "TestPantry",
            sheets = listOf(
                XLSXWorkbook.Sheet(
                    name = "Prodotti",
                    columns = listOf(
                        XLSXWorkbook.Column("Nome", 24.0),
                        XLSXWorkbook.Column("Prezzo", 12.0),
                        XLSXWorkbook.Column("Congelato", 10.0)
                    ),
                    rows = listOf(
                        listOf(
                            XLSXWorkbook.Cell.Text("Latte & <Pane>"),
                            XLSXWorkbook.Cell.Number(2.49),
                            XLSXWorkbook.Cell.Bool(false)
                        )
                    )
                )
            )
        )

        val bytes = XLSXWriter().data(wb)
        val entryNames = mutableListOf<String>()
        var sheetXml = ""

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryNames.add(entry.name)
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    sheetXml = zis.bufferedReader().readText()
                }
                zis.closeEntry()
            }
        }

        assertTrue("[Content_Types].xml" in entryNames)
        assertTrue("xl/workbook.xml" in entryNames)
        assertTrue("xl/styles.xml" in entryNames)
        assertTrue("xl/worksheets/sheet1.xml" in entryNames)
        assertTrue(sheetXml.contains("Latte &amp; &lt;Pane&gt;"))
        assertTrue(sheetXml.contains("2.49"))
    }
}
