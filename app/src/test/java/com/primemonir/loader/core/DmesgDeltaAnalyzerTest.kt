package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DmesgDeltaAnalyzerTest {

    @Test
    fun extractDeltaReturnsOnlyLinesEmittedAfterWatermark() {
        val before = listOf(
            "[  100.100000] binder: 1234:1234 ready",
            "[  101.200000] healthd: battery l=85"
        )
        val after = listOf(
            "[  100.100000] binder: 1234:1234 ready",
            "[  101.200000] healthd: battery l=85",
            "[  102.500000] paradise: disagrees about version of symbol module_layout",
            "[  102.500120] paradise: Unknown symbol module_layout (err -22)"
        )
        val delta = DmesgDeltaAnalyzer.extractDelta(before, after)
        assertEquals(2, delta.size)
        assertTrue(delta.first().contains("module_layout"))
    }

    @Test
    fun diagnosesEalreadyCorrectly() {
        val diag = DmesgDeltaAnalyzer.analyze(
            beforeLines = listOf("[   10.000000] boot ok"),
            afterLines = listOf("[   10.000000] boot ok"),
            insmodOutput = listOf("insmod: failed to load /dev/.pm_rt_abc/drv.ko: File exists"),
            exitCode = 1
        )
        assertEquals(DmesgErrorCategory.EALREADY, diag.category)
    }

    @Test
    fun diagnosesVermagicMismatchCorrectly() {
        val diag = DmesgDeltaAnalyzer.analyze(
            beforeLines = listOf("[   10.000000] init"),
            afterLines = listOf(
                "[   10.000000] init",
                "[   12.000000] paradise: version magic '6.6.127-4k' should be '6.6.102-android15'"
            ),
            insmodOutput = listOf("insmod: failed to load drv.ko: Exec format error"),
            exitCode = 1
        )
        assertEquals(DmesgErrorCategory.VERMAGIC_MISMATCH, diag.category)
        assertTrue(diag.matchedEvidence.isNotEmpty())
    }

    @Test
    fun diagnosesUnknownSymbolModversionsCorrectly() {
        val diag = DmesgDeltaAnalyzer.analyze(
            beforeLines = listOf("[   10.000000] init"),
            afterLines = listOf(
                "[   10.000000] init",
                "[   13.100000] paradise: Unknown symbol kallsyms_lookup_name (err -2)"
            ),
            insmodOutput = listOf("insmod: failed to load drv.ko: No such file or directory"),
            exitCode = 1
        )
        assertEquals(DmesgErrorCategory.UNKNOWN_SYMBOL_MODVERSIONS, diag.category)
    }

    @Test
    fun diagnoses16kPageSizeMismatchCorrectly() {
        val diag = DmesgDeltaAnalyzer.analyze(
            beforeLines = listOf("[   10.000000] init"),
            afterLines = listOf(
                "[   10.000000] init",
                "[   14.200000] module: invalid page size for 16k kernel"
            ),
            insmodOutput = emptyList(),
            exitCode = 1
        )
        assertEquals(DmesgErrorCategory.PAGE_SIZE_16K_MISMATCH, diag.category)
    }

    @Test
    fun diagnosesSelinuxAvcDeniedCorrectly() {
        val diag = DmesgDeltaAnalyzer.analyze(
            beforeLines = listOf("[   10.000000] init"),
            afterLines = listOf(
                "[   10.000000] init",
                "[   15.300000] audit: type=1400 audit(0.0:99): avc: denied { module_load } for scontext=u:r:su:s0"
            ),
            insmodOutput = listOf("insmod: Permission denied"),
            exitCode = 1
        )
        assertEquals(DmesgErrorCategory.SELINUX_AVC_DENIED, diag.category)
    }
}
