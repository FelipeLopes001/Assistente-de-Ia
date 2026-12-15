package br.com.meuassistenteia

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class DocumentReader(private val context: Context) {
    companion object {
        const val MAX_FILE_BYTES = 10 * 1024 * 1024
        const val MAX_TEXT_CHARS = 35_000
        const val MAX_ATTACHMENTS = 3
    }

    fun read(uri: Uri): AttachedDocument {
        val resolver = context.contentResolver
        val metadata = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        val name = metadata?.take(160) ?: "anexo"
        val mime = resolver.getType(uri).orEmpty().lowercase()
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                require(total <= MAX_FILE_BYTES) { "O arquivo " + name + " excede 10 MB." }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: throw IllegalArgumentException("Não foi possível abrir o arquivo.")
        val extension = name.substringAfterLast('.', "").lowercase()
        val text = when {
            mime == "application/pdf" || extension == "pdf" -> readPdf(bytes)
            extension == "docx" || mime.contains("wordprocessingml") -> readDocx(bytes)
            mime.startsWith("text/") || extension in setOf("txt", "md", "csv", "json", "xml", "log") ->
                String(bytes, Charsets.UTF_8)
            else -> throw IllegalArgumentException("Formato não suportado: " + name + ". Use TXT, MD, CSV, JSON, PDF ou DOCX.")
        }
        return AttachedDocument(name, SecurityGuards.boundedText(text, MAX_TEXT_CHARS), mime)
    }

    private fun readPdf(bytes: ByteArray): String {
        PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            require(document.numberOfPages <= 200) { "O PDF ultrapassa o limite de 200 páginas." }
            return PDFTextStripper().getText(document)
        }
    }

    private fun readDocx(bytes: ByteArray): String {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") {
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    var total = 0
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= 5 * 1024 * 1024) { "Documento DOCX descompactado excede o limite." }
                        output.write(buffer, 0, read)
                    }
                    return String(output.toByteArray(), Charsets.UTF_8)
                        .replace(Regex("<w:tab[^>]*/>"), " ")
                        .replace(Regex("</w:p>"), "\n")
                        .replace(Regex("<[^>]+>"), " ")
                        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                        .replace(Regex("\\s+"), " ")
                }
            }
        }
        throw IllegalArgumentException("O DOCX não contém word/document.xml.")
    }
}
