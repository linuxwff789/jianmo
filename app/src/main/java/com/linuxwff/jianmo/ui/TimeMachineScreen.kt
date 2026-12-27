package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.data.TimeNote
import com.linuxwff.jianmo.editor.MarkdownTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TimeMachineScreen(app: AppState) {
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var notes by remember { mutableStateOf<List<TimeNote>>(emptyList()) }
    var draft by remember { mutableStateOf("") }

    BackHandler { app.screen = AppScreen.Home }
    LaunchedEffect(Unit) {
        notes = withContext(Dispatchers.IO) { app.repo.loadTimeNotes() }
    }
    LaunchedEffect(notes.size) {
        if (notes.isNotEmpty()) {
            try { listState.animateScrollToItem(notes.size - 1) } catch (_: Throwable) {}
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
                onClick = { app.screen = AppScreen.Home },
                icon = Icons.Outlined.Close,
                contentDescription = "返回",
            )
            Spacer(Modifier.weight(1f))
            Text("时光机", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.ink)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(46.dp))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (notes.isEmpty()) {
                item {
                    Text(
                        "这是一条时光消息记录。记录灵感碎片，之后可以随时回看。",
                        fontSize = 13.sp,
                        color = colors.secondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(notes.size) { idx ->
                val note = notes[idx]
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = formatTime(note.timestamp),
                        fontSize = 11.sp,
                        color = colors.secondary,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.chip.copy(alpha = 0.85f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(text = note.text, fontSize = app.prefs.fontSize.sp, color = colors.ink)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlatField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "消息",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            TagButton(label = "发送", selected = true, onClick = {
                val text = draft.trim()
                if (text.isNotEmpty()) {
                    scope.launch {
                        val note = withContext(Dispatchers.IO) { app.repo.addTimeNote(text) }
                        if (note != null) {
                            notes = withContext(Dispatchers.IO) { app.repo.loadTimeNotes() }
                            draft = ""
                        }
                    }
                }
            })
        }
    }
}

private fun formatTime(ts: Long): String {
    if (ts <= 0L) return ""
    return SimpleDateFormat("yyyy/MM/dd a hh:mm", Locale.CHINA).format(Date(ts))
}
