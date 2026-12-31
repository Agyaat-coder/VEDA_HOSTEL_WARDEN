package com.devesh.vedahostelwarden

import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.devesh.vedahostelwarden.ui.components.WardenExitDialog
import com.devesh.vedahostelwarden.ui.components.hostelCodeShareChooser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WardenExitAndShareRegressionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exitDialogDispatchesBothActionsIndependently() {
        var stayCalls = 0
        var exitCalls = 0
        composeRule.setContent {
            MaterialTheme {
                WardenExitDialog(onStay = { stayCalls++ }, onExit = { exitCalls++ })
            }
        }
        composeRule.onNodeWithText("Stay").performClick()
        composeRule.runOnIdle {
            assertEquals(1, stayCalls)
            assertEquals(0, exitCalls)
        }
        composeRule.onNodeWithText("Exit").performClick()
        composeRule.runOnIdle {
            assertEquals(1, stayCalls)
            assertEquals(1, exitCalls)
        }
    }

    @Test
    @Suppress("DEPRECATION")
    fun chooserContainsInvitationAndSupportsNonActivityContext() {
        val chooser = hostelCodeShareChooser("Example Hostel", "ABC123", requiresNewTask = true)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertTrue(chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals("Join Example Hostel on VEDA Residence using Hostel Code: ABC123",
            send.getStringExtra(Intent.EXTRA_TEXT))

        val activityChooser = hostelCodeShareChooser("Example Hostel", "ABC123", requiresNewTask = false)
        assertEquals(0, activityChooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
