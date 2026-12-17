package dev.hermes.pocket

// A format ID identifies a renderer. The local proposal key identifies one
// review, including before Hermes has chosen a format ID. Do not group by title.
internal data class FormatGroup(
    val id:String?,
    val drafts:List<Proposal>,
    val approved:Format?=null,
    val depth:Int=0
)

internal data class FormatGroups(val implemented:List<FormatGroup>, val drafts:List<FormatGroup>)

internal fun draftCodes(drafts:List<Proposal>):Map<String,String> {
    val counts=drafts.groupingBy { it.key.take(8) }.eachCount()
    return drafts.associate { draft ->
        val short=draft.key.take(8)
        draft.key to ("#"+if(counts[short]==1) short else draft.key)
    }
}

// Derive the sections from the installed catalog each time the library loads.
// Reclassification must never write to the shelf, approve a rule or start a turn.
internal fun formatGroups(formats:Map<String,Format>,drafts:List<Proposal>):FormatGroups {
    val (ready,waiting)=drafts.partition { d ->
        d.pending==null && d.problem.isEmpty() &&
            runCatching { d.layout?.checkParent(formats)?.ready==true }.getOrDefault(false)
    }
    val reviews=ready.groupBy { it.layout!!.id }
    val implemented=(formats.keys+reviews.keys).map { id ->
        val group=reviews[id].orEmpty()
        val path=mutableListOf(id)
        var parent=formats[(formats[id] ?: group.first().layout!!).parent]
        while(parent!=null && parent.id !in path){
            path.add(0,parent.id)
            parent=formats[parent.parent]
        }
        path.joinToString("/") to FormatGroup(id,group,formats[id],path.size-1)
    }.sortedBy { it.first }.map { it.second }
    val remaining=waiting.groupBy { it.layout?.id }.map { (id,items) -> FormatGroup(id,items) }
    return FormatGroups(implemented,remaining)
}
