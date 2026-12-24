package io.legado.app.model.localBook

import io.legado.app.utils.HtmlFormatter
import org.jsoup.nodes.TextNode
import org.jsoup.select.Elements

internal object EpubTextContentFormatter {

    fun format(elements: Elements, removeRubyAnnotations: Boolean): String {
        elements.select("title,script,style,link,meta").remove()
        elements.select("[style*=display:none], [style*=display: none], [hidden]").remove()
        elements.select("img[src=\"cover.jpeg\"]").forEachIndexed { index, image ->
            if (index > 0) image.remove()
        }
        elements.select("img").forEach { image ->
            val src = image.attr("src")
            if (src.isBlank()) {
                image.remove()
                return@forEach
            }
            image.clearAttributes()
            image.attr("src", src)
        }
        // Keep rows and cell boundaries in the text reader, where HTML table layout is unavailable.
        elements.select("table > caption").tagName("div")
        elements.select("table > tr, table > thead > tr, table > tbody > tr, table > tfoot > tr")
            .forEach { row ->
                row.children().filter { it.normalName() == "td" || it.normalName() == "th" }
                    .forEachIndexed { index, cell ->
                        cell.tagName("span")
                        if (index != 0) cell.before(TextNode(" | "))
                    }
                row.tagName("div")
            }
        if (removeRubyAnnotations) {
            elements.select("ruby").forEach { ruby ->
                ruby.select("rp,rt").remove()
                val textNode = TextNode(ruby.text())
                ruby.replaceWith(textNode)
                val previous = textNode.previousSibling()
                val next = textNode.nextSibling()
                when {
                    previous is TextNode && next is TextNode -> {
                        previous.text(previous.text() + textNode.text() + next.text())
                        textNode.remove()
                        next.remove()
                    }

                    previous is TextNode -> {
                        previous.text(previous.text() + textNode.text())
                        textNode.remove()
                    }

                    next is TextNode -> {
                        textNode.text(textNode.text() + next.text())
                        next.remove()
                    }
                }
            }
        } else {
            elements.select("ruby > rt, ruby > rtc > rt").forEach { annotation ->
                // Publishers often omit rp because CSS renders the pronunciation above the base.
                if (annotation.previousElementSibling()?.normalName() != "rp") {
                    annotation.before(TextNode("("))
                }
                if (annotation.nextElementSibling()?.normalName() != "rp") {
                    annotation.after(TextNode(")"))
                }
            }
        }
        return HtmlFormatter.formatKeepImg(elements.outerHtml())
    }
}
