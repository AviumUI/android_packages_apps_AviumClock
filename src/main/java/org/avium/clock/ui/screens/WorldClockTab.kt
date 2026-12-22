/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avium.clock.R
import org.avium.clock.data.WorldCity
import org.avium.clock.data.WorldCityCatalog
import org.avium.clock.ui.components.AnalogClockDial
import org.avium.clock.ui.components.ClockResponsiveSpec
import org.avium.clock.ui.components.ExpressiveSegmentedItemSurface
import org.avium.clock.ui.components.ExpressiveSquircleFab
import org.avium.clock.ui.components.rememberClockResponsiveSpec
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WorldClockTab(
    savedCityIds: List<String>,
    showAnalogClock: Boolean,
    nextAlarmTriggerMillis: Long?,
    onAddCityClick: () -> Unit,
    onRemoveCity: (String) -> Unit,
    onMoveCity: (String, Int) -> Unit,
    onPinCityToTop: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    var nowZdt by remember { mutableStateOf(ZonedDateTime.now()) }

    LaunchedEffect(showAnalogClock) {
        val interval = if (showAnalogClock) 250L else 1000L
        while (true) {
            nowZdt = ZonedDateTime.now()
            delay(interval)
        }
    }

    val savedCities = remember(savedCityIds) {
        savedCityIds.mapNotNull { WorldCityCatalog.findById(it) }
    }
    var isReordering by remember { mutableStateOf(false) }
    LaunchedEffect(savedCities.size) {
        if (savedCities.size <= 1) {
            isReordering = false
        }
    }

    val locale = Locale.getDefault()
    val timeFormatter = remember(is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm")
    }
    val secondsFormatter = remember { DateTimeFormatter.ofPattern(":ss") }
    val amPmFormatter = remember(locale) { DateTimeFormatter.ofPattern("a", locale) }
    val dateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spec = rememberClockResponsiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)
        val dialSize = minOf(maxWidth * 0.56f, maxHeight * 0.36f, 220.dp).coerceAtLeast(120.dp)
        val useSideBySideHero = spec.isCompactHeight && showAnalogClock && maxWidth >= 500.dp
        val heroTimeFontSize = when {
            spec.isCompactHeight -> 40.sp
            spec.isNarrow && spec.isLargeFont -> 38.sp
            spec.isNarrow || spec.isLargeFont -> 44.sp
            else -> 52.sp
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = spec.maxContentWidth)
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = spec.horizontalPadding,
                end = spec.horizontalPadding,
                top = if (spec.isCompactHeight) 8.dp else 12.dp,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            // Top bar
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (spec.isCompactHeight) 10.dp else 14.dp,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tab_clock),
                        style = if (spec.isCompactHeight) {
                            MaterialTheme.typography.headlineMediumEmphasized
                        } else {
                            MaterialTheme.typography.headlineLargeEmphasized
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            // Hero Local Clock Card
            item(key = "local_hero") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                ) {
                    val digitalInfo: @Composable (Alignment.Horizontal) -> Unit = { align ->
                        Column(
                            horizontalAlignment = align,
                            verticalArrangement = Arrangement.spacedBy(if (spec.isCompactHeight) 8.dp else 12.dp),
                        ) {
                            if (!showAnalogClock) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(MaterialShapes.Cookie12Sided.toShape())
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = nowZdt.format(timeFormatter),
                                    style = MaterialTheme.typography.displayLargeEmphasized.copy(
                                        fontSize = heroTimeFontSize,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = nowZdt.format(secondsFormatter),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                                if (!is24Hour) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = nowZdt.format(amPmFormatter),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }

                            Text(
                                text = nowZdt.format(dateFormatter),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            // Next alarm pill chip if active
                            if (nextAlarmTriggerMillis != null && nextAlarmTriggerMillis > System.currentTimeMillis()) {
                                val alarmZdt = Instant.ofEpochMilli(nextAlarmTriggerMillis)
                                    .atZone(ZoneId.systemDefault())
                                val alarmPattern = if (is24Hour) "EEE HH:mm" else "EEE h:mm a"
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Alarm,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = alarmZdt.format(DateTimeFormatter.ofPattern(alarmPattern, locale)),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (useSideBySideHero) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                        ) {
                            AnalogClockDial(time = nowZdt, size = dialSize)
                            digitalInfo(Alignment.Start)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    vertical = if (spec.isCompactHeight) 16.dp else 24.dp,
                                    horizontal = if (spec.isNarrow) 14.dp else 20.dp,
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (spec.isCompactHeight) 10.dp else 14.dp),
                        ) {
                            if (showAnalogClock) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(dialSize + 14.dp)
                                            .clip(MaterialShapes.Cookie12Sided.toShape())
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                                    )
                                    AnalogClockDial(time = nowZdt, size = dialSize)
                                }
                            }
                            digitalInfo(Alignment.CenterHorizontally)
                        }
                    }
                }
            }

            // World cities section title & reorder toggle
            item(key = "cities_section") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.clock_world_cities_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (savedCities.size > 1) {
                        FilledTonalButton(
                            onClick = { isReordering = !isReordering },
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isReordering) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (isReordering) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = if (isReordering) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (isReordering) R.string.action_done else R.string.action_reorder,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            if (savedCities.isEmpty()) {
                item(key = "empty_cities") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(MaterialShapes.Clover4Leaf.toShape())
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.clock_empty_cities),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(items = savedCities, key = { _, it -> it.id }) { index, city ->
                    WorldCityCard(
                        city = city,
                        index = index,
                        count = savedCities.size,
                        localNow = nowZdt,
                        is24Hour = is24Hour,
                        spec = spec,
                        isReordering = isReordering,
                        onMoveUp = { onMoveCity(city.id, -1) },
                        onMoveDown = { onMoveCity(city.id, 1) },
                        onPinToTop = { onPinCityToTop(city.id) },
                        onRemove = { onRemoveCity(city.id) },
                        modifier = Modifier.padding(
                            bottom = if (index < savedCities.lastIndex) 2.dp else 0.dp,
                        ),
                    )
                }
            }
        }

        // Squircle FAB to add world city
        ExpressiveSquircleFab(
            onClick = onAddCityClick,
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.clock_add_city_cd),
            size = if (spec.isCompactHeight) 56.dp else 64.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = spec.horizontalPadding + 4.dp, bottom = 16.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WorldCityCard(
    city: WorldCity,
    index: Int,
    count: Int,
    localNow: ZonedDateTime,
    is24Hour: Boolean,
    spec: ClockResponsiveSpec,
    isReordering: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onPinToTop: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val cityZone = remember(city.zoneId) {
        runCatching { ZoneId.of(city.zoneId) }.getOrDefault(ZoneId.systemDefault())
    }
    val cityNow = localNow.withZoneSameInstant(cityZone)
    val timeText = cityNow.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm"))
    val amPm = if (is24Hour) null else cityNow.format(DateTimeFormatter.ofPattern("a", locale))
    val diffText = formatZoneDifference(localNow, cityNow)
    val cityTimeFontSize = if (spec.isNarrow || spec.isLargeFont) 26.sp else 32.sp

    ExpressiveSegmentedItemSurface(
        index = index,
        count = count,
        onClick = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (spec.isNarrow) 14.dp else 20.dp,
                    end = if (spec.isNarrow) 8.dp else 12.dp,
                    top = 15.dp,
                    bottom = 15.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Text(
                    text = city.displayName(locale),
                    style = if (spec.isNarrow) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${city.displayCountry(locale)} · $diffText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isReordering) {
                val canMoveUp = index > 0
                val canMoveDown = index < count - 1
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (index > 1) {
                        FilledTonalIconButton(
                            onClick = onPinToTop,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerticalAlignTop,
                                contentDescription = stringResource(R.string.clock_pin_top_cd),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    FilledTonalIconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier
                            .size(36.dp)
                            .alpha(if (canMoveUp) 1f else 0.35f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.clock_move_up_cd),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier
                            .size(36.dp)
                            .alpha(if (canMoveDown) 1f else 0.35f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.clock_move_down_cd),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (spec.isNarrow) 4.dp else 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = cityTimeFontSize,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (amPm != null) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = amPm,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onRemove,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.clock_remove_city_cd),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CityPickerSheet(
    savedCityIds: List<String>,
    onToggleCity: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val locale = Locale.getDefault()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focusManager = LocalFocusManager.current
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) {
            focusManager.clearFocus(force = true)
        }
        wasImeVisible = imeVisible
    }

    // Live-ticking clock inside CityPickerSheet so city times update dynamically
    var localNow by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            localNow = ZonedDateTime.now()
            delay(1000L)
        }
    }

    val filtered = remember(query) { WorldCityCatalog.search(query) }
    val savedSet = remember(savedCityIds) { savedCityIds.toSet() }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val listMaxHeight = (screenHeightDp * 0.55f).dp.coerceIn(180.dp, 420.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.clock_city_picker_title),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.clock_search_cities_hint)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(imageVector = Icons.Rounded.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.clock_no_cities_found),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMaxHeight),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(items = filtered, key = { _, it -> it.id }) { index, city ->
                            val cityZone = runCatching { ZoneId.of(city.zoneId) }
                                .getOrDefault(ZoneId.systemDefault())
                            val cityNow = localNow.withZoneSameInstant(cityZone)
                            val cityTime = cityNow.format(
                                DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale),
                            )
                            val alreadyAdded = city.id in savedSet
                            val diffLabel = formatZoneDifference(localNow, cityNow)

                            ExpressiveSegmentedItemSurface(
                                index = index,
                                count = filtered.size,
                                onClick = { onToggleCity(city.id) },
                                containerColor = if (alreadyAdded) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp),
                                    ) {
                                        Text(
                                            text = city.displayName(locale),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${city.displayCountry(locale)} · $diffLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = cityTime,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        if (alreadyAdded) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatZoneDifference(localNow: ZonedDateTime, cityNow: ZonedDateTime): String {
    val dayDelta = ChronoUnit.DAYS.between(localNow.toLocalDate(), cityNow.toLocalDate())
    val dayStr = when {
        dayDelta > 0L -> stringResource(R.string.clock_tomorrow)
        dayDelta < 0L -> stringResource(R.string.clock_yesterday)
        else -> stringResource(R.string.clock_today)
    }

    val diffSeconds = cityNow.offset.totalSeconds - localNow.offset.totalSeconds
    if (diffSeconds == 0) {
        return "$dayStr · ${stringResource(R.string.clock_same_time)}"
    }

    val absMinutes = abs(diffSeconds) / 60
    val hours = absMinutes / 60
    val remMins = absMinutes % 60
    val durationText = when {
        hours > 0 && remMins > 0 -> stringResource(R.string.duration_hours_mins, hours, remMins)
        hours > 0 -> stringResource(R.string.duration_hours_only, hours)
        else -> stringResource(R.string.duration_mins_only, remMins)
    }
    val offsetStr = if (diffSeconds > 0) {
        stringResource(R.string.clock_offset_ahead, durationText)
    } else {
        stringResource(R.string.clock_offset_behind, durationText)
    }
    return "$dayStr · $offsetStr"
}
