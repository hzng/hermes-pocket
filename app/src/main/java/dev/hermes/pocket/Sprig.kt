package dev.hermes.pocket

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import org.json.JSONArray
import kotlin.math.*

val Lime = Color(0xFFBFFA89)
val Ink = Color(0xFF121512)

internal val Mood.skin: Color get()=when(this){
    Mood.Thinking -> Color(0xFFAACCFF)
    Mood.Working -> Color(0xFF78F0DB)
    Mood.Approval -> Color(0xFFFFD376)
    Mood.Error -> Color(0xFFFFA28C)
    Mood.Curious -> Color(0xFFDBFA85)
    else -> Lime
}

private val Eye=Color(0xFF10251E)
private val LeafLight=Color(0xFFE5FF9B)
private val LeafDark=Color(0xFF53D9A3)

internal class SprigArt(data:JSONArray) {
    private val poses=Array(data.length()){ i ->
        Array(3){ part ->
            val path=data.getJSONArray(i).getJSONArray(part)
            FloatArray(path.length()){ path.getDouble(it).toFloat() }
        }
    }
    private val paths=Array(3){ Path() }
    private val last=FloatArray(poses.size){Float.NaN}
    private val eyeCenters=Array(2){Offset.Zero}
    private val pose=SprigMotion()
    private val left=Path().apply {
        moveTo(282f,164f)
        cubicTo(240f,166f,207f,145f,199f,100f)
        cubicTo(251f,94f,283f,117f,282f,164f)
        close()
    }
    private val right=Path().apply {
        moveTo(269f,162f)
        cubicTo(265f,101f,301f,67f,363f,65f)
        cubicTo(366f,121f,330f,161f,269f,162f)
        close()
    }
    private val leftFill=Brush.linearGradient(listOf(Mint,Color(0xFF41CC91)),Offset(202f,108f),Offset(280f,160f))
    private val rightFill=Brush.linearGradient(listOf(LeafLight,Lime,LeafDark),Offset(327f,64f),Offset(290f,161f))
    private val glint=Path().apply {
        moveTo(0f,-1f)
        quadraticTo(.11f,-.12f,1f,0f)
        quadraticTo(.11f,.12f,0f,1f)
        quadraticTo(-.11f,.12f,-1f,0f)
        quadraticTo(-.11f,-.12f,0f,-1f)
        close()
    }
    private val gloss=Path().apply {
        moveTo(180f,209f)
        quadraticTo(194f,188f,228f,181f)
    }
    private val glossStroke=Stroke(11f,cap=StrokeCap.Round)
    private val smileStroke=Stroke(18f,cap=StrokeCap.Round)
    private val lip=Stroke(4f)
    private var lastTint=Color.Unspecified
    private lateinit var finish:Brush
    private fun bodyFill(tint:Color):Brush {
        if(lastTint!=tint){
            val green=((tint.green-tint.red)*4.2f).coerceIn(0f,1f)
            val bottom=lerp(lerp(tint,Eye,.16f),LeafDark,green)
            finish=Brush.radialGradient(listOf(lerp(tint,Color.White,.51f),tint,bottom),
                Offset(216f,166f),310f)
            lastTint=tint
        }
        return finish
    }
    // Only project new outlines when the expression changes, never for a blink.
    private fun project(weights:FloatArray){
        if(weights.contentEquals(last))return
        weights.copyInto(last)
        paths.forEachIndexed { part,path ->
            fun point(i:Int):Float {
                var v=0f
                for(j in poses.indices) v+=poses[j][part][i]*weights[j]
                return v
            }
            path.reset()
            path.moveTo(point(0),point(1))
            for(i in 2 until poses[0][part].size step 4)
                path.quadraticTo(point(i),point(i+1),point(i+2),point(i+3))
            path.close()
            if(part!=0)eyeCenters[part-1]=path.getBounds().center
        }
    }
    private fun DrawScope.star(x:Float,y:Float,r:Float,color:Color){
        if(r<.5f)return
        withTransform({ translate(x,y);scale(r,r,Offset.Zero) }){drawPath(glint,color)}
    }
    fun draw(scope:DrawScope,mood:Mood,weights:FloatArray,tint:Color,seconds:Float,
             boop:Float=-1f,motion:Boolean=true)=with(scope) {
        project(weights)
        pose.sample(mood,seconds,boop,motion)
        val unit=size.minDimension/438f
        val small=size.minDimension/density<80f
        val smile=weights[Mood.Success.mesh]
        val worry=weights[Mood.Error.mesh]
        withTransform({
            translate(center.x,center.y)
            scale(unit,unit,Offset.Zero)
            translate(-280f+pose.x,-246f+pose.y)
            rotate(pose.roll,Offset(280f,278f))
            scale(1f/pose.stretch,pose.stretch,Offset(280f,285f))
        }){
            rotate(-pose.flutter,Offset(277f,156f)){ drawPath(left,leftFill) }
            rotate(pose.flutter,Offset(277f,156f)){ drawPath(right,rightFill) }
            drawPath(paths[0],bodyFill(tint))
            drawPath(paths[0],Color.White.copy(.28f),style=lip)
            drawPath(gloss,Color.White.copy(.57f),style=glossStroke)
            for(i in 0..1){
                val side=2*i-1f
                val at=eyeCenters[i]
                val here=at+Offset(pose.gaze+side*10f,pose.pitch)
                val happy=max(smile,if(i==1)pose.wink else 0f)
                val open=pose.blink*(1f-.15f*worry)
                if(!small || happy>.2f) {
                    drawOval(Color(0xFFFF8478),here+Offset(32f*side-18f,32f),Size(36f,17f),
                        alpha=.24f+.45f*happy)
                }
                withTransform({
                    translate(here.x-at.x,here.y-at.y)
                    rotate(9f*worry*side,at)
                    scale(if(i==1 && mood==Mood.Approval)1.16f else 1.08f,open,at)
                }){
                    // Keep catchlights inside the eye even at a steep projected angle.
                    val turn=weights[Mood.Curious.mesh]+worry
                    if(turn<1f)drawPath(paths[i+1],Eye,alpha=(1f-turn)*(1f-happy))
                    if(turn>0f)drawRoundRect(Eye,at-Offset(18f,36f),Size(36f,72f),CornerRadius(18f),alpha=turn*(1f-happy))
                    drawCircle(Color.White,if(small)8f else 7f,at+Offset(-4f,-15f),alpha=.92f*(1f-happy))
                }
                if(worry>0f)drawLine(Eye,here+Offset(-14f*side,-57f),here+Offset(12f*side,-47f),
                    9f,StrokeCap.Round,alpha=worry)
                if(happy>0f)drawArc(Eye,196f,148f,false,here-Offset(24f,11f),Size(48f,49f),
                    alpha=happy,style=smileStroke)
            }
        }
        withTransform({translate(center.x,center.y);scale(unit,unit,Offset.Zero)}){
            if(mood==Mood.Thinking){
                for(i in 0..2){
                    val b=if(motion)sin(seconds*5f-i*1.1f) else 0f
                    drawCircle(tint,11f+2f*b,Offset(112f+i*32f,-111f-6f*b))
                }
            }
            if(mood==Mood.Approval){
                drawLine(tint,Offset(-153f,-155f),Offset(-145f,-121f),18f,StrokeCap.Round)
                drawCircle(tint,10f,Offset(-140f,-96f))
            }
            if(mood==Mood.Success || boop>=0f){
                star(164f,-111f,31f*pose.twinkle,LeafLight)
                star(-159f,-118f,22f*pose.twinkle,Mint)
                star(183f,-61f,13f*pose.twinkle,Color.White)
            }
        }
    }
}

// Read timing in Canvas only. Limit background work to the visible, resumed activity.
@Composable
fun Sprig(mood:Mood,modifier:Modifier,tap:Int=0) {
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val art=remember { SprigArt(JSONArray(context.assets.open("sprig.json").bufferedReader().use { it.readText() })) }
    val blend=remember { FloatArray(5) }
    val motion=motionAllowed()
    val mix=blend.indices.map {
        animateFloatAsState(if(it==mood.mesh)1f else 0f,if(motion)tween(290) else snap(),label="Sprig pose")
    }
    val tint by animateColorAsState(mood.skin,if(motion)tween(290) else snap(),label="Sprig color")
    var time by remember(mood,tap){mutableFloatStateOf(0f)}
    var running by remember { mutableStateOf(motion) }
    var poked by remember(mood) { mutableStateOf(false) }
    LaunchedEffect(tap){
        if(tap>0){ poked=true;delay(830);poked=false }
    }
    LaunchedEffect(lifecycle,mood,tap,motion) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            val systemScale=coroutineContext[MotionDurationScale]
            snapshotFlow { systemScale?.scaleFactor ?: if(motion)1f else 0f }.collectLatest { duration ->
                running=duration>0f
                if(!running){ time=0f;return@collectLatest }
                val start=withFrameMillis { it }
                while(isActive){
                    val now=withFrameMillis { it }
                    time=(now-start)/1000f/duration
                    delay(if(mood==Mood.Idle && time>1f)32L else 20L)
                }
            }
        }
    }
    Canvas(modifier.semantics { contentDescription="Sprig, ${mood.name.lowercase()}" }){
        for(i in blend.indices)blend[i]=mix[i].value
        art.draw(this,mood,blend,tint,time,if(poked)time else -1f,running)
    }
}
