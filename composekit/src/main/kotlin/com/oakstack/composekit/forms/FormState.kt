package com.oakstack.composekit.forms

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

/** Returns the message to show, or null if the text is fine. */
public typealias Rule = (String) -> String?

public fun required(message: String): Rule = { if (it.isBlank()) message else null }

/** Empty text passes, so that a field can be optional; combine it with [required] if it is not. */
public fun matches(pattern: Regex, message: String): Rule = { if (it.isEmpty() || pattern.matches(it)) null else message }

public fun minLength(length: Int, message: String): Rule = { if (it.isEmpty() || it.length >= length) null else message }

/**
 * One text field. It complains only after the user has left it or tried to submit; from then on the
 * message follows every keystroke, so it is gone as soon as the mistake is.
 */
@Stable
public class FieldState internal constructor(initial: String, wasTouched: Boolean) {
    /** The answer of the remote check, together with the text it was asked for. */
    private class Verdict(val text: String, val message: String?)

    private var rules: List<Rule> = emptyList()
    private var remoteCheck: (suspend (String) -> String?)? = null

    private var currentText by mutableStateOf(initial)
    private var ruleMessage: String? by mutableStateOf(null)
    public var text: String
        get() = currentText
        set(value) {
            currentText = value
            ruleMessage = askRules(value)
        }

    internal var touched: Boolean by mutableStateOf(wasTouched)
    private var verdict: Verdict? by mutableStateOf(null)
    internal val focus = FocusRequester()

    /**
     * Called with every composition, because rules may use values of the caller. The state holds the
     * message and not the rules: those are new objects each time, and would compose the screen for ever.
     */
    internal fun use(rules: List<Rule>, remoteCheck: (suspend (String) -> String?)?) {
        this.rules = rules
        this.remoteCheck = remoteCheck
        ruleMessage = askRules(Snapshot.withoutReadObservation { text })
    }

    private fun askRules(text: String) = rules.firstNotNullOfOrNull { it(text) }

    /** An answer that belongs to an older text never shows up under the new one. */
    public val error: String?
        get() = if (touched) ruleMessage ?: verdict?.takeIf { it.text == text }?.message else null

    public val isChecking: Boolean
        get() = touched && remoteCheck != null && ruleMessage == null && verdict?.text != text

    internal suspend fun checkWhileTyping() = snapshotFlow { text }.collectLatest {
        delay(PAUSE_IN_TYPING)
        if (ruleMessage == null) check()
    }

    internal suspend fun validate(): Boolean {
        touched = true
        ruleMessage = askRules(text)
        if (ruleMessage != null) return false
        check()
        return error == null && !isChecking
    }

    private suspend fun check() {
        val check = remoteCheck ?: return
        val asked = text
        if (verdict?.text == asked) return
        val message = try {
            if (asked.isEmpty()) null else check(asked)
        } catch (_: IOException) {
            null // Nobody could be asked. The server has the last word when the form arrives.
        }
        verdict = Verdict(asked, message)
    }

    private companion object {
        val PAUSE_IN_TYPING = 400.milliseconds
    }
}

@Stable
public class FormState internal constructor() {
    private val fields = mutableListOf<FieldState>()

    /**
     * Checks all fields, so that every mistake becomes visible at once, and puts the cursor into the
     * first wrong one. Returns whether the form may be sent.
     */
    public suspend fun submit(): Boolean {
        val shown = fields.toList()
        val valid = coroutineScope { shown.map { async { it.validate() } }.awaitAll() }
        // A field that has left the screen meanwhile cannot be corrected and does not count.
        val firstWrong = shown.filterIndexed { i, field -> !valid[i] && field in fields }.firstOrNull() ?: return true
        firstWrong.focus.requestFocus()
        return false
    }

    internal fun add(field: FieldState) {
        fields += field
    }

    internal fun remove(field: FieldState) {
        fields -= field
    }
}

@Composable
public fun rememberFormState(): FormState = remember { FormState() }

/**
 * The text survives rotation and the death of the process. [remoteCheck] is for questions only a server
 * can answer, such as "is this name taken"; it runs after a pause in typing and when the form is sent, but
 * not for an empty text. An [IOException] means that nobody could be asked and lets the text pass; turn
 * other failures of your HTTP library into one, they are not caught.
 */
@Composable
public fun rememberFieldState(
    vararg rules: Rule,
    initial: String = "",
    remoteCheck: (suspend (String) -> String?)? = null,
): FieldState {
    val field = rememberSaveable(
        saver = listSaver({ listOf(it.text, it.touched) }, { FieldState(it[0] as String, it[1] as Boolean) }),
    ) { FieldState(initial, false) }
    field.use(rules.asList(), remoteCheck)
    return field
}
