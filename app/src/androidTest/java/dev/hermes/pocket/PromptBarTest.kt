package dev.hermes.pocket

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.*
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PromptBarTest {
    @get:Rule val ui=createComposeRule()
    private var draft by mutableStateOf("")
    private var screen by mutableStateOf(Screen(ready=true,model="Example"))
    private val actions=mutableListOf<String>()
    private val add get()=ui.onNodeWithContentDescription("Add files and sources")
    private val send get()=ui.onNodeWithContentDescription("Send")

    @Composable private fun Bar(){
        val focus=remember { FocusRequester() }
        MaterialTheme {
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
                Box(Modifier.width(324.dp)){
                    PromptBar(screen,draft,focus,AttachmentActions({actions+="photos"},{actions+="files"}),
                        true,{draft=it},{actions+="mentions"},{actions+="model"},{actions+="effort"},
                        {actions+="stop"},{actions+="send"}){}
                }
            }
        }
    }

    @Test fun sourcesAndPicksPreserveDraft(){
        ui.setContent { Bar() }
        send.assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextInput("Plan my day")
        for(name in listOf("Photos","Files","Notes & skills")){
            add.performClick()
            ui.onNodeWithText("Slash commands").assertIsNotEnabled()
            ui.onNodeWithText(name).performClick()
        }
        ui.onNodeWithContentDescription("Choose model").performClick()
        ui.onNodeWithContentDescription(EFFORT_PANEL).performClick()
        send.assertIsEnabled()
        ui.runOnIdle {
            assertEquals("Plan my day",draft)
            assertEquals(listOf("photos","files","mentions","model","effort"),actions)
        }
    }

    @Test fun shortcutsRespectAttachmentLimitsAndBusyState(){
        ui.setContent { Bar() }
        add.performClick()
        ui.onNodeWithText("Slash commands").performClick()
        ui.runOnIdle { assertEquals("/",draft) }
        ui.onNodeWithContentDescription("Clear slash command").performClick()
        ui.runOnIdle { assertEquals("",draft) }
        ui.onNode(hasSetTextAction()).performTextInput("@")
        ui.runOnIdle {
            assertEquals("",draft)
            assertEquals(listOf("mentions"),actions)
            screen=screen.copy(files=List(MAX_ATTACHMENTS){ChatFile(Uri.EMPTY,"item-$it.pdf")})
        }
        add.performClick()
        ui.onNodeWithText("Photos").assertIsNotEnabled()
        ui.onNodeWithText("Files").assertIsNotEnabled()
        ui.onNodeWithText("Slash commands").assertIsNotEnabled()
        ui.onNodeWithText("Notes & skills").performClick()
        send.assertIsEnabled()
        ui.runOnIdle { screen=screen.copy(turns=listOf(Turn("demo","hello",phase=Phase.Working,admission="ok"))) }
        ui.onNodeWithContentDescription("Stop").performClick()
        ui.runOnIdle { assertEquals("stop",actions.last()) }
    }

    @Test fun dictationAppendsOnlyConfirmedSpeechAndNeverSends(){
        draft="Draft"
        var cancel=true
        val owner=object:ActivityResultRegistryOwner {
            override val activityResultRegistry=object:ActivityResultRegistry(){
                override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,
                                              options:ActivityOptionsCompat?) {
                    val request=input as Intent
                    assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH,request.action)
                    assertTrue(request.getBooleanExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,false))
                    assertFalse(request.extras.toString().contains("Draft"))
                    dispatchResult(requestCode,if(cancel)Activity.RESULT_CANCELED else Activity.RESULT_OK,
                        Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS,arrayListOf(" more text ")))
                }
            }
        }
        ui.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner){ Bar() } }
        val mic=ui.onNodeWithContentDescription("Dictate")
        mic.performClick()
        ui.runOnIdle { assertEquals("Draft",draft);cancel=false }
        mic.performClick()
        ui.runOnIdle {
            assertEquals("Draft more text",draft)
            assertTrue(actions.isEmpty())
        }
    }
}
