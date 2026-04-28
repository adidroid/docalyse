package webScraping

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

// print the source HTML of the target page

suspend fun scrapeWebsite(): Result<List<String>> = withContext(Dispatchers.IO) {
    try {
        val document = Jsoup.connect("https://stackoverflow.com/questions/2169294/how-to-add-manifest-permission-to-an-application")
            .userAgent("Mozilla/5.0")
            .header("Accept-Language", "en-US,en;q=0.9")
            .timeout(15_000)
            .get()

        val titles = document.select("h1 a")
            .map { it.text() }

        Result.success(titles)

    } catch (e: Exception) {
        Result.failure(e)
    }
}



