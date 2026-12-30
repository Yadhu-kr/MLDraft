package com.draftforge.mlcounter.ui.overlay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.AspectPreset
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.OverlayCalibration
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.overlay.DraftOverlayService
import com.draftforge.mlcounter.overlay.SlotCoordinateMapper
import com.draftforge.mlcounter.ui.theme.TacticalColors
import kotlinx.coroutines.launch

@Composable
fun OverlayScreen(
    container: AppContainer,
    onRequestStartOverlay: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db by container.mlbbRepository.database.collectAsState()
    val profile by container.preferencesRepository.userProfile.collectAsState(initial = UserProfile())
    val isRunning by DraftOverlayService.isRunning.collectAsState()

    var refreshStatus by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    val canDrawOverlay = Settings.canDrawOverlays(context)
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalColors.Background),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Live Overlay & Data",
                color = TacticalColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Read-only MediaProjection draft scanner — no game files modified.",
                color = TacticalColors.TextSecondary,
                fontSize = 11.5.sp
            )
        }

        // Permissions card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalColors.Surface)
                    .border(1.dp, TacticalColors.Border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("PERMISSIONS", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                PermissionRow(
                    title = "Display over other apps",
                    granted = canDrawOverlay,
                    onGrant = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                )
                PermissionRow(
                    title = "Foreground notifications",
                    granted = notifGranted,
                    onGrant = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )

                Button(
                    onClick = {
                        if (isRunning) {
                            DraftOverlayService.stop(context)
                        } else {
                            onRequestStartOverlay()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) TacticalColors.Crimson else TacticalColors.CyanDim
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isRunning) "Stop Live Draft Overlay" else "Start Live Draft Overlay",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Side & Calibration card
        item {
            val cal = profile.overlayCalibration
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalColors.Surface)
                    .border(1.dp, TacticalColors.Border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("DRAFT SLOT CALIBRATION", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = profile.draftSide == DraftSide.BLUE,
                        onClick = { scope.launch { container.preferencesRepository.setDraftSide(DraftSide.BLUE) } },
                        label = { Text("Blue Side (Enemy Right)", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TacticalColors.CyanDim, selectedLabelColor = Color.White)
                    )
                    FilterChip(
                        selected = profile.draftSide == DraftSide.RED,
                        onClick = { scope.launch { container.preferencesRepository.setDraftSide(DraftSide.RED) } },
                        label = { Text("Red Side", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TacticalColors.CrimsonDim, selectedLabelColor = TacticalColors.Crimson)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = cal.preset == preset,
                            onClick = {
                                scope.launch {
                                    container.preferencesRepository.updateCalibration(
                                        if (preset == AspectPreset.CUSTOM) cal.copy(preset = AspectPreset.CUSTOM)
                                        else OverlayCalibration.forPreset(preset)
                                    )
                                }
                            },
                            label = { Text(preset.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TacticalColors.CyanDim, selectedLabelColor = Color.White)
                        )
                    }
                }

                // Live visual schematic preview
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (cal.preset == AspectPreset.RATIO_16_9) 16f / 9f else 20f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF070B12))
                        .border(1.dp, TacticalColors.Border, RoundedCornerShape(10.dp))
                ) {
                    val w = size.width.toInt()
                    val h = size.height.toInt()
                    val rects = SlotCoordinateMapper.enemySlotRects(w, h, cal, profile.draftSide)
                    // Subtle center draft area box
                    drawRect(
                        color = TacticalColors.Card,
                        topLeft = Offset(size.width * 0.14f, size.height * 0.10f),
                        size = Size(size.width * 0.72f, size.height * 0.80f)
                    )
                    rects.forEach { r ->
                        drawRect(
                            color = TacticalColors.Crimson.copy(alpha = 0.25f),
                            topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                            size = Size(r.width.toFloat(), r.height.toFloat())
                        )
                        drawRect(
                            color = TacticalColors.Crimson,
                            topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                            size = Size(r.width.toFloat(), r.height.toFloat()),
                            style = Stroke(width = 3f)
                        )
                    }
                }

                CalibrationSlider("First Slot Y", cal.firstSlotY, 0.08f..0.35f) { v ->
                    scope.launch { container.preferencesRepository.updateCalibration(cal.copy(preset = AspectPreset.CUSTOM, firstSlotY = v)) }
                }
                CalibrationSlider("Slot Spacing", cal.slotSpacingY, 0.10f..0.20f) { v ->
                    scope.launch { container.preferencesRepository.updateCalibration(cal.copy(preset = AspectPreset.CUSTOM, slotSpacingY = v)) }
                }
                val activeX = if (profile.draftSide == DraftSide.BLUE) cal.blueEnemyColumnX else cal.redEnemyColumnX
                CalibrationSlider("Enemy Column X", activeX, 0.02f..0.98f) { v ->
                    val updated = if (profile.draftSide == DraftSide.BLUE) {
                        cal.copy(preset = AspectPreset.CUSTOM, blueEnemyColumnX = v)
                    } else {
                        cal.copy(preset = AspectPreset.CUSTOM, redEnemyColumnX = v)
                    }
                    scope.launch { container.preferencesRepository.updateCalibration(updated) }
                }
            }
        }

        // Database status & refresh card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalColors.Surface)
                    .border(1.dp, TacticalColors.Border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("DATABASE STATUS", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (db != null) "${db!!.heroes.size} heroes · ${db!!.items.size} items · ${db!!.rankTier}" else "Loading...",
                    color = TacticalColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Updated: ${db?.updatedAt?.take(19)?.replace('T', ' ') ?: "—"} UTC",
                    color = TacticalColors.TextSecondary,
                    fontSize = 11.sp
                )
                refreshStatus?.let { msg ->
                    Text(msg, color = TacticalColors.Emerald, fontSize = 11.sp)
                }
                OutlinedButton(
                    enabled = !isRefreshing,
                    onClick = {
                        isRefreshing = true
                        refreshStatus = "Fetching latest live data..."
                        scope.launch {
                            val res = container.mlbbRepository.refreshFromRemote()
                            refreshStatus = res.fold(
                                onSuccess = { "Updated: ${it.heroes.size} heroes, ${it.items.size} items" },
                                onFailure = { "Refresh failed: ${it.localizedMessage}" }
                            )
                            isRefreshing = false
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = TacticalColors.Cyan)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRefreshing) "Refreshing..." else "Refresh Live Data", color = TacticalColors.Cyan, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Attribution footer
        item {
            Text(
                text = "Data from MLBB Meta Analyser, MLBBDex & Rone Arena API. Game data © Moonton. Unofficial fan-made utility.",
                color = TacticalColors.TextMuted,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (granted) TacticalColors.Emerald else TacticalColors.Gold,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(title, color = TacticalColors.TextPrimary, fontSize = 12.5.sp)
        }
        if (!granted) {
            OutlinedButton(
                onClick = onGrant,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Grant", color = TacticalColors.Cyan, fontSize = 11.sp)
            }
        } else {
            Text("Ready", color = TacticalColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TacticalColors.TextSecondary, fontSize = 11.sp)
            Text("${"%.3f".format(value)}", color = TacticalColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = TacticalColors.Cyan,
                activeTrackColor = TacticalColors.Cyan
            )
        )
    }
}
