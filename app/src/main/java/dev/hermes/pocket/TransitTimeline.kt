package dev.hermes.pocket

import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Stepper rail and Tear Ticket perforations drawn with the card. No frame loop.
@Composable internal fun TransitTimeline(rows:List<Values>) {
    val (alternatives,legs) = remember(rows) { rows.partition(Transit::isAlternative) }
    var limit by rememberSaveable(rows.hashCode()) { mutableIntStateOf(4) }
    val visible = legs.take(limit)
    val notes = legs.filter { row -> listOf("fallback","note","status","source").any { !row[it].isNullOrBlank() } }
    Column(Modifier.fillMaxWidth()) {
        val start = legs.firstOrNull()?.get("from")
        val end = legs.lastOrNull()?.get("to")
        if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
            Text("$start → $end",fontSize=21.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
        }
        visible.forEachIndexed { i,row ->
            val first = i==0
            val last = i==legs.lastIndex
            Box(Modifier.fillMaxWidth().drawBehind {
                val x=8.dp.toPx()
                val y=26.dp.toPx()
                drawLine(Lime.copy(.45f),Offset(x,if(first)y else 0f),
                    Offset(x,if(last)y else size.height),1.dp.toPx())
                drawCircle(Lime,5.dp.toPx(),Offset(x,y))
                if(!last)drawCircle(Page,3.dp.toPx(),Offset(x,y))
            }.padding(start=24.dp,bottom=if(last)0.dp else 18.dp)) {
                Ticket(row)
            }
        }
        if(limit<legs.size) TextButton({limit+=4}) { Text("Show more legs  ·  "+(legs.size-limit)+" left") }
        if(notes.isNotEmpty() || alternatives.isNotEmpty()){
            HorizontalDivider(Modifier.padding(top=18.dp,bottom=10.dp),color=Line)
            Text("Trip notes & alternatives",fontSize=17.sp,fontWeight=FontWeight.SemiBold)
            alternatives.forEach { row ->
                val detail = listOf("leg","mode","service","from","departure","to","arrival","boarding")
                    .mapNotNull { row[it]?.takeIf(String::isNotBlank) }.joinToString(" · ")
                Backup("Alternative",detail)
                row["fallback"]?.takeIf(String::isNotBlank)?.let { Backup("Backup",it) }
                Details(row)
            }
            notes.forEach { row ->
                val label = route(row).ifBlank { row.getValue("leg") }
                row["fallback"]?.takeIf(String::isNotBlank)?.let { Backup("Backup for $label",it) }
                if(listOf("note","status","source").any { !row[it].isNullOrBlank() }){
                    Text(label,Modifier.padding(top=12.dp),color=Lime,fontSize=13.sp,fontWeight=FontWeight.Medium)
                    Details(row)
                }
            }
        }
    }
}

private fun route(row:Values) = listOfNotNull(row["mode"],row["service"])
    .filter(String::isNotBlank).distinct().joinToString(" ")

@Composable private fun Ticket(row:Values){
    val leg = row.getValue("leg")
    val route = route(row)
    Column(Modifier.fillMaxWidth().background(Card,RoundedCornerShape(17.dp))
        .padding(horizontal=14.dp,vertical=12.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text(route.ifBlank { leg },Modifier.weight(1f,fill=false)
                .background(Lime,RoundedCornerShape(7.dp)).padding(horizontal=9.dp,vertical=3.dp),
                color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=18.sp)
            if(route.isNotBlank() && leg!=route){
                Spacer(Modifier.width(8.dp))
                Text(if(leg.all(Char::isDigit))"Leg $leg" else leg,Modifier.weight(1f,fill=false),
                    color=Muted,fontSize=13.sp,lineHeight=17.sp,textAlign=TextAlign.End)
            }
        }
        val from = row["from"].orEmpty()
        val to = row["to"].orEmpty()
        val dep = row["departure"].orEmpty()
        val arr = row["arrival"].orEmpty()
        if(from.isNotBlank() || to.isNotBlank() || dep.isNotBlank() || arr.isNotBlank()){
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(from.ifBlank { if(dep.isNotBlank())"Departs" else "" },Modifier.weight(1f),
                    color=Muted,fontSize=14.sp,lineHeight=18.sp)
                Text("→",Modifier.padding(horizontal=6.dp),color=Muted)
                Text(to.ifBlank { if(arr.isNotBlank())"Arrives" else "" },Modifier.weight(1f),
                    color=Muted,fontSize=14.sp,lineHeight=18.sp,textAlign=TextAlign.End)
            }
            if(dep.isNotBlank() || arr.isNotBlank())Row(Modifier.fillMaxWidth()){
                Text(dep,Modifier.weight(1f),fontSize=21.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold)
                Text(arr,Modifier.weight(1f),fontSize=21.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.End)
            }
        }
        val boarding = row["boarding"].orEmpty()
        if(boarding.isNotBlank()){
            Spacer(Modifier.height(12.dp))
            Canvas(Modifier.fillMaxWidth().height(1.dp)){
                drawLine(Muted.copy(.38f),Offset.Zero,Offset(size.width,0f),1.dp.toPx(),
                    pathEffect=PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),4.dp.toPx())))
                drawCircle(Page,6.dp.toPx(),Offset(-14.dp.toPx(),0f))
                drawCircle(Page,6.dp.toPx(),Offset(size.width+14.dp.toPx(),0f))
            }
            TripLink("Board at $boarding","https://www.google.com/maps/search/?api=1&query="+Uri.encode(boarding))
        }
    }
}

@Composable private fun Backup(title:String,value:String){
    Column(Modifier.fillMaxWidth().padding(top=10.dp).background(Lime.copy(.08f),RoundedCornerShape(14.dp)).padding(12.dp)){
        Text(title,color=Lime,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
        Text(value,fontSize=15.sp,lineHeight=21.sp)
    }
}

@Composable private fun Details(row:Values){
    for(key in listOf("note","status")){
        row[key]?.takeIf(String::isNotBlank)?.let {
            Text(it,Modifier.padding(top=4.dp),fontSize=15.sp,lineHeight=21.sp,color=if(key=="status")Muted else LocalContentColor.current)
        }
    }
    row["source"]?.takeIf(String::isNotBlank)?.let { TripLink("View timetable",it) }
}

@Composable private fun TripLink(label:String,url:String){
    val handler=LocalUriHandler.current
    var failed by remember(url){mutableStateOf(false)}
    TextButton({failed=runCatching { handler.openUri(url) }.isFailure},contentPadding=PaddingValues(0.dp)){
        Text("$label  ↗",color=Lime,fontSize=14.sp)
    }
    if(failed)Text("No app could open this link.",color=Muted)
}
