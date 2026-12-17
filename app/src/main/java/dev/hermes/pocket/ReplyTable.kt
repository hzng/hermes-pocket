package dev.hermes.pocket

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

// React Bits Spotlight Card and Animated List-inspired emphasis. The light is
// static and only four rows are measured at a time, even for long comparisons.
@Composable internal fun ReplyTable(layout:Format,rows:List<Values>) {
    val flight=layout.id==Flights.id
    val columns=remember(layout,rows){ if(flight) Flights.fields else GeneralTable.columns(layout,rows) }
    val labels=columns.map { it.label }
    val scroll=rememberScrollState()
    val scope=rememberCoroutineScope()
    val atRight by remember(flight) { derivedStateOf {
        if(flight) scroll.value > scroll.maxValue/2 else !scroll.canScrollForward
    } }
    var page by rememberSaveable(rows.hashCode()){ mutableIntStateOf(0) }
    val start=page*4
    val visible=remember(rows,page,columns){
        rows.drop(start).take(4).map { if(flight) Flights.cells(it) else tableCells(columns,it) }
    }
    val shape=RoundedCornerShape(18.dp)
    val sheen=remember { Brush.linearGradient(listOf(Color(0xFF2F402A),Card,Card)) }

    Column(Modifier.fillMaxWidth().clip(shape).background(Card).border(1.dp,Line,shape)){
        Row(Modifier.fillMaxWidth().background(sheen).padding(horizontal=14.dp,vertical=13.dp),
            verticalAlignment=Alignment.CenterVertically){
            if(flight) Text("✈",color=Lime,fontSize=20.sp)
            else Canvas(Modifier.size(18.dp)){
                val cell=size.width/3
                for(i in 0..2) for(j in 0..2) drawRoundRect(
                    color=if(i==0 || j==0)Lime else Lime.copy(alpha=.42f),
                    topLeft=androidx.compose.ui.geometry.Offset(cell*i,cell*j),
                    size=androidx.compose.ui.geometry.Size(cell*.76f,cell*.76f),
                    cornerRadius=androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
            }
            Spacer(Modifier.width(9.dp))
            Text(if(flight)"Flight comparison" else "Table",Modifier.weight(1f),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
            val count=if(flight) {
                if(rows.size==1)"1 flight" else "${rows.size} flights"
            } else {
                (if(rows.size==1)"1 row" else "${rows.size} rows")+" · "+
                    (if(columns.size==1)"1 column" else "${columns.size} columns")
            }
            Text(count,fontSize=12.sp,color=Muted)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()){
            val scale=LocalDensity.current.fontScale.coerceAtLeast(1f)
            val widths=if(flight){
                val wide=maxWidth>=650.dp*scale
                val unit=if(wide) maxWidth/1.75f else maxWidth.coerceAtLeast(324.dp*scale)
                listOf(.25f,.20f,.20f,.35f,.38f,.37f).map { unit*it }
            }else{
                val slots=(maxWidth/(100.dp*scale)).toInt().coerceAtLeast(2).coerceAtMost(columns.size)
                // Allocate whole pixels, so rounding never adds a phantom scroll affordance.
                with(LocalDensity.current){
                    val pixels=maxWidth.roundToPx()
                    List(columns.size){ i -> (pixels/slots+if(i==0)pixels%slots else 0).toDp() }
                }
            }
            Column(Modifier.horizontalScroll(scroll)){
                TableRow(labels,labels,widths,scroll,header=true)
                visible.forEachIndexed { index, values ->
                    TableRow(values,labels,widths,scroll,shaded=index%2==1)
                }
            }
        }
        if(scroll.canScrollForward || scroll.canScrollBackward){
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),
                verticalAlignment=Alignment.CenterVertically){
                Canvas(Modifier.weight(1f).height(3.dp)){
                    val width=size.width
                    drawRect(Line)
                    val range=scroll.maxValue.coerceAtLeast(1)
                    val thumb=width*scroll.viewportSize/(scroll.viewportSize.toFloat()+range)
                    val x=(width-thumb)*scroll.value/range
                    drawRect(Lime,topLeft=androidx.compose.ui.geometry.Offset(x,0f),
                        size=androidx.compose.ui.geometry.Size(thumb,size.height))
                }
                Spacer(Modifier.width(16.dp))
                TextButton({scope.launch {
                    val total=scroll.viewportSize+scroll.maxValue
                    val cell=(total/columns.size).coerceAtLeast(1)
                    val step=(scroll.viewportSize/cell-1).coerceAtLeast(1)
                    scroll.scrollTo(when {
                        atRight -> 0
                        flight -> scroll.maxValue
                        else -> (scroll.value/cell+step)*cell
                    })
                }}){
                    Text(if(flight) {
                        if(atRight)"←  Show route" else "Show arrivals  →"
                    }else if(atRight)"←  First columns" else "More columns  →")
                }
            }
        }
        if(rows.size>4){
            HorizontalDivider(color=Line)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                verticalAlignment=Alignment.CenterVertically){
                TextButton({page--},enabled=page>0){Text("Previous")}
                Text("${start+1}–${start+visible.size} of ${rows.size}",fontSize=13.sp,color=Muted)
                TextButton({page++},enabled=start+visible.size<rows.size){Text("Next")}
            }
        }
    }
}

internal fun tableCells(columns:List<Field>,row:Values) =
    columns.map { row[it.key]?.takeIf(String::isNotBlank) ?: "—" }

@Composable private fun TableRow(values:List<String>,labels:List<String>,widths:List<Dp>,scroll:ScrollState,
                                  header:Boolean=false,shaded:Boolean=false){
    val fill=when {
        header -> Color(0xFF303732)
        shaded -> Color(0xFF202522)
        else -> Color(0xFF1A1E1C)
    }
    Row(Modifier.height(IntrinsicSize.Min).clearAndSetSemantics {
        if(header)heading()
        contentDescription=if(header)values.joinToString() else values.mapIndexed { i,value ->
            labels[i]+" "+(if(value=="—")"unavailable" else value)
        }.joinToString()
    }){
        values.forEachIndexed { index,value ->
            // The single scroll surface keeps the header and all rows aligned.
            // Pin the opaque first cell during placement without recomposition.
            val pin=if(index==0)Modifier.zIndex(1f).offset { IntOffset(scroll.value,0) } else Modifier
            Box(pin.width(widths[index]).fillMaxHeight().background(fill)
                .padding(horizontal=9.dp,vertical=if(header)10.dp else 14.dp),
                contentAlignment=Alignment.CenterStart){
                Text(value,
                    color=when {
                        header -> Color(0xFFCED7D0)
                        index==0 -> Lime
                        value=="—" -> Muted
                        else -> LocalContentColor.current
                    },
                    fontSize=if(header)12.sp else 14.sp,
                    lineHeight=if(header)16.sp else 19.sp,
                    fontWeight=if(header || index==0)FontWeight.SemiBold else FontWeight.Normal,
                    style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
            }
        }
    }
}
