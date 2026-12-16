package dev.hermes.pocket

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import org.json.JSONArray
import kotlin.math.*

enum class Mood { Idle, Thinking, Curious, Error, Success }
val Lime = Color(0xFFBFFA89)
val Ink = Color(0xFF121512)

private class Rig(data: JSONArray) {
    val poses = Array(data.length()) { frame ->
        Array(3) { part ->
            val path = data.getJSONArray(frame).getJSONArray(part)
            FloatArray(path.length()) { path.getDouble(it).toFloat() }
        }
    }
    private val paths = Array(3){ Path() }
    private val weights = Array(3){ FloatArray(poses.size){Float.NaN} }
    private var lastTint=Color.Unspecified
    private lateinit var finish:Brush
    fun fill(tint:Color):Brush {
        if(lastTint!=tint){
            finish=Brush.linearGradient(listOf(lerp(tint,Color.White,.23f),tint,lerp(tint,Ink,.1f)),
                Offset(150f,130f),Offset(335f,429f))
            lastTint=tint
        }
        return finish
    }
    fun shape(part: Int, mix: List<State<Float>>): Path {
        val path=paths[part]
        val current=weights[part]
        var changed=false
        for(i in current.indices){
            val next=mix[i].value
            if(current[i]!=next){
                current[i]=next
                changed=true
            }
        }
        if(!changed)return path
        fun point(i: Int): Float {
            var value = 0f
            for (j in poses.indices) value += poses[j][part][i] * current[j]
            return value
        }
        path.reset()
        path.moveTo(point(0), point(1))
        for (i in 2 until poses[0][part].size step 4)
            path.quadraticTo(point(i),point(i+1),point(i+2),point(i+3))
        path.close()
        return path
    }
}

// The five projected vector poses come from design/export.mjs. Blend on the
// drawing pass so a blink never recomposes the conversation.
@Composable
fun Sprig(mood: Mood, modifier: Modifier) {
    val context = LocalContext.current
    val rig = remember { Rig(JSONArray(context.assets.open("sprig.json").bufferedReader().use { it.readText() })) }
    val motion = motionAllowed()
    val mix = Mood.entries.map {
        animateFloatAsState(if(it == mood) 1f else 0f, tween(320), label = "Pose")
    }
    val tint by animateColorAsState(when(mood) {
        Mood.Error -> Color(0xFFFFA384)
        Mood.Thinking -> Color(0xFFB2D9FF)
        Mood.Curious -> Color(0xFFFFDD8C)
        else -> Lime
    }, label = "Tint")
    val clock = rememberInfiniteTransition(label="Life")
    val time = if (motion) clock.animateFloat(0f, 12f, infiniteRepeatable(tween(12000,easing=LinearEasing)),label="Drift") else remember { mutableFloatStateOf(0f) }
    Canvas(modifier.semantics { contentDescription = "Sprig, ${mood.name.lowercase()}" }) {
        val t = time.value
        val wave = sin(t * PI.toFloat() / 2)
        val hop = mix[Mood.Success.ordinal].value * abs(sin(t*PI.toFloat()*1.5f))
        val jitter = mix[Mood.Error.ordinal].value * sin(t * PI.toFloat() * 6)
        val x = 6f*sin(t * PI.toFloat()) + 3f*jitter
        val y = 8f*wave - 25f*hop
        val scale = size.minDimension / 400f
        withTransform({
            translate(center.x, center.y)
            scale(scale,scale,Offset.Zero)
            translate(-280f+x,-280f+y)
        }) {
            drawPath(rig.shape(0,mix),rig.fill(tint))
            for (side in 1..2) {
                val eye = rig.shape(side,mix)
                val at = eye.getBounds().center
                val blink = ((abs((t + side * .013f) % 4f - 3.23f) / .10f).coerceIn(.08f,1f))
                val gaze = 6f * tanh(5f * sin(t * PI.toFloat()/3f))
                withTransform({
                    translate(gaze, -3f * wave)
                    scale(1f,blink,at)
                }) {
                    val smile = mix[Mood.Success.ordinal].value
                    drawPath(eye,Ink,alpha=1f-smile)
                    if(smile>0) drawArc(Ink,196f,148f,false,at-Offset(22f,12f),androidx.compose.ui.geometry.Size(44f,46f),alpha=smile,style=Stroke(15f,cap=StrokeCap.Round))
                }
            }
        }
    }
}
