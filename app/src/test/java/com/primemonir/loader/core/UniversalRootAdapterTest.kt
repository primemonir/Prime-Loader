package com.primemonir.loader.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalRootAdapterTest {

    @Test
    fun classifiesAllSupportedRootManagersAccurately() {
        fun env(mgr: String, granted: Boolean = true) = RootEnvironment(checked = true, isRootGranted = granted, rootManager = mgr)
        assertEquals(UniversalRootAdapter.RootBackend.KERNELSU_NEXT, UniversalRootAdapter.classifyBackend(env("KernelSU Next")))
        assertEquals(UniversalRootAdapter.RootBackend.KERNELSU, UniversalRootAdapter.classifyBackend(env("KernelSU")))
        assertEquals(UniversalRootAdapter.RootBackend.APATCH, UniversalRootAdapter.classifyBackend(env("APatch")))
        assertEquals(UniversalRootAdapter.RootBackend.MAGISK_DELTA, UniversalRootAdapter.classifyBackend(env("Magisk Delta 26.4")))
        assertEquals(UniversalRootAdapter.RootBackend.MAGISK_DELTA, UniversalRootAdapter.classifyBackend(env("Kitsune Mask")))
        assertEquals(UniversalRootAdapter.RootBackend.MAGISK, UniversalRootAdapter.classifyBackend(env("Magisk 28.0")))
        assertEquals(UniversalRootAdapter.RootBackend.GENERIC_SU, UniversalRootAdapter.classifyBackend(env("Root (uid=0)")))
        assertEquals(UniversalRootAdapter.RootBackend.NONE, UniversalRootAdapter.classifyBackend(env("Not Rooted", false)))
    }

    @Test
    fun adapterSeparationMatchesBackendCapabilities() {
        assertNotNull(UniversalRootAdapter.adapterFor(UniversalRootAdapter.RootBackend.MAGISK).moduleInstallCommand("/bin/magisk", "/tmp/a.zip"))
        assertNotNull(UniversalRootAdapter.adapterFor(UniversalRootAdapter.RootBackend.MAGISK_DELTA).moduleInstallCommand("/bin/magisk", "/tmp/a.zip"))
        assertNotNull(UniversalRootAdapter.adapterFor(UniversalRootAdapter.RootBackend.KERNELSU_NEXT).moduleInstallCommand("/data/adb/ksud", "/tmp/a.zip"))
        assertNotNull(UniversalRootAdapter.adapterFor(UniversalRootAdapter.RootBackend.APATCH).moduleInstallCommand("/data/adb/apd", "/tmp/a.zip"))
        assertNull(UniversalRootAdapter.adapterFor(UniversalRootAdapter.RootBackend.GENERIC_SU).moduleInstallCommand("/bin/su", "/tmp/a.zip"))
        assertFalse(UniversalRootAdapter.adapterFor(UniversalRootAdapter.RootBackend.GENERIC_SU).supportsAdbBootHooks())
    }

    @Test
    fun allowlistInteractivePolicyPermitsSafeDiagnosticPipelinesAndBlocksBypassAndMutatingCommands() {
        // Allowed read-only diagnostic commands & safe pipes
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("id").first)
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("uname -a").first)
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("getprop ro.build.version.release").first)
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("dmesg | grep -i paradise | tail -n 8").first)
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("ls /data/adb/modules").first)
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("pm list packages -3").first)
        assertTrue(UniversalRootAdapter.validateInteractiveCommand("wm density").first)

        // Blocked mutating, unallowlisted, chaining, redirection, subshell & credential paths
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("rm -rf /").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("dd if=/tmp/x of=/dev/block/by-name/boot").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("echo x > /dev/block/by-name/boot").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("cat /data/misc/wifi/WifiConfigStore.xml").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("sh -c 'rm -rf /'").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("eval 'id'").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("id && rm -rf /data").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("id; whoami").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("uname $(id)").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("pm uninstall com.example.app").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("wm density 320").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("mount -o rw,remount /system").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("/system/bin/rm -rf /data").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("id\nwhoami").first)
        assertFalse(UniversalRootAdapter.validateInteractiveCommand("a".repeat(600)).first)
    }

    @Test
    fun execInteractiveUserCommandRejectsBlockedCommandWithExit126BeforeSpawningSu() = runTest {
        val res = UniversalRootAdapter.execInteractiveUserCommand("sh -c 'rm -rf /'")
        assertFalse(res.succeeded)
        assertEquals(126, res.exitCode)
        assertTrue(res.stderr.any { it.contains("RootCommandPolicy", ignoreCase = true) })
    }
}
