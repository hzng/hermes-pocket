package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class SprigMotionTest {
    @Test fun realActivitySelectsTheExpression() {
        val busy=Screen(turns=listOf(Turn("s","q",phase=Phase.Working)))
        assertEquals(Mood.Idle,Screen().mood)
        assertEquals(Mood.Thinking,busy.mood)
        assertEquals(Mood.Working,busy.copy(activity="Reading a note").mood)
        assertEquals(Mood.Working,Screen(uploading=true).mood)
        assertEquals(Mood.Approval,busy.copy(activity="Reading",challenge=obj()).mood)
        assertEquals(Mood.Error,busy.copy(error="Offline").mood)
        assertEquals(Mood.Success,Screen(success=true).mood)
    }

    @Test fun disabledMotionHasStaticOpenEyesAndNoDrift() {
        val p=SprigMotion()
        for(mood in Mood.entries){
            p.sample(mood,0f,motion=false)
            val reference=listOf(p.x,p.y,p.stretch,p.roll,p.gaze,p.pitch,p.flutter,p.twinkle)
            for(t in listOf(.33f,.6f,2.73f,6.18f,64f)){
                p.sample(mood,t,motion=false)
                assertEquals(reference,listOf(p.x,p.y,p.stretch,p.roll,p.gaze,p.pitch,p.flutter,p.twinkle))
                assertEquals(1f,p.blink,0f)
            }
        }
    }

    @Test fun reactionsSettleAndTheBlinkReopens() {
        val p=SprigMotion()
        p.sample(Mood.Idle,2.73f)
        assertTrue(p.blink<.1f)
        p.sample(Mood.Idle,3f,.4f)
        assertTrue(p.wink>.9f && p.blink==1f)
        p.sample(Mood.Success,.33f)
        assertTrue(p.y< -18f)
        p.sample(Mood.Success,1.5f)
        assertTrue(p.y> -7f && p.twinkle==0f)
        p.sample(Mood.Error,1.5f)
        assertTrue(kotlin.math.abs(p.x)<=3f)
    }
}
