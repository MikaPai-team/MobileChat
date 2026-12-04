package com.mobilechat.app.ui

import android.os.Build

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mobilechat.app.ChatViewModel
import com.mobilechat.app.data.*
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: ChatViewModel, onBack: () -> Unit, onSettings: () -> Unit) {
    val id by vm.selectedId.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val allMessages by vm.messages.collectAsStateWithLifecycle()
    val allAttachments by vm.attachments.collectAsStateWithLifecycle()
    val draft by vm.draft.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val generation by vm.generation.collectAsStateWithLifecycle()
    val commandPicker by vm.commandPicker.collectAsStateWithLifecycle()
    val conversation = conversations.firstOrNull { it.id == id }
    if (conversation == null) {
        Column { PageTitle("对话", onBack); Text("正在读取会话…", Modifier.padding(24.dp)) }
        return
    }
    val messages = allMessages.filter { it.conversationId == id }
    val provider = settings.providers.firstOrNull { it.id == conversation.providerId }
    val modelMenu = remember(conversation.id) { MutableTransitionState(false) }
    val modelMenuVisible = !modelMenu.isIdle || modelMenu.currentState
    BackHandler(enabled = modelMenuVisible) { modelMenu.targetState = false }
    var choosingEffort by remember(conversation.id) { mutableStateOf(false) }
    var showingHelp by remember { mutableStateOf(false) }
    var attachMenu by remember(conversation.id) { mutableStateOf(false) }
    var menuAction by remember(conversation.id) { mutableStateOf<(() -> Unit)?>(null) }
    var editingMessage by remember(conversation.id) { mutableStateOf<MessageEntity?>(null) }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { vm.importAttachments(it, true) }
    val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.importAttachments(it, false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { vm.finishPhoto(it) }
    fun chooseMenuAction(action: () -> Unit) {
        if (!attachMenu) return
        menuAction = action
        attachMenu = false
    }
    LaunchedEffect(commandPicker) {
        when (commandPicker) {
            "model" -> modelMenu.targetState = true
            "effort" -> choosingEffort = true
            "help" -> showingHelp = true
        }
        vm.commandPicker.value = null
    }
    val list = rememberSaveable(conversation.id, saver = LazyListState.Saver) { LazyListState() }
    val scope = rememberCoroutineScope()
    val copy = copyText()
    val focus = LocalFocusManager.current
    LaunchedEffect(modelMenu.targetState) { if (modelMenu.targetState) focus.clearFocus() }
    val backdrop = if ((settings.glass || modelMenuVisible) && Build.VERSION.SDK_INT >= 33 && LocalView.current.isHardwareAccelerated) {
        rememberLayerBackdrop()
    } else null
    val backgroundSemantics = if (modelMenuVisible) Modifier.semantics { hideFromAccessibility() } else Modifier
    val density = LocalDensity.current
    var topHeight by remember { mutableIntStateOf(100) }
    var bottomHeight by remember { mutableIntStateOf(130) }
    var following by rememberSaveable(conversation.id) { mutableStateOf(true) }
    val nearLatest by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < 32 } }
    LaunchedEffect(list, conversation.id) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) following = false } }
    LaunchedEffect(list, conversation.id) { snapshotFlow { !list.isScrollInProgress && nearLatest }.collect { if (it) following = true } }
    LaunchedEffect(messages.size, generation?.text, generation?.reasoning, bottomHeight, following) { if (following && messages.isNotEmpty()) list.scrollToItem(0) }
    val lastAssistant = messages.lastOrNull { it.role == "assistant" && it.replacesId == null }?.id
    Box(Modifier.fillMaxSize().statusBarsPadding().imePadding().clipToBounds()) {
        Box(Modifier.fillMaxSize().then(backgroundSemantics).then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
            .background(MaterialTheme.colorScheme.background)) {
            LazyColumn(Modifier.fillMaxSize().testTag("chat-messages"), state = list, reverseLayout = true,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = with(density) { topHeight.toDp() } + 12.dp,
                    bottom = with(density) { bottomHeight.toDp() } + 12.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(messages.asReversed(), key = { it.id }) { message ->
                    val text = generation?.takeIf { it.messageId == message.id }?.text ?: message.text
                    val reasoning = generation?.takeIf { it.messageId == message.id }?.reasoning ?: message.reasoning
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.role == "user") Alignment.End else Alignment.Start) {
                        if (message.role == "user") {
                            var messageMenu by remember(message.id) { mutableStateOf(false) }
                            Box {
                                Column(Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                                    .combinedClickable(onClick = {}, onLongClick = { messageMenu = true }, onLongClickLabel = "复制或编辑消息").padding(16.dp)) {
                                    allAttachments.filter { it.messageId == message.id }.forEach { attachment ->
                                        if (attachment.kind == "image") AsyncImage(vm.repository.files.file(attachment.id), attachment.name, Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Fit)
                                        else Text("${attachment.name} · ${formatSize(attachment.size)}", style = MaterialTheme.typography.bodySmall)
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    if (text.isNotBlank()) Text(text, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                DropdownMenu(expanded = messageMenu, onDismissRequest = { messageMenu = false }) {
                                    DropdownMenuItem(text = { Text("复制") }, enabled = text.isNotEmpty(), onClick = { copy(text); messageMenu = false })
                                    DropdownMenuItem(text = { Text("编辑") }, enabled = !busy, onClick = { editingMessage = message; messageMenu = false })
                                }
                            }
                        } else {
                            Text(if (message.replacesId != null) "重新生成 · ${message.modelName ?: conversation.model}" else message.modelName ?: conversation.model, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            generation?.takeIf { it.messageId == message.id }?.webSearchStatus?.let { status ->
                                Text(status, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (reasoning.isNotBlank()) ReasoningProgress(message.id, reasoning, message.status == "generating" && text.isEmpty())
                            if (text.isNotEmpty()) MarkdownReply(text, copy, animate = generation?.messageId == message.id)
                            else if (message.status == "generating" && reasoning.isBlank()) Text("等待模型回复…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (message.status == "generating") LinearProgressIndicator(Modifier.width(40.dp).padding(top = 8.dp))
                            message.error?.let { Text(it, Modifier.padding(top = 8.dp), color = if (message.status == "failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (text.isNotEmpty()) TextButton(onClick = { copy(text) }) { Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("复制") }
                                if (message.id == lastAssistant || message.replacesId == lastAssistant) TextButton(onClick = { vm.regenerate(message.id) }, enabled = !busy) {
                                    Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(if (message.status in setOf("failed", "interrupted", "stopped")) "重试" else "重新生成")
                                }
                            }
                            if (message.outputTokens != null) Text("输入 ${message.inputTokens ?: "—"} · 输出 ${message.outputTokens} tokens", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().then(backgroundSemantics).onSizeChanged { topHeight = it.height }
            .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack, modifier = Modifier.size(48.dp).chrome(backdrop, settings.glass, CircleShape)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回会话列表")
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TextButton(onClick = { modelMenu.targetState = true }, enabled = !busy,
                    modifier = Modifier.widthIn(max = 360.dp).chrome(backdrop, settings.glass, CircleShape),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                    ModelIcon(conversation.model, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(conversation.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(conversation.model, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ExpandMore, "切换站点和模型", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onSettings, modifier = Modifier.size(48.dp).chrome(backdrop, settings.glass, CircleShape)) {
                Icon(Icons.Default.Settings, "设置")
            }
        }
        AnimatedVisibility(
            visible = !nearLatest && messages.isNotEmpty(),
            modifier = Modifier.align(Alignment.BottomEnd).then(backgroundSemantics)
                .padding(end = 12.dp, bottom = with(density) { bottomHeight.toDp() } + 8.dp),
            enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { it / 3 } +
                scaleIn(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 1f)),
            exit = fadeOut(tween(150)) + slideOutVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it / 3 } +
                scaleOut(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow), targetScale = 0.92f, transformOrigin = TransformOrigin(1f, 1f)),
        ) {
            FilledTonalButton(onClick = {
                following = false
                scope.launch { list.animateScrollToItem(0); following = true }
            }) { Text("回到最新消息") }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().then(backgroundSemantics).testTag("chat-composer")
            .onSizeChanged { bottomHeight = it.height }.navigationBarsPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (draft.text.trimStart().startsWith("/") || draft.attachments.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().chrome(backdrop, settings.glass).padding(horizontal = 8.dp)) {
                    if (draft.text.trimStart().startsWith("/")) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                            listOf("/model", "/effort", "/help").forEach { command ->
                                AssistChip(onClick = { vm.editText(command) }, enabled = !busy, label = { Text(command) })
                            }
                        }
                    }
                    if (draft.attachments.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(4.dp)) {
                        items(draft.attachments, key = { it.id }) { attachment ->
                            Row(Modifier.widthIn(max = 220.dp).background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(attachment.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                IconButton(onClick = { vm.removeAttachment(attachment.id) }, enabled = !busy && !importing) { Icon(Icons.Default.Close, "移除 ${attachment.name}", Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
            }
            val status = when {
                importing -> "正在准备附件…"
                busy && generation?.conversationId != id -> "正在处理…"
                else -> null
            }
            status?.let { Text(it, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Column(Modifier.fillMaxWidth().chrome(backdrop, settings.glass, RoundedCornerShape(30.dp))
                .padding(top = 4.dp)) {
                val style = MaterialTheme.typography.bodyLarge
                BasicTextField(value = draft.text, onValueChange = vm::editText, maxLines = 5,
                    textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { contentDescription = "消息" },
                    decorationBox = { input ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                            if (draft.text.isEmpty()) Text("输入消息…", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            input()
                        }
                    })
                Row(Modifier.fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(onClick = { attachMenu = true }, enabled = !busy && !importing && menuAction == null) {
                            Icon(Icons.Default.Add, "附件与工具")
                        }
                        ComposerMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }, onClosed = {
                            val action = menuAction
                            menuAction = null
                            action?.invoke()
                        }) {
                            ComposerMenuItem(Icons.Default.PhotoCamera, "相机") { chooseMenuAction { vm.takePhoto { camera.launch(it) } } }
                            ComposerMenuItem(Icons.Default.Photo, "相片") { chooseMenuAction {
                                photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } }
                            ComposerMenuItem(Icons.Default.AttachFile, "文件") { chooseMenuAction { documents.launch(arrayOf("*/*")) } }
                            ComposerMenuItem(Icons.Default.Language, "联网搜索", checked = conversation.webSearch) {
                                chooseMenuAction { vm.changeWebSearch(!conversation.webSearch) }
                            }
                            ComposerMenuItem(Icons.Default.Speed, "推理强度") { chooseMenuAction { choosingEffort = true } }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (conversation.webSearch) {
                        IconButton(onClick = { vm.changeWebSearch(false) }, enabled = !busy) {
                            Icon(Icons.Default.Language, "关闭联网搜索", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    ReasoningEffortPicker(
                        model = conversation.model,
                        effort = conversation.reasoningEffort,
                        defaultEffort = provider?.reasoningEffort,
                        expanded = choosingEffort && !modelMenuVisible,
                        enabled = !busy,
                        onOpen = { choosingEffort = true },
                        onDismiss = { choosingEffort = false },
                        onChange = { vm.changeEffort(it) },
                        onChooseModel = {
                            choosingEffort = false
                            modelMenu.targetState = true
                        },
                    )
                    if (busy) {
                        FilledIconButton(onClick = vm::stop, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Stop, "停止") }
                    } else {
                        FilledIconButton(onClick = vm::send, modifier = Modifier.size(48.dp),
                            enabled = !importing && (draft.text.isNotBlank() || draft.attachments.isNotEmpty())) {
                            Icon(Icons.Default.ArrowUpward, "发送")
                        }
                    }
                }
            }
        }
        if (modelMenuVisible) {
            Box(Modifier.matchParentSize().pointerInput(modelMenu) {
                detectTapGestures { modelMenu.targetState = false }
            })
            AnimatedMenuPanel(
                visibility = modelMenu,
                origin = TransformOrigin(0.5f, 0f),
                modifier = Modifier.align(Alignment.TopCenter)
                    .padding(start = 12.dp, end = 12.dp, top = with(density) { topHeight.toDp() }, bottom = 20.dp)
                    .width(264.dp).heightIn(max = 376.dp)
                    .semantics { paneTitle = "站点与模型" },
                glass = true,
                backdrop = backdrop,
            ) {
                ModelMenu(
                    stations = settings.providers,
                    conversation = conversation,
                    enabled = modelMenu.targetState && !busy,
                    onSelect = { station, model ->
                        modelMenu.targetState = false
                        vm.changeProvider(station, model)
                    },
                    onAddStation = {
                        modelMenu.targetState = false
                        onSettings()
                    },
                )
            }
        }
    }
    editingMessage?.let { message ->
        var editedText by remember(message.id) { mutableStateOf(message.text) }
        var saving by remember(message.id) { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { if (!saving) editingMessage = null }, title = { Text("编辑消息") }, text = {
            OutlinedTextField(value = editedText, onValueChange = { editedText = it }, modifier = Modifier.fillMaxWidth(),
                minLines = 3, maxLines = 10, enabled = !saving)
        }, confirmButton = {
            TextButton(enabled = !busy && !saving && (editedText.isNotBlank() || allAttachments.any { it.messageId == message.id }), onClick = {
                saving = true
                scope.launch { try { vm.editMessage(message.id, editedText) { editingMessage = null }.join() } finally { saving = false } }
            }) { Text("保存") }
        }, dismissButton = { TextButton(enabled = !saving, onClick = { editingMessage = null }) { Text("取消") } })
    }
    if (showingHelp) AlertDialog(onDismissRequest = { showingHelp = false }, title = { Text("会话命令") }, text = {
        Text("/model　打开模型选择\n/model 模型名称　直接切换模型\n/effort　选择推理强度\n/effort high　直接设置强度\n/effort default　跟随站点默认值\n/help　查看帮助\n\n推理强度：${reasoningEfforts.joinToString("、")}。命令不会发送到模型，附件会保留。")
    }, confirmButton = { TextButton(onClick = { showingHelp = false }) { Text("知道了") } })
}

@Composable
private fun ModelMenu(
    stations: List<Provider>,
    conversation: ConversationEntity,
    enabled: Boolean,
    onSelect: (Provider, String) -> Unit,
    onAddStation: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxWidth().selectableGroup(), contentPadding = PaddingValues(vertical = 6.dp)) {
        stations.forEachIndexed { index, station ->
            item(key = "station:${station.id}") {
                Text(station.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }
                        .padding(start = 14.dp, end = 14.dp, top = if (index == 0) 5.dp else 10.dp))
            }
            val hasCurrentModel = station.id == conversation.providerId
            val models = (station.models + listOfNotNull(conversation.model.takeIf { hasCurrentModel })).distinct()
            items(models, key = { "model:${station.id}:$it" }) { model ->
                val selected = hasCurrentModel && model == conversation.model
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(station, model) })
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModelIcon(model, Modifier.size(17.dp))
                    Text(model, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (stations.isEmpty()) item {
            DropdownMenuItem(text = { Text("添加站点") }, onClick = onAddStation, enabled = enabled,
                leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(18.dp)) })
        }
    }
}

@Composable
private fun ComposerMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = expanded
    val closed = visibility.isIdle && !visibility.currentState
    val onAnimationEnd by rememberUpdatedState(onClosed)
    LaunchedEffect(closed) { if (closed) onAnimationEnd() }
    if (closed) return

    val menuWidth = 228.dp
    val startPadding = 6.dp
    val anchorCenter = 24.dp / menuWidth
    val origin = TransformOrigin(
        if (LocalLayoutDirection.current == LayoutDirection.Ltr) anchorCenter else 1f - anchorCenter,
        1f,
    )
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val startInset = with(LocalDensity.current) { startPadding.roundToPx() }
    val position = remember(gap, startInset) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val start = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left - startInset
                    else anchorBounds.right - popupContentSize.width + startInset
                return IntOffset(
                    start.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                    (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(gap),
                )
            }
        }
    }
    Popup(position, onDismissRequest, PopupProperties(focusable = true)) {
        AnimatedMenuPanel(
            visibility = visibility,
            origin = origin,
            // Leave room inside the popup window for the spring overshoot.
            modifier = Modifier.padding(start = startPadding, top = 20.dp, end = 16.dp).width(menuWidth),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp), content = content)
        }
    }
}

@Composable
private fun AnimatedMenuPanel(
    visibility: MutableTransitionState<Boolean>,
    origin: TransformOrigin,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    backdrop: Backdrop? = null,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visibleState = visibility, modifier = modifier, enter = EnterTransition.None, exit = ExitTransition.None) {
        val expansion = transition.animateFloat(transitionSpec = {
            if (targetState == EnterExitState.Visible) spring(dampingRatio = 0.68f, stiffness = 620f)
            else tween(durationMillis = 210, easing = FastOutSlowInEasing)
        }, label = "菜单展开") { if (it == EnterExitState.Visible) 1f else 0f }
        val panelAlpha = transition.animateFloat(transitionSpec = {
            if (targetState == EnterExitState.Visible) tween(durationMillis = 150, easing = LinearOutSlowInEasing)
            else tween(durationMillis = 180, delayMillis = 25)
        }, label = "菜单透明度") { if (it == EnterExitState.Visible) 1f else 0f }
        val itemReveal = transition.animateFloat(transitionSpec = {
            if (targetState == EnterExitState.Visible) tween(durationMillis = 155, delayMillis = 55)
            else tween(durationMillis = 105)
        }, label = "菜单项显现") { if (it == EnterExitState.Visible) 1f else 0f }

        // Keep the glass backdrop outline fixed while the panel scales.
        val extraRadius = if (glass) 0.dp else 86.dp * (1f - expansion.value.coerceIn(0f, 1f))
        val shape = RoundedCornerShape(28.dp + extraRadius)
        val drawGlass = glass && backdrop != null
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.graphicsLayer {
                // A parent scale would also transform the live backdrop's sampled coordinates.
                if (!drawGlass) {
                    val progress = expansion.value.coerceAtLeast(0f)
                    scaleX = 0.30f + 0.70f * progress
                    scaleY = 0.13f + 0.87f * progress
                }
                alpha = panelAlpha.value
                transformOrigin = origin
            },
            shape = shape,
            color = when {
                drawGlass -> Color.Transparent
                glass -> colors.surface.copy(alpha = 0.96f)
                else -> colors.surface
            },
            contentColor = colors.onSurface,
            border = if (glass && !drawGlass) BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)) else null,
            shadowElevation = if (glass) 6.dp else 10.dp,
        ) {
            Box(if (drawGlass) Modifier.chrome(backdrop, glass = true, shape = shape) else Modifier) {
                val itemEffect = if (glass) Modifier else Modifier.blur(7.dp * (1f - itemReveal.value))
                Box(Modifier.graphicsLayer { alpha = itemReveal.value }.then(itemEffect)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ComposerMenuItem(icon: ImageVector, label: String, checked: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(onClick = onClick, modifier = Modifier.heightIn(min = 54.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        leadingIcon = {
            Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(21.dp)) }
        },
        text = { Text(label, fontWeight = FontWeight.Medium) },
        trailingIcon = if (checked) { { Icon(Icons.Default.Check, "已开启", Modifier.size(18.dp)) } } else null)
}

@Composable
private fun ReasoningProgress(id: String, text: String, thinking: Boolean) {
    var expanded by rememberSaveable(id) { mutableStateOf(true) }
    val gray = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (thinking) "思考进展" else "思考过程", style = MaterialTheme.typography.labelMedium, color = gray, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (expanded) "收起思考过程" else "展开思考过程", Modifier.size(18.dp), tint = gray)
        }
        if (expanded) MarkdownReply(text, copyText(), animate = thinking, textColor = gray, textSize = 14.sp)
    }
}

private fun formatSize(bytes: Long): String = if (bytes >= 1_000_000) "${"%.1f".format(java.util.Locale.ROOT, bytes / 1_000_000f)} MB" else "${(bytes / 1000).coerceAtLeast(1)} KB"
