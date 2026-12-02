package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.AccessCodeRecord
import com.example.data.CourseTarget
import com.example.data.LogEntry
import com.example.data.LogLevel
import com.example.data.SolverProgress
import com.example.ui.QureoUiState
import com.example.ui.components.Cyber3DBackground
import com.example.ui.components.Elevated3DCard
import com.example.ui.components.GlobalAnnouncementBanner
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun UserDashboardScreen(
    uiState: QureoUiState,
    onCodeInputChanged: (String) -> Unit,
    onActivateCode: () -> Unit,
    onLogoutSession: () -> Unit,
    onSelectCourse: (CourseTarget) -> Unit,
    onStartSolver: () -> Unit,
    onStopSolver: () -> Unit,
    onClearLogs: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary

    Cyber3DBackground(accentColor = accent) {
        if (uiState.appConfig.maintenanceMode) {
            MaintenanceOverlayScreen(
                bannerText = uiState.appConfig.bannerText,
                accentColor = accent,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Header Bar
                UserTopBar(
                    accentColor = accent,
                    realtimeConnected = uiState.realtimeConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AnimatedVisibility(
                        visible = uiState.appConfig.bannerText.isNotBlank(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        GlobalAnnouncementBanner(
                            bannerText = uiState.appConfig.bannerText,
                            accentColor = accent,
                        )
                    }

                    val session = uiState.activeSession
                    if (session == null) {
                        CodeOnlyLoginSection(
                            codeInput = uiState.codeInput,
                            isLoading = uiState.isActivating,
                            errorMessage = uiState.activationError,
                            deviceId = uiState.deviceId,
                            accentColor = accent,
                            onCodeChanged = onCodeInputChanged,
                            onSubmit = onActivateCode,
                        )
                    } else {
                        ActiveSessionCard(
                            session = session,
                            detectedGrade = uiState.solverProgress.detectedGrade,
                            isRunning = uiState.solverProgress.isRunning,
                            accentColor = accent,
                            onLogout = onLogoutSession,
                        )

                        CourseSelectorRow(
                            selected = uiState.selectedCourse,
                            enabled = !uiState.solverProgress.isRunning,
                            accentColor = accent,
                            onSelect = onSelectCourse,
                        )

                        SolverControlsRow(
                            isRunning = uiState.solverProgress.isRunning,
                            isExhausted = session.isExhausted,
                            accentColor = accent,
                            onStart = onStartSolver,
                            onStop = onStopSolver,
                        )

                        LiveMetricsGrid(
                            progress = uiState.solverProgress,
                            accentColor = accent,
                        )

                        CompactTerminalLogCard(
                            logs = uiState.solverLogs,
                            accentColor = accent,
                            onClear = onClearLogs,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Bottom Glowing Progress Bar (always visible when logged in)
                if (uiState.activeSession != null) {
                    BottomGlowingProgressBar(
                        progress = uiState.solverProgress,
                        accentColor = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                    )
                } else {
                    DeveloperCreditFooter(
                        accentColor = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .navigationBarsPadding()
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UserTopBar(
    accentColor: Color,
    realtimeConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 3D Glowing Emblem
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .shadow(10.dp, RoundedCornerShape(14.dp), ambientColor = accentColor, spotColor = accentColor)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accentColor.copy(alpha = 0.25f), ObsidianSurfaceElevated)
                        )
                    )
                    .border(1.2.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                        ),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall.copy(color = accentColor),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (realtimeConnected) EmeraldSuccess else AmberWarning)
                    )
                    Text(
                        text = if (realtimeConnected) "متصل لحظياً بالخادم" else "مزامنة سحابية نشطة",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeOnlyLoginSection(
    codeInput: String,
    isLoading: Boolean,
    errorMessage: String?,
    deviceId: String,
    accentColor: Color,
    onCodeChanged: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current

    Spacer(modifier = Modifier.height(12.dp))

    Elevated3DCard(
        glowColor = accentColor,
        contentPadding = PaddingValues(22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Glowing Key Emblem
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .shadow(16.dp, CircleShape, ambientColor = accentColor, spotColor = accentColor)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accentColor.copy(alpha = 0.28f), ObsidianSurface)
                        )
                    )
                    .border(1.5.dp, accentColor.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(32.dp),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "بوابة التفعيل السريع",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                )
                Text(
                    text = "أدخل كود التفعيل الخاص بك فقط — يتم ربط حساب الطالب تلقائياً في الخلفية",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                    textAlign = TextAlign.Center,
                )
            }

            // Single Access Code Input (Strictly NO Student ID or Password fields)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = onCodeChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("access_code_input"),
                    singleLine = true,
                    enabled = !isLoading,
                    label = {
                        Text(
                            text = stringResource(R.string.access_code_label),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    placeholder = {
                        Text(
                            text = "QUR-XXXXXX",
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextMuted,
                        )
                    },
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = 1.5.sp,
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = accentColor,
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim()
                                if (!pasted.isNullOrBlank()) onCodeChanged(pasted)
                            },
                            modifier = Modifier.testTag("paste_code_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "لصق الكود",
                                tint = TextSecondary,
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedContainerColor = ObsidianBg.copy(alpha = 0.7f),
                        unfocusedContainerColor = ObsidianBg.copy(alpha = 0.5f),
                        cursorColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedLabelColor = TextSecondary,
                    ),
                )
            }

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonDanger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CrimsonDanger,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFFDA4AF),
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "جاري التحقق من الكود...",
                        style = MaterialTheme.typography.titleSmall.copy(color = accentColor),
                    )
                }
            } else {
                Tactile3DButton(
                    text = stringResource(R.string.activate_button),
                    icon = Icons.Rounded.AutoAwesome,
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    tag = "activate_code_button",
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Persistent Device ID Fingerprint Card
    if (deviceId.isNotBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, ObsidianBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "معرف الجهاز:",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                    )
                    Text(
                        text = deviceId.take(14) + "…",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(deviceId)) },
                    modifier = Modifier.testTag("copy_device_id_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveSessionCard(
    session: AccessCodeRecord,
    detectedGrade: String?,
    isRunning: Boolean,
    accentColor: Color,
    onLogout: () -> Unit,
) {
    Elevated3DCard(glowColor = accentColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "جلسة مفعّلة",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EmeraldSuccess.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, EmeraldSuccess.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = session.code,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.Bold,
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = detectedGrade ?: "بيانات الطالب مؤمّنة ومرتبطة تلقائياً",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                    )
                }
            }

            IconButton(
                onClick = onLogout,
                enabled = !isRunning,
                modifier = Modifier.testTag("logout_code_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = stringResource(R.string.cd_logout),
                    tint = if (isRunning) TextMuted else CrimsonDanger,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Remaining Uses Pill Row
        val usageColor = when {
            session.remainingUses <= 0 -> CrimsonDanger
            session.remainingUses == 1 -> AmberWarning
            else -> EmeraldSuccess
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ObsidianBg.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "الاستخدامات المتبقية للكود",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${session.remainingUses} متبقي",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = usageColor,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = "(${session.usedCount}/${session.maxUses})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextMuted,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseSelectorRow(
    selected: CourseTarget,
    enabled: Boolean,
    accentColor: Color,
    onSelect: (CourseTarget) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "اختر المسار المستهدف",
            style = MaterialTheme.typography.titleSmall.copy(color = TextSecondary),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CourseTarget.entries.forEach { target ->
                val isSelected = target == selected
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) accentColor.copy(alpha = 0.18f) else ObsidianSurface,
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) accentColor else ObsidianBorder,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = enabled) { onSelect(target) }
                        .testTag("course_chip_${target.code.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = when (target) {
                                CourseTarget.ALL -> Icons.Rounded.AutoAwesome
                                CourseTarget.JAVASCRIPT -> Icons.Rounded.Code
                                CourseTarget.PYTHON -> Icons.Rounded.Terminal
                                CourseTarget.FINANCIAL_LITERACY -> Icons.Rounded.School
                            },
                            contentDescription = null,
                            tint = if (isSelected) accentColor else TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = target.labelAr,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (isSelected) accentColor else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SolverControlsRow(
    isRunning: Boolean,
    isExhausted: Boolean,
    accentColor: Color,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Tactile3DButton(
            text = stringResource(R.string.start_solving),
            icon = Icons.Rounded.PlayArrow,
            containerColor = accentColor,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            enabled = !isRunning && !isExhausted,
            tag = "start_solver_button",
            onClick = onStart,
            modifier = Modifier.weight(1f),
        )
        Tactile3DButton(
            text = stringResource(R.string.stop_solving),
            icon = Icons.Rounded.Stop,
            containerColor = CrimsonDanger,
            contentColor = Color.White,
            enabled = isRunning,
            tag = "stop_solver_button",
            onClick = onStop,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LiveMetricsGrid(
    progress: SolverProgress,
    accentColor: Color,
) {
    val mins = progress.elapsedSeconds / 60
    val secs = progress.elapsedSeconds % 60
    val formattedTimer = String.format(Locale.US, "%02d:%02d", mins, secs)
    val speedLabel = if (progress.itemsPerMinute > 0.05) {
        String.format(Locale.US, "%.1f / د", progress.itemsPerMinute)
    } else if (progress.isRunning) {
        "نشط"
    } else {
        "0.0 / د"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Metric3DCard(
                label = "تم الحل",
                value = "${progress.solvedItemsCount}",
                icon = Icons.Rounded.CheckCircle,
                tint = EmeraldSuccess,
                isMono = true,
                modifier = Modifier.weight(1f),
            )
            Metric3DCard(
                label = "الوقت المنقضي",
                value = formattedTimer,
                icon = Icons.Rounded.Timer,
                tint = accentColor,
                isMono = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Metric3DCard(
                label = "المسار النشط",
                value = progress.currentCourse,
                icon = Icons.Rounded.School,
                tint = Color(0xFF8B5CF6),
                isMono = false,
                modifier = Modifier.weight(1f),
            )
            Metric3DCard(
                label = "معدل السرعة",
                value = speedLabel,
                icon = Icons.Rounded.Speed,
                tint = AmberWarning,
                isMono = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Metric3DCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    isMono: Boolean,
    modifier: Modifier = Modifier,
) {
    Elevated3DCard(
        modifier = modifier,
        glowColor = tint,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            style = if (isMono) {
                MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CompactTerminalLogCard(
    logs: List<LogEntry>,
    accentColor: Color,
    onClear: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Elevated3DCard(
        glowColor = accentColor,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        // Terminal Title Bar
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
                    text = "سجل التشغيل الفوري",
                    style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (logs.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("clear_logs_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "مسح السجل",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Box(Modifier.size(8.dp).clip(CircleShape).background(CrimsonDanger.copy(alpha = 0.8f)))
                Box(Modifier.size(8.dp).clip(CircleShape).background(AmberWarning.copy(alpha = 0.8f)))
                Box(Modifier.size(8.dp).clip(CircleShape).background(EmeraldSuccess.copy(alpha = 0.8f)))
            }
        }

        // Terminal Body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .background(ObsidianTerminalBg)
                .padding(12.dp),
        ) {
            if (logs.isEmpty()) {
                Text(
                    text = "> جاهز... اضغط \"بدء الحل\" لمتابعة العمليات مباشرة هنا.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextMuted,
                    ),
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(logs, key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            LogLevel.SUCCESS -> EmeraldSuccess
                            LogLevel.WARN -> AmberWarning
                            LogLevel.ERROR -> CrimsonDanger
                            LogLevel.INFO -> TextSecondary
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "[${entry.timestamp}]",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = accentColor.copy(alpha = 0.8f),
                                ),
                            )
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = color,
                                    lineHeight = 16.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomGlowingProgressBar(
    progress: SolverProgress,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val animatedFraction by animateFloatAsState(
        targetValue = progress.progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.85f),
        label = "progress_bar_fraction",
    )
    val animatedPercent by animateIntAsState(
        targetValue = (progress.progressFraction.coerceIn(0f, 1f) * 100f).toInt(),
        animationSpec = tween(durationMillis = 300),
        label = "progress_bar_percent",
    )

    Surface(
        modifier = modifier,
        color = ObsidianSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        shadowElevation = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = progress.currentStep,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextSecondary,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "$animatedPercent%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                    ),
                    modifier = Modifier.testTag("progress_percentage_text"),
                )
            }

            // Glowing Progress Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(11.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(ObsidianBg)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(99.dp)),
            ) {
                if (animatedFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction.coerceAtLeast(0.02f))
                            .height(11.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = RoundedCornerShape(99.dp),
                                ambientColor = accentColor,
                                spotColor = accentColor,
                            )
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.7f),
                                        accentColor,
                                        Color.White.copy(alpha = 0.85f),
                                    )
                                )
                            )
                    )
                }
            }

            DeveloperCreditFooter(
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun DeveloperCreditFooter(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val neonCyan = Color(0xFF00E5FF)
    val electricPurple = Color(0xFFA855F7)
    val hotPink = Color(0xFFFF2E93)
    val emeraldGreen = Color(0xFF10B981)
    val neonPalette = listOf(neonCyan, electricPurple, hotPink, emeraldGreen, neonCyan)

    val infiniteTransition = rememberInfiniteTransition(label = "mazen_neon_transition")

    val gradientShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 700f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "neon_gradient_shift",
    )

    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "neon_glow_pulse",
    )

    val activeGlowColor by infiniteTransition.animateColor(
        initialValue = neonCyan,
        targetValue = neonCyan,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 4800
                neonCyan at 0
                electricPurple at 1200
                hotPink at 2400
                emeraldGreen at 3600
                neonCyan at 4800
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "neon_active_glow_color",
    )

    val flowingGradient = Brush.linearGradient(
        colors = neonPalette,
        start = Offset(gradientShift, 0f),
        end = Offset(gradientShift + 360f, 90f),
        tileMode = TileMode.Mirror,
    )

    val borderGradient = Brush.linearGradient(
        colors = neonPalette.map { it.copy(alpha = 0.45f + 0.45f * glowPulse) },
        start = Offset(gradientShift * 0.8f, 0f),
        end = Offset(gradientShift * 0.8f + 320f, 60f),
        tileMode = TileMode.Mirror,
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier.testTag("developer_credit_footer"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .drawBehind {
                        // Soft pulsing ambient neon halo behind the badge
                        val haloRadius = size.width * 0.65f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeGlowColor.copy(alpha = 0.30f * glowPulse),
                                    accentColor.copy(alpha = 0.12f * glowPulse),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = haloRadius.coerceAtLeast(1f),
                            ),
                            radius = haloRadius,
                            center = center,
                        )
                    }
                    .shadow(
                        elevation = (10f + 8f * glowPulse).dp,
                        shape = RoundedCornerShape(99.dp),
                        ambientColor = activeGlowColor,
                        spotColor = activeGlowColor,
                    )
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianSurfaceElevated.copy(alpha = 0.92f),
                                ObsidianBg.copy(alpha = 0.96f),
                            )
                        )
                    )
                    .border(
                        width = 1.25.dp,
                        brush = borderGradient,
                        shape = RoundedCornerShape(99.dp),
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = activeGlowColor.copy(alpha = 0.75f + 0.25f * glowPulse),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.developer_credit),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp,
                            brush = flowingGradient,
                            shadow = Shadow(
                                color = activeGlowColor.copy(alpha = 0.75f * glowPulse),
                                offset = Offset.Zero,
                                blurRadius = 14f + 8f * glowPulse,
                            ),
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .shadow(
                                elevation = (6f * glowPulse).dp,
                                shape = CircleShape,
                                ambientColor = activeGlowColor,
                                spotColor = activeGlowColor,
                            )
                            .clip(CircleShape)
                            .background(activeGlowColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun MaintenanceOverlayScreen(
    bannerText: String,
    accentColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(24.dp),
    ) {
        Elevated3DCard(
            glowColor = AmberWarning,
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 460.dp),
            contentPadding = PaddingValues(26.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .shadow(16.dp, CircleShape, ambientColor = AmberWarning, spotColor = AmberWarning)
                        .clip(CircleShape)
                        .background(AmberWarning.copy(alpha = 0.16f))
                        .border(1.5.dp, AmberWarning.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.maintenance_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = bannerText.ifBlank { stringResource(R.string.maintenance_subtitle) },
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary),
                    textAlign = TextAlign.Center,
                )

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = accentColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(accentColor))
                        Text(
                            text = "سيتم فتح التطبيق تلقائياً فور انتهاء الصيانة",
                            style = MaterialTheme.typography.bodySmall.copy(color = accentColor),
                        )
                    }
                }
            }
        }

        DeveloperCreditFooter(
            accentColor = accentColor,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        )
    }
}
