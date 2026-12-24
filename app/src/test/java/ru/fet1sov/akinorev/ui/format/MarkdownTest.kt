package ru.fet1sov.akinorev.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {
    @Test
    fun parsesHeadingsParagraphsAndRules() {
        val blocks = parseMarkdown("# Title\n\nHello `world`\n\n---")
        assertEquals(3, blocks.size)
        val heading = blocks[0] as MarkdownBlock.Heading
        assertEquals(1, heading.level)
        assertEquals("Title", (heading.nodes.single() as InlineNode.Text).text)
        val paragraph = blocks[1] as MarkdownBlock.Paragraph
        assertTrue(paragraph.nodes.any { it is InlineNode.Text && it.code })
        assertEquals(MarkdownBlock.HorizontalRule, blocks[2])
    }

    @Test
    fun parsesListsQuotesAndCodeBlocks() {
        val source = """
            - one
            - two **bold**
            1. first
            > quote line
            ```kotlin
            val x = 1 // comment
            ```
        """.trimIndent()
        val blocks = parseMarkdown(source)
        val items = blocks.filterIsInstance<MarkdownBlock.ListItem>()
        assertEquals(3, items.size)
        assertFalse(items[0].ordered)
        assertTrue(items[2].ordered)
        assertEquals(1, items[2].number)
        val bold = items[1].nodes.filterIsInstance<InlineNode.Text>().single { it.bold }
        assertEquals("bold", bold.text)
        val quote = blocks.filterIsInstance<MarkdownBlock.Quote>().single()
        assertEquals("quote line", (quote.lines.single().single() as InlineNode.Text).text)
        val code = blocks.filterIsInstance<MarkdownBlock.CodeBlock>().single()
        assertEquals("kotlin", code.language)
        assertTrue(code.code.contains("val x = 1"))
    }

    @Test
    fun inlineSupportsLinksBoldItalicAndCode() {
        val nodes = parseInline("see **bold** and *it* [site](https://example.com) `code`")
        assertTrue(nodes.filterIsInstance<InlineNode.Text>().any { it.bold })
        assertTrue(nodes.filterIsInstance<InlineNode.Text>().any { it.italic })
        assertTrue(nodes.filterIsInstance<InlineNode.Text>().any { it.link == "https://example.com" })
        assertTrue(nodes.filterIsInstance<InlineNode.Text>().any { it.code })
        val dangerous = parseInline("[x](javascript:alert(1))")
        assertTrue(dangerous.filterIsInstance<InlineNode.Text>().none { it.link != null })
    }

    @Test
    fun autolinksAndTrimsTrailingPunctuation() {
        val nodes = parseInline("open https://akinorev.su/page, thanks")
        val link = nodes.filterIsInstance<InlineNode.Text>().single { it.link != null }
        assertEquals("https://akinorev.su/page", link.link)
        val www = parseInline("www.example.com")
        assertEquals("https://www.example.com", www.filterIsInstance<InlineNode.Text>().single().link)
    }

    @Test
    fun emojiMarkersRespectBoundariesAndCode() {
        val nodes = parseInline("hi :pepe: and :smile:.")
        val emojis = nodes.filterIsInstance<InlineNode.Emoji>()
        assertEquals(listOf("pepe", "smile"), emojis.map { it.name })
        val inWord = parseInline("a:pepe:b")
        assertTrue(inWord.none { it is InlineNode.Emoji })
        val inCode = parseInline("` :pepe: `")
        assertTrue(inCode.none { it is InlineNode.Emoji })
        val image = parseInline("[[emoji:https://cdn/e.webp]]")
        assertEquals("https://cdn/e.webp", (image.single() as InlineNode.EmojiImage).url)
    }

    @Test
    fun mentionsAndSpecialMentions() {
        val nodes = parseInline(
            "@alice hello @everyone",
            MarkdownOptions(mentionLinks = true, specialMentions = true),
        )
        val mention = nodes.filterIsInstance<InlineNode.Text>().single { it.mention != null }
        assertEquals("alice", mention.mention)
        val special = nodes.filterIsInstance<InlineNode.Text>().single { it.specialMention != null }
        assertEquals("everyone", special.specialMention)
        val noLinks = parseInline("@alice hi", MarkdownOptions(mentionLinks = false))
        assertTrue(noLinks.none { it is InlineNode.Text && it.mention != null })
        val email = parseInline("user@example.com", MarkdownOptions(mentionLinks = true))
        assertTrue(email.none { it is InlineNode.Text && it.mention != null })
    }

    @Test
    fun contactLinksEmailAndPhoneWhenEnabled() {
        val emailNodes = parseInline("Почта: test@example.com", MarkdownOptions(contactLinks = true))
        val email = emailNodes.filterIsInstance<InlineNode.Text>().single { it.link != null }
        assertEquals("test@example.com", email.text)
        assertEquals("mailto:test@example.com", email.link)

        val phoneNodes = parseInline("Звони: +7 (999) 123-45-67 или 8 999 123 45 67", MarkdownOptions(contactLinks = true))
        val phones = phoneNodes.filterIsInstance<InlineNode.Text>().filter { it.link != null }
        assertEquals(2, phones.size)
        assertEquals("+7 (999) 123-45-67", phones[0].text)
        assertEquals("tel:+79991234567", phones[0].link)
        assertEquals("8 999 123 45 67", phones[1].text)
        assertEquals("tel:+79991234567", phones[1].link)
    }

    @Test
    fun contactLinksDisabledByDefaultAndSkippedInsideCodeAndUrls() {
        val disabled = parseInline("test@example.com +7 999 123-45-67")
        assertTrue(disabled.none { it is InlineNode.Text && it.link != null })

        val code = parseInline("`test@example.com`", MarkdownOptions(contactLinks = true))
        assertTrue(code.none { it is InlineNode.Text && it.link != null })

        val mixed = parseInline(
            "https://example.com/test@example.com 89991234567",
            MarkdownOptions(contactLinks = true),
        )
        val links = mixed.filterIsInstance<InlineNode.Text>().filter { it.link != null }
        assertEquals(2, links.size)
        assertEquals("https://example.com/test@example.com", links[0].link)
        assertEquals("tel:+79991234567", links[1].link)
    }

    @Test
    fun markdownEmojiNames() {
        val names = findEmojiNamesInMarkdown(":pepe: **:smile:**")
        assertTrue("pepe" in names)
        assertTrue("smile" in names)
    }
}
