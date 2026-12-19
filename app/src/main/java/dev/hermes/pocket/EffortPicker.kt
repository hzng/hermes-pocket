package dev.hermes.pocket

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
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

// Wake Slider's bar crest, sampled on a small Canvas only while the level changes.
@Composable private fun EffortWave(level:String,modifier:Modifier){
    val motion=motionAllowed()
    val energy by animateFloatAsState(amplitude(level),
        if(motion)spring(dampingRatio=.72f,stiffness=280f) else snap(),label="Effort wave")
    Canvas(modifier) {
        val amount=energy.coerceIn(0f,1f)
        val count=31
        val spacing=size.width/count
        for(i in 0 until count){
            val t=(i+.5f)/count
            val x=t*size.width
            val peak=sin(PI.toFloat()*t).pow(1.2f)
            val pulse=abs(cos(t*9f-amount*4f))
            val h=size.height*(.025f+.45f*amount*peak*(.22f+.78f*pulse))
            val color=lerp(Color(0xFF598A69),Lime,peak)
            drawLine(color,Offset(x,center.y-h),Offset(x,center.y+h),spacing*.55f,StrokeCap.Round)
        }
    }
}

// Rubber Segment. A faster leading edge stretches the pill and the tail catches
// up. Rows with no selection draw no thumb. Each option is a native radio target.
@Composable private fun SegmentTrack(items:List<Item>,chosen:String,select:(String)->Unit){
    val index=items.indexOfFirst { it.value==chosen }
    val motion=motionAllowed()
    val track=if(index<0)Modifier else {
        val lead by animateFloatAsState(index.toFloat(),if(motion)tween(180) else snap(),label="Leading edge")
        val tail by animateFloatAsState(index.toFloat(),if(motion)tween(255) else snap(),label="Trailing edge")
        Modifier.drawBehind {
            val unit=size.width/items.size
            val left=minOf(lead,tail)*unit
            val width=(1+abs(lead-tail))*unit
            val x=if(layoutDirection==LayoutDirection.Ltr)left else size.width-left-width
            val origin=Offset(x+1f,1f)
            val dim=Size(width-2f,size.height-2f)
            val corner=CornerRadius(24.dp.toPx())
            drawRoundRect(Color(0xFF304329),origin,dim,corner)
            drawRoundRect(Lime.copy(.4f),origin,dim,corner,style=Stroke(1.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Page).padding(4.dp)
        .height(IntrinsicSize.Min).then(track)){
        items.forEach { item ->
            val selected=item.value==chosen
            Box(Modifier.weight(1f).fillMaxHeight().heightIn(min=48.dp)
                .clip(RoundedCornerShape(24.dp)).selectable(selected,role=Role.RadioButton,
                    onClick={select(item.value)}).padding(horizontal=4.dp,vertical=8.dp),
                contentAlignment=Alignment.Center){
                Text(item.title,color=if(selected)Lime else Color(0xFFCCD1CB),fontSize=14.sp,
                    fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center,lineHeight=18.sp)
            }
        }
    }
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
        Row(Modifier.fillMaxWidth().background(wash,shape).border(1.dp,Color(0xFF36453B),shape)
            .padding(18.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).semantics(mergeDescendants=true){liveRegion=LiveRegionMode.Polite}){
                Text(option?.title ?: effortLabel(current),fontSize=27.sp,lineHeight=32.sp,
                    fontWeight=FontWeight.SemiBold,color=Lime)
                Spacer(Modifier.height(5.dp))
                Text(option?.detail ?: "Current setting reported by Hermes.",fontSize=14.sp,lineHeight=19.sp,
                    minLines=2,color=Color(0xFFD1D9D1))
            }
            Spacer(Modifier.width(8.dp))
            EffortWave(chosen,Modifier.fillMaxWidth(.37f).height(80.dp))
        }
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()){
            val longest=if(panel.items.any { it.title.length>7 })94.dp else 78.dp
            val capacity=(maxWidth/(longest*LocalDensity.current.fontScale.coerceAtLeast(1f))).toInt().coerceIn(1,4)
            val rows=effortRows(panel.items,capacity)
            Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                rows.forEach { group -> SegmentTrack(group,chosen){ chosen=it } }
            }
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
