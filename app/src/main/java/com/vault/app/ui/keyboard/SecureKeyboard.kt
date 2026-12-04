package com.vault.app.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class KeyboardPanel {
    ALPHA,
    NUMBER,
    SYMBOL
}

private enum class ShiftMode {
    OFF,
    ONCE,
    LOCKED
}

private data class DualKey(
    val primary: Char,
    val secondary: Char
)

private val ALPHA_ROW_1 = listOf(
    DualKey('q', '1'), DualKey('w', '2'), DualKey('e', '3'), DualKey('r', '4'), DualKey('t', '5'),
    DualKey('y', '6'), DualKey('u', '7'), DualKey('i', '8'), DualKey('o', '9'), DualKey('p', '0')
)

private val ALPHA_ROW_2 = listOf(
    DualKey('a', '~'), DualKey('s', '!'), DualKey('d', '@'), DualKey('f', '#'), DualKey('g', '%'),
    DualKey('h', '\''), DualKey('j', '&'), DualKey('k', '*'), DualKey('l', '?')
)

private val ALPHA_ROW_3 = listOf(
    DualKey('z', '('), DualKey('x', ')'), DualKey('c', '-'), DualKey('v', '_'), DualKey('b', ':'),
    DualKey('n', ';'), DualKey('m', '/')
)

private val SYMBOL_ROW_1 = listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")")
private val SYMBOL_ROW_2 = listOf("-", "_", "=", "+", "[", "]", "{", "}", "\\", "|")
private val SYMBOL_ROW_3 = listOf(";", ":", "'", "\"", ",", ".", "<", ">", "/", "?")
private val SYMBOL_ROW_4 = listOf("`", "~")

/**
 * Custom anti-shoulder-surfing security keyboard:
 * - Zero key magnification popup
 * - Dual-character 26-key layout: tap for primary char, swipe up or long-press for secondary char
 * - 123 numeric pad & full ASCII symbol panel
 * - No voice input or IME language switching
 */
@Composable
fun SecureKeyboard(
    onCharInput: (Char) -> Unit,
    onBackspace: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String = "解锁",
    enabled: Boolean = true
) {
    var panel by remember { mutableStateOf(KeyboardPanel.ALPHA) }
    var shiftMode by remember { mutableStateOf(ShiftMode.OFF) }

    val containerColor = MaterialTheme.colorScheme.surfaceVariant
    val keyBgColor = MaterialTheme.colorScheme.surface
    val specialKeyBgColor = MaterialTheme.colorScheme.secondaryContainer
    val actionBgColor = MaterialTheme.colorScheme.primary
    val actionContentColor = MaterialTheme.colorScheme.onPrimary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (panel) {
            KeyboardPanel.ALPHA -> {
                val isUpper = shiftMode != ShiftMode.OFF
                val emitAlpha: (Char, Boolean) -> Unit = { ch, isPrimary ->
                    if (enabled) {
                        val output = if (isPrimary && isUpper) ch.uppercaseChar() else ch
                        onCharInput(output)
                        if (isPrimary && shiftMode == ShiftMode.ONCE) {
                            shiftMode = ShiftMode.OFF
                        }
                    }
                }

                // Row 1: q-p with 1-0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ALPHA_ROW_1.forEach { key ->
                        DualCharKeyButton(
                            dualKey = key,
                            isUpper = isUpper,
                            keyBgColor = keyBgColor,
                            enabled = enabled,
                            onPrimary = { emitAlpha(key.primary, true) },
                            onSecondary = { emitAlpha(key.secondary, false) }
                        )
                    }
                }

                // Row 2: a-l with ~!@#%'&*?
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ALPHA_ROW_2.forEach { key ->
                        DualCharKeyButton(
                            dualKey = key,
                            isUpper = isUpper,
                            keyBgColor = keyBgColor,
                            enabled = enabled,
                            onPrimary = { emitAlpha(key.primary, true) },
                            onSecondary = { emitAlpha(key.secondary, false) }
                        )
                    }
                }

                // Row 3: Shift + z-m with ()-_:;/ + Backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpecialKeyButton(
                        weight = 1.45f,
                        bgColor = if (shiftMode != ShiftMode.OFF) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            specialKeyBgColor
                        },
                        enabled = enabled,
                        onClick = {
                            shiftMode = when (shiftMode) {
                                ShiftMode.OFF -> ShiftMode.ONCE
                                ShiftMode.ONCE -> ShiftMode.LOCKED
                                ShiftMode.LOCKED -> ShiftMode.OFF
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (shiftMode == ShiftMode.LOCKED) {
                                Icons.Filled.KeyboardCapslock
                            } else {
                                Icons.Outlined.KeyboardArrowUp
                            },
                            contentDescription = "大小写切换",
                            tint = if (shiftMode != ShiftMode.OFF) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }

                    ALPHA_ROW_3.forEach { key ->
                        DualCharKeyButton(
                            dualKey = key,
                            isUpper = isUpper,
                            keyBgColor = keyBgColor,
                            enabled = enabled,
                            onPrimary = { emitAlpha(key.primary, true) },
                            onSecondary = { emitAlpha(key.secondary, false) }
                        )
                    }

                    RepeatableBackspaceKey(
                        weight = 1.45f,
                        bgColor = specialKeyBgColor,
                        enabled = enabled,
                        onBackspace = onBackspace
                    )
                }

                // Row 4: 123 | 符 | Space | Action (Blue)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SpecialKeyButton(
                        weight = 1.5f,
                        bgColor = specialKeyBgColor,
                        enabled = enabled,
                        onClick = { panel = KeyboardPanel.NUMBER }
                    ) {
                        Text("123", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }

                    SpecialKeyButton(
                        weight = 1.2f,
                        bgColor = specialKeyBgColor,
                        enabled = enabled,
                        onClick = { panel = KeyboardPanel.SYMBOL }
                    ) {
                        Text("符", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }

                    SpecialKeyButton(
                        weight = 4.2f,
                        bgColor = keyBgColor,
                        enabled = enabled,
                        onClick = { if (enabled) onCharInput(' ') }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SpaceBar,
                            contentDescription = "空格",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    SpecialKeyButton(
                        weight = 2.1f,
                        bgColor = actionBgColor,
                        contentColor = actionContentColor,
                        enabled = enabled,
                        onClick = { if (enabled) onConfirm() }
                    ) {
                        Text(
                            text = actionLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = actionContentColor
                        )
                    }
                }
            }

            KeyboardPanel.NUMBER -> {
                val emit: (Char) -> Unit = { ch -> if (enabled) onCharInput(ch) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Left 3x4 numeric pad
                    Column(
                        modifier = Modifier.weight(3f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            listOf('1', '2', '3'),
                            listOf('4', '5', '6'),
                            listOf('7', '8', '9')
                        ).forEach { rowDigits ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowDigits.forEach { digit ->
                                    SimpleKeyButton(
                                        label = digit.toString(),
                                        bgColor = keyBgColor,
                                        enabled = enabled,
                                        fontSize = 20,
                                        onClick = { emit(digit) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SpecialKeyButton(
                                weight = 1f,
                                bgColor = specialKeyBgColor,
                                enabled = enabled,
                                onClick = { panel = KeyboardPanel.ALPHA }
                            ) {
                                Text("ABC", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                            SimpleKeyButton(
                                label = "0",
                                bgColor = keyBgColor,
                                enabled = enabled,
                                fontSize = 20,
                                onClick = { emit('0') }
                            )
                            SpecialKeyButton(
                                weight = 1f,
                                bgColor = specialKeyBgColor,
                                enabled = enabled,
                                onClick = { panel = KeyboardPanel.SYMBOL }
                            ) {
                                Text("符", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    // Right action column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            RepeatableBackspaceKey(
                                weight = 1f,
                                bgColor = specialKeyBgColor,
                                enabled = enabled,
                                onBackspace = onBackspace
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SimpleKeyButton(
                                label = ".",
                                bgColor = specialKeyBgColor,
                                enabled = enabled,
                                fontSize = 20,
                                onClick = { emit('.') }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SimpleKeyButton(
                                label = "-",
                                bgColor = specialKeyBgColor,
                                enabled = enabled,
                                fontSize = 20,
                                onClick = { emit('-') }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SpecialKeyButton(
                                weight = 1f,
                                bgColor = actionBgColor,
                                contentColor = actionContentColor,
                                enabled = enabled,
                                onClick = { if (enabled) onConfirm() }
                            ) {
                                Text(
                                    text = actionLabel,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = actionContentColor
                                )
                            }
                        }
                    }
                }
            }

            KeyboardPanel.SYMBOL -> {
                val emit: (String) -> Unit = { s ->
                    if (enabled && s.isNotEmpty()) onCharInput(s[0])
                }

                listOf(SYMBOL_ROW_1, SYMBOL_ROW_2, SYMBOL_ROW_3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEach { sym ->
                            SimpleKeyButton(
                                label = sym,
                                bgColor = keyBgColor,
                                enabled = enabled,
                                fontSize = 17,
                                onClick = { emit(sym) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpecialKeyButton(
                        weight = 1.4f,
                        bgColor = specialKeyBgColor,
                        enabled = enabled,
                        onClick = { panel = KeyboardPanel.ALPHA }
                    ) {
                        Text("ABC", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    SpecialKeyButton(
                        weight = 1.3f,
                        bgColor = specialKeyBgColor,
                        enabled = enabled,
                        onClick = { panel = KeyboardPanel.NUMBER }
                    ) {
                        Text("123", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    SYMBOL_ROW_4.forEach { sym ->
                        SimpleKeyButton(
                            label = sym,
                            bgColor = keyBgColor,
                            enabled = enabled,
                            fontSize = 17,
                            onClick = { emit(sym) }
                        )
                    }
                    SpecialKeyButton(
                        weight = 1.8f,
                        bgColor = keyBgColor,
                        enabled = enabled,
                        onClick = { if (enabled) onCharInput(' ') }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SpaceBar,
                            contentDescription = "空格",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RepeatableBackspaceKey(
                        weight = 1.3f,
                        bgColor = specialKeyBgColor,
                        enabled = enabled,
                        onBackspace = onBackspace
                    )
                    SpecialKeyButton(
                        weight = 1.8f,
                        bgColor = actionBgColor,
                        contentColor = actionContentColor,
                        enabled = enabled,
                        onClick = { if (enabled) onConfirm() }
                    ) {
                        Text(
                            text = actionLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = actionContentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DualCharKeyButton(
    dualKey: DualKey,
    isUpper: Boolean,
    keyBgColor: Color,
    enabled: Boolean,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val swipeThresholdPx = with(LocalDensity.current) { 22.dp.toPx() }
    val displayPrimary = if (isUpper) dualKey.primary.uppercaseChar() else dualKey.primary
    val gestureScope = rememberCoroutineScope()
    val currentOnPrimary by rememberUpdatedState(onPrimary)
    val currentOnSecondary by rememberUpdatedState(onSecondary)

    Box(
        modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (pressed) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else keyBgColor
            )
            .pointerInput(dualKey, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    var committed = false
                    val longPressJob = gestureScope.launch {
                        delay(420L)
                        if (!committed) {
                            committed = true
                            currentOnSecondary()
                        }
                    }

                    try {
                        val startY = down.position.y
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                if (!committed) {
                                    committed = true
                                    currentOnPrimary()
                                }
                                break
                            }
                            if (!committed && (startY - change.position.y) >= swipeThresholdPx) {
                                committed = true
                                longPressJob.cancel()
                                currentOnSecondary()
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = dualKey.secondary.toString(),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 2.dp, end = 4.dp)
        )
        Text(
            text = displayPrimary.toString(),
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        )
    }
}

@Composable
private fun RowScope.SimpleKeyButton(
    label: String,
    bgColor: Color,
    enabled: Boolean,
    fontSize: Int = 18,
    weight: Float = 1f,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        modifier = Modifier
            .weight(weight)
            .height(50.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = fontSize.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RowScope.SpecialKeyButton(
    weight: Float,
    bgColor: Color,
    enabled: Boolean,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        contentColor = contentColor,
        modifier = Modifier
            .weight(weight)
            .height(50.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun RowScope.RepeatableBackspaceKey(
    weight: Float,
    bgColor: Color,
    enabled: Boolean,
    onBackspace: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val gestureScope = rememberCoroutineScope()
    val currentOnBackspace by rememberUpdatedState(onBackspace)

    Box(
        modifier = Modifier
            .weight(weight)
            .height(50.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (pressed) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else bgColor
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentOnBackspace()
                    val repeatJob = gestureScope.launch {
                        delay(420L)
                        while (true) {
                            currentOnBackspace()
                            delay(65L)
                        }
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                        }
                    } finally {
                        repeatJob.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "退格",
            tint = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}
