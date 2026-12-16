package dev.hermes.pocket

import java.net.URLDecoder
import kotlin.math.*

private val wikiLink=Regex("""\[\[([^\[\]\n|#]{1,768})(?:[|#][^\]\n]*)?\]\]""")
private val markdownLink=Regex("""\[[^\]\n]*\]\(<?([^)>#\n]{1,768}\.md)(?:#[^)>\n]*)?>?\)""",RegexOption.IGNORE_CASE)
private val inlineCode=Regex("""`[^`\n]*`""")

internal fun noteTargets(body:String):List<String>{
    val targets=linkedSetOf<String>()
    var fence=""
    for(line in body.lineSequence()){
        val marker=line.trimStart().take(3)
        if(marker=="```" || marker=="~~~"){
            if(fence.isEmpty()) fence=marker else if(fence==marker) fence=""
            continue
        }
        if(fence.isNotEmpty() || '[' !in line) continue
        val clean=inlineCode.replace(line,"")
        for(pattern in listOf(wikiLink,markdownLink)){
            for(match in pattern.findAll(clean)){
                val raw=match.groupValues[1].trim()
                if(raw.isEmpty() || ':' in raw) continue
                val decoded=runCatching{URLDecoder.decode(raw.replace("+","%2B"),"UTF-8")}.getOrDefault(raw)
                targets+=decoded
                if(targets.size>=128) return targets.toList()
            }
        }
    }
    return targets.toList()
}

internal class NoteIndex(paths:List<String>){
    private val exact=paths.associateBy { it.lowercase() }
    private val names=paths.groupBy { it.substringAfterLast('/').lowercase() }
    fun resolve(source:String,raw:String):String?{
        val name=(if(raw.endsWith(".md",true))raw else "$raw.md").lowercase()
        val relative=mutableListOf<String>()
        val parent=source.substringBeforeLast('/',"").lowercase()
        if(!name.startsWith('/') && parent.isNotEmpty()) relative.addAll(parent.split('/'))
        for(part in name.split('/')){
            when(part){
                "", "." -> continue
                ".." -> if(relative.isEmpty()) return null else relative.removeAt(relative.lastIndex)
                else -> relative.add(part)
            }
        }
        return exact[relative.joinToString("/")] ?: exact[name.trimStart('/')] ?: names[name]?.singleOrNull()
    }
}

internal data class Vertex(val path:String,val x:Float,val y:Float,val degree:Int)
internal data class MapLayout(val points:List<Vertex>,val edges:List<Pair<Int,Int>>)

// Fixed work per page. Run once on Default, never on the drawing thread.
internal fun layoutNotes(paths:List<String>,outgoing:Map<String,List<String>>,all:List<String>):MapLayout {
    val index=NoteIndex(all)
    val nodes=paths.toMutableList()
    val edges=linkedSetOf<Pair<Int,Int>>()
    for((from,path) in paths.withIndex()){
        for(raw in outgoing[path].orEmpty()){
            val target=index.resolve(path,raw) ?: continue
            if(target==path) continue
            if(target !in nodes && nodes.size<48) nodes+=target
            val to=nodes.indexOf(target)
            if(to>=0 && edges.size<144) edges+=min(from,to) to max(from,to)
        }
    }
    val count=nodes.size
    val degree=IntArray(count)
    for((a,b) in edges){degree[a]++;degree[b]++}
    val x=FloatArray(count){ cos(it*2.4).toFloat()*sqrt((it+.1f)/count)*.4f }
    val y=FloatArray(count){ sin(it*2.4).toFloat()*sqrt((it+.1f)/count)*.52f }
    val dx=FloatArray(count)
    val dy=FloatArray(count)
    val length=.72f/sqrt(count.coerceAtLeast(5).toFloat())
    repeat(100){step ->
        for(i in nodes.indices){
            dx[i]=-x[i]*.28f
            dy[i]=-y[i]*.16f
        }
        fun force(a:Int,b:Int,pull:Float){
            val fx=(x[a]-x[b])*pull
            val fy=(y[a]-y[b])*pull
            dx[a]+=fx; dy[a]+=fy
            dx[b]-=fx; dy[b]-=fy
        }
        for(a in nodes.indices)for(b in 0 until a){
            val u=x[a]-x[b]
            val v=y[a]-y[b]
            force(a,b,length*length*.23f/(u*u+v*v+.0001f))
        }
        for((a,b) in edges){
            val d=hypot(x[a]-x[b],y[a]-y[b]).coerceAtLeast(.001f)
            force(a,b,(length-d)/d*.52f)
        }
        val limit=.035f*(100-step)/100
        for(i in nodes.indices){
            x[i]+=(dx[i]*.19f).coerceIn(-limit,limit)
            y[i]+=(dy[i]*.19f).coerceIn(-limit,limit)
        }
    }
    fun normalize(values:FloatArray) {
        val lo=values.minOrNull() ?: return
        val hi=values.maxOrNull() ?: return
        for(i in values.indices) values[i]=.5f+(values[i]-(lo+hi)/2)/(hi-lo).coerceAtLeast(.45f)*.73f
    }
    normalize(x)
    normalize(y)
    return MapLayout(nodes.indices.map { Vertex(nodes[it],x[it],y[it],degree[it]) },edges.toList())
}
