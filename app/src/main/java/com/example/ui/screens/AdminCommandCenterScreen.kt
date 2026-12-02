package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccessCodeRecord
import com.example.data.AppConfig
import com.example.data.LogEntry
import com.example.data.LogLevel
import com.example.ui.QureoUiState
import com.example.ui.components.Cyber3DBackground
import com.example.ui.components.Elevated3DCard
import com.example.ui.components.Tactile3DButton
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTerminalBg
import com.example.ui.theme.PresetThemeColors
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.parseHexColor

@Composable
fun AdminCommandCenterScreen(
    uiState: QureoUiState,
    onBack: () -> Unit,
    onGenerateCode: () -> String,
    onRefreshCodes: () -> Unit,
    onCreateCode: (code: String, studentId: String, studentPassword: String, maxUses: Int, onSuccess: () -> Unit) -> Unit,
    onUpdateStudent: (id: String, studentId: String, studentPassword: String, maxUses: Int, usedCount: Int) -> Unit,
    onResetDevice: (AccessCodeRecord) -> Unit,
    onDeleteCode: (AccessCodeRecord) -> Unit,
    onToggleMaintenanceInstant: (Boolean) -> Unit,
    onSaveConfig: (AppConfig, Boolean) -> Unit,
    onClearFeedback: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val accent = MaterialTheme.colorScheme.primary
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Codes, 1 = Remote Control & Logs
    var editingRecord by remember { mutableStateOf<AccessCodeRecord?>(null) }
    var deletingRecord by remember { mutableStateOf<AccessCodeRecord?>(null) }

    Cyber3DBackground(accentColor = accent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Command Center Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("admin_back_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianSurfaceElevated,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        onClick = onBack,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = TextPrimary,
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.admin_title),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                            )
                        }
                        Text(
                            text = "/admin • Supabase Live Command Center",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = accent,
                            ),
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("admin_refresh_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    onClick = onRefreshCodes,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (uiState.isAdminLoading) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh),
                                tint = accent,
                            )
                        }
                    }
                }
            }

            // Feedback Banner
            AnimatedVisibility(visible = !uiState.adminMessage.isNullOrBlank() || !uiState.adminError.isNullOrBlank()) {
                val isErr = !uiState.adminError.isNullOrBlank()
                val text = uiState.adminError ?: uiState.adminMessage.orEmpty()
                val tint = if (isErr) CrimsonDanger else EmeraldSuccess
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { onClearFeedback() },
                    shape = RoundedCornerShape(12.dp),
                    color = tint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Segmented Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AdminTabPill(
                    title = "إدارة الأكواد (${uiState.adminCodes.size})",
                    icon = Icons.Rounded.Key,
                    selected = selectedTab == 0,
                    accentColor = accent,
                    tag = "admin_tab_codes",
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                AdminTabPill(
                    title = "التحكم عن بُعد",
                    icon = Icons.Rounded.SettingsRemote,
                    selected = selectedTab == 1,
                    accentColor = accent,
                    tag = "admin_tab_config",
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f),
                )
            }

            // Active Tab Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
            ) {
                if (selectedTab == 0) {
                    AdminAccessCodesTab(
                        codes = uiState.adminCodes,
                        isLoading = uiState.isAdminLoading,
                        accentColor = accent,
                        onGenerateCode = onGenerateCode,
                        onCreateCode = onCreateCode,
                        onEditClick = { editingRecord = it },
                        onResetDevice = onResetDevice,
                        onDeleteClick = { deletingRecord = it },
                    )
                } else {
                    AdminRemoteConfigTab(
                        appConfig = uiState.appConfig,
                        useProxyRouting = uiState.useProxyRouting,
                        realtimeConnected = uiState.realtimeConnected,
                        systemLogs = uiState.systemLogs,
                        isSaving = uiState.isAdminLoading,
                        accentColor = accent,
                        onToggleMaintenanceInstant = onToggleMaintenanceInstant,
                        onSaveConfig = onSaveConfig,
                    )
                }
            }
        }
    }

    // Edit Student Modal Dialog
    editingRecord?.let { record ->
        EditStudentDialog(
            record = record,
            accentColor = accent,
            onDismiss = { editingRecord = null },
            onSave = { studentId, studentPassword, maxUses, usedCount ->
                onUpdateStudent(record.id, studentId, studentPassword, maxUses, usedCount)
                editingRecord = null
            },
        )
    }

    // Delete Confirmation Dialog
    deletingRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { deletingRecord = null },
            containerColor = ObsidianSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("تأكيد حذف الكود") },
            text = {
                Text("هل أنت متأكد من حذف الكود ${record.code} المرتبط بالطالب ${record.studentId}؟ لا يمكن التراجع عن هذا الإجراء.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCode(record)
                        deletingRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                    modifier = Modifier.testTag("confirm_delete_code_button"),
                ) {
                    Text("حذف نهائي", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRecord = null }) {
                    Text("إلغاء", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun AdminTabPill(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)) else null,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) accentColor else TextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AdminAccessCodesTab(
    codes: List<AccessCodeRecord>,
    isLoading: Boolean,
    accentColor: Color,
    onGenerateCode: () -> String,
    onCreateCode: (String, String, String, Int, () -> Unit) -> Unit,
    onEditClick: (AccessCodeRecord) -> Unit,
    onResetDevice: (AccessCodeRecord) -> Unit,
    onDeleteClick: (AccessCodeRecord) -> Unit,
) {
    var newCode by remember { mutableStateOf(onGenerateCode()) }
    var newStudentId by remember { mutableStateOf("") }
    var newStudentPassword by remember { mutableStateOf("") }
    var newMaxUses by remember { mutableStateOf("5") }
    var searchQuery by remember { mutableStateOf("") }

    val filteredCodes = remember(codes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) codes
        else codes.filter {
            it.code.lowercase().contains(q) ||
                it.studentId.lowercase().contains(q) ||
                (it.deviceId?.lowercase()?.contains(q) == true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Create New Code Form Card
        item(key = "create_form") {
            Elevated3DCard(glowColor = accentColor) {
                Text(
                    text = "إنشاء كود تفعيل جديد",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Code Input + Random Generator Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = newCode,
                            onValueChange = { newCode = it },
                            label = { Text("الكود") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = adminTextFieldColors(accentColor),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_new_code_input"),
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("admin_random_code_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                        onClick = { newCode = onGenerateCode() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = stringResource(R.string.cd_generate_code),
                                tint = accentColor,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = newStudentId,
                            onValueChange = { newStudentId = it },
                            label = { Text("Student ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = adminTextFieldColors(accentColor),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_student_id_input"),
                        )
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = newStudentPassword,
                            onValueChange = { newStudentPassword = it },
                            label = { Text("Password") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = adminTextFieldColors(accentColor),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_student_password_input"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = newMaxUses,
                            onValueChange = { value -> newMaxUses = value.filter { it.isDigit() } },
                            label = { Text("الحد الأقصى") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = TextPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = adminTextFieldColors(accentColor),
                            modifier = Modifier
                                .width(120.dp)
                                .testTag("admin_max_uses_input"),
                        )
                    }
                    Tactile3DButton(
                        text = "إنشاء الكود",
                        icon = Icons.Rounded.Add,
                        containerColor = accentColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        enabled = !isLoading,
                        tag = "admin_create_code_button",
                        onClick = {
                            val uses = newMaxUses.toIntOrNull()?.coerceAtLeast(1) ?: 1
                            onCreateCode(newCode, newStudentId, newStudentPassword, uses) {
                                newCode = onGenerateCode()
                                newStudentId = ""
                                newStudentPassword = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Search Bar
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("بحث بالكود أو Student ID أو معرف الجهاز...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = adminTextFieldColors(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_search_codes_input"),
            )
        }

        if (filteredCodes.isEmpty()) {
            item(key = "empty_codes") {
                Elevated3DCard(glowColor = ObsidianBorder) {
                    Text(
                        text = if (isLoading) "جاري تحميل الأكواد من Supabase..." else "لا توجد أكواد مطابقة حالياً.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                    )
                }
            }
        } else {
            items(filteredCodes, key = { it.id }) { record ->
                AccessCodeAdminCard(
                    record = record,
                    accentColor = accentColor,
                    onEdit = { onEditClick(record) },
                    onResetDevice = { onResetDevice(record) },
                    onDelete = { onDeleteClick(record) },
                )
            }
        }
    }
}

@Composable
private fun AccessCodeAdminCard(
    record: AccessCodeRecord,
    accentColor: Color,
    onEdit: () -> Unit,
    onResetDevice: () -> Unit,
    onDelete: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showPassword by remember { mutableStateOf(false) }

    val usageTint = when {
        record.isExhausted -> CrimsonDanger
        record.remainingUses == 1 -> AmberWarning
        else -> EmeraldSuccess
    }
    val deviceBound = !record.deviceId.isNullOrBlank()

    Elevated3DCard(
        glowColor = if (record.isExhausted) CrimsonDanger else accentColor,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        // Header Row: Code + Usage Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = record.code,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                    ),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = usageTint.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, usageTint.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "${record.usedCount} / ${record.maxUses}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = usageTint,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (deviceBound) Color(0xFF3B82F6).copy(alpha = 0.16f) else ObsidianSurface,
                border = BorderStroke(
                    0.8.dp,
                    if (deviceBound) Color(0xFF3B82F6).copy(alpha = 0.45f) else ObsidianBorder,
                ),
            ) {
                Text(
                    text = if (deviceBound) "مرتبط: ${record.deviceId?.take(6)}…" else "غير مرتبط",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = if (deviceBound) Color(0xFF93C5FD) else TextMuted,
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Student Credentials Row
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ObsidianTerminalBg,
            border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "ID: ${record.studentId}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "PW: ${if (showPassword) record.studentPassword else "••••••••"}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "إظهار/إخفاء كلمة المرور",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4 Quick Action Buttons (Copy, Edit Student, Reset Device, Delete)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AdminQuickAction(
                label = "نسخ",
                icon = Icons.Rounded.ContentCopy,
                tint = accentColor,
                onClick = { clipboard.setText(AnnotatedString(record.code)) },
                modifier = Modifier.weight(1f),
            )
            AdminQuickAction(
                label = "تعديل",
                icon = Icons.Rounded.Edit,
                tint = Color(0xFF38BDF8),
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            )
            AdminQuickAction(
                label = "فك جهاز",
                icon = Icons.Rounded.LinkOff,
                tint = AmberWarning,
                enabled = deviceBound,
                onClick = onResetDevice,
                modifier = Modifier.weight(1f),
            )
            AdminQuickAction(
                label = "حذف",
                icon = Icons.Rounded.Delete,
                tint = CrimsonDanger,
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AdminQuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveTint = if (enabled) tint else TextMuted
    Surface(
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = effectiveTint.copy(alpha = if (enabled) 0.12f else 0.05f),
        border = BorderStroke(0.8.dp, effectiveTint.copy(alpha = if (enabled) 0.35f else 0.15f)),
        enabled = enabled,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = effectiveTint,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = effectiveTint,
                    fontSize = 10.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminRemoteConfigTab(
    appConfig: AppConfig,
    useProxyRouting: Boolean,
    realtimeConnected: Boolean,
    systemLogs: List<LogEntry>,
    isSaving: Boolean,
    accentColor: Color,
    onToggleMaintenanceInstant: (Boolean) -> Unit,
    onSaveConfig: (AppConfig, Boolean) -> Unit,
) {
    var themeHex by remember(appConfig.themeColor) { mutableStateOf(appConfig.themeColor) }
    var bannerText by remember(appConfig.bannerText) { mutableStateOf(appConfig.bannerText) }
    var proxyUrl by remember(appConfig.proxyUrl) { mutableStateOf(appConfig.proxyUrl) }
    var proxyRoutingEnabled by remember(useProxyRouting) { mutableStateOf(useProxyRouting) }

    LaunchedEffect(appConfig) {
        themeHex = appConfig.themeColor
        bannerText = appConfig.bannerText
        proxyUrl = appConfig.proxyUrl
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Instant Maintenance Mode Switch Card
        Elevated3DCard(
            glowColor = if (appConfig.maintenanceMode) AmberWarning else EmeraldSuccess,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "وضع الصيانة الفوري (Maintenance Mode)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = if (appConfig.maintenanceMode) {
                            "التطبيق مغلق حالياً أمام المستخدمين"
                        } else {
                            "التطبيق يعمل بشكل طبيعي للمستخدمين"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (appConfig.maintenanceMode) AmberWarning else EmeraldSuccess,
                        ),
                    )
                }
                Switch(
                    checked = appConfig.maintenanceMode,
                    onCheckedChange = onToggleMaintenanceInstant,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBg,
                        checkedTrackColor = AmberWarning,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = ObsidianBg,
                    ),
                    modifier = Modifier.testTag("admin_maintenance_switch"),
                )
            }
        }

        // Theme Color Picker + Banner + Cloudflare Proxy Card
        Elevated3DCard(glowColor = parseHexColor(themeHex, accentColor)) {
            Text(
                text = "إعدادات المظهر والاتصال (app_config)",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "لون السمة الديناميكي (Theme Color)",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PresetThemeColors.forEach { (hex, _) ->
                    val swatchColor = parseHexColor(hex)
                    val isSelected = themeHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape,
                            )
                            .clickable { themeHex = hex },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = themeHex,
                    onValueChange = { themeHex = it },
                    label = { Text("Hex Color (#RRGGBB)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary,
                    ),
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(themeHex, accentColor))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = adminTextFieldColors(accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_theme_hex_input"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = bannerText,
                onValueChange = { bannerText = it },
                label = { Text("رسالة الإعلان العام (Global Banner)") },
                placeholder = { Text("اتركه فارغاً لإخفاء الشريط العلوي") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = adminTextFieldColors(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_banner_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = proxyUrl,
                    onValueChange = { proxyUrl = it },
                    label = { Text("Cloudflare Worker Proxy URL") },
                    placeholder = { Text("https://qureo-proxy.your-worker.workers.dev") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = adminTextFieldColors(accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_proxy_url_input"),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تمرير طلبات Android عبر البروكسي",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = "افتراضياً يعمل تطبيق Android مباشرة بدون قيود CORS",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextMuted,
                            fontSize = 11.sp,
                        ),
                    )
                }
                Switch(
                    checked = proxyRoutingEnabled,
                    onCheckedChange = { proxyRoutingEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBg,
                        checkedTrackColor = accentColor,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Tactile3DButton(
                text = "حفظ ومزامنة الإعدادات",
                icon = Icons.Rounded.Save,
                containerColor = accentColor,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                enabled = !isSaving,
                tag = "admin_save_config_button",
                onClick = {
                    onSaveConfig(
                        appConfig.copy(
                            themeColor = themeHex.trim().ifBlank { "#00E5FF" },
                            bannerText = bannerText.trim(),
                            proxyUrl = proxyUrl.trim(),
                        ),
                        proxyRoutingEnabled,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Live Realtime System Logs Panel
        Elevated3DCard(
            glowColor = accentColor,
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(0.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "السجلات الحية للنظام (Realtime Logs)",
                        style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = (if (realtimeConnected) EmeraldSuccess else AmberWarning).copy(alpha = 0.16f),
                ) {
                    Text(
                        text = if (realtimeConnected) "WS LIVE" else "POLLING",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (realtimeConnected) EmeraldSuccess else AmberWarning,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 240.dp)
                    .background(ObsidianTerminalBg)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (systemLogs.isEmpty()) {
                    Text(
                        text = "> لا توجد أحداث مسجلة بعد...",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextMuted,
                        ),
                    )
                } else {
                    systemLogs.takeLast(40).reversed().forEach { entry ->
                        val color = when (entry.level) {
                            LogLevel.SUCCESS -> EmeraldSuccess
                            LogLevel.WARN -> AmberWarning
                            LogLevel.ERROR -> CrimsonDanger
                            LogLevel.INFO -> TextSecondary
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "[${entry.timestamp}]",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = accentColor.copy(alpha = 0.8f),
                                ),
                            )
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall.copy(color = color),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditStudentDialog(
    record: AccessCodeRecord,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (studentId: String, studentPassword: String, maxUses: Int, usedCount: Int) -> Unit,
) {
    var studentId by remember { mutableStateOf(record.studentId) }
    var studentPassword by remember { mutableStateOf(record.studentPassword) }
    var maxUses by remember { mutableStateOf(record.maxUses.toString()) }
    var usedCount by remember { mutableStateOf(record.usedCount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceElevated,
        titleContentColor = TextPrimary,
        title = {
            Text(
                text = "تعديل بيانات ${record.code}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = studentId,
                        onValueChange = { studentId = it },
                        label = { Text("Student ID") },
                        singleLine = true,
                        colors = adminTextFieldColors(accentColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = studentPassword,
                        onValueChange = { studentPassword = it },
                        label = { Text("Student Password") },
                        singleLine = true,
                        colors = adminTextFieldColors(accentColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = usedCount,
                            onValueChange = { usedCount = it.filter { ch -> ch.isDigit() } },
                            label = { Text("المستخدم") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = adminTextFieldColors(accentColor),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = maxUses,
                            onValueChange = { maxUses = it.filter { ch -> ch.isDigit() } },
                            label = { Text("الحد الأقصى") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = adminTextFieldColors(accentColor),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        studentId,
                        studentPassword,
                        maxUses.toIntOrNull()?.coerceAtLeast(1) ?: record.maxUses,
                        usedCount.toIntOrNull()?.coerceAtLeast(0) ?: record.usedCount,
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("حفظ التعديل")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun adminTextFieldColors(accentColor: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accentColor,
    unfocusedBorderColor = ObsidianBorder,
    focusedContainerColor = ObsidianBg.copy(alpha = 0.72f),
    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.50f),
    cursorColor = accentColor,
    focusedLabelColor = accentColor,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
)
