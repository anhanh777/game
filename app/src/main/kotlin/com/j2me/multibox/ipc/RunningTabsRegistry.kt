package com.j2me.multibox.ipc

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class RunningTabInfo(
    val boxId: String,
    val name: String,
    val slot: Int,
    val jarPath: String
)

/**
 * Multi-process-safe atomic JSON registry storing currently running Box tabs
 * so any :box_N BoxActivity can render the top tab switcher bar cleanly.
 */
object RunningTabsRegistry {

    const val ACTION_RUNNING_TABS_UPDATED = "com.j2me.multibox.ACTION_RUNNING_TABS_UPDATED"
    private const val FILE_NAME = "running_tabs.json"

    fun saveTabs(filesDir: File, tabs: List<RunningTabInfo>) {
        val sorted = tabs.sortedBy { it.slot }
        val json = toJson(sorted)
        val target = File(filesDir, FILE_NAME)
        val temp = File(filesDir, "$FILE_NAME.tmp")
        runCatching {
            temp.writeText(json)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    fun loadTabs(filesDir: File): List<RunningTabInfo> {
        val target = File(filesDir, FILE_NAME)
        if (!target.exists()) return emptyList()
        return runCatching { fromJson(target.readText()) }.getOrDefault(emptyList())
    }

    fun toJson(tabs: List<RunningTabInfo>): String {
        val arr = JSONArray()
        tabs.forEach { tab ->
            arr.put(
                JSONObject().apply {
                    put("boxId", tab.boxId)
                    put("name", tab.name)
                    put("slot", tab.slot)
                    put("jarPath", tab.jarPath)
                }
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String): List<RunningTabInfo> {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        val out = ArrayList<RunningTabInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val boxId = obj.optString("boxId")
            val slot = obj.optInt("slot", 0)
            if (boxId.isNotBlank() && slot in 1..8) {
                out.add(
                    RunningTabInfo(
                        boxId = boxId,
                        name = obj.optString("name", boxId),
                        slot = slot,
                        jarPath = obj.optString("jarPath", "")
                    )
                )
            }
        }
        return out
    }
}
