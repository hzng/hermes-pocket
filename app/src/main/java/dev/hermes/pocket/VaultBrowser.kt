package dev.hermes.pocket

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Branch(val path:String, val ancestors:List<Boolean>, val last:Boolean, val count:Int=0){
    val folder get()=path.endsWith("/")
    val title get()=path.removeSuffix("/").substringAfterLast('/')
}

internal fun branches(paths:List<String>, collapsed:Set<String>):List<Branch> {
    val children=mutableMapOf<String,MutableSet<String>>()
    val counts=mutableMapOf<String,Int>()
    for(path in paths){
        var parent=""
        for(part in path.split('/')){
            val next=if(parent+part==path) path else parent+part+"/"
            children.getOrPut(parent){mutableSetOf()}.add(next)
            if(next.endsWith('/')) counts[next]=(counts[next] ?: 0)+1
            parent=next
        }
    }
    val rows=mutableListOf<Branch>()
    fun visit(parent:String, lines:List<Boolean>){
        val sorted=children[parent]?.sortedWith(compareBy<String> { !it.endsWith("/") }.thenBy { it.lowercase() }) ?: return
        sorted.forEachIndexed { i,path ->
            val last=i==sorted.lastIndex
            rows+=Branch(path,lines,last,counts[path] ?: 0)
            if(path.endsWith('/') && path !in collapsed) visit(path,lines+!last)
        }
    }
    visit("", emptyList())
    return rows
}

@Composable internal fun VaultBrowser(notes:Notes, vault:Vault, search:String, ready:Boolean){
    var graph by rememberSaveable { mutableStateOf(false) }
    var collapsed by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var picked by rememberSaveable { mutableStateOf("") }
    val matches by produceState(vault.paths,vault.paths,search){
        value=withContext(Dispatchers.Default){vault.paths.filter { it.contains(search.trim(),true) }}
    }
    val state=rememberLazyListState()
    Row(Modifier.fillMaxWidth().padding(bottom=10.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.clip(RoundedCornerShape(15.dp)).background(Card).padding(4.dp)){
            listOf("Tree","Graph").forEachIndexed { index,label ->
                val active=graph==(index==1)
                val fill by animateColorAsState(if(active)Lime else Color.Transparent,label="View")
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(fill)
                    .clickable { graph=index==1 }.padding(horizontal=14.dp,vertical=9.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Icon(if(index==1) Icons.Default.Share else Icons.Default.Menu,null,Modifier.size(17.dp),tint=if(active)Ink else Muted)
                    Spacer(Modifier.width(6.dp))
                    Text(label,color=if(active)Ink else Muted,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("${matches.size} "+(if(matches.size==1)"note" else "notes")+if(vault.more)" loaded" else "",
            fontSize=13.sp,color=Muted)
    }
    fun open(path:String){
        if(ready){
            picked=path
            notes.read(path)
        }
    }
    if(vault.more){
        TextButton({notes.list(true)},enabled=ready){Text("Load more notes")}
    }
    if(matches.isEmpty()){
        if(ready && vault.problem.isEmpty()) Text(if(search.isBlank())"No Markdown notes yet." else "No matches in loaded notes.",color=Muted)
        return
    }
    if(graph){
        NoteGraph(notes,matches,vault.paths,ready,::open)
        return
    }
    val rows by produceState(emptyList<Branch>(),matches,collapsed,search.isBlank()){
        value=withContext(Dispatchers.Default){branches(matches,if(search.isBlank())collapsed.toSet() else emptySet())}
    }
    LaunchedEffect(search){ if(search.isNotBlank()) state.scrollToItem(0) }
    LazyColumn(state=state,contentPadding=PaddingValues(bottom=32.dp)){
        items(rows,key={it.path},contentType={it.folder}){row ->
            val folded=row.path in collapsed && search.isBlank()
            BranchRow(row,folded,picked==row.path) {
                picked=row.path
                if(!row.folder) open(row.path)
                else if(search.isBlank()){
                    collapsed=if(folded) collapsed-row.path else collapsed+row.path
                }
            }
        }
    }
}

@Composable private fun BranchRow(row:Branch,folded:Boolean,selected:Boolean,click:()->Unit){
    val depth=row.ancestors.size.coerceAtMost(7)
    val reveal=remember { Animatable(if(selected)1f else 0f) }
    LaunchedEffect(selected){reveal.animateTo(if(selected)1f else 0f,tween(220))}
    Row(Modifier.fillMaxWidth().height(49.dp).clip(RoundedCornerShape(12.dp))
        .background(if(selected)Lime.copy(.065f) else Color.Transparent)
        .clickable(onClick=click),verticalAlignment=Alignment.CenterVertically){
        Canvas(Modifier.width((34+depth*18).dp).fillMaxHeight()){
            val step=18.dp.toPx()
            val x=12.dp.toPx()+depth*step
            val stroke=1.4.dp.toPx()
            val lineColor=Color(0xff434b46)
            row.ancestors.takeLast(depth).forEachIndexed { index, visible ->
                val pos=12.dp.toPx()+index*step
                if(visible) drawLine(lineColor,Offset(pos,0f),Offset(pos,size.height),stroke)
            }
            val r=9.dp.toPx()
            val path=Path().apply {
                moveTo(x,0f)
                lineTo(x,center.y-r)
                quadraticTo(x,center.y,x+r,center.y)
                lineTo(size.width-4.dp.toPx(),center.y)
            }
            if(!row.last) drawLine(lineColor,Offset(x,0f),Offset(x,size.height),stroke)
            drawPath(path,lineColor,style=Stroke(stroke))
            if(reveal.value>0f){
                val measure=PathMeasure().apply {setPath(path,false)}
                val trace=Path()
                measure.getSegment(0f,measure.length*reveal.value,trace,true)
                drawPath(trace,Lime,style=Stroke(2.dp.toPx(),cap=StrokeCap.Round))
            }
        }
        val tint=if(row.folder || selected)Lime else Muted
        if(row.folder) {
            val angle by animateFloatAsState(if(folded)-90f else 0f,tween(180),label="Fold")
            Icon(Icons.Default.KeyboardArrowDown,if(folded)"Expand" else "Collapse",Modifier.size(20.dp).rotate(angle),tint=tint)
        } else {
            Text("#",Modifier.width(20.dp),fontWeight=FontWeight.Medium,color=Color(0xff93b8a2))
        }
        Text(row.title,Modifier.weight(1f).padding(start=5.dp),maxLines=1,overflow=TextOverflow.Ellipsis,
            fontSize=15.sp,color=if(row.folder)tint else Color(0xffe0e5e1),
            fontWeight=if(row.folder)FontWeight.SemiBold else FontWeight.Normal)
        if(row.folder) Text(row.count.toString(),Modifier.padding(end=12.dp),fontSize=12.sp,color=Muted)
    }
}
