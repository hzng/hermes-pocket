package dev.hermes.pocket

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ControlsTest {
    @get:Rule val ui=createComposeRule()

    @Test fun dragWaveToModelStopThenApplyOnce(){
        val panel=Panel(EFFORT_PANEL,listOf(Item("Low","","low"),Item("Deep","","deep"),
            Item("Max","","max"),Item("Default","","reset")))
        val sent=mutableListOf<String>()
        ui.setContent { EffortPicker(panel,"Demo","max",true,{},{}){sent.add(it)} }
        val wave=ui.onNodeWithContentDescription("Effort level")
        wave.performTouchInput { swipe(Offset(width*.95f,centerY),Offset(width*.65f,centerY),450) }
        ui.onNodeWithText("Deep").assertExists()
        ui.runOnIdle { assertTrue(sent.isEmpty()) }
        ui.onNodeWithText("Apply").performClick()
        ui.runOnIdle { assertEquals(listOf("deep"),sent) }
        wave.performSemanticsAction(SemanticsActions.SetProgress){it(0f)}
        ui.onNodeWithText("Apply").performClick()
        ui.runOnIdle { assertEquals(listOf("deep","reset"),sent) }
    }

    @Test fun pinchAndDragInsideScrollableChatKeepPinsTappable(){
        val rows=Places.example().sample
        val points=rows.mapIndexed { i,r->i to r.point()!! }.toMap()
        val navigation=PlaceNavigation()
        var picked by mutableIntStateOf(0)
        val scroll=ScrollState(0)
        ui.setContent {
            Column(Modifier.verticalScroll(scroll)){
                OpenPlacesMap(points,rows,picked,{ picked=it },navigation,Modifier.size(312.dp,234.dp))
                    { _,_,_-> } // Exercise the real camera and markers with no network requests.
                Spacer(Modifier.height(1200.dp))
            }
        }
        val surface=ui.onNodeWithContentDescription("Places map")
        val base=overview(points,312,234).camera()
        surface.performTouchInput {
            down(0,center-Offset(60f,0f))
            down(1,center+Offset(60f,0f))
            repeat(12){
                val d=Offset(60f+6f*(it+1),0f)
                updatePointerTo(0,center-d)
                updatePointerTo(1,center+d)
                move()
            }
            up(1)
            up(0)
        }
        val zoomed=ui.runOnIdle { navigation.manual!! }
        assertTrue(zoomed.world>base.world*1.25)
        surface.performTouchInput { swipe(center,center+Offset(65f,-145f),370) }
        ui.runOnIdle {
            assertTrue(navigation.manual!!.top>zoomed.top)
            assertTrue(navigation.manual!!.left<zoomed.left)
            assertEquals(0,scroll.value)
            navigation.reveal(points.getValue(1))
        }
        ui.onNodeWithContentDescription("Pin 2, Yasaka Shrine").performTouchInput { click() }
        ui.runOnIdle {
            assertEquals(1,picked)
            navigation.reset()
            assertFalse(navigation.changed)
        }
        ui.onNodeWithContentDescription("Pin 3, Kiyomizu-dera").assertIsDisplayed()
    }
}
