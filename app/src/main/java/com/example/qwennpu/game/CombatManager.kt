package com.example.qwennpu.game

import kotlin.math.max
import kotlin.random.Random

class CombatManager {

    fun createEnemy(npc: NPC, playerLevel: Int): Enemy {
        val castleDifficulty = when (npc.castle) {
            Castle.EMBERHOLD -> 1
            Castle.TIDECRYPT -> 2
            Castle.STORMSPIRE -> 3
            Castle.ROOTMAZE -> 3
            Castle.VOIDKEEP -> 4
            Castle.NONE -> 1
        }
        return if (npc.isWarden) {
            Enemy(
                name = npc.name,
                maxHp = 80 + castleDifficulty * 40,
                hp = 80 + castleDifficulty * 40,
                attack = 12 + castleDifficulty * 5,
                defense = 5 + castleDifficulty * 3,
                magicPower = 8 + castleDifficulty * 4,
                xpReward = 50 + castleDifficulty * 30,
                goldReward = 30 + castleDifficulty * 20,
                isBoss = true,
                castle = npc.castle
            )
        } else {
            Enemy(
                name = npc.name,
                maxHp = 30 + playerLevel * 8,
                hp = 30 + playerLevel * 8,
                attack = 5 + playerLevel * 2,
                defense = 2 + playerLevel,
                magicPower = 3 + playerLevel,
                xpReward = 10 + playerLevel * 5,
                goldReward = 5 + playerLevel * 3,
                isBoss = false,
                castle = npc.castle
            )
        }
    }

    fun createCombatState(player: Player, enemy: Enemy): CombatState {
        val attack = player.characterClass.baseHealth / 10 + player.level * 2
        val defense = when (player.characterClass) {
            CharacterClass.WARRIOR -> 8 + player.level
            CharacterClass.ARCHER -> 5 + player.level
            CharacterClass.WIZARD -> 3 + player.level
        }
        val magic = when (player.characterClass) {
            CharacterClass.WIZARD -> 15 + player.level * 3
            CharacterClass.ARCHER -> 8 + player.level * 2
            CharacterClass.WARRIOR -> 5 + player.level
        }
        val maxMp = when (player.characterClass) {
            CharacterClass.WIZARD -> 50 + player.level * 5
            CharacterClass.ARCHER -> 30 + player.level * 3
            CharacterClass.WARRIOR -> 20 + player.level * 2
        }
        return CombatState(
            enemy = enemy,
            playerHp = player.health,
            playerMaxHp = player.maxHealth,
            playerMp = maxMp,
            playerMaxMp = maxMp,
            playerAttack = attack,
            playerDefense = defense,
            playerMagic = magic
        )
    }

    fun executePlayerTurn(state: CombatState, action: CombatAction): CombatResult {
        if (state.result != CombatResult.ONGOING || state.turn != 0) return state.result

        when (action) {
            CombatAction.ATTACK -> {
                val baseDmg = state.playerAttack - state.enemy.defense / 2
                val variance = Random.nextInt(-2, 3)
                val damage = max(1, baseDmg + variance)
                state.enemy.hp = max(0, state.enemy.hp - damage)
                state.addLog("You strike ${state.enemy.name} for $damage damage!", true)
            }
            CombatAction.MAGIC -> {
                if (state.playerMp < 8) {
                    state.addLog("Not enough MP! You fumble the spell.", true)
                } else {
                    state.playerMp -= 8
                    val baseDmg = (state.playerMagic * 1.5).toInt() - state.enemy.defense / 3
                    val variance = Random.nextInt(-1, 3)
                    val damage = max(1, baseDmg + variance)
                    state.enemy.hp = max(0, state.enemy.hp - damage)
                    state.addLog("You cast a spell for $damage damage!", true)
                }
            }
            CombatAction.ITEM -> {
                val heal = 30
                state.playerHp = minOf(state.playerMaxHp, state.playerHp + heal)
                state.addLog("You use a potion and restore $heal HP!", true)
            }
            CombatAction.FLEE -> {
                val chance = if (state.enemy.isBoss) 0.25 else 0.65
                if (Random.nextFloat() < chance) {
                    state.result = CombatResult.FLED
                    state.addLog("You flee from battle!", true)
                    return CombatResult.FLED
                } else {
                    state.addLog("You try to flee but ${state.enemy.name} blocks your escape!", true)
                }
            }
        }

        state.turnsTaken++

        // Check enemy death
        if (state.enemy.hp <= 0) {
            state.result = CombatResult.VICTORY
            state.addLog("${state.enemy.name} is defeated! Victory!", true)
            return CombatResult.VICTORY
        }

        // Enemy turn
        state.turn = 1
        executeEnemyTurn(state)

        // Check player death
        if (state.playerHp <= 0) {
            state.result = CombatResult.DEFEAT
            state.addLog("You have been defeated...", false)
            return CombatResult.DEFEAT
        }

        state.turn = 0
        return CombatResult.ONGOING
    }

    private fun executeEnemyTurn(state: CombatState) {
        val isSpecial = state.enemy.isBoss && Random.nextFloat() < 0.2f
        val baseDmg = if (isSpecial) {
            (state.enemy.attack * 1.5).toInt() - state.playerDefense / 2
        } else {
            state.enemy.attack - state.playerDefense / 2
        }
        val variance = Random.nextInt(-2, 3)
        val damage = max(1, baseDmg + variance)
        state.playerHp = max(0, state.playerHp - damage)
        state.damageTaken += damage

        if (isSpecial) {
            state.addLog("${state.enemy.name} unleashes a devastating attack for $damage damage!", false)
        } else {
            state.addLog("${state.enemy.name} attacks for $damage damage!", false)
        }
    }

    fun getVictoryRewards(state: CombatState, player: Player): Pair<Boolean, String> {
        val xp = state.enemy.xpReward
        val gold = state.enemy.goldReward
        player.gold += gold
        val leveled = player.addXp(xp)
        val msg = "Gained $xp XP and $gold gold!" + if (leveled) " Level up!" else ""
        return leveled to msg
    }

    fun applyDefeatPenalty(player: Player) {
        val goldLost = (player.gold * 0.2).toInt()
        player.gold -= goldLost
        player.health = max(1, player.maxHealth / 2)
    }
}
