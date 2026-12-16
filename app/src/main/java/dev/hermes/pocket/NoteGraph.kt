package dev.hermes.pocket

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*
import kotlin.random.Random

private const val PAGE_SIZE=32
private val Iris=Color(0xffbda2ff)
private val Glacier=Color(0xff8cdacf)

@Composable internal fun NoteGraph(notes:Notes,matches:List<String>,all:List<String>,ready:Boolean,open:(String)->Unit){
    var page by rememberSaveable { mutableIntStateOf(0) }
    val lastPage=matches.lastIndex/PAGE_SIZE
    val current=page.coerceIn(0,lastPage)
    val batch=remember(matches,current){
        matches.subList(current*PAGE_SIZE,min(matches.size,(current+1)*PAGE_SIZE))
    }
    var layout by remember(batch){mutableStateOf<MapLayout?>(null)}
    var progress by remember(batch){mutableIntStateOf(0)}
    var skipped by remember(batch){mutableIntStateOf(0)}
    var selection by rememberSaveable { mutableStateOf("") }
    var zoom by remember {mutableFloatStateOf(1f)}
    var pan by remember { mutableStateOf(Offset.Zero) }
    fun reset(){zoom=1f; pan=Offset.Zero}
    LaunchedEffect(batch,all,ready){
        if(!ready) return@LaunchedEffect
        // Let the query settle before reading a new set of source notes.
        delay(260)
        val links=mutableMapOf<String,List<String>>()
        progress=0
        skipped=0
        // Old Pocket Notes clients support single reads. Bound concurrent RPCs,
        // parse on a worker, and drop bodies before fetching the next group.
        for(group in batch.chunked(3)){
            val results=group.map{ path -> async { path to notes.targets(path) } }.awaitAll()
            for((path,targets) in results){
                if(targets==null) skipped++ else links[path]=targets
            }
            progress+=group.size
        }
        layout=withContext(Dispatchers.Default){layoutNotes(batch,links,all)}
        reset()
    }
    val map=layout
    val picked=map?.points?.find{it.path==selection} ?: map?.points?.maxByOrNull{it.degree}
    Column(Modifier.fillMaxSize().padding(bottom=12.dp)){
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(24.dp))
            .background(Color(0xff11131c)).border(1.dp,Color(0xff30313f),RoundedCornerShape(24.dp))){
            Shards { pan }
            if(map!=null && picked!=null){
                NetworkCanvas(map,picked,{zoom},{pan},{selection=it}){pivot,move,change,size ->
                    val next=(zoom*change).coerceIn(.8f,4f)
                    val offset=pivot-size.center
                    val position=offset+(pan-offset)*(next/zoom)+move
                    zoom=next
                    val room=size*(next*.5f)
                    pan=Offset(position.x.coerceIn(-room.width,room.width),position.y.coerceIn(-room.height,room.height))
                }
                Text("${map.points.size} notes  ·  ${map.edges.size} links",Modifier.padding(16.dp),color=Color(0xffc5c3d2),fontSize=12.sp)
                if(zoom!=1f || pan!=Offset.Zero){
                    TextButton({reset()},Modifier.align(Alignment.TopEnd)){Text("Recenter")}
                }
            }else{
                Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(if(ready)"Reading links · $progress / ${batch.size}" else "Waiting for vault",color=Iris)
                    LinearProgressIndicator(progress={progress.toFloat()/batch.size},modifier=Modifier.padding(top=12.dp).width(132.dp),color=Iris)
                }
            }
        }
        if(skipped>0) Text("$skipped unreadable · Refresh to retry",color=Muted,fontSize=12.sp)
        if(lastPage>0){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                TextButton({page=current-1},enabled=current>0){Text("Previous")}
                Text("Group ${current+1} of ${lastPage+1}",color=Muted,fontSize=13.sp)
                TextButton({page=current+1},enabled=current<lastPage){Text("Next")}
            }
        }
        if(picked!=null) Row(Modifier.fillMaxWidth().padding(top=10.dp).clip(RoundedCornerShape(18.dp)).background(Card)
            .clickable(enabled=ready){open(picked.path)}.padding(horizontal=16.dp,vertical=14.dp),
            verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(picked.path.substringAfterLast('/').dropLast(3),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold)
                Text(picked.path,color=Muted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Text("Open ↗",color=Lime)
        }
    }
}

@Composable private fun NetworkCanvas(map:MapLayout,selected:Vertex,zoom:()->Float,pan:()->Offset,
    select:(String)->Unit,transform:(Offset,Offset,Float,Size)->Unit){
    val dot=LocalDensity.current
    val labels=remember(map){map.points.map{it.path.substringAfterLast('/').dropLast(3).let {name ->
        if(name.length>19)name.take(18)+"…" else name
    }}}
    val paint=remember(dot){ Paint(Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=Paint.Align.CENTER
        textSize=with(dot){12.sp.toPx()}
        typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        setShadowLayer(5f,0f,1f,0xff080813.toInt())
    }}
    val active=map.points.indexOf(selected)
    val adjacent=remember(map,active){map.edges.mapNotNull{(a,b)->when(active){a->b;b->a;else->null}}.toSet()}
    val order=remember(map,active){ map.points.indices.sortedByDescending {
        when(it){active->1000;in adjacent->100+map.points[it].degree;else->map.points[it].degree}
    }}
    fun position(vertex:Vertex,area:Size)=area.center+pan()+Offset(
        (vertex.x-.5f)*area.width,(vertex.y-.5f)*area.height)*zoom()
    Canvas(Modifier.fillMaxSize().semantics{
        contentDescription="Link graph, selected ${selected.path}"
        customActions=map.points.map { node -> CustomAccessibilityAction(node.path){select(node.path);true} }
    }.pointerInput(map){
        detectTransformGestures { pivot,move,change,_ -> transform(pivot,move,change,size.toSize()) }
    }.pointerInput(map){
        detectTapGestures { tap ->
            val nearest=map.points.minByOrNull { (position(it,size.toSize())-tap).getDistanceSquared() }
            if(nearest!=null && (position(nearest,size.toSize())-tap).getDistance()<30.dp.toPx()) select(nearest.path)
        }
    }){
        val positions=map.points.map {position(it,size)}
        for((a,b) in map.edges){
            val highlight=active==a || active==b
            drawLine(if(highlight)Lime.copy(.68f) else Iris.copy(.38f),positions[a],positions[b],
                if(highlight)1.5.dp.toPx() else 1.dp.toPx())
        }
        val occupied=mutableListOf<Rect>()
        for(i in order){
            val p=positions[i]
            val focus=i==active
            val color=when {focus->Lime; i in adjacent->Glacier; else->Iris}
            val radius=(if(focus)9f else 4f+sqrt(map.points[i].degree.toFloat())).dp.toPx()
            drawCircle(color.copy(.11f),radius*2.1f,p)
            drawCircle(color,radius,p)
            if(focus)drawCircle(color.copy(.68f),radius+4.dp.toPx(),p,style=Stroke(1.dp.toPx()))
            val w=paint.measureText(labels[i])
            val cx=p.x.coerceIn(min(w/2+5f,center.x),max(size.width-w/2-5f,center.x))
            val top=p.y+radius+6.dp.toPx()
            val bounds=Rect(cx-w/2-4f,top,cx+w/2+4f,top+paint.textSize*1.4f)
            if(bounds.bottom>size.height || top<34.dp.toPx() || p.x !in 0f..size.width)continue
            val exclusion=bounds.inflate(6.dp.toPx())
            if(!focus && (occupied.any{ it.overlaps(bounds) } || positions.any { exclusion.contains(it) }))continue
            occupied+=bounds
            paint.color=if(focus)Lime.toArgb() else 0xffe6e4f1.toInt()
            drawContext.canvas.nativeCanvas.drawText(labels[i],cx,top+paint.textSize,paint)
        }
    }
}

// A cached layer of faceted ribbons moves slightly with pan. No idle frame loop.
@Composable private fun Shards(pan:()->Offset){
    val reveal=remember {Animatable(0f)}
    LaunchedEffect(Unit){ reveal.animateTo(1f,tween(650)) }
    Box(Modifier.fillMaxSize().graphicsLayer{
        alpha=reveal.value
        scaleX=1.12f; scaleY=1.12f
        translationX=pan().x*.022f
        translationY=pan().y*.022f+(1f-reveal.value)*24f
    }.drawWithCache {
        val random=Random(701)
        val facets=List(166){i ->
            val t=random.nextFloat()
            val layer=if(i%2==0)1f else -1f
            val x=t*size.width
            val y=size.height*(.5f+layer*(.38f+.095f*sin(t*5f+layer))+(random.nextFloat()-.5f)*.19f)
            val d=size.width*(.01f+.09f*random.nextFloat())
            val tip=Offset(x+d,y+d*cos(t*5f+layer)*layer)
            val edge=Offset(x-d*.4f,y+d*(random.nextFloat()-.42f))
            val shape=Path().apply{moveTo(x,y);lineTo(tip.x,tip.y);lineTo(edge.x,edge.y);close()}
            val tint=if(i%4==0)Glacier else Iris
            shape to Brush.linearGradient(listOf(tint.copy(.025f),tint.copy(.1f+random.nextFloat()*.32f)),edge,tip)
        }
        val glow=Brush.radialGradient(listOf(Color(0xff26253e),Color.Transparent),size.center,size.maxDimension*.62f)
        onDrawBehind {
            drawRect(glow)
            for((shape,brush) in facets)drawPath(shape,brush)
            for(i in 1..4)for(j in 1..6){
                val at=Offset(i*size.width/5,j*size.height/7)
                val color=Iris.copy(.21f)
                drawLine(color,at-Offset(7f,0f),at+Offset(7f,0f),2f)
                drawLine(color,at-Offset(0f,7f),at+Offset(0f,7f),2f)
            }
        }
    })
}
