package dev.hermes.pocket

// Native adaptations of React Bits Pill Nav, Rubber Segment and Spotlight Card.
// Sources and credits in design/React-Bits-review.md.
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.*

internal val Mint=Color(0xFF8DE7D6)
internal val Lilac=Color(0xFFC7B7FF)
internal val Peach=Color(0xFFFFC79B)
internal val Raised=Color(0xFF242A29)
internal val Tile=RoundedCornerShape(22.dp)

internal fun Modifier.spotlight(tone:Color=Mint,shape:Shape=Tile,strong:Boolean=false):Modifier =
    clip(shape).background(Brush.linearGradient(listOf(
        lerp(Card,tone,if(strong).115f else .048f),Card,Color(0xFF181C1D))))
        .border(1.dp,Brush.linearGradient(listOf(tone.copy(if(strong).28f else .15f),Line,Color.White.copy(.065f))),shape)

@Composable internal fun Badge(text:String,tone:Color=Lime,dot:Boolean=false){
    Row(Modifier.background(tone.copy(.10f),RoundedCornerShape(11.dp)).padding(horizontal=9.dp,vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        if(dot)Box(Modifier.size(6.dp).background(tone,CircleShape))
        Text(text,Modifier.widthIn(max=96.dp),color=tone,fontSize=12.sp,lineHeight=16.sp,
            fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

// A single spring-driven thumb. All choices keep native tab semantics and touch targets.
@Composable internal fun PocketSwitch(labels:List<String>,selected:Int,modifier:Modifier=Modifier,
                                     enabled:Boolean=true,choose:(Int)->Unit){
    val motion=motionAllowed()
    val position by animateFloatAsState(selected.toFloat(),if(motion)spring(.82f,430f) else snap(),label="Tab highlight")
    val shape=RoundedCornerShape(18.dp)
    Row(modifier.fillMaxWidth().selectableGroup().background(Color(0xFF171B1C),shape)
        .border(1.dp,Line,shape).padding(4.dp).drawWithCache {
            val width=size.width/labels.size
            val radius=CornerRadius(14.dp.toPx())
            val fill=Brush.horizontalGradient(listOf(Lime,Color(0xFFA4EFB0)))
            onDrawBehind {
                val p=position.coerceIn(0f,labels.lastIndex.toFloat())
                val x=if(layoutDirection==LayoutDirection.Ltr)p else labels.lastIndex-p
                val stretch=min(x,labels.lastIndex-x)*5.dp.toPx()
                drawRoundRect(fill,Offset(x*width-stretch,0f),Size(width+stretch*2,size.height),radius)
            }
        }){
        labels.forEachIndexed { i,label ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                .selectable(i==selected,enabled=enabled,role=Role.Tab){choose(i)}
                .heightIn(min=46.dp).padding(horizontal=4.dp,vertical=6.dp),contentAlignment=Alignment.Center){
                val active=if(i==0)position<.5f else position>=.5f
                Text(label,fontWeight=FontWeight.SemiBold,color=if(active)Ink else Muted,fontSize=15.sp,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center,lineHeight=19.sp)
            }
        }
    }
}

internal enum class Glyph { Chat, Library, Clock, Sliders, Spark, Mail, Calendar, Task, Plug, Gem, Globe, Pen, Layers }

// Draw the same rounded 24-unit outlines at navigation and list sizes.
@Composable internal fun Mark(icon:Glyph,color:Color,modifier:Modifier=Modifier){
    Canvas(modifier.size(22.dp)) {
        val u=size.minDimension/24
        val stroke=Stroke(1.8f,cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun line(x:Float,y:Float,x2:Float,y2:Float)=drawLine(color,Offset(x,y),Offset(x2,y2),1.8f,StrokeCap.Round)
        fun ring(x:Float,y:Float,r:Float)=drawCircle(color,r,Offset(x,y),style=stroke)
        fun box(x:Float,y:Float,w:Float,h:Float,r:Float=3f)=drawRoundRect(color,Offset(x,y),Size(w,h),CornerRadius(r),style=stroke)
        fun outline(vararg points:Float){
            val path=Path().apply { moveTo(points[0],points[1]);for(i in 2 until points.size step 2)lineTo(points[i],points[i+1]) }
            drawPath(path,color,style=stroke)
        }
        scale(u,u,Offset.Zero) {
            when(icon){
                Glyph.Chat -> {
                    drawPath(Path().apply{
                        moveTo(4f,16f);quadraticTo(2f,14f,2f,11f);cubicTo(2f,0f,22f,0f,22f,11f)
                        quadraticTo(22f,20f,10f,19f);lineTo(4f,21f);close()
                    },color,style=stroke)
                    for(x in listOf(8f,12f,16f))drawCircle(color,1.1f,Offset(x,11f))
                }
                Glyph.Library -> {box(3f,4f,4f,16f,1f);box(8f,4f,4f,16f,1f);rotate(-15f,Offset(17f,12f)){box(15f,5f,5f,15f,1f);line(15f,9f,20f,9f)}}
                Glyph.Clock -> {ring(12f,12f,9f);outline(12f,7f,12f,12f,16f,14f)}
                Glyph.Sliders -> {line(3f,7f,6f,7f);ring(9f,7f,2.6f);line(12f,7f,21f,7f);line(3f,17f,12f,17f);ring(15f,17f,2.6f);line(18f,17f,21f,17f)}
                Glyph.Spark -> {
                    drawPath(Path().apply{
                        moveTo(10f,4f);quadraticTo(11f,12f,18f,13f);quadraticTo(11f,14f,10f,21f)
                        quadraticTo(9f,14f,2f,13f);quadraticTo(9f,12f,10f,4f)
                    },color,style=stroke)
                    line(18f,3f,18f,8f);line(15.5f,5.5f,20.5f,5.5f)
                }
                Glyph.Mail -> { box(2.5f,5f,19f,14f);outline(3f,7f,12f,13f,21f,7f) }
                Glyph.Calendar -> {box(3f,5f,18f,16f);line(3f,10f,21f,10f);line(8f,3f,8f,7f);line(16f,3f,16f,7f);line(8f,15f,11f,15f)}
                Glyph.Task -> {box(3f,3f,18f,18f,5f);outline(7.5f,12f,11f,15.5f,17f,9f)}
                Glyph.Plug -> {line(9f,3f,9f,8f);line(15f,3f,15f,8f);line(5f,8f,19f,8f);outline(6f,8f,6f,13f,10f,17f,14f,17f,18f,13f,18f,8f);line(12f,17f,12f,21f)}
                Glyph.Gem -> {outline(3f,15f,8f,5f,15f,2f,21f,13f,17f,21f,8f,20f,3f,15f);outline(8f,20f,13f,10f,15f,2f);line(13f,10f,21f,13f)}
                Glyph.Globe -> {ring(12f,12f,9f);drawOval(color,Offset(8f,3f),Size(8f,18f),style=stroke);line(3f,12f,21f,12f)}
                Glyph.Pen -> {outline(4f,20f,5f,15f,17f,3f,21f,7f,9f,19f,4f,20f);line(14f,6f,18f,10f)}
                Glyph.Layers -> {outline(2f,8f,12f,3f,22f,8f,12f,13f,2f,8f);outline(3f,13f,12f,17f,21f,13f);outline(3f,17f,12f,21f,21f,17f)}
            }
        }
    }
}

@Composable internal fun IconTile(icon:Glyph,tone:Color){
    Box(Modifier.size(42.dp).background(tone.copy(.11f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){
        Mark(icon,tone)
    }
}

// Static illustration. Cache the silhouettes and lighting for the current size.
// No shader loop, bitmaps or per-frame clock.
internal fun Modifier.horizon():Modifier=clipToBounds().drawWithCache {
    val w=size.width
    val h=size.height
    val sun=Offset(.78f*w,.39f*h)
    val glow=Brush.radialGradient(listOf(Color(0x888FF2C1),Color(0x335BB4BB),Color.Transparent),sun,w*.46f)
    val orb=Brush.verticalGradient(listOf(Color(0xFFE5FFAC),Color(0xFF8FEDD1)),h*.16f,h*.65f)
    val fade=Brush.horizontalGradient(0f to Color(0xFF192827),.30f to Color(0xFF192827),.76f to Color.Transparent)
    val colors=listOf(Color(0xFF588F7D),Color(0xFF33665D),Color(0xFF1E4944),Color(0xFF112F31))
    val hills=List(4){ layer ->
        Path().apply {
            moveTo(0f,h)
            for(i in 0..96){
                val u=i/96f
                val z=.66f+layer*.09f+sin(u*9+layer*2.2f)*.092f+cos(25*u+layer)*.029f+sin(i*7.4f)*.008f
                lineTo(w*u,h*z)
            }
            lineTo(w,h);close()
        }
    }
    val pines=Path().apply {
        for(i in 0..20){
            val x=w*(.81f+i*.011f)
            val top=h*(.89f-.15f*(i/20f)-.19f*(.5f+.5f*cos(i*5.3f)))
            val dx=(h-top)*.15f
            moveTo(x,top);lineTo(x-dx,top+(h-top)*.46f);lineTo(x-dx*.5f,top+(h-top)*.46f)
            lineTo(x-dx*1.4f,h);lineTo(x+dx*1.4f,h);lineTo(x+dx*.5f,top+(h-top)*.46f)
            lineTo(x+dx,top+(h-top)*.46f);close()
        }
    }
    val r=min(h*.185f,w*.083f)
    onDrawBehind {
        drawRect(Color(0xFF193637))
        drawRect(glow)
        repeat(23){i -> drawCircle(Color.White.copy(.48f),if(i%4==0)1.dp.toPx() else .55.dp.toPx(),
            Offset(w*(.48f+((i*37)%53)*.01f),h*(.08f+((i*11+i*i*3)%43)*.01f))) }
        drawCircle(orb,r,sun)
        repeat(3){drawCircle(Mint.copy(.26f-it*.055f),r*(1.33f+it*.43f),sun,style=Stroke(.7.dp.toPx()))}
        hills.forEachIndexed{i,path->drawPath(path,colors[i])}
        drawPath(pines,Color(0xFF0E2527))
        drawRect(fade)
    }
}
