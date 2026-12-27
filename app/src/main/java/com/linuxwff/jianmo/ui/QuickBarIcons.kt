package com.linuxwff.jianmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FormatIndentIncrease
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.editor.QuickBarConfig

private fun iconFor(token: String): ImageVector? = when (token) {
    "undo" -> Icons.Outlined.Undo
    "redo" -> Icons.Outlined.Redo
    "copy" -> Icons.Outlined.ContentCopy
    "format" -> Icons.Outlined.FormatPaint
    "time" -> Icons.Outlined.Schedule
    "date" -> Icons.Outlined.CalendarToday
    "weekday" -> Icons.Outlined.DateRange
    "datetime" -> Icons.Outlined.Event
    "indent" -> Icons.Outlined.FormatIndentIncrease
    "cursor_left" -> Icons.Outlined.KeyboardArrowLeft
    "cursor_right" -> Icons.Outlined.KeyboardArrowRight
    "focus_top" -> Icons.Outlined.VerticalAlignTop
    "focus_bottom" -> Icons.Outlined.VerticalAlignBottom
    "up_paragraph" -> Icons.Outlined.ArrowUpward
    "search" -> Icons.Outlined.Search
    "move_cursor" -> Icons.Outlined.TextFields
    else -> null
}

private fun glyphFor(token: String, customSnippets: List<String>): String {
    return when (token) {
        "quote_cn" -> "“”"
        "quote_jp" -> "「」"
        "paren" -> "（）"
        "book" -> "《》"
        "bracket" -> "【】"
        else -> {
            val text = QuickBarConfig.customText(token)
                ?: token.removePrefix("snippet:").toIntOrNull()?.let { customSnippets.getOrNull(it) }
            text?.trim()?.takeIf { it.isNotEmpty() }?.let { s -> s.take(1) } ?: "·"
        }
    }
}

@Composable
fun QuickActionCircle(
    token: String,
    customSnippets: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    selected: Boolean = false,
) {
    val colors = LocalAppColors.current
    val label = QuickBarConfig.label(token, customSnippets)
    Box(
        modifier = modifier
            .size(size)
            .background(if (selected) colors.accentSoft else colors.card, CircleShape)
            .border(1.dp, if (selected) colors.accent else colors.border.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        val icon = iconFor(token)
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.accent else colors.ink,
                modifier = Modifier.size(size * 0.52f),
            )
        } else {
            Text(
                text = glyphFor(token, customSnippets),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) colors.accent else colors.ink,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun QuickActionPreview(
    token: String,
    customSnippets: List<String>,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val colors = LocalAppColors.current
    val label = QuickBarConfig.label(token, customSnippets)
    Box(
        modifier = modifier
            .size(size)
            .background(colors.chip, CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val icon = iconFor(token)
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(size * 0.55f),
            )
        } else {
            Text(
                text = glyphFor(token, customSnippets),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                maxLines = 1,
            )
        }
    }
}
