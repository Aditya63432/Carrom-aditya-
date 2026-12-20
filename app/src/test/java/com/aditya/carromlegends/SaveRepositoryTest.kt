package com.aditya.carromlegends

import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.FileSaveRepository
import com.aditya.carromlegends.save.LoadSource
import com.aditya.carromlegends.save.MatchOutcome
import com.aditya.carromlegends.save.SaveData
import com.aditya.carromlegends.save.Settings
import com.aditya.carromlegends.save.Stats
import com.aditya.carromlegends.save.Transaction
import com.aditya.carromlegends.save.withMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SaveRepositoryTest {
    private fun dir(): File = Files.createTempDirectory("carrom-save").toFile()

    private fun sample() = SaveData(
        installId = "abc", name = "Adi", avatar = 2, coins = 1234, xp = 560,
        ownedStrikers = setOf("classic", "silver"), ownedBoards = setOf("wood"),
        strikerLevels = mapOf("silver" to 2), equippedStriker = "silver", equippedBoard = "wood",
        achievements = mapOf("first_win" to 1), claimedAchievements = setOf("first_win"),
        missions = mapOf("win3" to 2), lastFreeShotClaimUtcMs = 1_700_000_000_000, loginStreak = 3,
        highestSeenUtcMs = 1_700_000_100_000, tournamentHistory = listOf("Beginner: won"),
        transactions = listOf(Transaction("t1", 5, 100, "Daily", 1234)),
        claimHistory = listOf("free shot 50"),
        stats = Stats(matchesPlayed = 4, matchesWon = 3, matchesLost = 1, bestStreak = 2, playSeconds = 99),
        settings = Settings(music = false, sound = true, vibration = false),
    )

    @Test
    fun aSaveSurvivesAWriteAndRead() {
        val repo = FileSaveRepository(dir())
        repo.save(sample())
        val r = repo.load()
        assertEquals(LoadSource.MAIN, r.source)
        assertEquals(sample(), r.data)
    }

    @Test
    fun aMissingSaveGivesAFreshDefault() {
        val r = FileSaveRepository(dir()).load()
        assertEquals(LoadSource.FRESH, r.source)
        assertFalse(r.recoveredFromCorruption)
        assertEquals(0, r.data.stats.matchesPlayed)
    }

    @Test
    fun aDamagedMainFileIsReplacedByTheBackup() {
        val d = dir()
        val repo = FileSaveRepository(d)
        repo.save(sample().copy(coins = 1))
        repo.save(sample().copy(coins = 2)) // the first one becomes the backup
        File(d, "carrom_save.json").writeText("{ this is not a save")
        val r = repo.load()
        assertEquals(LoadSource.BACKUP, r.source)
        assertTrue(r.recoveredFromCorruption)
        assertEquals(1L, r.data.coins)
        assertTrue("damaged file is kept for inspection", File(d, "carrom_save.json.corrupt").exists())
    }

    @Test
    fun ifEverythingIsDamagedTheGameStartsFreshWithoutCrashing() {
        val d = dir()
        val repo = FileSaveRepository(d)
        repo.save(sample())
        repo.save(sample())
        File(d, "carrom_save.json").writeText("garbage")
        File(d, "carrom_save.bak").writeText("garbage")
        val r = repo.load()
        assertEquals(LoadSource.FRESH, r.source)
        assertTrue(r.recoveredFromCorruption)
        assertEquals(0L, r.data.coins)
    }

    @Test
    fun editingTheFileByHandIsDetected() {
        val text = FileSaveRepository.encode(sample())
        val edited = text.replace("1234", "9999999")
        assertTrue(edited != text)
        assertNull(FileSaveRepository.decode(edited))
    }

    @Test
    fun aSaveFromANewerGameVersionIsNotLoaded() {
        val future = FileSaveRepository.encode(sample().copy(version = SaveData.CURRENT_VERSION + 1))
        assertNull(FileSaveRepository.decode(future))
    }

    @Test
    fun noTemporaryFileIsLeftBehind() {
        val d = dir()
        FileSaveRepository(d).save(sample())
        assertFalse(File(d, "carrom_save.tmp").exists())
    }

    @Test
    fun negativeCoinsInAFileAreClampedToZero() {
        val text = FileSaveRepository.encode(sample().copy(coins = -50))
        assertEquals(0L, FileSaveRepository.decode(text)!!.coins)
    }

    @Test
    fun matchResultsUpdateStatsAndStreaks() {
        var d = SaveData()
        d = d.withMatch(MatchOutcome(GameMode.CLASSIC, true, true, 5, 120))
        d = d.withMatch(MatchOutcome(GameMode.CLASSIC, true, true, 6, 100))
        d = d.withMatch(MatchOutcome(GameMode.FREESTYLE, false, false, 2, 90))
        d = d.withMatch(MatchOutcome(GameMode.FREESTYLE, false, null, 2, 90))
        assertEquals(4, d.stats.matchesPlayed)
        assertEquals(2, d.stats.matchesWon)
        assertEquals(1, d.stats.matchesLost)
        assertEquals(1, d.stats.matchesDrawn)
        assertEquals(2, d.stats.bestStreak)
        assertEquals(0, d.stats.currentStreak)
        assertEquals(50, d.stats.winPercent)
    }

    @Test
    fun practiceDoesNotCountAsAMatch() {
        val d = SaveData().withMatch(MatchOutcome(GameMode.PRACTICE, false, true, 12, 300))
        assertEquals(0, d.stats.matchesPlayed)
        assertEquals(12, d.stats.coinsPocketed)
    }
}
