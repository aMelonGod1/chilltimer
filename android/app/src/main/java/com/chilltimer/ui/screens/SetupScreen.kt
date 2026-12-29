package com.chilltimer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chilltimer.alarm.MiuiSetupHelper
import com.chilltimer.core.AcCommand
import com.chilltimer.core.AcFanSpeed
import com.chilltimer.core.AcMode
import com.chilltimer.core.BrandInfo
import com.chilltimer.core.IrSignal
import com.chilltimer.core.ReliabilitySettings
import com.chilltimer.data.ChillTimerUiState
import com.chilltimer.ui.theme.AmberWarn
import com.chilltimer.ui.theme.CoralDanger
import com.chilltimer.ui.theme.CoralDeep
import com.chilltimer.ui.theme.EmeraldDeep
import com.chilltimer.ui.theme.EmeraldOk
import com.chilltimer.ui.theme.FrostCyan
import com.chilltimer.ui.theme.FrostDeep
import com.chilltimer.ui.theme.FrostIce
import com.chilltimer.ui.theme.FrostTeal
import com.chilltimer.ui.theme.GlassBorder
import com.chilltimer.ui.theme.HeatOrange
import com.chilltimer.ui.theme.HeroGlowBottom
import com.chilltimer.ui.theme.HeroGlowTop
import com.chilltimer.ui.theme.SlateBorder
import com.chilltimer.ui.theme.SlateCard
import com.chilltimer.ui.theme.SlateCardElevated
import com.chilltimer.ui.theme.TextPrimary
import com.chilltimer.ui.theme.TextSecondary

private data class BrandFamily(
    val key: String,
    val title: String,
    val subtitle: String,
    val codes: List<BrandInfo>,
)

private data class PairTestAction(
    val id: String,
    val label: String,
    val prompt: String,
    val icon: ImageVector,
    val accent: Color,
    val command: AcCommand,
)

private val PAIR_TEST_ACTIONS = listOf(
    PairTestAction(
        id = "off",
        label = "Power OFF",
        prompt = "Tap to send Power OFF — does your AC beep or shut down?",
        icon = Icons.Rounded.PowerSettingsNew,
        accent = CoralDanger,
        command = AcCommand(power = false, tempC = 24, mode = AcMode.COOL, fan = AcFanSpeed.AUTO),
    ),
    PairTestAction(
        id = "on_24",
        label = "ON · 24°C",
        prompt = "Tap to send Power ON (Cool 24°C) — does your AC turn on or beep?",
        icon = Icons.Rounded.AcUnit,
        accent = FrostCyan,
        command = AcCommand(power = true, tempC = 24, mode = AcMode.COOL, fan = AcFanSpeed.AUTO),
    ),
    PairTestAction(
        id = "cool_20",
        label = "Cool 20°C",
        prompt = "Tap to set 20°C Cool — does the AC display change to 20°?",
        icon = Icons.Rounded.Thermostat,
        accent = FrostTeal,
        command = AcCommand(power = true, tempC = 20, mode = AcMode.COOL, fan = AcFanSpeed.MEDIUM),
    ),
    PairTestAction(
        id = "warm_27",
        label = "Warm 27°C",
        prompt = "Tap to set 27°C Cool — does the AC display change to 27°?",
        icon = Icons.Rounded.Thermostat,
        accent = HeatOrange,
        command = AcCommand(power = true, tempC = 27, mode = AcMode.COOL, fan = AcFanSpeed.LOW),
    ),
    PairTestAction(
        id = "fan_high",
        label = "Fan High",
        prompt = "Tap to switch fan speed to High — does the fan speed up?",
        icon = Icons.Rounded.Air,
        accent = EmeraldOk,
        command = AcCommand(power = true, tempC = 24, mode = AcMode.COOL, fan = AcFanSpeed.HIGH),
    ),
)

private fun groupBrandsIntoFamilies(brands: List<BrandInfo>): List<BrandFamily> {
    fun familyKey(brand: BrandInfo): Triple<String, String, String> = when {
        brand.id.startsWith("mhi") -> Triple("mhi", "Mitsubishi Heavy", "SRK-ZM / ZJ / RLA502")
        brand.id.startsWith("mitsubishi") -> Triple("mitsubishi", "Mitsubishi Electric", "MSZ-GE / GL / FH / 144-bit")
        brand.id == "midea" -> Triple("midea", "Midea / Coolix", "Midea, Carrier, Comfee")
        brand.id == "gree" -> Triple("gree", "Gree", "Gree, Tosot, C&H")
        brand.id == "daikin" -> Triple("daikin", "Daikin", "ARC433 split units")
        brand.id == "panasonic" -> Triple("panasonic", "Panasonic", "Kaseikyo AC series")
        brand.id == "lg" -> Triple("lg", "LG", "28-bit split AC")
        brand.id == "samsung" -> Triple("samsung", "Samsung", "Dual-frame AC")
        brand.id == "haier" -> Triple("haier", "Haier", "104-bit split AC")
        brand.id == "toshiba" -> Triple("toshiba", "Toshiba", "RAS series")
        brand.id == "fujitsu" -> Triple("fujitsu", "Fujitsu General", "AR-RAH2E / AR-RY4")
        else -> Triple(brand.id, brand.name, brand.notes)
    }

    val grouped = LinkedHashMap<String, MutableList<BrandInfo>>()
    val meta = HashMap<String, Pair<String, String>>()
    brands.forEach { b ->
        val (k, title, sub) = familyKey(b)
        grouped.getOrPut(k) { mutableListOf() }.add(b)
        meta[k] = title to sub
    }
    return grouped.map { (k, list) ->
        val (title, sub) = meta[k]!!
        BrandFamily(key = k, title = title, subtitle = sub, codes = list)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    state: ChillTimerUiState,
    onSelectBrand: (String) -> Unit,
    onTestBrandOff: (String) -> Unit,
    onTestBrandCommand: (String, AcCommand, String) -> Unit,
    onParseAndTestCustomIr: (String, String) -> Unit,
    onTestCustomSignal: (IrSignal) -> Unit,
    onSaveCustomOffSignal: (IrSignal) -> Unit,
    onUpdateReliability: (ReliabilitySettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val families = remember(state.brands) { groupBrandsIntoFamilies(state.brands) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // null = Step 1 (pick brand); "ALL" = scan all 13 code sets; otherwise family.key
    var activeWizardKey by rememberSaveable { mutableStateOf<String?>(null) }
    var candidateIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedActionId by rememberSaveable { mutableStateOf("off") }
    var showCustomImport by rememberSaveable { mutableStateOf(false) }
    var selectedFormat by rememberSaveable { mutableStateOf("auto") }
    var customIrInput by rememberSaveable { mutableStateOf("") }

    val activeCandidates: List<BrandInfo> = remember(activeWizardKey, families, state.brands) {
        when (activeWizardKey) {
            null -> emptyList()
            "ALL" -> state.brands
            else -> families.firstOrNull { it.key == activeWizardKey }?.codes ?: state.brands
        }
    }

    val wizardTitle = remember(activeWizardKey, families) {
        when (activeWizardKey) {
            "ALL" -> "All AC Code Sets"
            null -> ""
            else -> families.firstOrNull { it.key == activeWizardKey }?.title ?: "AC Pairing"
        }
    }

    val currentBrandName = if (state.profile.useCustomOffSignal && state.profile.customOffSignal != null) {
        "Custom IR (${state.profile.customOffSignal.name.ifBlank { "Imported" }})"
    } else {
        state.brands.firstOrNull { it.id == state.profile.brandId }?.name ?: state.profile.brandId
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Mi Remote-Style AC Pairing Wizard Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.28f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(HeroGlowTop, HeroGlowBottom)
                        )
                    )
                    .padding(18.dp)
            ) {
                if (activeWizardKey == null || activeCandidates.isEmpty()) {
                    // STEP 1: Brand Picker (Mi Remote Style)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AC Pairing Wizard",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Saved: $currentBrandName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FrostCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = FrostDeep.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "${state.brands.size} codes",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FrostIce,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Pick your AC brand to test buttons (Power OFF, ON, Temp, Fan) step-by-step like Mi Remote.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        // Quick Scan All Brands banner
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeWizardKey = "ALL"
                                    candidateIndex = 0
                                    selectedActionId = "off"
                                },
                            color = FrostDeep.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(FrostCyan.copy(alpha = 0.18f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Radar,
                                        contentDescription = null,
                                        tint = FrostCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Scan All Brands (${state.brands.size} Code Sets)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Not sure or rebadged AC? Test every protocol in order",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FrostIce
                                    )
                                }
                            }
                        }

                        // Search filter
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search brand (e.g. Mitsubishi, Daikin…)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = TextSecondary
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FrostCyan,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            )
                        )

                        // 2-column Brand Grid
                        val filteredFamilies = remember(families, searchQuery) {
                            val q = searchQuery.trim().lowercase()
                            if (q.isEmpty()) families
                            else families.filter { f ->
                                f.title.lowercase().contains(q) ||
                                    f.subtitle.lowercase().contains(q) ||
                                    f.codes.any { it.name.lowercase().contains(q) || it.notes.lowercase().contains(q) }
                            }
                        }

                        filteredFamilies.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { family ->
                                    val isCurrentFamily = !state.profile.useCustomOffSignal &&
                                        family.codes.any { it.id == state.profile.brandId }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                activeWizardKey = family.key
                                                val savedIdx = family.codes.indexOfFirst { it.id == state.profile.brandId }
                                                candidateIndex = if (savedIdx >= 0) savedIdx else 0
                                                selectedActionId = "off"
                                            },
                                        color = if (isCurrentFamily) FrostDeep.copy(alpha = 0.65f) else SlateCard,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrentFamily) FrostCyan.copy(alpha = 0.7f) else GlassBorder
                                        ),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = family.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isCurrentFamily) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Active",
                                                        tint = EmeraldOk,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = family.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (family.codes.size == 1) "1 code set" else "${family.codes.size} code sets",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FrostCyan
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    // STEP 2: Mi Remote Step-by-Step Tester ("Code X of Y")
                    val safeIdx = candidateIndex.coerceIn(0, activeCandidates.lastIndex)
                    val candidate = activeCandidates[safeIdx]
                    val currentAction = PAIR_TEST_ACTIONS.firstOrNull { it.id == selectedActionId }
                        ?: PAIR_TEST_ACTIONS.first()
                    val isLastInBrand = safeIdx == activeCandidates.lastIndex

                    val pulseTransition = rememberInfiniteTransition(label = "ir_pulse")
                    val pulseScale by pulseTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = if (state.isTransmitting) 1.24f else 1.04f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = if (state.isTransmitting) 420 else 1800,
                                easing = FastOutSlowInEasing
                            ),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulse_scale"
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Top bar with Back + Code counter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { activeWizardKey = null },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to brands",
                                    tint = FrostIce
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wizardTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = candidate.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FrostCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = FrostDeep,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "${safeIdx + 1} / ${activeCandidates.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = FrostIce,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (safeIdx + 1).toFloat() / activeCandidates.size.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = FrostCyan,
                            trackColor = SlateCardElevated
                        )

                        Text(
                            text = candidate.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )

                        // Command selector pills (test Power OFF, ON, Cool 20, Warm 27, Fan High!)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PAIR_TEST_ACTIONS.forEach { action ->
                                val selected = action.id == currentAction.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedActionId = action.id
                                    },
                                    label = { Text(action.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = action.accent.copy(alpha = 0.22f),
                                        selectedLabelColor = TextPrimary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = SlateBorder,
                                        selectedBorderColor = action.accent
                                    )
                                )
                            }
                        }

                        // Big Circular Mi-Remote Tactile IR Fire Button
                        Box(
                            modifier = Modifier
                                .padding(vertical = 8.dp)
                                .size(156.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Outer animated IR wave ring
                            Box(
                                modifier = Modifier
                                    .size(144.dp)
                                    .scale(pulseScale)
                                    .background(
                                        color = currentAction.accent.copy(
                                            alpha = if (state.isTransmitting) 0.24f else 0.10f
                                        ),
                                        shape = CircleShape
                                    )
                            )
                            // Main circular button
                            Surface(
                                modifier = Modifier
                                    .size(118.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !state.isTransmitting) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (currentAction.id == "off") {
                                            onTestBrandOff(candidate.id)
                                        } else {
                                            onTestBrandCommand(
                                                candidate.id,
                                                currentAction.command,
                                                currentAction.label
                                            )
                                        }
                                    },
                                shape = CircleShape,
                                color = SlateCardElevated,
                                border = BorderStroke(2.dp, currentAction.accent)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = currentAction.icon,
                                        contentDescription = currentAction.label,
                                        tint = currentAction.accent,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (state.isTransmitting) "Sending…" else "TAP TEST",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = currentAction.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        Text(
                            text = currentAction.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FrostIce,
                            textAlign = TextAlign.Center
                        )

                        // Mi Remote "Did it respond?" Yes / No buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!isLastInBrand) {
                                        candidateIndex = safeIdx + 1
                                    } else if (activeWizardKey != "ALL") {
                                        // Offer full scan seamlessly
                                        activeWizardKey = "ALL"
                                        candidateIndex = 0
                                    } else {
                                        candidateIndex = 0
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralDanger)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        !isLastInBrand -> "No · Next"
                                        activeWizardKey != "ALL" -> "Try All Brands"
                                        else -> "Restart Scan"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSelectBrand(candidate.id)
                                    activeWizardKey = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldDeep,
                                    contentColor = TextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Yes · Save", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2. Collapsible Custom IR Import Card (Pronto Hex / Flipper .ir / Raw µs)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(
                1.dp,
                if (state.profile.useCustomOffSignal) FrostCyan.copy(alpha = 0.5f) else GlassBorder
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCustomImport = !showCustomImport },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Custom IR Import",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (state.profile.useCustomOffSignal && state.profile.customOffSignal != null) {
                                "Active: ${state.profile.customOffSignal.name.ifBlank { "Imported" }} (${state.profile.customOffSignal.frequencyHz / 1000} kHz)"
                            } else {
                                "Paste Pronto Hex, Flipper Zero .ir, or raw timings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.profile.useCustomOffSignal) EmeraldOk else TextSecondary
                        )
                    }
                    Icon(
                        imageVector = if (showCustomImport) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle Custom IR",
                        tint = FrostIce
                    )
                }

                AnimatedVisibility(visible = showCustomImport) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val formats = listOf(
                                "auto" to "Auto",
                                "pronto" to "Pronto Hex",
                                "flipper" to "Flipper .ir",
                                "raw" to "Raw µs",
                            )
                            formats.forEach { (key, label) ->
                                FilterChip(
                                    selected = selectedFormat == key,
                                    onClick = { selectedFormat = key },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = FrostDeep,
                                        selectedLabelColor = FrostIce
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customIrInput,
                            onValueChange = { customIrInput = it },
                            label = { Text("Paste IR code here") },
                            placeholder = { Text("0000 006D 0022 ... or Flipper .ir file") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FrostCyan,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            )
                        )

                        if (state.customParseError != null) {
                            Text(
                                text = state.customParseError,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralDanger
                            )
                        }

                        Button(
                            onClick = { onParseAndTestCustomIr(selectedFormat, customIrInput) },
                            enabled = !state.isTransmitting && customIrInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlateCardElevated,
                                contentColor = FrostIce
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Parse & Test", fontWeight = FontWeight.SemiBold)
                        }

                        if (state.parsedCustomSignals.isNotEmpty()) {
                            HorizontalDivider(color = SlateBorder)
                            state.parsedCustomSignals.forEachIndexed { idx, signal ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = signal.name.ifBlank { "Signal ${idx + 1}" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "${signal.frequencyHz / 1000} kHz · ${signal.patternUs.size} pulses",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onTestCustomSignal(signal) },
                                        enabled = !state.isTransmitting,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Test", color = FrostIce)
                                    }
                                    FilledTonalButton(
                                        onClick = { onSaveCustomOffSignal(signal) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = FrostDeep,
                                            contentColor = FrostIce
                                        )
                                    ) {
                                        Text("Save OFF")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Xiaomi / MIUI / HyperOS Reliability Checklist Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (state.isXiaomiDevice) {
                        "Xiaomi / MIUI / HyperOS Reliability"
                    } else {
                        "Background Alarm Reliability"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Enable these so scheduled AC shutoffs fire on time even when your screen is off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                ChecklistRow(
                    title = "Exact Alarms",
                    subtitle = if (state.canScheduleExactAlarms) "Allowed" else "Required for exact shutoff timing",
                    isOk = state.canScheduleExactAlarms,
                    actionLabel = "Grant",
                    onAction = { MiuiSetupHelper.openExactAlarmSettings(context) }
                )

                ChecklistRow(
                    title = "Battery Optimization",
                    subtitle = if (state.isIgnoringBatteryOptimizations) {
                        "Unrestricted (recommended)"
                    } else {
                        "Set to No Restrictions to prevent Doze kills"
                    },
                    isOk = state.isIgnoringBatteryOptimizations,
                    actionLabel = "Fix",
                    onAction = { MiuiSetupHelper.requestIgnoreBatteryOptimizations(context) }
                )

                ChecklistRow(
                    title = "Notifications",
                    subtitle = if (state.hasNotificationPermission) {
                        "Allowed for 2-min aim reminders"
                    } else {
                        "Allow pre-fire aim reminders & results"
                    },
                    isOk = state.hasNotificationPermission,
                    actionLabel = "Allow",
                    onAction = { onRequestNotificationPermission() }
                )

                ChecklistRow(
                    title = "MIUI / HyperOS Autostart",
                    subtitle = "Enable Autostart so alarms survive reboots",
                    isOk = false,
                    neutralStatus = true,
                    actionLabel = "Open",
                    onAction = { MiuiSetupHelper.openMiuiAutostartSettings(context) }
                )

                HorizontalDivider(color = SlateBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default 3x Repeat IR Burst", color = TextPrimary)
                        Text(
                            "Transmits 3 times (1s gap) on scheduled shutoff",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.reliability.defaultRepeatBurstCount >= 3,
                        onCheckedChange = { enabled ->
                            onUpdateReliability(
                                state.reliability.copy(
                                    defaultRepeatBurstCount = if (enabled) 3 else 1
                                )
                            )
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = FrostCyan)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default 2-min Aim Reminder", color = TextPrimary)
                        Text(
                            "Notifies 2 min before sleep timer fires",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.reliability.preFireReminderEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateReliability(
                                state.reliability.copy(preFireReminderEnabled = enabled)
                            )
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = FrostCyan)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    subtitle: String,
    isOk: Boolean,
    neutralStatus: Boolean = false,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = when {
                isOk -> EmeraldOk
                neutralStatus -> FrostCyan
                else -> AmberWarn
            },
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (!isOk) {
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SlateCardElevated,
                    contentColor = FrostIce
                )
            ) {
                Text(actionLabel)
            }
        }
    }
}
