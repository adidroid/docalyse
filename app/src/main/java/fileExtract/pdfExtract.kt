package fileExtract

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
class PdfTextFileExtractor : FileDocumentExtractor {

    override fun canHandle(
        mimeType: String,
        extension: String
    ): Boolean {
        return extension.lowercase() == "pdf" ||
                mimeType.contains("pdf", ignoreCase = true)
    }

    override suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument {

        val textBlocks = mutableListOf<TextBlock>()
        val warnings = mutableListOf<String>()

        val pfd = ParcelFileDescriptor.open(
            file,
            ParcelFileDescriptor.MODE_READ_ONLY
        )

        val renderer = PdfRenderer(pfd)
        val pageCount = renderer.pageCount   // ✅ read early

        for (pageIndex in 0 until pageCount) {
            val pageText =
                PdfTextExtractorUtil.extractTextFromPage(file, pageIndex)

            if (pageText.isNotBlank()) {
                textBlocks.add(
                    TextBlock(
                        text = pageText,
                        page = pageIndex + 1
                    )
                )
            }
        }

        renderer.close()
        pfd.close()

        if (textBlocks.isEmpty()) {
            val ocrBlocks = PdfOcrExtractor().extractFromPdf(file)

            if (ocrBlocks.isNotEmpty()) {
                return ExtractedDocument(
                    sourceUri = file.toURI(),
                    mimeType = mimeType,
                    textBlocks = ocrBlocks,
                    warnings = listOf("Text extracted using OCR")
                )
            } else {
                warnings.add("No text found even after OCR")
            }
        }


        return ExtractedDocument(
            sourceUri = file.toURI(),
            mimeType = mimeType,
            textBlocks = textBlocks,
            metadata = DocumentMetadata(
                pageCount = pageCount    // ✅ safe
            ),
            warnings = warnings
        )
    }
}






object PdfTextExtractorUtil {

    fun extractTextFromPage(
        file: File,
        pageIndex: Int
    ): String {
        PDDocument.load(file).use { document ->
            val stripper = PDFTextStripper()
            stripper.startPage = pageIndex + 1
            stripper.endPage = pageIndex + 1
            return stripper.getText(document).trim()
        }
    }
}

