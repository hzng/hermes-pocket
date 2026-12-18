package dev.hermes.pocket

import kotlin.math.*

// The five projected base meshes are exported in this order by design/export.mjs.
// Tool activity and approval use their own choreography over existing meshes.
enum class Mood(internal val mesh:Int) {
    Idle(0), Thinking(1), Curious(2), Error(3), Success(4), Working(0), Approval(2)
}

// Sampled on the draw pass. Keep a single reusable pose per canvas.
internal class SprigMotion {
    var x=0f
    var y=0f
    var stretch=1f
    var roll=0f
    var flutter=0f
    var gaze=0f
    var pitch=0f
    var blink=1f
    var wink=0f
    var twinkle=0f

    private fun pulse(t:Float,center:Float,radius:Float):Float {
        val f=(1f-abs(t-center)/radius).coerceIn(0f,1f)
        return f*f*(3-2*f)
    }

    fun sample(mood:Mood,seconds:Float,boop:Float=-1f,motion:Boolean=true) {
        val t=if(motion) seconds else 0f
        val tau=2f*PI.toFloat()
        val wave=sin(t*tau/3.8f)
        val turn=sin(t*tau/4.7f)
        val cycle=t%10f
        val glance=pulse(cycle,1.6f,.84f)-pulse(cycle,6.8f,1.25f)
        val beat=sin(t*tau/1.6f)
        val scan=sin(t*tau/2.1f)
        val hop=if(mood==Mood.Success) pulse(t,.33f,.27f)+.38f*pulse(t,.78f,.16f) else 0f
        val tap=if(motion) pulse(boop,.39f,.27f) else 0f
        val recoil=if(motion) pulse(boop,.12f,.12f)+pulse(boop,.67f,.11f) else 0f
        val wobble=if(mood==Mood.Error) sin(t*tau*4f)*(1f-t/.55f).coerceAtLeast(0f) else 0f
        x=3f*turn+13f*wobble
        y=6f*wave-26f*hop-21f*tap+6f*recoil
        stretch=1f+.017f*wave+.074f*(hop+tap)-.085f*recoil
        roll=2.2f*turn-10f*tap+6f*wobble
        flutter=6f*wave+3f*beat+18f*(hop+tap)-14f*recoil
        gaze=when(mood) {
            Mood.Thinking -> 12f*turn
            Mood.Working -> 25f*scan
            Mood.Curious -> 14f+6f*turn
            Mood.Approval -> 19f
            else -> 14f*glance
        }
        pitch=when(mood) {
            Mood.Curious -> 10f+2f*beat
            Mood.Working -> 9f+3f*beat
            Mood.Thinking -> -4f*beat
            else -> -3f*wave
        }
        when(mood) {
            Mood.Thinking -> { roll+=3f*beat; y-=5f*beat }
            Mood.Curious -> roll-=4f+2f*wave
            Mood.Approval -> { roll+=9f; y-=8f*beat }
            Mood.Working -> { roll+=5f*scan; y+=4f*beat }
            Mood.Error -> { roll-=6f; y+=7f }
            Mood.Success -> { roll+=9f*hop; stretch-=.085f*pulse(t,.6f,.11f) }
            Mood.Idle -> Unit
        }
        val blinkTime=t%8.7f
        blink=1f-.93f*maxOf(pulse(blinkTime,2.73f,.119f),pulse(blinkTime,5.9f,.11f),pulse(blinkTime,6.18f,.092f))
        wink=if(motion) pulse(boop,.4f,.31f) else if(boop>=0f)1f else 0f
        twinkle=if(!motion) 1f else if(mood==Mood.Success) pulse(t,.52f,.51f) else tap
    }
}
