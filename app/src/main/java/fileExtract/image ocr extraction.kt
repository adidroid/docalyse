package fileExtract
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.io.File

class ImageOcrFileExtractor : FileDocumentExtractor {

    private val recognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override fun canHandle(
        mimeType: String,
        extension: String
    ): Boolean {
        return mimeType.startsWith("image/") ||
                extension in listOf("jpg", "jpeg", "png", "webp")
    }

    override suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument {

        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            ?: return ExtractedDocument(
                sourceUri = file.toURI(),
                mimeType = mimeType,
                textBlocks = emptyList(),
                warnings = listOf("Failed to decode image")
            )

        val image = InputImage.fromBitmap(bitmap, 0)
        val result = recognizer.process(image).await()

        val blocks = result.textBlocks.map {
            TextBlock(
                text = it.text,
                confidence = null
            )
        }

        return ExtractedDocument(
            sourceUri = file.toURI(),
            mimeType = mimeType,
            textBlocks = blocks
        )
    }
}
