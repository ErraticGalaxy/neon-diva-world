package com.erraticgalaxy.supermikubros

import com.erraticgalaxy.supermikubros.data.ControlLayoutMode
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GameSurfaceView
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
    fun allEightLevelsBuildWithValidGoalsAndSpawns() {
        assertEquals(8, LevelLibrary.LEVEL_COUNT)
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
    fun saveSlotDataSerializesAndDeserializesCleanly() {
        val stars = IntArray(LevelLibrary.LEVEL_COUNT)
        stars[0] = 0b111
        stars[4] = 0b101
        val scores = IntArray(LevelLibrary.LEVEL_COUNT)
        scores[0] = 14500
        scores[4] = 22800

        val original = com.erraticgalaxy.supermikubros.data.SaveSlotData(
            slotId = 2,
            exists = true,
            characterId = PlayableCharacter.TETO.id,
            currentLevelIndex = 5,
            clearedMask = 0b00011111,
            score = 37300,
            coins = 42,
            lives = 6,
            powerName = PowerState.DIVA_FIRE.name,
            starMasks = stars,
            bestScores = scores,
            updatedAtMs = 1700000000000L
        )

        val json = original.toJsonString()
        val parsed = com.erraticgalaxy.supermikubros.data.SaveSlotData.fromJsonString(2, json)

        assertTrue(parsed.exists)
        assertEquals(2, parsed.slotId)
        assertEquals(PlayableCharacter.TETO, parsed.character)
        assertEquals(5, parsed.currentLevelIndex)
        assertEquals("2-2", parsed.currentWorldCode)
        assertEquals(5, parsed.clearedCount)
        assertEquals(5, parsed.totalStarCoins)
        assertEquals(0b111, parsed.getStarMask(0))
        assertEquals(0b101, parsed.getStarMask(4))
        assertEquals(37300, parsed.score)
        assertEquals(42, parsed.coins)
        assertEquals(6, parsed.lives)
        assertEquals(PowerState.DIVA_FIRE, parsed.powerState)
        assertEquals(22800, parsed.getBestScore(4))
    }

    @Test
    fun miniGamesCatalogContainsEightPlayableGames() {
        assertEquals(8, com.erraticgalaxy.supermikubros.ui.MiniGameKind.entries.size)
        val ids = com.erraticgalaxy.supermikubros.ui.MiniGameKind.entries.map { it.id }.toSet()
        assertEquals(8, ids.size)
    }

    @Test
    fun divaStudioProAndAdManagerConfigAreValid() {
        assertEquals(8, com.erraticgalaxy.supermikubros.studio.ColoringPage.entries.size)
        assertEquals(13, com.erraticgalaxy.supermikubros.studio.StudioTool.entries.size)
        assertEquals(3, com.erraticgalaxy.supermikubros.studio.LiveLesson.entries.size)
        assertEquals(5, com.erraticgalaxy.supermikubros.studio.SymmetryMode.entries.size)
        assertEquals(8, com.erraticgalaxy.supermikubros.studio.StudioStamp.entries.size)
        assertEquals(5, com.erraticgalaxy.supermikubros.studio.StudioPaper.entries.size)
        assertEquals(4, com.erraticgalaxy.supermikubros.studio.StudioPalette.entries.size)
        assertEquals(4, com.erraticgalaxy.supermikubros.billing.CoinPack.entries.size)
        assertEquals(4, com.erraticgalaxy.supermikubros.billing.CoinPack.entries.map { it.sku }.toSet().size)
        assertEquals(4, com.erraticgalaxy.supermikubros.data.GraphicsQuality.entries.size)
        assertEquals(com.erraticgalaxy.supermikubros.data.GraphicsQuality.ULTRA_4K, com.erraticgalaxy.supermikubros.data.GraphicsQuality.fromId("ultra_4k"))
        assertTrue(com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP >= 50)
        assertTrue(com.erraticgalaxy.supermikubros.ads.AdManager.REVIVE_LIVES >= 1)
        assertTrue(com.erraticgalaxy.supermikubros.ads.AdManager.INTERSTITIAL_EVERY_N_CLEARS >= 2)
        assertTrue(com.erraticgalaxy.supermikubros.ads.AdManager.BANNER_AD_UNIT_ID.startsWith("ca-app-pub-"))
        assertTrue(com.erraticgalaxy.supermikubros.ads.AdManager.REWARDED_AD_UNIT_ID.startsWith("ca-app-pub-"))
        assertTrue(com.erraticgalaxy.supermikubros.ads.AdManager.INTERSTITIAL_AD_UNIT_ID.startsWith("ca-app-pub-"))
    }

    @Test
    fun divaShopCatalogMusicOverridesAndPointFormulasWork() {
        val items = com.erraticgalaxy.supermikubros.data.ShopItem.entries
        assertEquals("Shop item IDs must be unique", items.size, items.map { it.id }.toSet().size)
        for (cat in com.erraticgalaxy.supermikubros.data.ShopCategory.entries) {
            assertTrue("Category $cat must have items", com.erraticgalaxy.supermikubros.data.ShopItem.inCategory(cat).isNotEmpty())
        }

        // Every purchasable song must have a valid synthesized pattern in ChiptuneEngine
        val songs = com.erraticgalaxy.supermikubros.data.ShopItem.inCategory(com.erraticgalaxy.supermikubros.data.ShopCategory.SONGS)
        assertEquals(3, songs.size)
        for (song in songs) {
            assertNotNull(song.music)
            assertTrue("Song ${song.id} must have a synth pattern", com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.hasSongPattern(song.music!!))
        }

        // Music override routing: overrides TITLE & stage tracks, leaves VICTORY/GAME_OVER/STAR_POWER/direct tracks intact
        val prevMenu = com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.menuMusicOverride
        val prevStage = com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.stageMusicOverride
        try {
            com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.menuMusicOverride = com.erraticgalaxy.supermikubros.audio.MusicTrack.POP_PARTY
            com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.stageMusicOverride = com.erraticgalaxy.supermikubros.audio.MusicTrack.TWIN_DRILL_TURBO
            assertEquals(com.erraticgalaxy.supermikubros.audio.MusicTrack.POP_PARTY, com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.resolveTrack(com.erraticgalaxy.supermikubros.audio.MusicTrack.TITLE))
            assertEquals(com.erraticgalaxy.supermikubros.audio.MusicTrack.TWIN_DRILL_TURBO, com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.resolveTrack(com.erraticgalaxy.supermikubros.audio.MusicTrack.OVERWORLD))
            assertEquals(com.erraticgalaxy.supermikubros.audio.MusicTrack.VICTORY, com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.resolveTrack(com.erraticgalaxy.supermikubros.audio.MusicTrack.VICTORY))
            assertEquals(com.erraticgalaxy.supermikubros.audio.MusicTrack.SAKURA_MOONLIGHT, com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.resolveTrack(com.erraticgalaxy.supermikubros.audio.MusicTrack.SAKURA_MOONLIGHT))
        } finally {
            com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.menuMusicOverride = prevMenu
            com.erraticgalaxy.supermikubros.audio.ChiptuneEngine.stageMusicOverride = prevStage
        }

        // Tightened monetization point reward math
        assertEquals(50, com.erraticgalaxy.supermikubros.data.DivaPoints.WELCOME_BONUS)
        assertEquals(20 + 40 + 45, com.erraticgalaxy.supermikubros.data.DivaPoints.forStageClear(8000, 3))
        assertEquals(0, com.erraticgalaxy.supermikubros.data.DivaPoints.forGameOver(1500))
        assertEquals(0, com.erraticgalaxy.supermikubros.data.DivaPoints.forMiniGame(100))
        assertEquals(40, com.erraticgalaxy.supermikubros.data.DivaPoints.forMiniGame(12000))

        // Every theme shop item maps to its distinct UiTheme
        val themes = com.erraticgalaxy.supermikubros.data.ShopItem.inCategory(com.erraticgalaxy.supermikubros.data.ShopCategory.THEMES)
        assertEquals(5, themes.map { com.erraticgalaxy.supermikubros.ui.UiTheme.fromShopItem(it) }.toSet().size)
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

    @Test
    fun controlMetricsNeverCrashAcrossPhonesTabletsAndSplitScreen() {
        val configs = listOf(
            Triple(1280f, 720f, 2.0f),   // Compact phone
            Triple(2400f, 1080f, 3.0f),  // Modern phone
            Triple(1920f, 1200f, 1.5f),  // 10-inch tablet
            Triple(2304f, 1440f, 1.75f), // Exact tablet geometry that previously threw empty-range coerceIn
            Triple(2560f, 1600f, 2.0f),  // High-res tablet
            Triple(2960f, 1848f, 2.0f),  // Ultra-large tablet
            Triple(400f, 240f, 2.0f)     // Tiny split-screen window
        )
        val scales = listOf(0.75f, 1.0f, 1.25f, 1.50f)

        for ((w, h, density) in configs) {
            for (scale in scales) {
                for (mode in ControlLayoutMode.entries) {
                    val m = GameSurfaceView.computeControlMetrics(w, h, density, scale, mode)
                    assertTrue("dpadW must be > 0 for $w x $h @ $density ($mode, $scale)", m.dpadW > 0f)
                    assertTrue("dpadH must be > 0 for $w x $h @ $density ($mode, $scale)", m.dpadH > 0f)
                    assertTrue("btnSize must be > 0 for $w x $h @ $density ($mode, $scale)", m.btnSize > 0f)
                    assertTrue("analogRadius must be > 0 for $w x $h @ $density ($mode, $scale)", m.analogRadius > 0f)
                    assertTrue("pauseSize must be > 0 for $w x $h @ $density ($mode, $scale)", m.pauseSize > 0f)
                    assertTrue("D-pad must stay left of center on $w x $h", m.marginX + m.dpadW * 2 + m.dpadGap < w * 0.55f)
                }
            }
        }
    }
}
