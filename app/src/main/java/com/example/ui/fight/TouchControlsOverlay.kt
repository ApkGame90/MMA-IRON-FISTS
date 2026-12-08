package com.example.ui.fight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combat.CombatInput
import com.example.i18n.LocalizedStrings
import com.example.model.ControlConfig
import com.example.ui.theme.*
import kotlin.math.hypot

class LiveInputBuffer {
  var moveX: Float = 0f
  var moveY: Float = 0f
  var blockHeld: Boolean = false

  @Volatile private var punchQueued = false
  @Volatile private var kickQueued = false
  @Volatile private var dodgeQueued = false
  @Volatile private var heavyQueued = false
  @Volatile private var specialQueued = false

  fun queuePunch() { punchQueued = true }
  fun queueKick() { kickQueued = true }
  fun queueDodge() { dodgeQueued = true }
  fun queueHeavy() { heavyQueued = true }
  fun queueSpecial() { specialQueued = true }

  fun consumeFrame(): CombatInput {
    val frame = CombatInput(
      moveX = moveX,
      moveY = moveY,
      punchTap = punchQueued,
      kickTap = kickQueued,
      blockHeld = blockHeld,
      dodgeTap = dodgeQueued,
      heavyTap = heavyQueued,
      specialTap = specialQueued,
    )
    punchQueued = false
    kickQueued = false
    dodgeQueued = false
    heavyQueued = false
    specialQueued = false
    return frame
  }
}

@Composable
fun TouchControlsOverlay(
  strings: LocalizedStrings,
  config: ControlConfig,
  p1Buffer: LiveInputBuffer,
  p2Buffer: LiveInputBuffer? = null, // non-null in 2P Same-Device mode
  modifier: Modifier = Modifier,
) {
  if (p2Buffer != null) {
    // 2P Same-Device split controls
    Row(
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      SameDeviceMiniPad(label = "P1", buffer = p1Buffer, strings = strings)
      SameDeviceMiniPad(label = "P2", buffer = p2Buffer, strings = strings)
    }
    return
  }

  val scale = config.scale.coerceIn(0.75f, 1.35f)
  val joystick = @Composable {
    VirtualJoystick(
      sizeDp = (128 * scale).dp,
      sensitivity = config.sensitivity,
      onMove = { x, y ->
        p1Buffer.moveX = x
        p1Buffer.moveY = y
      },
      modifier = Modifier.testTag("virtual_joystick"),
    )
  }

  val actions = @Composable {
    ActionCluster(
      scale = scale,
      strings = strings,
      buffer = p1Buffer,
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    if (!config.swapHands) {
      Box(Modifier.align(Alignment.BottomStart)) { joystick() }
      Box(Modifier.align(Alignment.BottomEnd)) { actions() }
    } else {
      Box(Modifier.align(Alignment.BottomStart)) { actions() }
      Box(Modifier.align(Alignment.BottomEnd)) { joystick() }
    }
  }
}

@Composable
private fun VirtualJoystick(
  sizeDp: Dp,
  sensitivity: Float,
  onMove: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  var knobOffset by remember { mutableStateOf(Offset.Zero) }

  Box(
    modifier = modifier
      .size(sizeDp)
      .pointerInput(sensitivity) {
        awaitPointerEventScope {
          var activeId: Long? = null
          val center = Offset(size.width / 2f, size.height / 2f)
          val maxRadius = (size.width / 2f) * 0.78f
          while (true) {
            val event = awaitPointerEvent()
            val changes = event.changes
            if (activeId == null) {
              val down = changes.firstOrNull { it.pressed }
              if (down != null) {
                activeId = down.id.value
                down.consume()
              }
            }
            val tracked = changes.firstOrNull { it.id.value == activeId }
            if (tracked == null || !tracked.pressed || event.type == PointerEventType.Release) {
              activeId = null
              knobOffset = Offset.Zero
              onMove(0f, 0f)
            } else {
              tracked.consume()
              val delta = tracked.position - center
              val dist = hypot(delta.x, delta.y)
              val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
              knobOffset = clamped
              val nx = ((clamped.x / maxRadius) * sensitivity).coerceIn(-1f, 1f)
              // Positive moveY = Up (high attack), Negative moveY = Down (low kick/low block/takedown)
              val ny = ((-clamped.y / maxRadius) * sensitivity).coerceIn(-1f, 1f)
              onMove(nx, ny)
            }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        color = Color(0x550B0D14),
        radius = size.minDimension / 2f,
      )
      drawCircle(
        color = Color(0xAA64748B),
        radius = size.minDimension / 2f,
        style = Stroke(width = 3f),
      )
      drawCircle(
        color = Color(0xFFE11D48).copy(alpha = 0.88f),
        radius = size.minDimension * 0.22f,
        center = Offset(size.width / 2f + knobOffset.x, size.height / 2f + knobOffset.y),
      )
    }
  }
}

@Composable
private fun ActionCluster(
  scale: Float,
  strings: LocalizedStrings,
  buffer: LiveInputBuffer,
) {
  val btnSize = (56 * scale).dp
  val bigBtn = (64 * scale).dp

  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      TouchActionButton(
        label = strings.dodgeBtn,
        color = Color(0xFF0EA5E9),
        size = btnSize,
        testTag = "btn_dodge",
        onTap = { buffer.queueDodge() },
      )
      TouchActionButton(
        label = strings.heavyBtn,
        color = Color(0xFFF59E0B),
        size = btnSize,
        testTag = "btn_heavy",
        onTap = { buffer.queueHeavy() },
      )
      TouchActionButton(
        label = strings.specialBtn,
        color = Color(0xFFA855F7),
        size = btnSize,
        testTag = "btn_special",
        onTap = { buffer.queueSpecial() },
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      HoldActionButton(
        label = strings.blockBtn,
        color = Color(0xFF475569),
        size = btnSize,
        testTag = "btn_block",
        onHoldChanged = { held -> buffer.blockHeld = held },
      )
      TouchActionButton(
        label = strings.kickBtn,
        color = Color(0xFFEA580C),
        size = bigBtn,
        testTag = "btn_kick",
        onTap = { buffer.queueKick() },
      )
      TouchActionButton(
        label = strings.punchBtn,
        color = CrimsonPrimary,
        size = bigBtn,
        testTag = "btn_punch",
        onTap = { buffer.queuePunch() },
      )
    }
  }
}

@Composable
private fun TouchActionButton(
  label: String,
  color: Color,
  size: Dp,
  testTag: String,
  onTap: () -> Unit,
) {
  var pressed by remember { mutableStateOf(false) }
  Box(
    modifier = Modifier
      .size(size)
      .clip(CircleShape)
      .background(if (pressed) color.copy(alpha = 0.95f) else color.copy(alpha = 0.42f))
      .border(2.dp, color.copy(alpha = 0.9f), CircleShape)
      .testTag(testTag)
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent()
            val anyDown = event.changes.any { it.pressed }
            if (anyDown && !pressed) {
              pressed = true
              onTap()
            } else if (!anyDown) {
              pressed = false
            }
            event.changes.forEach { it.consume() }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label.take(7),
      color = Color.White,
      fontSize = 10.sp,
      fontWeight = FontWeight.ExtraBold,
      maxLines = 1,
    )
  }
}

@Composable
private fun HoldActionButton(
  label: String,
  color: Color,
  size: Dp,
  testTag: String,
  onHoldChanged: (Boolean) -> Unit,
) {
  var held by remember { mutableStateOf(false) }
  Box(
    modifier = Modifier
      .size(size)
      .clip(CircleShape)
      .background(if (held) color.copy(alpha = 0.95f) else color.copy(alpha = 0.42f))
      .border(2.dp, SteelSilver.copy(alpha = 0.8f), CircleShape)
      .testTag(testTag)
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent()
            val nowHeld = event.changes.any { it.pressed }
            if (nowHeld != held) {
              held = nowHeld
              onHoldChanged(nowHeld)
            }
            event.changes.forEach { it.consume() }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label.take(6),
      color = Color.White,
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
  }
}

@Composable
private fun SameDeviceMiniPad(
  label: String,
  buffer: LiveInputBuffer,
  strings: LocalizedStrings,
) {
  Column(
    modifier = Modifier
      .background(Color(0x660B0D14), RoundedCornerShape(14.dp))
      .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
      .padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(label, color = ChampionshipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      HoldDirButton("◀", Modifier.testTag("${label}_left")) { buffer.moveX = if (it) -1f else 0f }
      HoldDirButton("▶", Modifier.testTag("${label}_right")) { buffer.moveX = if (it) 1f else 0f }
      HoldActionButton(strings.blockBtn, Color(0xFF475569), 48.dp, "${label}_block") { buffer.blockHeld = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      TouchActionButton(strings.punchBtn, CrimsonPrimary, 48.dp, "${label}_punch") { buffer.queuePunch() }
      TouchActionButton(strings.kickBtn, Color(0xFFEA580C), 48.dp, "${label}_kick") { buffer.queueKick() }
      TouchActionButton(strings.specialBtn, Color(0xFFA855F7), 48.dp, "${label}_sp") { buffer.queueSpecial() }
    }
  }
}

@Composable
private fun HoldDirButton(
  symbol: String,
  modifier: Modifier = Modifier,
  onHold: (Boolean) -> Unit,
) {
  var held by remember { mutableStateOf(false) }
  Box(
    modifier = modifier
      .size(48.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (held) CrimsonPrimary else Color(0x55232733))
      .border(1.dp, MetallicBorder, RoundedCornerShape(10.dp))
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent()
            val down = event.changes.any { it.pressed }
            if (down != held) {
              held = down
              onHold(down)
            }
            event.changes.forEach { it.consume() }
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Text(symbol, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
  }
}
