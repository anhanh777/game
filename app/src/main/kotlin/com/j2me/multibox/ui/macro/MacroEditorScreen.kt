package com.j2me.multibox.ui.macro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.j2me.multibox.macro.J2meKeyCode
import com.j2me.multibox.macro.MacroStep
import com.j2me.multibox.ui.theme.MinimalDarkTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroEditorScreen(
    gameTitle: String,
    initialJson: String,
    onSave: (List<MacroStep>) -> Unit,
    onBack: () -> Unit
) {
    val steps = remember {
        mutableStateListOf<MacroStep>().apply {
            addAll(MacroStep.listFromJson(initialJson))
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
                        Column {
                            Text("Macro Đăng Nhập", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(gameTitle, fontSize = 11.sp, color = MinimalDarkTokens.TextSecondary)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Quay lại",
                                tint = MinimalDarkTokens.TextPrimary
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            onSave(steps.toList())
                            onBack()
                        }) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = "Lưu Macro",
                                tint = MinimalDarkTokens.AccentPrimary
                            )
                        }
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = MinimalDarkTokens.BorderHairline)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "THÊM BƯỚC NHANH",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = MinimalDarkTokens.TextMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroQuickAddChip("+ Chờ 1.5s", MinimalDarkTokens.AccentWarning, Modifier.weight(1f)) {
                    steps.add(MacroStep.Wait(1500))
                }
                MacroQuickAddChip("+ Bấm OK", MinimalDarkTokens.AccentPrimary, Modifier.weight(1f)) {
                    steps.add(MacroStep.KeyPress(J2meKeyCode.FIRE))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroQuickAddChip("+ Nhập User", MinimalDarkTokens.AccentOnline, Modifier.weight(1f)) {
                    steps.add(MacroStep.TypeText("\${USERNAME}"))
                }
                MacroQuickAddChip("+ Nhập Pass", MinimalDarkTokens.AccentOnline, Modifier.weight(1f)) {
                    steps.add(MacroStep.TypeText("\${PASSWORD}"))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroQuickAddChip("+ Xuống", MinimalDarkTokens.AccentPrimary, Modifier.weight(1f)) {
                    steps.add(MacroStep.KeyPress(J2meKeyCode.DOWN))
                }
                MacroQuickAddChip("+ Dừng Captcha", MinimalDarkTokens.AccentDanger, Modifier.weight(1f)) {
                    steps.add(MacroStep.AwaitManualInput("Nhập Captcha"))
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                "KỊCH BẢN (${steps.size} BƯỚC)",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = MinimalDarkTokens.TextMuted
            )

            if (steps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Bấm các nút phía trên để thêm bước đăng nhập tự động.",
                        fontSize = 13.sp,
                        color = MinimalDarkTokens.TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(steps) { index, step ->
                        val (accentColor, title, subtitle) = when (step) {
                            is MacroStep.Wait -> Triple(
                                MinimalDarkTokens.AccentWarning,
                                "Chờ ${step.durationMs}ms",
                                "Tạm dừng trước bước tiếp theo"
                            )
                            is MacroStep.KeyPress -> Triple(
                                MinimalDarkTokens.AccentPrimary,
                                "Nhấn phím (code ${step.keyCode})",
                                "Giữ ${step.holdMs}ms"
                            )
                            is MacroStep.TypeText -> Triple(
                                MinimalDarkTokens.AccentOnline,
                                "Gõ chuỗi: ${step.template}",
                                "Tự điền từ Kho Tài Khoản"
                            )
                            is MacroStep.AwaitManualInput -> Triple(
                                MinimalDarkTokens.AccentDanger,
                                "Chờ nhập tay",
                                step.prompt
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MinimalDarkTokens.SurfaceCard,
                            border = BorderStroke(1.dp, MinimalDarkTokens.BorderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MinimalDarkTokens.TextPrimary
                                        )
                                        Text(
                                            subtitle,
                                            fontSize = 11.sp,
                                            color = MinimalDarkTokens.TextMuted
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { steps.removeAt(index) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Xóa bước",
                                        tint = MinimalDarkTokens.TextMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSave(steps.toList())
                    onBack()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MinimalDarkTokens.AccentPrimaryStrong,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text("Lưu Kịch Bản Macro", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MacroQuickAddChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MinimalDarkTokens.SurfaceCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = accent
            )
        }
    }
}
