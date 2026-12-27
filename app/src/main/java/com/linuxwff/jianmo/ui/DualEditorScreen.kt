package com.linuxwff.jianmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.editor.SensitiveWords
import kotlinx.coroutines.delay

@Composable
fun DualEditorScreen(app: AppState, firstId: String, secondId: String) {
    val colors = LocalAppColors.current
    EditorWindowChrome(app.prefs.hideStatusBar)
    val firstMeta = remember(firstId) { app.articles.firstOrNull { it.id == firstId } }
    val secondMeta = remember(secondId) { app.articles.firstOrNull { it.id == secondId } }
    val initialFirst = remember(firstId) { app.repo.readBody(firstId) }
    val initialSecond = remember(secondId) { app.repo.readBody(secondId) }

    var titleA by remember(firstId) { mutableStateOf(firstMeta?.title ?: "") }
    var bodyA by remember(firstId) { mutableStateOf(initialFirst) }
    var titleB by remember(secondId) { mutableStateOf(secondMeta?.title ?: "") }
    var bodyB by remember(secondId) { mutableStateOf(initialSecond) }

    val latestTitleA = rememberUpdatedState(titleA)
    val latestBodyA = rememberUpdatedState(bodyA)
    val latestTitleB = rememberUpdatedState(titleB)
    val latestBodyB = rememberUpdatedState(bodyB)
    val baseA = remember(firstId) { arrayOf(initialFirst) }
    val baseB = remember(secondId) { arrayOf(initialSecond) }

    LaunchedEffect(firstId, bodyA) {
        delay(700)
        if (bodyA != baseA[0]) {
            baseA[0] = bodyA
            app.saveBody(firstId, bodyA)
        }
    }
    LaunchedEffect(secondId, bodyB) {
        delay(700)
        if (bodyB != baseB[0]) {
            baseB[0] = bodyB
            app.saveBody(secondId, bodyB)
        }
    }
    DisposableEffect(firstId) {
        onDispose {
            if (latestBodyA.value != baseA[0]) {
                baseA[0] = latestBodyA.value
                app.saveBody(firstId, latestBodyA.value)
            }
        }
    }
    DisposableEffect(secondId) {
        onDispose {
            if (latestBodyB.value != baseB[0]) {
                baseB[0] = latestBodyB.value
                app.saveBody(secondId, latestBodyB.value)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(paperBackground(colors, app.prefs.paperStyle))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                onClick = { app.dualPane = false },
                icon = Icons.Outlined.Close,
                contentDescription = "退出双栏模式",
            )
            Spacer(Modifier.weight(1f))
            Text("双栏模式", fontSize = 14.sp, color = colors.secondary)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(44.dp))
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            DualPane(
                app = app,
                id = firstId,
                title = titleA,
                onTitleChange = {
                    titleA = it
                    app.updateTitle(firstId, it)
                },
                body = bodyA,
                onBodyChange = { bodyA = it },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            Box(Modifier.width(1.dp).fillMaxHeight().background(colors.divider))
            DualPane(
                app = app,
                id = secondId,
                title = titleB,
                onTitleChange = {
                    titleB = it
                    app.updateTitle(secondId, it)
                },
                body = bodyB,
                onBodyChange = { bodyB = it },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun DualPane(
    app: AppState,
    id: String,
    title: String,
    onTitleChange: (String) -> Unit,
    body: String,
    onBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
    ) {
        BasicTextField(
            value = title,
            onValueChange = onTitleChange,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (title.isEmpty()) {
                        Text("标题", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.secondary.copy(alpha = 0.55f))
                    }
                    inner()
                }
            },
        )
        PlainTextEditor(
            text = body,
            onTextChange = onBodyChange,
            readOnly = false,
            fontSize = (app.prefs.fontSize * 0.8f).coerceAtLeast(13f),
            colors = colors,
            fontFamily = editorFontFamily(app.prefs.fontMode),
            lineSpacing = app.prefs.lineSpacing.coerceAtMost(1.8f),
            horizontalMargin = 10f,
            firstLineIndent = false,
            autoPair = app.prefs.autoPair,
            autoDeleteSymbols = app.prefs.autoDeleteSymbols,
            sensitiveWords = SensitiveWords.parse(app.prefs.sensitiveWords),
            autoBlankLineOnNewline = app.prefs.autoBlankLineOnNewline,
            keepBlankLinesOnPaste = app.prefs.pasteKeepBlankLines,
            typewriterMode = app.prefs.typewriterMode,
        )
    }
}
