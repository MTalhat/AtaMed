package com.talha.atamed.data.parser

import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

object SharedStrings {
    internal fun localTag(name: String?): String = name?.substringAfter(':').orEmpty()

    fun parse(
        input: InputStream,
        parserFactory: () -> XmlPullParser,
    ): List<String> {
        val parser = parserFactory()
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        } catch (_: Exception) {
            // Some pull parser implementations ignore this toggle.
        }
        parser.setInput(input, "UTF-8")

        val strings = ArrayList<String>(2048)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localTag(parser.name) == "si") {
                strings.add(readRichTextContainer(parser, containerTag = "si"))
            }
            event = parser.next()
        }
        return strings
    }

    /**
     * Reads text from an OOXML `<is>` inline-string element (positioned at START_TAG of `is`),
     * concatenating `<t>` runs while skipping `<rPh>` phonetic pronunciation runs.
     */
    fun readInlineString(parser: XmlPullParser): String =
        readRichTextContainer(parser, containerTag = "is")

    private fun readRichTextContainer(parser: XmlPullParser, containerTag: String): String {
        val sb = StringBuilder()
        var phoneticDepth = 0
        var inText = false

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localTag(parser.name)
                    if (tag == "rPh") {
                        phoneticDepth++
                    } else if (tag == "t" && phoneticDepth == 0) {
                        inText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText && phoneticDepth == 0 && parser.text != null) {
                        sb.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localTag(parser.name)
                    if (tag == "rPh" && phoneticDepth > 0) {
                        phoneticDepth--
                    } else if (tag == "t") {
                        inText = false
                    } else if (tag == containerTag) {
                        break
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }
}
