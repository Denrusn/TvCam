package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun TvActionButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  enabled: Boolean = true,
  shape: Shape = RoundedCornerShape(10.dp),
  contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
  onFocusStateChanged: ((Boolean) -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scale by animateFloatAsState(
    targetValue = if (isFocused) 1.04f else 1f,
    animationSpec = spring(),
    label = "tv_btn_scale",
  )
  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline
      },
    label = "tv_btn_border",
  )
  val containerColor by animateColorAsState(
    targetValue =
      when {
        isFocused && selected -> MaterialTheme.colorScheme.primaryContainer
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
      },
    label = "tv_btn_bg",
  )

  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    border = BorderStroke(if (isFocused) 2.5.dp else 1.dp, borderColor),
    colors =
      ButtonDefaults.outlinedButtonColors(
        containerColor = containerColor,
        contentColor =
          if (selected || isFocused) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurface,
      ),
    contentPadding = contentPadding,
    modifier =
      modifier
        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
        .scale(scale)
        .onFocusChanged {
          isFocused = it.isFocused
          onFocusStateChanged?.invoke(it.isFocused)
        },
  ) {
    content()
  }
}

@Composable
fun TvFocusableSurface(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = RoundedCornerShape(10.dp),
  containerColor: Color = MaterialTheme.colorScheme.surface,
  focusedContainerColor: Color? = null,
  focusedBorderWidth: Dp = 2.5.dp,
  showBorder: Boolean = true,
  onFocusStateChanged: ((Boolean) -> Unit)? = null,
  content: @Composable (isFocused: Boolean) -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }
  val borderColor by animateColorAsState(
    targetValue =
      if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    label = "tv_surface_border",
  )
  val resolvedContainerColor =
    if (isFocused && focusedContainerColor != null) focusedContainerColor else containerColor

  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    color = resolvedContainerColor,
    border =
      if (showBorder) BorderStroke(if (isFocused) focusedBorderWidth else 1.dp, borderColor)
      else null,
    modifier =
      modifier.onFocusChanged { state ->
        isFocused = state.isFocused
        onFocusStateChanged?.invoke(state.isFocused)
      },
  ) {
    content(isFocused)
  }
}

/**
 * Android TV D-Pad friendly OutlinedTextField:
 * - Shows a clear focus ring and editing hint when focused by remote.
 * - Pressing DPAD_CENTER / Enter explicitly requests focus & shows the TV soft keyboard.
 * - Pressing Up / Down reliably moves focus out of the single-line field.
 * - Pressing Left / Right at text boundaries moves focus to adjacent controls (e.g., Save button).
 */
@Composable
fun TvOutlinedTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  focusRequester: FocusRequester = remember { FocusRequester() },
  imeAction: ImeAction = ImeAction.Next,
  onImeDone: (() -> Unit)? = null,
) {
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  var isFocused by remember { mutableStateOf(false) }

  var fieldValue by remember {
    mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
  }
  if (fieldValue.text != value) {
    fieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
  }

  val shape = RoundedCornerShape(12.dp)
  Column(
    modifier =
      modifier
        .clip(shape)
        .background(
          if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
          else Color.Transparent
        )
        .border(
          width = if (isFocused) 2.dp else 0.dp,
          color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
          shape = shape,
        )
        .padding(4.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    OutlinedTextField(
      value = fieldValue,
      onValueChange = { updated ->
        fieldValue = updated
        if (updated.text != value) {
          onValueChange(updated.text)
        }
      },
      label = { Text(label) },
      singleLine = true,
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          focusedLabelColor = MaterialTheme.colorScheme.primary,
        ),
      keyboardOptions = KeyboardOptions(imeAction = imeAction),
      keyboardActions =
        KeyboardActions(
          onNext = { focusManager.moveFocus(FocusDirection.Down) },
          onDone = {
            keyboardController?.hide()
            if (onImeDone != null) {
              onImeDone()
            } else {
              focusManager.moveFocus(FocusDirection.Down)
            }
          },
        ),
      modifier =
        Modifier.fillMaxWidth()
          .focusRequester(focusRequester)
          .onFocusChanged { isFocused = it.isFocused }
          .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown) {
              when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                  focusRequester.requestFocus()
                  keyboardController?.show()
                  true
                }
                Key.DirectionUp -> {
                  focusManager.moveFocus(FocusDirection.Up)
                  true
                }
                Key.DirectionDown -> {
                  focusManager.moveFocus(FocusDirection.Down)
                  true
                }
                Key.DirectionLeft -> {
                  if (fieldValue.selection.collapsed && fieldValue.selection.start == 0) {
                    focusManager.moveFocus(FocusDirection.Left)
                    true
                  } else {
                    false
                  }
                }
                Key.DirectionRight -> {
                  if (
                    fieldValue.selection.collapsed &&
                      fieldValue.selection.start == fieldValue.text.length
                  ) {
                    focusManager.moveFocus(FocusDirection.Right)
                    true
                  } else {
                    false
                  }
                }
                else -> false
              }
            } else {
              false
            }
          },
    )

    if (isFocused) {
      Text(
        text = "按确认键呼出输入法，按上/下方向键切换下一项",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }
  }
}

/**
 * Full-row focusable switch for Android TV remote control.
 * The inner Switch is marked non-focusable so D-pad focuses the whole row cleanly.
 */
@Composable
fun TvSettingSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
) {
  TvFocusableSurface(
    onClick = { onCheckedChange(!checked) },
    shape = RoundedCornerShape(12.dp),
    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    focusedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    focusedBorderWidth = 2.5.dp,
    modifier = modifier.fillMaxWidth(),
  ) { isFocused ->
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
          color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = if (checked) "已开启" else "已关闭",
          style = MaterialTheme.typography.labelMedium,
          color =
            if (checked) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Switch(
          checked = checked,
          onCheckedChange = null,
          modifier = Modifier.focusProperties { canFocus = false },
        )
      }
    }
  }
}
