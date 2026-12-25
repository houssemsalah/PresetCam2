package com.presetcam.domain.selftest

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RobustCasesTest {
    private val base = buildJsonObject {
        put("shutterSound", true)
        put("timer", 3)
        put("level", 0.5)
        put("look", "FILM")
        put("grid", buildJsonObject { put("on", false); put("lines", 2) })
    }

    @Test
    fun everyBooleanAndNumberIsChangedButNamesStay() {
        val (tweaked, n) = JsonTweak.changeEvery(base)
        assertEquals(5, n)
        assertEquals(JsonPrimitive("FILM"), tweaked["look"])
        assertEquals(JsonTweak.differences(base, tweaked).toSet(), setOf("shutterSound", "timer", "level", "grid.on", "grid.lines"))
    }

    @Test
    fun aSettingThatIsLostAfterTheRestartFailsAndIsNamed() {
        val (written, _) = JsonTweak.changeEvery(base)
        val read = JsonObject(written + ("shutterSound" to JsonPrimitive(true)))
        val j = RobustCases.judgeTrip("App settings", RoundTrip(written, read), Severity.P1)
        assertEquals(CaseStatus.FAIL, j.status)
        assertTrue(j.problems.single().contains("shutterSound"))
        assertEquals(CaseStatus.PASS, RobustCases.judgeTrip("App settings", RoundTrip(written, written), Severity.P1).status)
    }

    @Test
    fun aCameraThatNeverComesBackFailsAndCountsAsUnreachable() {
        val o = RobustCases.judgeInterrupt(Interrupt.PREVIEW, InterruptShot(backMs = null), Severity.P1)
        assertEquals(CaseStatus.FAIL, o.judgement.status)
        assertEquals(1.0, o.judgement.metrics[CameraCases.UNREACHABLE])
    }

    @Test
    fun aLostPhotoThatTheAppExplainsIsOnlyAWarning() {
        val after = PhotoShot(saved = true, timings = mapOf("shutter_to_saved" to 900L))
        val told = RobustCases.judgeInterrupt(Interrupt.PHOTO, InterruptShot(backMs = 800, keptDuring = false, duringNote = "Photo not saved", after = after), Severity.P1)
        assertEquals(CaseStatus.WARN, told.judgement.status)
        val silent = RobustCases.judgeInterrupt(Interrupt.PHOTO, InterruptShot(backMs = 800, keptDuring = false, after = after), Severity.P1)
        assertEquals(CaseStatus.FAIL, silent.judgement.status)
        val fine = RobustCases.judgeInterrupt(Interrupt.PHOTO, InterruptShot(backMs = 800, keptDuring = true, after = after), Severity.P1)
        assertEquals(CaseStatus.PASS, fine.judgement.status)
    }

    @Test
    fun storageChecksUseTheAppsOwnNotesAndMessages() = runBlocking {
        val probe = object : StorageProbe {
            override fun freeBytes(): Long = 100L * 1024 * 1024
            override fun tempBytes(): Long = 10L * 1024 * 1024
            override fun bytesPerPhoto(): Long = 5L * 1024 * 1024
            override fun recordingMessage(code: Int, saved: Boolean): String? =
                if (saved) "Recording stopped and saved: the storage is full." else "Recording not saved: the storage is full."
        }
        fun case(check: String) = FullTestPlan.cases.first { it.exec == CaseExec.ROBUST_STORAGE && it.params["check"] == check }
        assertEquals(CaseStatus.WARN, RobustCases.run(case("free"), null, null, probe).judgement.status)
        assertEquals(CaseStatus.PASS, RobustCases.run(case("notes"), null, null, probe).judgement.status)
        assertEquals(CaseStatus.PASS, RobustCases.run(case("recording"), null, null, probe).judgement.status)
        assertEquals(CaseStatus.PASS, RobustCases.run(case("temp"), null, null, probe).judgement.status)
    }

    @Test
    fun thePlanHasTheNewAreaWithUniqueIds() {
        val robust = FullTestPlan.cases.filter { it.area == TestArea.ROBUST }
        assertEquals(FullTestPlan.SETTINGS_STORES.size + 1 + Interrupt.entries.size + 4, robust.size)
        assertEquals(FullTestPlan.cases.size, FullTestPlan.cases.map { it.id }.toSet().size)
        assertTrue(robust.filter { it.exec == CaseExec.ROBUST_INTERRUPT }.all { it.needsCamera && FullTestRunner.screenFor(it) == FullTestPlan.Screen.CAMERA })
    }
}
