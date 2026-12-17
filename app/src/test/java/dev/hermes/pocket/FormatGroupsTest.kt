package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class FormatGroupsTest {
    private val trip=Transit.example()
    private val old=Proposal(layout=trip.copy(missing=Transit.capabilities),catalogHash="before-timeline")

    @Test fun oldSupportedDraftMovesOnLoadWithoutApprovalOrStorageChanges(){
        val stored=Shelf(drafts=listOf(old)).encode()
        val shelf=Shelf.decode(stored)
        val groups=formatGroups(shelf.formats,shelf.drafts)
        assertTrue(groups.drafts.isEmpty())
        val group=groups.implemented.single()
        assertEquals(trip.id,group.id)
        assertNull(group.approved)
        assertEquals(old.key,group.drafts.single().key)
        assertTrue(shelf.formats.isEmpty())
        assertTrue(formatInstructions(shelf.formats.values).isEmpty())
        assertTrue(shelf.writes.isEmpty())
    }

    @Test fun oneFormatManyReviewsAndIndependentApproval(){
        val another=Proposal(layout=trip.copy(title="Evening journey"))
        val shelf=Shelf(drafts=listOf(old,another))
        val group=formatGroups(shelf.formats,shelf.drafts).implemented.single()
        assertEquals(listOf(old,another),group.drafts)
        assertEquals(2,draftCodes(group.drafts).values.distinct().size)
        val applied=shelf.approved(trip,old.key)
        val after=formatGroups(applied.formats,applied.drafts).implemented.single()
        assertEquals(applied.formats[trip.id],after.approved)
        assertEquals(listOf(another),after.drafts)
        assertEquals(draftCodes(group.drafts)[another.key],draftCodes(after.drafts)[another.key])
    }

    @Test fun unresolvedDraftDoesNotBecomeAvailableJustBySharingAnIdOrTitle(){
        val blocked=Proposal(layout=trip.copy(missing=listOf("Live location")))
        val pending=Proposal(layout=trip,pending=Turn("optimizer","update"))
        val error=Proposal(layout=trip,problem="Cannot sync")
        val orphan=Proposal(layout=trip.copy(parent="missing.v1"))
        val incomplete=Proposal(layout=trip.copy(sample=emptyList()))
        val fresh=Proposal()
        val waiting=listOf(blocked,pending,error,orphan,incomplete,fresh)
        val sibling=Proposal(layout=trip.copy(id="travel.transit.timeline.v2"))
        val groups=formatGroups(mapOf(trip.id to trip),waiting+old+sibling)
        assertEquals(listOf(old),groups.implemented.single{it.id==trip.id}.drafts)
        assertEquals(2,groups.implemented.size)
        assertEquals(waiting,groups.drafts.flatMap { it.drafts })
        assertEquals(listOf(fresh),groups.drafts.single{it.id==null}.drafts)
    }

    @Test fun draftCodeSurvivesRefineAndReloadAndCollisionsAreDistinct(){
        val unsent=Proposal(key="cafe1234-abc")
        val refined=unsent.copy(layout=trip,revision=newId())
        val reloaded=Shelf.decode(Shelf(drafts=listOf(refined)).encode())
        assertEquals(draftCodes(listOf(unsent)),draftCodes(reloaded.drafts))
        val other=Proposal(key="cafe1234-xyz")
        val codes=draftCodes(listOf(unsent,other))
        assertNotEquals(codes[unsent.key],codes[other.key])
        assertEquals(codes,draftCodes(listOf(other,unsent)))
    }
}
