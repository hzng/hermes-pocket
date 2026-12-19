package dev.hermes.pocket

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.google.android.gms.common.*

@Composable internal fun ExplorePlaces(rows:List<Values>) {
    if(rows.isEmpty()) return
    var selected by rememberSaveable(rows){mutableIntStateOf(0)}
    val index=selected.coerceIn(rows.indices)
    val place=rows[index]
    val app=LocalContext.current.applicationContext
    var opened by remember(rows){mutableStateOf(false)}
    var pins by remember(rows){mutableStateOf<Map<Int,PlacePoint>?>(null)}
    val navigation=remember(rows){PlaceNavigation()}
    var googleRequest by remember(rows){mutableIntStateOf(0)}
    var googleTarget by remember(rows){mutableStateOf<Int?>(null)}
    var useGoogle by remember(rows){mutableStateOf(BuildConfig.GOOGLE_MAPS &&
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app)==ConnectionResult.SUCCESS)}
    LaunchedEffect(opened,rows) {
        if(opened) pins=resolvePins(app,rows) else pins=null
    }
    val points=pins
    val choose:(Int)->Unit={ selected=it }
    val crop=RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().spotlight(Mint).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Explore",Modifier.weight(1f).padding(start=4.dp),fontSize=21.sp,fontWeight=FontWeight.SemiBold)
            Badge(if(rows.size==1)"1 place" else "${rows.size} places",Mint)
            if(opened) TextButton({ opened=false; navigation.reset(); googleTarget=null; pins=null }){Text("Hide map")}
        }
        val map=Modifier.fillMaxWidth().height(234.dp).clip(crop)
        when {
            !opened -> MapCover(if(useGoogle)"Google Maps" else "OpenStreetMap",
                rows.any { it.point()==null }) { opened=true }
            points==null -> Row(verticalAlignment=Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
                Text("Locating places…",Modifier.padding(start=10.dp),color=Muted)
            }
            points.isEmpty() -> Text("No clear matches. Try Directions below or ask for precise addresses.",
                color=Peach,fontSize=14.sp)
            else -> {
                if(useGoogle) GooglePlacesMap(points,rows,index,choose,map,googleRequest,googleTarget)
                else OpenPlacesMap(points,rows,index,choose,navigation,map)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(if(index !in points)"No pin for this place" else
                        "${points.size} of ${rows.size} mapped",Modifier.weight(1f),fontSize=13.sp,
                        color=if(index !in points)Peach else Muted)
                    if(useGoogle) {
                        TextButton({useGoogle=false}){Text("Use open map")}
                        TextButton({googleTarget=null;googleRequest++}){Text("Show all")}
                    } else TextButton({
                        if(navigation.changed) navigation.reset() else navigation.focused=true
                    },enabled=navigation.changed || index in points){
                        Text(if(navigation.changed)"Show all" else "Zoom to pin")
                    }
                }
            }
        }
        PlaceRail(rows,index){ i ->
            choose(i)
            points?.get(i)?.let { point ->
                if(useGoogle){googleTarget=i;googleRequest++} else navigation.reveal(point)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal=5.dp),
            verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text(place.getValue("name"),fontWeight=FontWeight.SemiBold,fontSize=21.sp,lineHeight=26.sp)
            listOfNotNull(place["area"],place["category"]).filter { it.isNotBlank() }
                .joinToString("   ·   ").takeIf { it.isNotBlank() }?.let {
                    Text(it,color=Mint,fontSize=14.sp)
                }
            Places.fields.filter { it.kind=="text" }.forEach { field ->
                place[field.key]?.takeIf { it.isNotBlank() }?.let { FieldView(field,it,index+1) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                val destination=place.point()?.let { "${it.lat},${it.lon}" }
                    ?: place.placeQuery().ifBlank { place.getValue("name") }
                FieldView(Places.fields.first { it.key=="where" },destination,index+1)
                place["source"]?.takeIf { it.isNotBlank() }?.let { FieldView(Places.fields.last(),it,index+1) }
            }
        }
    }
}

// Adapt React Bits AnimatedList's selected tile and SpotlightCard's edge light.
// Only visible items are composed. No perpetual animation or scrolling when motion is off.
@Composable private fun PlaceRail(rows:List<Values>,index:Int,onSelect:(Int)->Unit) {
    val state=rememberLazyListState()
    val motion=motionAllowed()
    LaunchedEffect(index){
        val view=state.layoutInfo
        if(view.visibleItemsInfo.none { it.index==index && it.offset>=0 && it.offset+it.size<=view.viewportEndOffset })
            state.scrollToItem(index)
    }
    LazyRow(state=state,horizontalArrangement=Arrangement.spacedBy(7.dp)){
        itemsIndexed(rows) { i,row ->
            val active=i==index
            val background by animateColorAsState(if(active)Lime else Raised,
                tween(if(motion)140 else 0),label="Selected place")
            Row(Modifier.widthIn(max=188.dp).clip(RoundedCornerShape(15.dp)).background(background)
                .selectable(active,role=Role.Tab){onSelect(i)}
                .heightIn(min=50.dp).padding(horizontal=10.dp,vertical=7.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Box(Modifier.size(25.dp).background(if(active)Card else Line,CircleShape),
                    contentAlignment=Alignment.Center){
                    Text("${i+1}",fontSize=12.sp,color=if(active)Lime else Mint)
                }
                Text(row.getValue("name"),fontSize=14.sp,fontWeight=FontWeight.Medium,
                    color=if(active) Card else Color.White,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable private fun MapCover(provider:String,lookup:Boolean,open:()->Unit) {
    Column(Modifier.fillMaxWidth().spotlight(Mint, RoundedCornerShape(18.dp),true).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Canvas(Modifier.size(44.dp)){
                val r=size.minDimension/2
                drawCircle(Mint.copy(.12f))
                drawCircle(Mint,r*.98f,style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                rotateNeedle(r)
            }
            Button(open,colors=ButtonDefaults.buttonColors(containerColor=Lime,contentColor=Card)){
                Text("Show map")
            }
        }
        Text(if(lookup)"Uses $provider and your device’s address lookup for unpinned places."
            else "Loads the map from $provider.",color=Muted,fontSize=13.sp,lineHeight=18.sp)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.rotateNeedle(r:Float){
    val tip=Offset(1.38f*r,.36f*r)
    val tail=Offset(.62f*r,1.64f*r)
    val left=Offset(.74f*r,.85f*r)
    val right=Offset(1.26f*r,1.15f*r)
    fun half(point:Offset)=Path().apply {
        moveTo(left.x,left.y);lineTo(point.x,point.y);lineTo(right.x,right.y);close()
    }
    drawPath(half(tip),Lime)
    drawPath(half(tail),Mint.copy(.55f))
}
