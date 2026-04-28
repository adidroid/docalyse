package fileExtract

import java.io.File
import java.util.zip.ZipFile
import org.xmlpull.v1.XmlPullParserFactory

class DocxFileExtractor : FileDocumentExtractor {

    override fun canHandle(mimeType: String, extension: String): Boolean {
        return extension == "docx" ||
                mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    }

    override suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument {

        val text = StringBuilder()

        ZipFile(file).use { zip ->
            val entry = zip.getEntry("word/document.xml")
                ?: return emptyDoc(file, mimeType)

            zip.getInputStream(entry).use { input ->
                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(input, null)

                var event = parser.eventType
                while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                    if (event == org.xmlpull.v1.XmlPullParser.TEXT) {
                        text.append(parser.text).append(' ')
                    }
                    event = parser.next()
                }
            }
        }

        return ExtractedDocument(
            sourceUri = file.toURI(),
            mimeType = mimeType,
            textBlocks = listOf(TextBlock(text = text.toString()))
        )
    }

    private fun emptyDoc(file: File, mime: String) =
        ExtractedDocument(file.toURI(), mime, emptyList(), listOf("Empty DOCX"))
}

