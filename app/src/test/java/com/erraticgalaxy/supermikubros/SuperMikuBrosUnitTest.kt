package com.erraticgalaxy.supermikubros

import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.InputState
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.game.PowerState
import com.erraticgalaxy.supermikubros.game.TileType
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperMikuBrosUnitTest {

    @Test
    fun allEightFemaleCharactersIncludingMikuAndTetoExist() {
        val ids = PlayableCharacter.entries.map { it.id }.toSet()
        assertEquals(8, ids.size)
        assertTrue(ids.contains("miku"))
        assertTrue(ids.contains("teto"))
        assertTrue(ids.contains("rin"))
        assertTrue(ids.contains("luka"))
        assertTrue(ids.contains("meiko"))
        assertTrue(ids.contains("gumi"))
        assertTrue(ids.contains("ia"))
        assertTrue(ids.contains("neru"))
        assertEquals(1, PlayableCharacter.TETO.maxAirJumps)
        assertTrue(PlayableCharacter.LUKA.canGlide)
        assertTrue(PlayableCharacter.IA.canGlide)
    }

    @Test
    fun allFourLevelsBuildWithValidGoalsAndSpawns() {
        for (i in 0 until LevelLibrary.LEVEL_COUNT) {
            val lvl = LevelLibrary.buildLevel(i)
            assertEquals(LevelLibrary.LEVEL_HEIGHT, lvl.height)
            assertTrue("Level $i should be wide", lvl.width >= 150)
            assertTrue("Level $i should have enemies", lvl.enemies.isNotEmpty())
            assertTrue("Goal X inside bounds", lvl.goalTileX in 10 until lvl.width)
            if (lvl.isCastleBoss) {
                assertEquals(TileType.AXE_SWITCH, lvl.getTile(lvl.goalTileX, 10))
            } else {
                assertEquals(TileType.FLAG_TOP, lvl.getTile(lvl.goalTileX, 2))
            }
        }
    }

    @Test
    fun playerRunsJumpsAndTetoCanDoubleJump() {
        val engine = GameEngine(character = PlayableCharacter.TETO, enableAudio = false)
        // Settle on ground
        repeat(40) { engine.step(1f / 60f, InputState()) }
        assertTrue("Player should land on ground", engine.player.onGround)
        val startX = engine.player.x

        // Run right + jump
        val jumpRight = InputState(right = true, jump = true)
        repeat(15) { engine.step(1f / 60f, jumpRight) }
        assertTrue("Player should move right", engine.player.x > startX + 0.5f)
        assertTrue("Player should be airborne", !engine.player.onGround)

        // Release jump briefly then press again for Teto's double jump!
        engine.step(1f / 60f, InputState(right = true, jump = false))
        assertEquals(1, engine.player.airJumpsRemaining)
        engine.step(1f / 60f, InputState(right = true, jump = true))
        assertEquals(0, engine.player.airJumpsRemaining)
        assertTrue("Double jump gives upward velocity", engine.player.vy < -5f)
    }

    @Test
    fun meikoStartsInSuperForm() {
        val engine = GameEngine(character = PlayableCharacter.MEIKO, enableAudio = false)
        assertEquals(PowerState.SUPER, engine.player.power)
    }

    @Test
    fun githubUpdaterSemverComparisonWorksCorrectly() {
        assertTrue(GitHubUpdater.compareVersions("v1.0.1", "1.0.0") > 0)
        assertTrue(GitHubUpdater.compareVersions("v1.10.0", "1.2.9") > 0)
        assertTrue(GitHubUpdater.compareVersions("2.0.0", "1.9.9") > 0)
        assertEquals(0, GitHubUpdater.compareVersions("v1.0.0", "1.0.0"))
        assertTrue(GitHubUpdater.compareVersions("1.0.0", "1.2.0") < 0)
        assertTrue(GitHubUpdater.compareVersions("1.2.0", "1.2.0-beta1") > 0)
        // Pre-alpha -> Alpha -> Beta -> Stable progression
        assertTrue(GitHubUpdater.compareVersions("0.1.0-prealpha.2", "0.1.0-prealpha") > 0)
        assertTrue(GitHubUpdater.compareVersions("0.1.0-alpha.1", "0.1.0-prealpha") > 0)
        assertTrue(GitHubUpdater.compareVersions("0.1.0-beta.1", "0.1.0-alpha.2") > 0)
        assertTrue(GitHubUpdater.compareVersions("0.1.0", "0.1.0-beta.1") > 0)
    }

    @Test
    fun githubReleaseJsonParserFindsApkAssetAndPrereleases() {
        val sampleArrayJson = """
            [
              {
                "tag_name": "v0.1.0-prealpha",
                "name": "Super Miku Bros v0.1.0-prealpha",
                "prerelease": true,
                "draft": false,
                "body": "Initial pre-alpha build with 8 divas & 4 worlds!",
                "html_url": "https://github.com/ErraticGalaxy/super-miku-bros/releases/tag/v0.1.0-prealpha",
                "assets": [
                  {
                    "name": "super-miku-bros-v0.1.0-prealpha-debug.apk",
                    "size": 5700000,
                    "url": "https://api.github.com/repos/ErraticGalaxy/super-miku-bros/releases/assets/123",
                    "browser_download_url": "https://github.com/ErraticGalaxy/super-miku-bros/releases/download/v0.1.0-prealpha/super-miku-bros-v0.1.0-prealpha-debug.apk"
                  }
                ]
              }
            ]
        """.trimIndent()

        val pre = GitHubUpdater.parseReleasesListJson(sampleArrayJson, includePrereleases = true)
        assertNotNull(pre)
        assertEquals("0.1.0-prealpha", pre!!.versionName)
        assertTrue(pre.isPrerelease)
        assertEquals("super-miku-bros-v0.1.0-prealpha-debug.apk", pre.apkFileName)
        assertEquals(null, GitHubUpdater.parseReleasesListJson(sampleArrayJson, includePrereleases = false))
    }
}
