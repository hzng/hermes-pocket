package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class VaultBrowserTest {
    @Test fun nestedFoldersCollapseAtTheirOwnBoundary(){
        val paths=listOf("Top.md","A/Plan.md","A/More/One.md","B/Plan.md")
        val tree=branches(paths,setOf("A/More/"))
        assertEquals(listOf("A/","A/More/","A/Plan.md","B/","B/Plan.md","Top.md"),tree.map {it.path})
        assertEquals(2,tree.first().count)
        assertEquals(listOf(true),tree[1].ancestors)
        assertTrue(tree.last().last)
    }

    @Test fun graphResolvesAliasesAndRelativeLinksWithoutGuessingAmbiguousNames(){
        val source="Travel/Plan.md"
        val paths=listOf(source,"Travel/Food.md","Work/Food.md","Packing list.md")
        val links=noteTargets("[[Food#Lunch|details]] [check](../Packing%20list.md#bag) `[[Example]]`\n```\n[[Fake]]\n```")
        assertEquals(listOf("Food","../Packing list.md"),links)
        val index=NoteIndex(paths)
        assertEquals("Travel/Food.md",index.resolve(source,links.first()))
        assertEquals("Packing list.md",index.resolve(source,links.last()))
        assertNull(index.resolve("Packing list.md","Food"))
        val diagram=layoutNotes(paths,mapOf(source to links, "Travel/Food.md" to listOf("Plan")),paths)
        assertEquals(setOf(0 to 1,0 to 3),diagram.edges.toSet())
        assertEquals(2,diagram.points.first().degree)
    }

    @Test fun layoutIsBoundedWithManyCrossLinks(){
        val paths=List(200){"Group/$it.md"}
        val batch=paths.take(32)
        val map=layoutNotes(batch,batch.associateWith { paths },paths)
        assertTrue(map.points.size<=48)
        assertTrue(map.edges.size<=144)
        assertTrue(map.points.all{it.x in 0f..1f && it.y in 0f..1f})
        val solo=layoutNotes(paths.take(1),emptyMap(),paths)
        assertEquals(.5f,solo.points.single().x)
    }

    @Test fun referencesArePathsAndCommandsStayIntact(){
        val refs=listOf("note:Travel/Spring break.md","skill:obsidian")
        assertEquals("Plan\n\nObsidian note: [[Travel/Spring break.md]]\nHermes skill: obsidian",withReferences("Plan",refs))
        assertEquals("/new",withReferences("/new",refs))
    }
}
