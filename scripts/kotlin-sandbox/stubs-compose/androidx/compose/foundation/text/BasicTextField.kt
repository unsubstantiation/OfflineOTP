// Compose Multiplatform dependency stub: androidx.compose.foundation.text.BasicTextField.
//
// The app's own ForestTextField renders through this foundation primitive (not Material 3). The real
// signature carries more parameters with defaults; a call site that passes named arguments for the
// subset declared here compiles against the artifact as well. The decorationBox is how the custom
// field draws its border, label and placeholder around the inner text field.
package androidx.compose.foundation.text

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation

@Composable
fun BasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = TextStyle(),
    keyboardOptions: KeyboardOptions = KeyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions(),
    singleLine: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    interactionSource: MutableInteractionSource? = null,
    decorationBox: (innerTextField: @Composable () -> Unit) -> Unit
) {
    decorationBox({})
}
