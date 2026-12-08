package com.example

import com.example.combat.CombatInput
import com.example.combat.CombatSimulation
import com.example.combat.FightPhase
import com.example.combat.GroundPosition
import com.example.data.RosterCatalog
import com.example.model.ArenaId
import com.example.model.WeightDivision
import com.example.multiplayer.LocalWifiMultiplayerManager
import org.junit.Assert.*
import org.junit.Test

class MmaGameLogicTest {

  @Test
  fun rosterHas30FightersAnd5ArenasAnd8Divisions() {
    assertEquals(30, RosterCatalog.thirtyFighters.size)
    assertEquals(5, ArenaId.entries.size)
    assertEquals(8, WeightDivision.entries.size)
    assertTrue(RosterCatalog.thirtyFighters.all { it.name.isNotBlank() && it.stats.overall in 50..99 })
  }

  @Test
  fun combatSimulationDealsDamageAndTriggersKo() {
    val f1 = RosterCatalog.thirtyFighters[0]
    val f2 = RosterCatalog.thirtyFighters[1]
    val sim = CombatSimulation(f1, f2, totalRounds = 3, roundDurationSec = 90f, isTrainingMode = false)

    // Advance past pre-fight bell
    var snap = sim.step(0.05f, CombatInput(), CombatInput())
    repeat(40) {
      snap = sim.step(0.05f, CombatInput(), CombatInput())
    }
    assertEquals(FightPhase.FIGHTING, snap.phase)

    // Move closer and throw punches/heavy hits until P2 takes significant damage or KO
    repeat(160) { idx ->
      val p1In = if (idx % 12 == 0) CombatInput(moveX = 1f, heavyTap = true) else CombatInput(moveX = 1f, punchTap = idx % 8 == 0)
      snap = sim.step(0.04f, p1In, CombatInput())
      if (snap.phase == FightPhase.REPLAY_SLOWMO || snap.phase == FightPhase.MATCH_OVER) return@repeat
    }
    assertTrue("Opponent should take damage or be knocked out", snap.p2.health < 100f || snap.winnerIsP1 == true)
  }

  @Test
  fun wifiRoomCodeEncodeDecodeWorksAndRejectsInvalid() {
    val code = LocalWifiMultiplayerManager.encodeRoomCode("192.168.43.1", 48291)
    assertEquals("IF-C0A82B01", code)
    val decoded = LocalWifiMultiplayerManager.decodeRoomCode(code)
    assertEquals("192.168.43.1" to 48291, decoded)

    val direct = LocalWifiMultiplayerManager.decodeRoomCode("192.168.1.25:48291")
    assertEquals("192.168.1.25" to 48291, direct)

    assertNull(LocalWifiMultiplayerManager.decodeRoomCode("INVALID-CODE"))
  }
}
