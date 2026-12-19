package dev.hermes.pocket

// Native adaptations for Hermes Pocket from the React Bits public library.
// David Haz, MIT + Commons Clause. See assets/React-Bits-LICENSE.txt.
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
internal fun motionAllowed() = Settings.Global.getFloat(LocalContext.current.contentResolver,
    Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f

@Composable
private fun loop(label:String,ms:Int):State<Float>{
    if(!motionAllowed()) return remember { mutableFloatStateOf(.25f) }
    val transition=rememberInfiniteTransition(label=label)
    return transition.animateFloat(0f,1f,infiniteRepeatable(tween(ms,easing=LinearEasing)),label=label)
}

// Floating Lines. Fold the shader's sin(x)*cos(phase) + cos(x)*sin(phase)
// into a sampled sine and draw only the colored contours on the sign-in hero.
@Composable
internal fun FloatingLines(){
    val flow by loop("Flow",32000)
    val waves=remember { listOf(
        Triple(1f,.2f,Color(0xFF8E8CF9)),
        Triple(2f,.15f,Color(0xFF65E9CC)),
        Triple(1.5f,.2f,Lime)) }
    val path=remember { Path() }
    // All 36 contours sample the same x coordinates. Cache their spatial
    // terms so each moving phase only needs one sine and cosine per contour.
    val waveTable=remember {
        listOf(1f,1.2f,.6f).map {frequency ->
            val x=FloatArray(65){(it/64f-.5f)*4.8f*frequency}
            FloatArray(65){sin(x[it])} to FloatArray(65){cos(x[it])}
        }
    }
    val spacing=remember {FloatArray(65)}
    val bend=remember {FloatArray(65)}
    val gradients=remember { waves.map { (_,_,tone) ->
        Brush.horizontalGradient(0f to tone.copy(.58f),.29f to tone.copy(.9f),
            .5f to tone.copy(.1f),.73f to tone.copy(.88f),1f to tone.copy(.55f))
    }}
    Canvas(Modifier.fillMaxSize()){
        val t=flow*2f*PI.toFloat()
        val w=size.width
        val h=size.height
        val (sinX,cosX)=waveTable[0]
        val (sinCurl,cosCurl)=waveTable[1]
        val (sinRipple,cosRipple)=waveTable[2]
        for((layer,wave) in waves.withIndex()){
            val (offset,step,tone)=wave
            val middle=h*(.42f+.094f*layer)
            drawRect(Brush.radialGradient(listOf(tone.copy(.112f),Color.Transparent),
                Offset(w*(.2f+layer*.3f),middle),h*.38f))
            val color=gradients[layer]
            val drift=sin(t+layer)*.68f
            val curlPhase=layer*1.26f+t
            val curlCos=cos(curlPhase)
            val curlSin=sin(curlPhase)
            val gapCos=cos(t+layer)
            val gapSin=sin(t+layer)
            val rippleCos=cos(layer+t*2f)
            val rippleSin=sin(layer+t*2f)
            for(j in bend.indices){
                bend[j]=.07f*(sinRipple[j]*rippleCos+cosRipple[j]*rippleSin)+
                    .083f*(cosCurl[j]*curlCos-sinCurl[j]*curlSin)
                spacing[j]=.009f*(cosCurl[j]*gapCos-sinCurl[j]*gapSin)
            }
            for(i in 0..11){
                val shift=offset+step*i
                val phase=shift+i*.032f+drift
                val amp=sin(shift+t*2f)*.074f
                val a=cos(phase)*amp
                val b=sin(phase)*amp
                val gap=i-5.5f
                path.reset()
                for(j in 0..64){
                    val u=j/64f
                    val y=middle+h*(sinX[j]*a+cosX[j]*b+bend[j]+gap*spacing[j])
                    if(j==0) path.moveTo(0f,y) else path.lineTo(u*w,y)
                }
                val intensity=(1f-abs(i-5.5f)/7f)*(if(layer==0) .68f else .87f)
                drawPath(path,color,style=Stroke(5.dp.toPx()),alpha=.06f*intensity)
                drawPath(path,color,style=Stroke(.85.dp.toPx()),alpha=intensity)
            }
        }
    }
}

@Composable
internal fun Wordmark(){
    val time by loop("Wordmark",11000)
    val x=sin(2*PI.toFloat()*time)
    Text("Hermes Pocket",style=TextStyle(
        brush=Brush.linearGradient(listOf(Color(0xFFF6FFF2),Lime,Color(0xFF8FEAD2),Color(0xFFF6FFF2)),
            Offset(280*x-160f,0f),Offset(850+280*x,120f)),
        fontSize=35.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1.45).sp))
}

// Star Border. PathMeasure gives us rounded-corner arc length without a
// separate mesh. Each tail wraps continuously through the start of the path.
@Composable
internal fun Modifier.starBorder(): Modifier {
    val phase by loop("Star border",4600)
    return drawWithCache {
        val rim=Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero,size).deflate(1.dp.toPx()),CornerRadius(17.dp.toPx()))) }
        val measure=PathMeasure().apply { setPath(rim,true) }
        val length=measure.length
        val segment=Path()
        val glow=Stroke(5.dp.toPx(),cap=StrokeCap.Round)
        val core=Stroke(1.6.dp.toPx(),cap=StrokeCap.Round)
        onDrawWithContent {
            drawContent()
            val head=phase*length
            val tail=length*.24f/42
            for(i in 0..41){
                val end=(head-i*tail+length)%length
                val alpha=(1f-i/42f).pow(2)
                segment.reset()
                if(end<tail) measure.getSegment(length+end-tail,length,segment)
                measure.getSegment(max(0f,end-tail),end,segment)
                drawPath(segment,Color.White.copy(.24f*alpha),style=glow)
                drawPath(segment,Color.White.copy(alpha),style=core)
            }
            val at=measure.getPosition(head)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(.63f),Color.Transparent),at,8.dp.toPx()),8.dp.toPx(),at)
        }
    }
}

// Prompt Bar's seven corresponding vertices. Morph to a stop control only
// while a request is active. The gateway determines whether Stop is enabled.
private val arrow=floatArrayOf(12f,4f,19f,11f,12.35f,4.35f,12.35f,20f,11.65f,20f,11.65f,4.35f,5f,11f)
private val square=floatArrayOf(12f,6f,18f,6f,18f,12f,18f,18f,6f,18f,6f,12f,6f,6f)
@Composable
internal fun SubmitButton(stop:Boolean,enabled:Boolean,act:()->Unit) {
    val morph by animateFloatAsState(if(stop)1f else 0f,
        if(motionAllowed())tween(240,easing=CubicBezierEasing(.77f,0f,.175f,1f)) else snap(),label="Send or stop")
    val path=remember { Path() }
    val fill=if(enabled)Lime else Color.White.copy(.11f)
    IconButton(onClick=act,enabled=enabled,modifier=Modifier.size(48.dp)
        .drawBehind {
            val inset=4.dp.toPx()
            drawRoundRect(fill,Offset(inset,inset),Size(size.width-2*inset,size.height-2*inset),
                CornerRadius(13.dp.toPx()))
        }
        .semantics { contentDescription=if(stop)"Stop" else "Send" }){
        Canvas(Modifier.size(24.dp)){
            val progress=morph
            val px=size.width/24f
            fun mix(i:Int)=(arrow[i]+(square[i]-arrow[i])*progress)*px
            path.reset()
            path.moveTo(mix(0),mix(1))
            for(i in 2..12 step 2) path.lineTo(mix(i),mix(i+1))
            path.close()
            val color=if(enabled)Ink else Color(0xFFD0DFD7)
            withTransform({
                val phase=sin(PI.toFloat()*progress)
                rotate(if(stop)8f*phase else -8f*phase)
                scale(1-.12f*phase,1+.12f*phase)
            }){
                drawPath(path,color)
                drawPath(path,color,style=Stroke(1.65f*px,join=StrokeJoin.Round))
            }
        }
    }
}

@Composable
internal fun ShinyStatus(message:String,modifier:Modifier){
    val sweep by loop("Tool activity",1800)
    val brightness by loop("Breath",1600)
    Row(modifier,verticalAlignment=Alignment.CenterVertically){
        Canvas(Modifier.size(17.dp)){
            val r=center.x
            drawPath(Path().apply {
                moveTo(r,0f)
                quadraticTo(r,r,2*r,r)
                quadraticTo(r,r,r,2*r)
                quadraticTo(r,r,0f,r)
                quadraticTo(r,r,r,0f)
            },Lime,alpha=.775f+.225f*cos(brightness*2*PI.toFloat()))
        }
        Spacer(Modifier.width(9.dp))
        val px=with(androidx.compose.ui.platform.LocalDensity.current){120.dp.toPx()}
        val start=sweep*px*3.6f-px
        Text(message,style=TextStyle(brush=Brush.linearGradient(listOf(Muted,Color.White,Muted),
            Offset(start,0f),Offset(start+px,px*.15f)),fontSize=15.sp),maxLines=1,
            overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
    }
}
