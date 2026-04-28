package fileExtract

import org.dhatim.fastexcel.reader.ReadableWorkbook
import java.io.File

class XlsxFileExtractor : FileDocumentExtractor {

    override fun canHandle(mimeType: String, extension: String): Boolean {
        return extension == "xlsx" ||
                mimeType == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }

    override suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument {

        val text = StringBuilder()

        ReadableWorkbook(file).use { wb ->
            wb.sheets.forEach { sheet ->
                sheet.openStream().use { rows ->
                    rows.forEach { row ->
                        row.forEach { cell ->
                            text.append(cell.text).append(" ")
                        }
                        text.append("\n")
                    }
                }
            }
        }

        return ExtractedDocument(
            sourceUri = file.toURI(),
            mimeType = mimeType,
            textBlocks = listOf(TextBlock(text = text.toString()))
        )
    }
}
