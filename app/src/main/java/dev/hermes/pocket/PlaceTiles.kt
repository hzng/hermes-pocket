package dev.hermes.pocket

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.*
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.*

// Only visible tiles after an explicit tap. An isolated client keeps Hermes authentication
// out of requests and respects OSM cache headers and expiry/revalidation.
private object Tiles {
    private var client:OkHttpClient?=null
    private val slots=Semaphore(4)
    @Synchronized private fun http(context:Context)=client ?: OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir,"map-tiles"),32L*1024*1024))
        .callTimeout(9,TimeUnit.SECONDS).followRedirects(false).build().also { client=it }
    suspend fun load(context:Context,path:String):ImageBitmap? = withContext(Dispatchers.IO) {
        slots.withPermit {
            val request=Request.Builder().url("https://tile.openstreetmap.org/$path.png")
                .header("User-Agent","HermesPocket/Android (+https://github.com/hzng/hermes-pocket)").build()
            try {
                http(context).newCall(request).execute().use { response ->
                    if(response.isSuccessful) response.body?.byteStream()?.use {
                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                    } else null
                }
            } catch(_:java.io.IOException){null}
        }
    }
}

// Hold the last complete layer during a pinch. Reproject it with the same camera as
// the pins until the replacement tiles arrive. Only one previous screen is retained.
@Composable private fun MapTiles(camera:PlaceCamera,w:Int,h:Int){
    val app=LocalContext.current.applicationContext
    val visible=camera.visibleTiles(w,h)
    val current=mutableMapOf<MapTile,ImageBitmap>()
    var failed=false
    for((path,copies) in visible.groupBy { it.path }) key(path){
        var image by remember { mutableStateOf<ImageBitmap?>(null) }
        var unavailable by remember { mutableStateOf(false) }
        LaunchedEffect(path){
            delay(85) // Skip transient levels and edges passed during a fast gesture.
            image=Tiles.load(app,path)
            unavailable=image==null
        }
        image?.let { bitmap -> copies.forEach { current[it]=bitmap } }
        if(unavailable)failed=true
    }
    var previous by remember { mutableStateOf<Map<MapTile,ImageBitmap>>(emptyMap()) }
    val ready=current.size==visible.size
    if(ready && previous!=current) SideEffect { previous=current }
    Canvas(Modifier.fillMaxSize()){
        fun paint(layer:Map<MapTile,ImageBitmap>){
            for((tile,image) in layer){
                val step=camera.world/(1 shl tile.level)
                if(step>4096) continue
                val x=(tile.x*step-camera.left)*density
                val y=(tile.y*step-camera.top)*density
                val endX=x+step*density
                val endY=y+step*density
                if(endX<=0 || endY<=0 || x>=size.width || y>=size.height)continue
                val start=IntOffset(x.roundToInt(),y.roundToInt())
                val dim=IntSize(endX.roundToInt()-start.x,endY.roundToInt()-start.y)
                if(dim.width>0 && dim.height>0)drawImage(image,dstOffset=start,dstSize=dim)
            }
        }
        if(!ready) paint(previous)
        paint(current)
    }
    if(failed) Text("Some map tiles unavailable",Modifier.background(Card).padding(4.dp),
        color=Muted,fontSize=12.sp)
}

@Stable internal class PlaceNavigation {
    var focused by mutableStateOf(false)
    var manual by mutableStateOf<PlaceCamera?>(null)
    val changed by derivedStateOf { focused || manual!=null }
    private var width=0
    private var height=0
    fun resize(w:Int,h:Int){
        if(width>0 && (width!=w || height!=h)){
            manual=manual?.move(Pixel(0.0,0.0),Pixel((w-width)/2.0,(h-height)/2.0),1.0,h)
        }
        width=w
        height=h
    }
    fun reset(){
        manual=null
        focused=false
    }
    fun reveal(point:PlacePoint){
        manual=manual?.centerOn(point,width,height)
    }
}

@Composable internal fun OpenPlacesMap(
    points:Map<Int,PlacePoint>,rows:List<Values>,selected:Int,onSelect:(Int)->Unit,
    navigation:PlaceNavigation,modifier:Modifier,
    tiles:@Composable (PlaceCamera,Int,Int)->Unit={camera,w,h->MapTiles(camera,w,h)}
) {
    val handler=LocalUriHandler.current
    BoxWithConstraints(modifier.background(Raised)) {
        val width=maxWidth.value.roundToInt()
        val height=maxHeight.value.roundToInt()
        SideEffect { navigation.resize(width,height) }
        val focus=selected.takeIf { navigation.focused && it in points }
        val base=remember(points,width,height,focus){overview(points,width,height,focus).camera()}
        val camera=navigation.manual ?: base
        val projected=remember(points){points.mapValues { it.value.mercator() }}
        Box(Modifier.fillMaxSize().semantics { contentDescription="Places map" }
            .pointerInput(navigation,base,width,height){
                detectTransformGestures { pivot,pan,scale,_ ->
                    navigation.manual=(navigation.manual ?: base).move(
                        Pixel((pivot.x/density).toDouble(),(pivot.y/density).toDouble()),
                        Pixel((pan.x/density).toDouble(),(pan.y/density).toDouble()),
                        scale.toDouble(),height)
                }
            }){
            tiles(camera,width,height)
            // Draw the active pin last. Co-located stops also remain available in the rail.
            val ordered=remember(projected,selected){projected.entries.sortedBy { it.key==selected }}
            ordered.forEach { (i,point) ->
                val p=camera.project(point,width)
                if(p.x !in 0.0..width.toDouble() || p.y !in 0.0..height.toDouble()) return@forEach
                val active=i==selected
                val label="Pin ${i+1}, ${rows[i]["name"]}"
                Box(Modifier.absoluteOffset((p.x-24).dp,(p.y-24).dp).size(48.dp)
                    .semantics { contentDescription=label; this.selected=active }
                    .clickable(role=Role.Button) {
                        val same=points.keys.filter { points[it]==points[i] }
                        onSelect(if(active) same[(same.indexOf(i)+1)%same.size] else i)
                    },contentAlignment=Alignment.Center){
                    Box(Modifier.size(if(active)38.dp else 32.dp)
                        .background(if(active)Lime else Card,CircleShape)
                        .border(2.dp,Color.White,CircleShape),contentAlignment=Alignment.Center){
                        Text("${i+1}",color=if(active) Card else Color.White,
                            fontWeight=FontWeight.Bold,fontSize=14.sp,lineHeight=16.sp)
                    }
                }
            }
        }
        Text("© OpenStreetMap contributors",Modifier.align(Alignment.BottomEnd)
            .background(Color.White.copy(.92f)).clickable {
                runCatching { handler.openUri("https://www.openstreetmap.org/copyright") }
            }.padding(horizontal=6.dp,vertical=3.dp),color=Color.Black,fontSize=10.sp,lineHeight=13.sp)
    }
}
