package dev.hermes.pocket

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.*

// Visual intensity only. Never infer a missing provider level from the artwork.
private fun amplitude(level:String)=when(level) {
    "none" -> 0f
    "minimal" -> .15f
    "low" -> .31f
    "medium" -> .58f
    "high" -> .82f
    "xhigh" -> .92f
    "max","ultra" -> 1f
    else -> .45f
}

@Composable internal fun EffortButton(level:String,changing:Boolean,enabled:Boolean,open:()->Unit) {
    val label=if(changing)"…" else effortLabel(level)
    val tint=if(enabled || changing)Lime else Muted
    val active=level.isNotBlank()
    Box(Modifier.padding(horizontal=5.dp).heightIn(min=48.dp)
        .clip(CircleShape).clickable(enabled=enabled,role=Role.Button,onClick=open)
        .semantics {
            contentDescription=EFFORT_PANEL
            stateDescription=when { changing -> "Applying"; active -> label; else -> "Profile default" }
        },contentAlignment=Alignment.Center){
        Row(Modifier.background(tint.copy(alpha=if(active).13f else .06f),CircleShape)
            .border(1.dp,tint.copy(alpha=if(active).3f else .14f),CircleShape)
            .padding(horizontal=9.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Canvas(Modifier.size(15.dp)){
                val amp=amplitude(level)
                repeat(5){ i ->
                    val x=size.width*(i+.5f)/5
                    val h=size.height*(.07f+amp*when(i){1->.23f;2->.43f;3->.29f;else->.07f})
                    drawLine(tint,Offset(x,center.y-h),Offset(x,center.y+h),1.65.dp.toPx(),StrokeCap.Round)
                }
            }
            Text(if(!changing && level=="xhigh")"XHigh" else label,color=tint,fontSize=13.sp,
                lineHeight=16.sp,fontWeight=FontWeight.SemiBold,
                modifier=Modifier.widthIn(max=66.dp).clearAndSetSemantics {},maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}

// React Bits Wake Slider. The waveform IS the track. Use Material's native
// touch, keyboard and accessibility handling, with one detent per offered choice.
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun EffortSlider(items:List<Item>,chosen:String,select:(String)->Unit){
    val stops=remember(items){effortStops(items)}
    if(stops.size<2){
        stops.singleOrNull()?.let { only ->
            OutlinedButton({select(only.value)},enabled=chosen!=only.value,modifier=Modifier.fillMaxWidth()){
                Text(only.title)
            }
        }
        return
    }
    val index=stops.indexOfFirst { it.value==chosen }
    val last=stops.lastIndex
    val motion=motionAllowed()
    val energy by animateFloatAsState(amplitude(chosen),
        if(motion)tween(150) else snap(),label="Wave intensity")
    val fraction=index.coerceAtLeast(0).toFloat()/last
    val wake by animateFloatAsState(fraction,
        if(motion)spring(dampingRatio=.85f,stiffness=550f) else snap(),label="Wave crest")
    val label=stops.getOrNull(index)?.title ?: effortLabel(chosen)
    Slider(
        value=index.coerceAtLeast(0).toFloat(),valueRange=0f..last.toFloat(),steps=last-1,
        onValueChange={ value ->
            val level=stops[value.roundToInt().coerceIn(0,last)].value
            if(level!=chosen)select(level)
        },
        modifier=Modifier.fillMaxWidth().semantics {
            contentDescription="Effort level"
            stateDescription=label
        },
        thumb={
            Box(Modifier.zIndex(1f).width(22.dp).height(62.dp),contentAlignment=Alignment.Center){
                Box(Modifier.width(16.dp).fillMaxHeight().background(Lime,CircleShape)
                    .border(1.dp,Color.White.copy(.65f),CircleShape),contentAlignment=Alignment.Center){
                    Box(Modifier.size(3.dp,20.dp).background(Color(0xFF355832),CircleShape))
                }
            }
        },
        track={
            Canvas(Modifier.fillMaxWidth().height(78.dp)){
                val count=(size.width/5.dp.toPx()).roundToInt().coerceIn(20,85)
                val spacing=size.width/count
                val rtl=layoutDirection==LayoutDirection.Rtl
                val amount=energy.coerceIn(0f,1f)
                val crest=wake.coerceIn(0f,1f)
                val mid=center.y
                for(i in 0 until count){
                    val t=(i+.5f)/count
                    val x=(if(rtl)1f-t else t)*size.width
                    val d=abs(t-crest)
                    val envelope=(1f-d*2.8f).coerceAtLeast(0f)
                    val pulse=.32f+.68f*abs(cos(14*t-amount*4f))
                    val h=(3f+amount*11f*pulse+envelope*envelope*18f+3f*abs(sin(18*t))).dp.toPx()
                    val tint=if(t<fraction)lerp(Mint,Lime,t)
                        else lerp(Color(0xFF4A6356),Color(0xFF88A88F),envelope)
                    drawLine(tint,Offset(x,mid-h),Offset(x,mid+h),spacing*.55f,StrokeCap.Round)
                }
                for(i in 0..last){
                    val x=size.width*(if(rtl)last-i else i)/last
                    drawCircle(if(i==index)Lime else Muted.copy(.6f),
                        (if(i==index)2.5f else 1.6f).dp.toPx(),Offset(x,size.height-3.dp.toPx()))
                }
            }
        }
    )
    Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.SpaceBetween){
        Text(stops.first().title,color=if(index==0)Lime else Muted,fontSize=13.sp,
            modifier=Modifier.weight(1f))
        Text(stops.last().title,color=if(index==last)Lime else Muted,fontSize=13.sp,
            modifier=Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.End)
    }
    if(index<0) TextButton({select(stops.first().value)}){Text("Use "+stops.first().title)}
}

@Composable internal fun EffortPicker(panel:Panel,model:String,current:String,preview:Boolean,
                                     close:()->Unit,refresh:()->Unit,apply:(String)->Unit) {
    var chosen by rememberSaveable(current,model,panel.items.map { it.value }){
        mutableStateOf(effortChoice(current))
    }
    val option=panel.items.find { it.value==chosen }
    val pending=panel.pendingEffort(current,chosen)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(start=20.dp,end=20.dp,bottom=24.dp)){
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)){
                Text(EFFORT_PANEL,fontWeight=FontWeight.SemiBold,fontSize=23.sp,color=MaterialTheme.colorScheme.onSurface,
                    modifier=Modifier.semantics { heading() })
                Text(listOf("This chat",model.substringAfterLast("/")).filter { it.isNotBlank() }.joinToString("  ·  "),
                    fontSize=14.sp,color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            IconButton(close) {
                Icon(Icons.Default.Close,"Close without applying",Modifier.size(32.dp)
                    .background(Line,CircleShape).padding(7.dp),tint=Muted)
            }
        }
        Spacer(Modifier.height(20.dp))
        if(panel.items.isEmpty()){
            Text(panel.note,color=Muted,modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
            if(!preview && panel.note!=EFFORT_LOADING)TextButton(refresh){Text("Refresh levels")}
            return@Column
        }
        val shape=RoundedCornerShape(22.dp)
        val wash=remember { Brush.linearGradient(listOf(Color(0xFF151B18),Color(0xFF23352A))) }
        Column(Modifier.fillMaxWidth().background(wash,shape).border(1.dp,Color(0xFF36453B),shape)
            .padding(horizontal=18.dp,vertical=16.dp)){
            Text(option?.title ?: effortLabel(current),fontSize=27.sp,lineHeight=32.sp,
                fontWeight=FontWeight.SemiBold,color=Lime)
            Spacer(Modifier.height(4.dp))
            Text(option?.detail ?: "Current setting reported by Hermes.",fontSize=14.sp,lineHeight=19.sp,
                minLines=2,color=Color(0xFFD1D9D1))
            Spacer(Modifier.height(6.dp))
            EffortSlider(panel.items,chosen){ chosen=it }
        }
        val hint=listOf(panel.note,"Higher effort can take longer and cost more.").filter { it.isNotBlank() }.joinToString(" ")
        Text(hint,Modifier.padding(horizontal=3.dp,vertical=12.dp),color=Muted,fontSize=13.sp,lineHeight=18.sp)
        if(!preview && panel.note.isNotBlank())TextButton(refresh){Text("Refresh levels")}
        Button({if(pending==null)close() else apply(pending)},
            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){
            Text(if(pending==null)"Done" else "Apply",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        }
    }
}
