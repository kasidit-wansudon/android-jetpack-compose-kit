package com.oakstack.composekit

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.oakstack.composekit.forms.KitTextField
import com.oakstack.composekit.forms.matches
import com.oakstack.composekit.forms.minLength
import com.oakstack.composekit.forms.rememberFieldState
import com.oakstack.composekit.forms.rememberFormState
import com.oakstack.composekit.forms.required
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class FormTest {
    @get:Rule
    val screen = createComposeRule()

    private val submitted = mutableListOf<Boolean>()
    private val asked = mutableListOf<String>()
    private var lookUp: suspend (String) -> String? = { if (it == "somchai") "Taken" else null }

    private fun field(label: String) = screen.onNode(hasText(label) and hasSetTextAction())
    private fun send() = screen.onNodeWithText("Send").performClick()

    @Composable
    private fun SignUp() {
        val form = rememberFormState()
        val scope = rememberCoroutineScope()
        val email = rememberFieldState(required("Enter an address"), matches(Regex(".+@.+"), "Needs an @"))
        val name = rememberFieldState(
            required("Enter a name"),
            minLength(3, "Too short"),
            remoteCheck = { asked += it; lookUp(it) },
        )
        Column {
            KitTextField(email, "Email", form = form)
            KitTextField(name, "Name", form = form)
            Button(onClick = { scope.launch { submitted += form.submit() } }) { Text("Send") }
        }
    }

    @Test
    fun `nothing is wrong before the user has left the field`() {
        screen.setContent { SignUp() }
        field("Email").performTextInput("som")
        screen.onNodeWithText("Needs an @").assertDoesNotExist()
        field("Name").performClick()
        screen.onNodeWithText("Needs an @").assertExists()
        field("Email").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Needs an @"))
        field("Email").performTextInput("@")
        field("Email").performTextReplacement("som@example.com")
        screen.onNodeWithText("Needs an @").assertDoesNotExist()
    }

    @Test
    fun `sending shows every mistake and goes to the first one`() {
        screen.setContent { SignUp() }
        send()
        screen.onNodeWithText("Enter an address").assertExists()
        screen.onNodeWithText("Enter a name").assertExists()
        field("Email").assertIsFocused()

        field("Email").performTextInput("som@example.com")
        send()
        field("Name").assertIsFocused()
        field("Name").performTextInput("malee")
        send()
        screen.waitForIdle()
        assertEquals(listOf(false, false, true), submitted)
    }

    @Test
    fun `the server is asked after a pause and not for every letter`() {
        screen.mainClock.autoAdvance = false
        screen.setContent { SignUp() }
        for (letter in "malee") {
            field("Name").performTextInput(letter.toString())
            screen.mainClock.advanceTimeBy(100)
        }
        assertEquals(emptyList<String>(), asked)
        screen.mainClock.advanceTimeBy(500)
        assertEquals(listOf("malee"), asked)
    }

    @Test
    fun `the server is not asked about an empty optional field`() {
        screen.setContent {
            val form = rememberFormState()
            val scope = rememberCoroutineScope()
            val nickname = rememberFieldState(remoteCheck = { asked += it; "Unknown" })
            Column {
                KitTextField(nickname, "Nickname", form = form)
                Button(onClick = { scope.launch { submitted += form.submit() } }) { Text("Send") }
            }
        }
        screen.mainClock.advanceTimeBy(1000)
        send()
        screen.waitForIdle()
        assertEquals(emptyList<String>(), asked)
        assertEquals(listOf(true), submitted)
    }

    @Test
    fun `a slow answer for an old text is not shown under the new one`() {
        val slow = CompletableDeferred<String?>()
        lookUp = { if (it == "somchai") slow.await() else null }
        screen.setContent { SignUp() }
        field("Email").performTextInput("som@example.com")
        field("Name").performTextInput("somchai")
        send()
        screen.onNodeWithContentDescription("Checking", useUnmergedTree = true).assertExists()
        field("Name").performTextReplacement("somchai2")
        slow.complete("Taken")
        screen.waitForIdle()
        screen.onNodeWithText("Taken").assertDoesNotExist()
        assertEquals("what was sent is not what was checked", listOf(false), submitted)
        send()
        screen.waitForIdle()
        assertEquals(listOf(false, true), submitted)
    }

    @Test
    fun `a field that disappears while it is checked does not matter any more`() {
        val slow = CompletableDeferred<String?>()
        var company by mutableStateOf(true)
        screen.setContent {
            val form = rememberFormState()
            val scope = rememberCoroutineScope()
            val taxId = rememberFieldState(remoteCheck = { slow.await() })
            Column {
                if (company) KitTextField(taxId, "Tax ID", form = form)
                Button(onClick = { scope.launch { submitted += form.submit() } }) { Text("Send") }
            }
        }
        field("Tax ID").performTextInput("123")
        send()
        company = false
        screen.waitForIdle()
        slow.complete("Unknown")
        screen.waitForIdle()
        assertEquals(listOf(true), submitted)
    }

    @Test
    fun `a taken name stops the form, a dead network does not`() {
        screen.setContent { SignUp() }
        field("Email").performTextInput("som@example.com")
        field("Name").performTextInput("somchai")
        send()
        screen.onNodeWithText("Taken").assertExists()
        lookUp = { throw IOException("offline") }
        field("Name").performTextReplacement("malee")
        send()
        screen.waitForIdle()
        assertEquals(listOf(false, true), submitted)
    }

    @Test
    fun `rules may use values of the screen, and looking at the error does not compose for ever`() {
        var least by mutableIntStateOf(3)
        var composed = 0
        screen.setContent {
            val name = rememberFieldState(minLength(least, "At least $least"))
            composed++
            Column {
                Text("Error: ${name.error}")
                KitTextField(name, "Name")
                KitTextField(rememberFieldState(), "Other")
            }
        }
        field("Name").performTextInput("abcd")
        field("Other").performClick()
        screen.onNodeWithText("Error: null").assertExists()
        least = 5
        screen.onNodeWithText("Error: At least 5").assertExists()
        assertTrue("composed $composed times", composed < 12)
    }

    @Test
    fun `text and messages survive the death of the process`() {
        val restoration = StateRestorationTester(screen)
        restoration.setContent { SignUp() }
        field("Email").performTextInput("som")
        send()
        restoration.emulateSavedInstanceStateRestore()
        field("Email").assert(hasText("som"))
        screen.onNodeWithText("Needs an @").assertExists()
    }
}
