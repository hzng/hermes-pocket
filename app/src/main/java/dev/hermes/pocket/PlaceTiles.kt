package dev.hermes.pocket

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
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

@Composable private fun TileImage(path:String,modifier:Modifier) {
    val app=LocalContext.current.applicationContext
    var bitmap by remember(path){mutableStateOf<ImageBitmap?>(null)}
    var failed by remember(path){mutableStateOf(false)}
    LaunchedEffect(path){
        bitmap=Tiles.load(app,path)
        failed=bitmap==null
    }
    bitmap?.let { Image(it,null,modifier) } ?: Box(modifier.background(Raised).border(1.dp,Line)) {
        if(failed) Text("Map offline",Modifier.align(Alignment.Center),color=Muted,fontSize=13.sp)
    }
}

@Composable internal fun OpenPlacesMap(
    points:Map<Int,PlacePoint>,rows:List<Values>,selected:Int,onSelect:(Int)->Unit,
    focused:Boolean,modifier:Modifier
) {
    val handler=LocalUriHandler.current
    BoxWithConstraints(modifier.background(Raised)) {
        val width=maxWidth.value.roundToInt()
        val height=maxHeight.value.roundToInt()
        val focus=selected.takeIf { focused && it in points }
        val frame=remember(points,width,height,focus){overview(points,width,height,focus)}
        val side=1 shl frame.zoom
        val startX=floor(frame.left/256).toInt()
        val startY=floor(frame.top/256).toInt()
        for(y in startY..floor((frame.top+height-1)/256).toInt()){
            if(y !in 0 until side) continue
            for(x in startX..floor((frame.left+width-1)/256).toInt()){
                val path="${frame.zoom}/${Math.floorMod(x,side)}/$y"
                key(x,y,path) {
                    TileImage(path,Modifier.absoluteOffset((x*256-frame.left).dp,(y*256-frame.top).dp)
                        .wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(256.dp))
                }
            }
        }
        // Draw the active pin last. Co-located stops also remain available in the rail.
        frame.pins.entries.sortedBy { it.key==selected }.forEach { (i,p) ->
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
        Text("© OpenStreetMap contributors",Modifier.align(Alignment.BottomEnd)
            .background(Color.White.copy(.92f)).clickable {
                runCatching { handler.openUri("https://www.openstreetmap.org/copyright") }
            }.padding(horizontal=6.dp,vertical=3.dp),color=Color.Black,fontSize=10.sp,lineHeight=13.sp)
    }
}
