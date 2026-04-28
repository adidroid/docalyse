package fileExtract

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.io.File
object PdfPageRenderer {

    fun renderPages(file: File): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()

        val pfd = ParcelFileDescriptor.open(
            file,
            ParcelFileDescriptor.MODE_READ_ONLY
        )

        val renderer = PdfRenderer(pfd)

        for (i in 0 until renderer.pageCount) {
            val page = renderer.openPage(i)

            val bitmap = Bitmap.createBitmap(
                page.width,
                page.height,
                Bitmap.Config.ARGB_8888
            )

            page.render(
                bitmap,
                null,
                null,
                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
            )

            bitmaps.add(bitmap)
            page.close()
        }

        renderer.close()
        pfd.close()

        return bitmaps
    }
}





class PdfOcrExtractor {

    private val recognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extractFromPdf(file: File): List<TextBlock> {
        val pages = PdfPageRenderer.renderPages(file)
        val blocks = mutableListOf<TextBlock>()

        pages.forEachIndexed { index, bitmap ->
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = recognizer.process(image).await()

            if (result.text.isNotBlank()) {
                blocks.add(
                    TextBlock(
                        text = result.text,
                        page = index + 1
                    )
                )
            }
        }

        return blocks
    }
}

