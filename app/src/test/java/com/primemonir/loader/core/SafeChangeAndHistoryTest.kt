package com.primemonir.loader.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafeChangeAndHistoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newHistory(name: String): SystemStateHistory {
        val f = tempFolder.newFile(name)
        f.delete()
        return SystemStateHistory(f)
    }

    @Test
    fun rejectsChangeWhenSnapshotFailsOrOriginalStateUnknown() = runTest {
        val history = newHistory("snap_fail.json")
        var applyCalled = false
        val mgr = SafeChangeManager(history) { cmd ->
            when {
                cmd == "read_fail" -> ShellExecResult(1, emptyList(), listOf("EACCES"), 1L)
                cmd == "read_unknown" -> ShellExecResult(0, listOf("Unknown"), emptyList(), 1L)
                cmd.startsWith("write") -> { applyCalled = true; ShellExecResult(0, listOf("30"), emptyList(), 1L) }
                else -> ShellExecResult(0, emptyList(), emptyList(), 1L)
            }
        }

        val (ok1, rec1) = mgr.applyWithRollback("vm_swappiness", "vm.swappiness", "read_fail", "write:30", { "write:$it" }, "read_fail", "30")
        assertFalse(ok1); assertFalse(applyCalled); assertEquals(ChangeStatus.REJECTED_SNAPSHOT_FAILED, rec1.status)

        val (ok2, rec2) = mgr.applyWithRollback("vm_swappiness", "vm.swappiness", "read_unknown", "write:30", { "write:$it" }, "read_unknown", "30")
        assertFalse(ok2); assertFalse(applyCalled); assertEquals(ChangeStatus.REJECTED_SNAPSHOT_FAILED, rec2.status)
    }

    @Test
    fun failsOperationAndCompensatesWhenApplyVerificationFails() = runTest {
        val history = newHistory("verify_fail.json")
        var liveVal = "60"
        val mgr = SafeChangeManager(history) { cmd ->
            when (cmd) {
                "read" -> ShellExecResult(0, listOf(liveVal), emptyList(), 1L)
                "write:30" -> { liveVal = "45"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                "write:60" -> { liveVal = "60"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                else -> ShellExecResult(1, emptyList(), emptyList(), 1L)
            }
        }
        val (ok, rec) = mgr.applyWithRollback("vm_swappiness", "vm.swappiness", "read", "write:30", { "write:$it" }, "read", "30")
        assertFalse(ok)
        assertEquals(ChangeStatus.APPLY_UNVERIFIED, rec.status)
        assertEquals("60", liveVal)
        assertEquals(ChangeStatus.ROLLBACK_VERIFIED, history.loadAll().last().status)
    }

    @Test
    fun failsRollbackWhenPostRollbackVerificationFailsAndSupportsIdempotentRetry() = runTest {
        val history = newHistory("rb_fail.json")
        var liveVal = "60"
        var blockRestore = true
        val mgr = SafeChangeManager(history) { cmd ->
            when (cmd) {
                "read" -> ShellExecResult(0, listOf(liveVal), emptyList(), 1L)
                "write:30" -> { liveVal = "30"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                "write:60" -> { if (!blockRestore) liveVal = "60"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                else -> ShellExecResult(1, emptyList(), emptyList(), 1L)
            }
        }
        assertTrue(mgr.applyWithRollback("vm_swappiness", "vm.swappiness", "read", "write:30", { "write:$it" }, "read", "30").first)
        assertFalse(mgr.rollbackByKey("vm_swappiness").first)
        assertEquals(ChangeStatus.ROLLBACK_FAILED, history.loadAll().last().status)

        blockRestore = false
        assertTrue(mgr.rollbackByKey("vm_swappiness").first)
        assertNull(history.latestActiveByKey("vm_swappiness"))
        val (rbIdem, idemMsg) = mgr.rollbackByKey("vm_swappiness")
        assertTrue(rbIdem)
        assertTrue(idemMsg.contains("Already restored", ignoreCase = true))
    }

    @Test
    fun recordsPartialFailureWhenBatchRollbackPartiallyFails() = runTest {
        val history = newHistory("partial.json")
        var sw = "60"; var ra = "128"
        val mgr = SafeChangeManager(history) { cmd ->
            when (cmd) {
                "read_sw" -> ShellExecResult(0, listOf(sw), emptyList(), 1L)
                "write_sw:30" -> { sw = "30"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                "write_sw:60" -> { sw = "60"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                "read_ra" -> ShellExecResult(0, listOf(ra), emptyList(), 1L)
                "write_ra:512" -> { ra = "512"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                "write_ra:128" -> ShellExecResult(0, emptyList(), emptyList(), 1L)
                else -> ShellExecResult(1, emptyList(), emptyList(), 1L)
            }
        }
        assertTrue(mgr.applyWithRollback("sw", "swappiness", "read_sw", "write_sw:30", { "write_sw:$it" }, "read_sw", "30").first)
        assertTrue(mgr.applyWithRollback("ra", "read_ahead", "read_ra", "write_ra:512", { "write_ra:$it" }, "read_ra", "512").first)
        val (restored, failed) = mgr.rollbackAllActive()
        assertEquals(1, restored); assertEquals(1, failed)
        assertEquals(ChangeStatus.PARTIAL_FAILURE, history.loadAll().last().status)
    }

    @Test
    fun recordsInterruptedStatusOnCancellationException() = runTest {
        val history = newHistory("interrupted.json")
        val mgr = SafeChangeManager(history) { cmd ->
            when (cmd) {
                "read" -> ShellExecResult(0, listOf("60"), emptyList(), 1L)
                "write:30" -> throw CancellationException("Interrupted")
                else -> ShellExecResult(0, emptyList(), emptyList(), 1L)
            }
        }
        var caught = false
        try { mgr.applyWithRollback("vm_swappiness", "vm.swappiness", "read", "write:30", { "write:$it" }, "read", "30") }
        catch (_: CancellationException) { caught = true }
        assertTrue(caught)
        val rec = history.loadAll().last()
        assertEquals(ChangeStatus.INTERRUPTED, rec.status)
        assertEquals("60", rec.previousValue)
        assertEquals("write:60", rec.restoreCommand)
    }

    @Test
    fun recordsInterruptedStatusWhenRollbackIsCancelled() = runTest {
        val history = newHistory("rb_interrupted.json")
        var live = "60"
        val mgr = SafeChangeManager(history) { cmd ->
            when (cmd) {
                "read" -> ShellExecResult(0, listOf(live), emptyList(), 1L)
                "write:30" -> { live = "30"; ShellExecResult(0, emptyList(), emptyList(), 1L) }
                "write:60" -> throw CancellationException("Rollback interrupted")
                else -> ShellExecResult(1, emptyList(), emptyList(), 1L)
            }
        }
        assertTrue(mgr.applyWithRollback("vm_swappiness", "vm.swappiness", "read", "write:30", { "write:$it" }, "read", "30").first)
        var caught = false
        try { mgr.rollbackByKey("vm_swappiness") } catch (_: CancellationException) { caught = true }
        assertTrue(caught)
        assertEquals(ChangeStatus.INTERRUPTED, history.loadAll().last().status)
    }
}
