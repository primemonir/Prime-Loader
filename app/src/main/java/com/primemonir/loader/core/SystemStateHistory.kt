package com.primemonir.loader.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Append-only persistent audit trail of every system modification, verification result,
 * interruption, and rollback attempt. Uses fsync + atomic rename and quarantines corrupt files cleanly.
 */
class SystemStateHistory(private val storeFile: File, private val maxEntries: Int = 120) {

    constructor(context: Context) : this(File(context.noBackupFilesDir, "prime_state_history.json"))

    @Synchronized
    fun record(entry: ChangeRecord) {
        val list = loadAll().toMutableList()
        list.add(entry)
        saveAll(list.takeLast(maxEntries))
    }

    @Synchronized
    fun latestActiveByKey(key: String): ChangeRecord? {
        val forKey = loadAll().filter { it.key == key }
        if (forKey.isEmpty()) return null
        val lastDecisive = forKey.lastOrNull {
            it.status == ChangeStatus.APPLIED_VERIFIED ||
                it.status == ChangeStatus.ROLLBACK_VERIFIED ||
                it.status == ChangeStatus.ROLLBACK_FAILED ||
                it.status == ChangeStatus.APPLY_UNVERIFIED
        } ?: return null
        if (lastDecisive.status == ChangeStatus.ROLLBACK_VERIFIED || lastDecisive.rolledBack) {
            return null
        }
        val lastRollbackIdx = forKey.indexOfLast { it.status == ChangeStatus.ROLLBACK_VERIFIED || it.rolledBack }
        val activeSlice = if (lastRollbackIdx >= 0) forKey.drop(lastRollbackIdx + 1) else forKey
        val baseline = activeSlice.firstOrNull {
            it.previousValue.isNotBlank() &&
                !it.previousValue.equals("unknown", ignoreCase = true) &&
                (it.status == ChangeStatus.APPLIED_VERIFIED || it.status == ChangeStatus.APPLY_UNVERIFIED)
        } ?: return null

        return lastDecisive.copy(
            previousValue = baseline.previousValue,
            restoreCommand = baseline.restoreCommand.ifBlank { lastDecisive.restoreCommand },
            verifyCommand = baseline.verifyCommand.ifBlank { lastDecisive.verifyCommand },
            rolledBack = false
        )
    }

    @Synchronized
    fun activeKeys(): List<String> = loadAll()
        .map { it.key }
        .distinct()
        .filter { latestActiveByKey(it) != null }

    @Synchronized
    fun loadAll(): List<ChangeRecord> {
        if (!storeFile.exists()) return emptyList()
        return try {
            val raw = storeFile.readText(Charsets.UTF_8).trim()
            if (raw.isEmpty()) return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val statusStr = o.optString("status", ChangeStatus.APPLIED_VERIFIED.name)
                    val status = runCatching { ChangeStatus.valueOf(statusStr) }.getOrDefault(ChangeStatus.APPLIED_VERIFIED)
                    add(
                        ChangeRecord(
                            id = o.optString("id"),
                            timestampMs = o.optLong("timestampMs"),
                            key = o.optString("key"),
                            target = o.optString("target"),
                            previousValue = o.optString("previousValue"),
                            appliedValue = o.optString("appliedValue"),
                            restoreCommand = o.optString("restoreCommand"),
                            verifyCommand = o.optString("verifyCommand"),
                            status = status,
                            detail = o.optString("detail"),
                            verified = o.optBoolean("verified"),
                            rolledBack = o.optBoolean("rolledBack")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Quarantine corrupted JSON file so future writes succeed cleanly without data-loop crashes
            runCatching {
                val quarantine = File(storeFile.parentFile, "${storeFile.name}.corrupt.${System.currentTimeMillis()}.bak")
                storeFile.renameTo(quarantine)
            }
            emptyList()
        }
    }

    @Synchronized
    fun clear() {
        runCatching { if (storeFile.exists()) storeFile.delete() }
    }

    private fun saveAll(entries: List<ChangeRecord>) {
        runCatching {
            storeFile.parentFile?.mkdirs()
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("timestampMs", e.timestampMs)
                        put("key", e.key)
                        put("target", e.target)
                        put("previousValue", e.previousValue)
                        put("appliedValue", e.appliedValue)
                        put("restoreCommand", e.restoreCommand)
                        put("verifyCommand", e.verifyCommand)
                        put("status", e.status.name)
                        put("detail", e.detail)
                        put("verified", e.verified)
                        put("rolledBack", e.rolledBack)
                    }
                )
            }
            val tmp = File(storeFile.parentFile, "${storeFile.name}.tmp")
            FileOutputStream(tmp).use { fos ->
                fos.write(arr.toString().toByteArray(Charsets.UTF_8))
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (!tmp.renameTo(storeFile)) {
                tmp.copyTo(storeFile, overwrite = true)
                tmp.delete()
            }
        }
    }
}
