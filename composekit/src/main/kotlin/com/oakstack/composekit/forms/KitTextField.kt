package com.oakstack.composekit.forms

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** Material's outlined field, connected to a [FieldState] and to the [FormState] it belongs to. */
@Composable
public fun KitTextField(
    field: FieldState,
    label: String,
    modifier: Modifier = Modifier,
    form: FormState? = null,
    hint: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    if (form != null) {
        DisposableEffect(form, field) {
            form.add(field)
            onDispose { form.remove(field) }
        }
    }
    LaunchedEffect(field) { field.checkWhileTyping() }

    var hadFocus by remember { mutableStateOf(false) }
    val message = field.error
    OutlinedTextField(
        value = field.text,
        onValueChange = { field.text = it },
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(field.focus)
            .onFocusChanged {
                if (hadFocus && !it.isFocused) field.touched = true
                hadFocus = it.isFocused
            }
            // Screen readers then say what is wrong, not only that something is.
            .semantics { if (message != null) error(message) },
        enabled = enabled,
        label = { Text(label) },
        isError = message != null,
        supportingText = (message ?: hint)?.let { text ->
            { Text(text, if (message != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier) }
        },
        trailingIcon = if (field.isChecking) {
            { CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = "Checking" }, strokeWidth = 2.dp) }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
    )
}
