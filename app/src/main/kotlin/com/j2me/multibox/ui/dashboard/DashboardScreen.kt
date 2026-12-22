package com.j2me.multibox.ui.dashboard

import android.graphics.BitmapFactory
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.j2me.multibox.data.db.GameEntity
import com.j2me.multibox.ipc.BoxStatus
import com.j2me.multibox.service.AutoStopTimeCalculator
import com.j2me.multibox.ui.theme.MinimalDarkTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private enum class BoxFilter { ALL, RUNNING, OFFLINE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onPickJarFile: () -> Unit,
    onOpenAccountVault: (BoxUiItem) -> Unit,
    onOpenMacroEditor: (GameEntity) -> Unit,
    onRequestIgnoreBatteryOptimization: () -> Unit,
    onExitApp: () -> Unit
) {
    val boxes by viewModel.boxItems.collectAsState()
    val games by viewModel.games.collectAsState()
    val errorMsg by viewModel.errorMessage.collectAsState()
    val loadingMsg by viewModel.loadingMessage.collectAsState()
    val batteryIgnored by viewModel.batteryOptimizationIgnored.collectAsState()
    val globalStopAtMs by viewModel.globalStopAtMs.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val context = LocalContext.current

    var showCreateBoxDialog by remember { mutableStateOf(false) }
    var showGamesManagerDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showStopAllDialog by remember { mutableStateOf(false) }
    var showAutoStopDialog by remember { mutableStateOf(false) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var renamingBox by remember { mutableStateOf<BoxUiItem?>(null) }
    var stoppingBox by remember { mutableStateOf<BoxUiItem?>(null) }
    var deletingBox by remember { mutableStateOf<BoxUiItem?>(null) }
    var cloningBox by remember { mutableStateOf<BoxUiItem?>(null) }

    var selectedFilter by remember { mutableStateOf(BoxFilter.ALL) }
    var isGridView by remember { mutableStateOf(false) }

    val runningBoxes = remember(boxes) {
        boxes.filter { it.runtime?.status != null && it.runtime.status != BoxStatus.OFFLINE }
    }
    val activeCount = runningBoxes.size
    val totalRamMb = remember(runningBoxes) {
        runningBoxes.sumOf { it.runtime?.memoryMb ?: 0 }
    }

    LaunchedEffect(globalStopAtMs, activeCount) {
        while (globalStopAtMs != null || activeCount > 0) {
            nowMs = System.currentTimeMillis()
            if (globalStopAtMs != null && nowMs >= (globalStopAtMs ?: 0L)) {
                viewModel.refreshAutoStopTimer()
            }
            delay(15_000L)
        }
    }

    val filteredBoxes = remember(boxes, selectedFilter) {
        when (selectedFilter) {
            BoxFilter.ALL -> boxes
            BoxFilter.RUNNING -> boxes.filter { it.runtime?.status != null && it.runtime.status != BoxStatus.OFFLINE }
            BoxFilter.OFFLINE -> boxes.filter { it.runtime?.status == null || it.runtime.status == BoxStatus.OFFLINE }
        }
    }

    LaunchedEffect(errorMsg) {
        errorMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        containerColor = MinimalDarkTokens.BgCanvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MinimalDarkTokens.BgTopBar,
                        titleContentColor = MinimalDarkTokens.TextPrimary
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MinimalDarkTokens.AccentPrimaryStrong.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, MinimalDarkTokens.AccentPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Gamepad,
                                        contentDescription = null,
                                        tint = MinimalDarkTokens.AccentPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    "J2ME Multi-Box",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp,
                                    color = MinimalDarkTokens.TextPrimary
                                )
                                Text(
                                    text = "$activeCount/8 đang treo · ${games.size} game",
                                    fontSize = 11.sp,
                                    color = MinimalDarkTokens.TextSecondary
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            onClick = { showGamesManagerDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MinimalDarkTokens.SurfaceElevated,
                            border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.Default.UploadFile,
                                    contentDescription = null,
                                    tint = MinimalDarkTokens.AccentPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "Game (${games.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MinimalDarkTokens.TextPrimary
                                )
                            }
                        }
                        if (games.isNotEmpty()) {
                            IconButton(onClick = { onOpenMacroEditor(games.first()) }) {
                                Icon(
                                    Icons.Default.Keyboard,
                                    contentDescription = "Macro",
                                    tint = MinimalDarkTokens.TextSecondary
                                )
                            }
                        }
                        IconButton(onClick = { showExitConfirmDialog = true }) {
                            Icon(
                                Icons.Default.PowerSettingsNew,
                                contentDescription = "Thoát app",
                                tint = MinimalDarkTokens.AccentDanger
                            )
                        }
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = MinimalDarkTokens.BorderHairline)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateBoxDialog = true },
                containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                contentColor = Color.White,
                shape = RoundedCornerShape(14.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Tạo Box", fontWeight = FontWeight.SemiBold) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (boxes.isEmpty()) {
            EmptyDashboardState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onPickJarFile = onPickJarFile,
                onCreateBox = { showCreateBoxDialog = true }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Hero Status Overview Card
                item(key = "hero_summary") {
                    CommandSummaryCard(
                        activeCount = activeCount,
                        totalBoxes = boxes.size,
                        totalRamMb = totalRamMb,
                        globalStopAtMs = globalStopAtMs,
                        nowMs = nowMs,
                        onOpenAutoStop = { showAutoStopDialog = true },
                        onStopAll = { showStopAllDialog = true }
                    )
                }

                // Battery Optimization Warning
                if (!batteryIgnored) {
                    item(key = "battery_warning") {
                        BatteryWarningBanner(onRequestPermission = onRequestIgnoreBatteryOptimization)
                    }
                }

                // Filter Chips & List/Grid View Switcher
                item(key = "filter_bar") {
                    FilterAndViewBar(
                        selectedFilter = selectedFilter,
                        totalCount = boxes.size,
                        runningCount = activeCount,
                        offlineCount = boxes.size - activeCount,
                        isGridView = isGridView,
                        onSelectFilter = { selectedFilter = it },
                        onToggleViewMode = { isGridView = !isGridView }
                    )
                }

                if (filteredBoxes.isEmpty()) {
                    item(key = "empty_filter") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (selectedFilter == BoxFilter.RUNNING) {
                                    "Chưa có Box nào đang treo"
                                } else {
                                    "Tất cả Box đều đang chạy"
                                },
                                color = MinimalDarkTokens.TextMuted,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else if (isGridView) {
                    val rows = filteredBoxes.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.box.boxId } }) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                BoxGridCard(
                                    item = item,
                                    modifier = Modifier.weight(1f),
                                    onZoomIn = { viewModel.startAndZoomBox(item) },
                                    onStop = { stoppingBox = item },
                                    onClone = { cloningBox = item },
                                    onDelete = { deletingBox = item }
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(filteredBoxes, key = { it.box.boxId }) { item ->
                        BoxCard(
                            item = item,
                            nowMs = nowMs,
                            onZoomIn = { viewModel.startAndZoomBox(item) },
                            onStop = { stoppingBox = item },
                            onTogglePin = { viewModel.togglePinBox(item.box.boxId) },
                            onAddShortcut = {
                                val res = BoxShortcutHelper.pinBoxShortcut(context, item.box.boxId, item.box.name)
                                uiScope.launch {
                                    snackbarHostState.showSnackbar(
                                        res.fold(
                                            onSuccess = { "Đã tạo lối tắt \"${item.box.name}\" ra màn hình chính" },
                                            onFailure = { it.message ?: "Không thể tạo lối tắt" }
                                        )
                                    )
                                }
                            },
                            onRename = { renamingBox = item },
                            onClone = { cloningBox = item },
                            onDelete = { deletingBox = item },
                            onOpenAccount = { onOpenAccountVault(item) }
                        )
                    }
                }
            }
        }
    }

    // --- Dialogs ---

    if (showCreateBoxDialog) {
        var boxName by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var selectedGameId by remember { mutableStateOf(games.firstOrNull()?.gameId ?: "") }

        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { showCreateBoxDialog = false },
            title = { Text("Tạo Box mới", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (games.isEmpty()) {
                        Text(
                            "Vui lòng thêm file game .jar trước khi tạo Box.",
                            color = MinimalDarkTokens.AccentDanger,
                            fontSize = 13.sp
                        )
                    } else {
                        OutlinedTextField(
                            value = boxName,
                            onValueChange = { boxName = it },
                            label = { Text("Tên Box (vd: Acc Chính, Buff 1)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("Ghi chú (Server, hành tinh...)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Text("Chọn game:", fontSize = 12.sp, color = MinimalDarkTokens.TextSecondary)
                        games.forEach { game ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedGameId = game.gameId }
                                    .padding(vertical = 2.dp)
                            ) {
                                RadioButton(
                                    selected = selectedGameId == game.gameId,
                                    onClick = { selectedGameId = game.gameId }
                                )
                                Text(game.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = games.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        viewModel.createBox(boxName, selectedGameId, note)
                        showCreateBoxDialog = false
                    }
                ) { Text("Tạo Box") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateBoxDialog = false }) { Text("Hủy") }
            }
        )
    }

    renamingBox?.let { target ->
        var newName by remember { mutableStateOf(target.box.name) }
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { renamingBox = null },
            title = { Text("Đổi tên Box", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Tên mới") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        viewModel.renameBox(target.box.boxId, newName)
                        renamingBox = null
                    }
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { renamingBox = null }) { Text("Hủy") }
            }
        )
    }

    loadingMsg?.let { msg ->
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(
                        color = MinimalDarkTokens.AccentPrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(msg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "Lần đầu chạy game có thể mất 2–3 giây...",
                            fontSize = 11.sp,
                            color = MinimalDarkTokens.TextSecondary
                        )
                    }
                }
            }
        )
    }

    stoppingBox?.let { target ->
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { stoppingBox = null },
            title = { Text("Tắt ${target.box.name}?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Box đang chạy ngầm sẽ dừng hoạt động ngay lập tức.",
                    color = MinimalDarkTokens.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MinimalDarkTokens.AccentDangerStrong),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        viewModel.stopBox(target.box.boxId)
                        stoppingBox = null
                    }
                ) { Text("Tắt Box", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { stoppingBox = null }) { Text("Hủy") }
            }
        )
    }

    if (showAutoStopDialog) {
        var hourInput by remember { mutableStateOf("02") }
        var minuteInput by remember { mutableStateOf("00") }

        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { showAutoStopDialog = false },
            title = { Text("Hẹn giờ tự tắt tất cả Box", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    globalStopAtMs?.let { stopAt ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF231D13),
                            border = BorderStroke(1.dp, MinimalDarkTokens.AccentWarning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Đang hẹn tắt lúc ${AutoStopTimeCalculator.formatClockTime(stopAt)} (còn ${AutoStopTimeCalculator.formatRemaining(nowMs, stopAt)})",
                                    fontSize = 12.sp,
                                    color = MinimalDarkTokens.AccentWarning,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        viewModel.cancelGlobalAutoStop()
                                        showAutoStopDialog = false
                                        uiScope.launch { snackbarHostState.showSnackbar("Đã hủy hẹn giờ tự tắt") }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Hủy", color = MinimalDarkTokens.AccentDanger, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    Text(
                        "Tắt nhanh sau:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MinimalDarkTokens.TextSecondary
                    )
                    val presetRows = listOf(
                        listOf("30 phút" to 30, "1 giờ" to 60, "2 giờ" to 120),
                        listOf("4 giờ" to 240, "6 giờ" to 360, "8 giờ" to 480)
                    )
                    presetRows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { (label, mins) ->
                                Surface(
                                    onClick = {
                                        viewModel.scheduleStopAllAfterMinutes(mins)
                                        val clock = AutoStopTimeCalculator.formatClockTime(
                                            AutoStopTimeCalculator.computeStopAtFromMinutes(System.currentTimeMillis(), mins)
                                        )
                                        showAutoStopDialog = false
                                        uiScope.launch {
                                            snackbarHostState.showSnackbar("Đã hẹn tự tắt tất cả Box lúc $clock")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MinimalDarkTokens.SurfaceCard,
                                    border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MinimalDarkTokens.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = MinimalDarkTokens.BorderHairline)

                    Text(
                        "Hoặc tắt đúng giờ (24h):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MinimalDarkTokens.TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = hourInput,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) hourInput = it },
                            label = { Text("Giờ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Text(":", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MinimalDarkTokens.TextSecondary)
                        OutlinedTextField(
                            value = minuteInput,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) minuteInput = it },
                            label = { Text("Phút") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        val h = (hourInput.toIntOrNull() ?: 0).coerceIn(0, 23)
                        val m = (minuteInput.toIntOrNull() ?: 0).coerceIn(0, 59)
                        viewModel.scheduleStopAllAtClock(h, m)
                        showAutoStopDialog = false
                        uiScope.launch {
                            snackbarHostState.showSnackbar(
                                String.format("Đã hẹn tự tắt tất cả Box lúc %02d:%02d", h, m)
                            )
                        }
                    }
                ) { Text("Đặt theo giờ") }
            },
            dismissButton = {
                TextButton(onClick = { showAutoStopDialog = false }) { Text("Đóng") }
            }
        )
    }

    if (showStopAllDialog) {
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { showStopAllDialog = false },
            title = { Text("Tắt toàn bộ $activeCount Box?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Tất cả các Box đang treo ngầm sẽ dừng lại nhưng ứng dụng vẫn mở.",
                    color = MinimalDarkTokens.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MinimalDarkTokens.AccentDangerStrong),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        viewModel.stopAllBoxes()
                        showStopAllDialog = false
                    }
                ) { Text("Tắt tất cả", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showStopAllDialog = false }) { Text("Hủy") }
            }
        )
    }

    deletingBox?.let { target ->
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { deletingBox = null },
            title = { Text("Xóa ${target.box.name}?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Xóa Box này sẽ tắt game (nếu đang chạy) và xóa toàn bộ dữ liệu RMS/cấu hình riêng của Box.",
                    color = MinimalDarkTokens.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MinimalDarkTokens.AccentDangerStrong),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        viewModel.deleteBox(target.box.boxId)
                        deletingBox = null
                    }
                ) { Text("Xóa vĩnh viễn", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { deletingBox = null }) { Text("Hủy") }
            }
        )
    }

    cloningBox?.let { target ->
        var cloneCount by remember(target.box.boxId) { mutableStateOf(1) }
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { cloningBox = null },
            title = { Text("Nhân bản ${target.box.name}", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tạo nhanh các Box mới cùng game (${target.gameTitle}) và giữ nguyên cài đặt màn hình, mỗi Box có RMS độc lập.",
                        fontSize = 13.sp,
                        color = MinimalDarkTokens.TextSecondary
                    )
                    Text("Số lượng tạo thêm:", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4).forEach { count ->
                            val selected = cloneCount == count
                            Surface(
                                onClick = { cloneCount = count },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MinimalDarkTokens.AccentPrimaryStrong else MinimalDarkTokens.SurfaceCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MinimalDarkTokens.AccentPrimary else MinimalDarkTokens.BorderHairline
                                )
                            ) {
                                Text(
                                    text = "+$count",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (selected) Color.White else MinimalDarkTokens.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        viewModel.cloneBox(target.box, cloneCount)
                        cloningBox = null
                    }
                ) { Text("Tạo +$cloneCount Box") }
            },
            dismissButton = {
                TextButton(onClick = { cloningBox = null }) { Text("Hủy") }
            }
        )
    }

    if (showExitConfirmDialog) {
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text("Thoát hoàn toàn ứng dụng?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Toàn bộ các Box đang treo ngầm sẽ dừng hoạt động và thoát app.",
                    color = MinimalDarkTokens.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MinimalDarkTokens.AccentDangerStrong),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        showExitConfirmDialog = false
                        viewModel.stopAllBoxes()
                        onExitApp()
                    }
                ) { Text("Thoát luôn", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showGamesManagerDialog) {
        AlertDialog(
            containerColor = MinimalDarkTokens.SurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            onDismissRequest = { showGamesManagerDialog = false },
            title = { Text("Thư viện Game (.jar)", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (games.isEmpty()) {
                        Text(
                            "Chưa có game nào được thêm.",
                            color = MinimalDarkTokens.TextSecondary,
                            fontSize = 13.sp
                        )
                    } else {
                        games.forEach { game ->
                            Surface(
                                color = MinimalDarkTokens.SurfaceCard,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            game.title,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${boxes.count { it.box.gameId == game.gameId }} Box đang dùng",
                                            fontSize = 11.sp,
                                            color = MinimalDarkTokens.TextSecondary
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                showGamesManagerDialog = false
                                                onOpenMacroEditor(game)
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Keyboard,
                                                contentDescription = "Macro",
                                                tint = MinimalDarkTokens.AccentPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteGame(game) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Xóa game",
                                                tint = MinimalDarkTokens.AccentDanger,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        showGamesManagerDialog = false
                        onPickJarFile()
                    }
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Thêm .jar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGamesManagerDialog = false }) { Text("Đóng") }
            }
        )
    }
}

@Composable
private fun EmptyDashboardState(
    modifier: Modifier = Modifier,
    onPickJarFile: () -> Unit,
    onCreateBox: () -> Unit
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MinimalDarkTokens.SurfaceCard,
            border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MinimalDarkTokens.AccentPrimaryStrong.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, MinimalDarkTokens.AccentPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Gamepad,
                            contentDescription = null,
                            tint = MinimalDarkTokens.AccentPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Text(
                    "Bắt đầu treo đa tài khoản",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = MinimalDarkTokens.TextPrimary
                )
                Text(
                    "Mỗi Box chạy trong tiến trình riêng với dữ liệu RMS cô lập, hỗ trợ thu nhỏ treo ngầm cùng lúc tới 8 tab.",
                    color = MinimalDarkTokens.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = onPickJarFile,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Bước 1 · Chọn file game .jar", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onCreateBox,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Bước 2 · Tạo Box tài khoản", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun CommandSummaryCard(
    activeCount: Int,
    totalBoxes: Int,
    totalRamMb: Int,
    globalStopAtMs: Long?,
    nowMs: Long,
    onOpenAutoStop: () -> Unit,
    onStopAll: () -> Unit
) {
    val hasTimer = globalStopAtMs != null && globalStopAtMs > nowMs
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MinimalDarkTokens.SurfaceCard,
        border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column {
                        Text(
                            text = "TRẠNG THÁI HỆ THỐNG",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = MinimalDarkTokens.TextMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$activeCount/8",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (activeCount > 0) MinimalDarkTokens.AccentOnline else MinimalDarkTokens.TextPrimary
                            )
                            Text(
                                text = "slot đang chạy · $totalBoxes Box",
                                fontSize = 12.sp,
                                color = MinimalDarkTokens.TextSecondary,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onOpenAutoStop,
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasTimer) Color(0xFF231D13) else MinimalDarkTokens.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (hasTimer) MinimalDarkTokens.AccentWarning.copy(alpha = 0.55f) else MinimalDarkTokens.BorderHairline
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Default.Timer,
                                contentDescription = null,
                                tint = if (hasTimer) MinimalDarkTokens.AccentWarning else MinimalDarkTokens.AccentPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (hasTimer && globalStopAtMs != null) {
                                    "${AutoStopTimeCalculator.formatClockTime(globalStopAtMs)} (${AutoStopTimeCalculator.formatRemaining(nowMs, globalStopAtMs)})"
                                } else {
                                    "Hẹn tắt"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasTimer) MinimalDarkTokens.AccentWarning else MinimalDarkTokens.TextPrimary
                            )
                        }
                    }

                    if (activeCount > 0) {
                        Surface(
                            onClick = onStopAll,
                            shape = RoundedCornerShape(10.dp),
                            color = MinimalDarkTokens.AccentDangerStrong.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MinimalDarkTokens.AccentDanger.copy(alpha = 0.4f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Stop,
                                    contentDescription = null,
                                    tint = MinimalDarkTokens.AccentDanger,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "Tắt hết",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MinimalDarkTokens.AccentDanger
                                )
                            }
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (activeCount / 8f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (activeCount >= 7) MinimalDarkTokens.AccentWarning else MinimalDarkTokens.AccentOnline,
                trackColor = MinimalDarkTokens.SurfaceMuted,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Default.Memory,
                        contentDescription = null,
                        tint = MinimalDarkTokens.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (activeCount > 0) "RAM đang dùng: ~$totalRamMb MB" else "Chưa có tiến trình game nào chạy",
                        fontSize = 11.sp,
                        color = MinimalDarkTokens.TextSecondary
                    )
                }
                Text(
                    text = if (activeCount > 0) "WakeLock + WiFiLock" else "Sẵn sàng",
                    fontSize = 11.sp,
                    color = if (activeCount > 0) MinimalDarkTokens.AccentPrimary else MinimalDarkTokens.TextMuted
                )
            }
        }
    }
}

@Composable
private fun BatteryWarningBanner(onRequestPermission: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF231D13),
        border = BorderStroke(1.dp, MinimalDarkTokens.AccentWarning.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Default.BatteryAlert,
                contentDescription = null,
                tint = MinimalDarkTokens.AccentWarning,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Chưa tắt tối ưu pin",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color(0xFFFEF3C7)
                )
                Text(
                    "Cấp quyền để Android không tắt Box khi khóa màn hình.",
                    fontSize = 11.sp,
                    color = Color(0xFFD6C7A1)
                )
            }
            Surface(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(8.dp),
                color = MinimalDarkTokens.AccentWarning.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, MinimalDarkTokens.AccentWarning.copy(alpha = 0.5f))
            ) {
                Text(
                    "Cấp quyền",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MinimalDarkTokens.AccentWarning,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterAndViewBar(
    selectedFilter: BoxFilter,
    totalCount: Int,
    runningCount: Int,
    offlineCount: Int,
    isGridView: Boolean,
    onSelectFilter: (BoxFilter) -> Unit,
    onToggleViewMode: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterPill(
                label = "Tất cả ($totalCount)",
                selected = selectedFilter == BoxFilter.ALL,
                onClick = { onSelectFilter(BoxFilter.ALL) }
            )
            FilterPill(
                label = "Đang treo ($runningCount)",
                selected = selectedFilter == BoxFilter.RUNNING,
                onClick = { onSelectFilter(BoxFilter.RUNNING) }
            )
            FilterPill(
                label = "Đang tắt ($offlineCount)",
                selected = selectedFilter == BoxFilter.OFFLINE,
                onClick = { onSelectFilter(BoxFilter.OFFLINE) }
            )
        }

        Surface(
            onClick = onToggleViewMode,
            shape = RoundedCornerShape(10.dp),
            color = MinimalDarkTokens.SurfaceCard,
            border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isGridView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                    contentDescription = if (isGridView) "Xem dạng danh sách" else "Xem dạng lưới 2 cột",
                    tint = MinimalDarkTokens.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MinimalDarkTokens.AccentPrimaryStrong.copy(alpha = 0.22f) else MinimalDarkTokens.SurfaceCard,
        border = BorderStroke(
            1.dp,
            if (selected) MinimalDarkTokens.AccentPrimary.copy(alpha = 0.6f) else MinimalDarkTokens.BorderHairline
        )
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MinimalDarkTokens.AccentPrimary else MinimalDarkTokens.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun PulsingStatusDot(color: Color, active: Boolean) {
    val alpha = if (active) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        ).value
    } else {
        1f
    }
    Box(
        modifier = Modifier
            .size(7.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun BoxThumbnail(
    snapshotPath: String?,
    slot: Int?,
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(MinimalDarkTokens.SurfaceElevated, MinimalDarkTokens.BgCanvas)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val snapBitmap = remember(snapshotPath) {
            snapshotPath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
        }
        if (snapBitmap != null) {
            Image(
                bitmap = snapBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.Gamepad,
                contentDescription = null,
                tint = MinimalDarkTokens.BorderHairline,
                modifier = Modifier.size(26.dp)
            )
        }

        if (isRunning && slot != null && slot > 0) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
            ) {
                Text(
                    text = "#$slot",
                    color = MinimalDarkTokens.AccentOnline,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun BoxCard(
    item: BoxUiItem,
    nowMs: Long,
    onZoomIn: () -> Unit,
    onStop: () -> Unit,
    onTogglePin: () -> Unit,
    onAddShortcut: () -> Unit,
    onRename: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
    onOpenAccount: () -> Unit
) {
    val status = item.runtime?.status ?: BoxStatus.OFFLINE
    val statusColor = statusColorFor(status)
    val statusLabel = statusLabelFor(status)
    val isRunning = status != BoxStatus.OFFLINE
    val isOnline = status == BoxStatus.ONLINE_FOREGROUND || status == BoxStatus.ONLINE_HEADLESS
    val uptimeText = if (isRunning && (item.runtime?.startedAtMs ?: 0L) > 0L) {
        " · Treo ${AutoStopTimeCalculator.formatUptime(nowMs, item.runtime!!.startedAtMs)}"
    } else {
        ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onZoomIn),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalDarkTokens.SurfaceCard),
        border = BorderStroke(
            width = 1.dp,
            color = if (isRunning) statusColor.copy(alpha = 0.45f) else MinimalDarkTokens.BorderHairline
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BoxThumbnail(
                    snapshotPath = item.snapshotPath,
                    slot = item.runtime?.slot,
                    isRunning = isRunning,
                    modifier = Modifier.size(width = 92.dp, height = 70.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                PulsingStatusDot(color = statusColor, active = isOnline)
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isRunning) "$statusLabel · ${item.runtime?.memoryMb ?: 0}MB$uptimeText" else statusLabel,
                                    color = statusColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Text(
                            item.gameTitle,
                            color = MinimalDarkTokens.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (item.isPinned) {
                            Icon(
                                Icons.Default.PushPin,
                                contentDescription = "Đã ghim",
                                tint = MinimalDarkTokens.AccentPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            item.box.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MinimalDarkTokens.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = item.box.note.ifBlank {
                            if (item.hasAccount) "Đã lưu tài khoản mã hóa" else "Chưa gắn tài khoản"
                        },
                        fontSize = 11.sp,
                        color = if (item.hasAccount) MinimalDarkTokens.AccentPrimary else MinimalDarkTokens.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 1.dp, color = MinimalDarkTokens.BorderHairline.copy(alpha = 0.6f))
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isRunning) {
                        Button(
                            onClick = onZoomIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Mở xem", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Surface(
                            onClick = onStop,
                            shape = RoundedCornerShape(10.dp),
                            color = MinimalDarkTokens.AccentDangerStrong.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MinimalDarkTokens.AccentDanger.copy(alpha = 0.4f)),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.Stop,
                                    contentDescription = null,
                                    tint = MinimalDarkTokens.AccentDanger,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "Tắt",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MinimalDarkTokens.AccentDanger
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = onZoomIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MinimalDarkTokens.AccentOnline.copy(alpha = 0.18f),
                                contentColor = MinimalDarkTokens.AccentOnline
                            ),
                            border = BorderStroke(1.dp, MinimalDarkTokens.AccentOnline.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Vào Game", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = if (item.isPinned) "Bỏ ghim" else "Ghim lên đầu",
                            tint = if (item.isPinned) MinimalDarkTokens.AccentPrimary else MinimalDarkTokens.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onAddShortcut, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.AddToHomeScreen,
                            contentDescription = "Tạo lối tắt màn hình chính",
                            tint = MinimalDarkTokens.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onOpenAccount, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.Key,
                            contentDescription = "Tài khoản",
                            tint = if (item.hasAccount) MinimalDarkTokens.AccentPrimary else MinimalDarkTokens.TextMuted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onClone, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Nhân bản Box",
                            tint = MinimalDarkTokens.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onRename, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Đổi tên",
                            tint = MinimalDarkTokens.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Xóa Box",
                            tint = MinimalDarkTokens.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxGridCard(
    item: BoxUiItem,
    modifier: Modifier = Modifier,
    onZoomIn: () -> Unit,
    onStop: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit
) {
    val status = item.runtime?.status ?: BoxStatus.OFFLINE
    val statusColor = statusColorFor(status)
    val statusLabel = statusLabelFor(status)
    val isRunning = status != BoxStatus.OFFLINE
    val isOnline = status == BoxStatus.ONLINE_FOREGROUND || status == BoxStatus.ONLINE_HEADLESS

    Card(
        modifier = modifier.clickable(onClick = onZoomIn),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MinimalDarkTokens.SurfaceCard),
        border = BorderStroke(
            1.dp,
            if (isRunning) statusColor.copy(alpha = 0.45f) else MinimalDarkTokens.BorderHairline
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            BoxThumbnail(
                snapshotPath = item.snapshotPath,
                slot = item.runtime?.slot,
                isRunning = isRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.45f)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PulsingStatusDot(color = statusColor, active = isOnline)
                Text(
                    text = statusLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                item.box.name,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MinimalDarkTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.gameTitle,
                fontSize = 10.sp,
                color = MinimalDarkTokens.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = if (isRunning) onStop else onZoomIn,
                    shape = RoundedCornerShape(8.dp),
                    color = if (isRunning) {
                        MinimalDarkTokens.AccentDangerStrong.copy(alpha = 0.16f)
                    } else {
                        MinimalDarkTokens.AccentOnline.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isRunning) MinimalDarkTokens.AccentDanger.copy(alpha = 0.4f) else MinimalDarkTokens.AccentOnline.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (isRunning) "Tắt" else "Vào",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isRunning) MinimalDarkTokens.AccentDanger else MinimalDarkTokens.AccentOnline,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Row {
                    IconButton(onClick = onClone, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Nhân bản",
                            tint = MinimalDarkTokens.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Xóa",
                            tint = MinimalDarkTokens.TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun statusColorFor(status: BoxStatus): Color = when (status) {
    BoxStatus.ONLINE_FOREGROUND, BoxStatus.ONLINE_HEADLESS -> MinimalDarkTokens.AccentOnline
    BoxStatus.RECONNECTING, BoxStatus.STARTING -> MinimalDarkTokens.AccentWarning
    BoxStatus.AWAITING_CAPTCHA -> MinimalDarkTokens.AccentDanger
    BoxStatus.OFFLINE -> MinimalDarkTokens.TextMuted
}

private fun statusLabelFor(status: BoxStatus): String = when (status) {
    BoxStatus.ONLINE_FOREGROUND -> "ĐANG MỞ"
    BoxStatus.ONLINE_HEADLESS -> "TREO NGẦM"
    BoxStatus.STARTING -> "ĐANG BẬT"
    BoxStatus.RECONNECTING -> "KẾT NỐI LẠI"
    BoxStatus.AWAITING_CAPTCHA -> "CẦN CAPTCHA"
    BoxStatus.OFFLINE -> "TẮT"
}
