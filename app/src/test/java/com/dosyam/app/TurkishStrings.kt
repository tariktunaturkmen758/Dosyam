package com.dosyam.app

import com.dosyam.app.core.i18n.AppLanguage
import org.junit.rules.ExternalResource
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Birim testlerinde Android kaynakları yüklenmez: `str()` / `plural()` metinleri values-tr/strings.xml'den okunur,
 * böylece testler kullanıcının gördüğü Türkçe cümleleri doğrular. Kullanım: `@get:Rule val tr = TurkishStrings()`.
 */
class TurkishStrings : ExternalResource() {
    private var oldLocale: Locale = Locale.getDefault()

    override fun before() {
        oldLocale = Locale.getDefault()
        Locale.setDefault(TR)
        AppLanguage.testResolver = { id, quantity, args ->
            val fmt = if (quantity == null) strings.getValue(id) else plurals.getValue(id).let { it[if (quantity == 1) "one" else "other"] ?: it.getValue("other") }
            if (args.isEmpty() && quantity == null) fmt else String.format(TR, fmt, *args)
        }
    }

    override fun after() {
        AppLanguage.testResolver = null
        Locale.setDefault(oldLocale)
    }

    companion object {
        val TR: Locale = Locale.forLanguageTag("tr-TR")

        private val xml by lazy {
            val f = listOf("src/main/res/values-tr/strings.xml", "app/src/main/res/values-tr/strings.xml").map(::File).first { it.exists() }
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
        }

        private fun ids(kind: String): Map<String, Int> =
            Class.forName("com.dosyam.app.R\$$kind").fields.associate { it.name to it.getInt(null) }

        private fun unescape(s: String) = s.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n").replace("\\@", "@").replace("\\?", "?")

        val strings: Map<Int, String> by lazy {
            val byName = ids("string")
            val nodes = xml.getElementsByTagName("string")
            (0 until nodes.length).map { nodes.item(it) as Element }.mapNotNull { e ->
                byName[e.getAttribute("name")]?.let { it to unescape(e.textContent) }
            }.toMap()
        }

        val plurals: Map<Int, Map<String, String>> by lazy {
            val byName = ids("plurals")
            val nodes = xml.getElementsByTagName("plurals")
            (0 until nodes.length).map { nodes.item(it) as Element }.mapNotNull { e ->
                val items = e.getElementsByTagName("item")
                val forms = (0 until items.length).map { items.item(it) as Element }.associate { it.getAttribute("quantity") to unescape(it.textContent) }
                byName[e.getAttribute("name")]?.let { it to forms }
            }.toMap()
        }
    }
}
