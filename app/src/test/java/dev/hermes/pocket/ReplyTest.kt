package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class ReplyTest {
    @Test fun stackUsesStableUniqueDestinations(){
        val reply=formatReply("Meet [here](https://example.org/a). Also https://example.org/a and https://www.b.example/test.")
        assertEquals("Meet here. Also example.org and b.example.",reply.body.text)
        assertEquals(listOf("example.org","b.example"),reply.sources.map { it.host })
        assertEquals(3,reply.body.getLinkAnnotations(0,reply.body.length).size)
    }
    @Test fun labelsAndParentheses(){
        val reply=formatReply("Open [Maps](https://example.org/place_(Kyoto)) or [local](file:///secret)")
        assertEquals("https://example.org/place_(Kyoto)",reply.sources.single().url)
        assertEquals("Open Maps or [local](file:///secret)",reply.body.text)
    }
    @Test fun codeRemainsLiteral(){
        assertTrue(formatReply("`https://example.org`").sources.isEmpty())
        val parts=blocks("## Notes\n\n- One\n2. Two\n> tip\n```kt\n  # x\n* y\n```")
        assertEquals(listOf("title","item","item","quote","code"),parts.map { it.kind })
        assertEquals("  # x\n* y",parts.last().text)
        assertEquals("kt",parts.last().marker)
    }
    @Test fun streamingOpenFence(){
        assertEquals("code",blocks("Before\n```json\n{").last().kind)
        assertTrue(formatReply("See [unfinished](htt").sources.isEmpty())
    }
}
