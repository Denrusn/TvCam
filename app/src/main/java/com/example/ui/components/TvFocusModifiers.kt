package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
  content: @Composable () -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scale by animateFloatAsState(
    targetValue = if (isFocused) 1.05f else 1f,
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
        selected -> MaterialTheme.colorScheme.primaryContainer
        isFocused -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
      },
    label = "tv_btn_bg",
  )

  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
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
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .scale(scale)
        .onFocusChanged { isFocused = it.isFocused },
  ) {
    content()
  }
}

@Composable
fun TvFocusableSurface(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(10.dp),
  containerColor: Color = MaterialTheme.colorScheme.surface,
  focusedBorderWidth: Dp = 2.5.dp,
  onFocusStateChanged: ((Boolean) -> Unit)? = null,
  content: @Composable (isFocused: Boolean) -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }
  val borderColor by animateColorAsState(
    targetValue =
      if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    label = "tv_surface_border",
  )

  Surface(
    onClick = onClick,
    shape = shape,
    color = containerColor,
    border = BorderStroke(if (isFocused) focusedBorderWidth else 1.dp, borderColor),
    modifier =
      modifier.onFocusChanged { state ->
        isFocused = state.isFocused
        onFocusStateChanged?.invoke(state.isFocused)
      },
  ) {
    content(isFocused)
  }
}
