package dev.hermes.pocket

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NotesTest {
    @Test fun copyAfterConflictPreservesDraft(){
        val sent=mutableListOf<JSONObject>()
        val notes=Notes {q,done ->
            sent.add(q)
            when(q.str("op")){
                "read"->done(obj("text" to "original","version" to "A"))
                else ->done(if(q.str("version")=="A") obj("error" to "conflict") else obj("version" to "C"))
            }
        }
        notes.read("Travel/Plan.md")
        notes.edit(notes.ui.value.note!!.copy(text="my edits"))
        notes.save()
        assertEquals("A",sent.last().str("version"))
        assertTrue(notes.ui.value.conflict)
        notes.copyDraft()
        assertEquals("my edits",notes.ui.value.note!!.text)
        notes.save()
        assertEquals("Travel/Plan copy.md",sent.last().str("path"))
        assertEquals("",sent.last().str("version"))
        assertEquals("C",notes.ui.value.note!!.version)
        assertFalse(notes.ui.value.note!!.dirty)
    }
    @Test fun disconnectedSaveDoesNotRepeat(){
        var count=0
        var late:((JSONObject)->Unit)?=null
        val notes=Notes {_,cb->count++;late=cb}
        notes.create("Shared text")
        notes.edit(notes.ui.value.note!!.copy(path="New"))
        notes.save()
        notes.interrupted()
        late!!(obj("version" to "stale"))
        assertTrue(notes.ui.value.note!!.dirty)
        assertEquals(1,count)
        assertTrue(notes.ui.value.problem.isNotBlank())
        notes.reset()
        assertNull(notes.ui.value.note)
    }
    @Test fun previewNeverContactsPi(){
        val notes=Notes {_,_->fail("Network request in preview")}
        notes.preview=true
        notes.list()
        notes.create("Android share")
        notes.edit(notes.ui.value.note!!.copy(path="A note"))
        notes.save()
        notes.close()
        notes.read("A note.md")
        assertEquals("Android share",notes.ui.value.note!!.text)
    }
    @Test fun friendlyToolStatusHidesDirectory(){
        assertEquals("Reading Trip.md",toolLabel(obj("name" to "read_file","args" to obj("path" to "/vault/private/Trip.md"))))
    }
}
