package com.instantaxtion.hunters.organizer

import com.instantaxtion.hunters.App
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class LaunchApp(val id: String, val label: String, val category: String, val launches: Int = 0) {
    val isHunters = App.forPackage(id.substringBefore('/')) != null
}

enum class Surface(val title: String) {
    BOTH("Both"), HOME("Home widget"), DRAWER("Hunters drawer")
}

data class Rules(
    val surface: Surface = Surface.BOTH,
    val frequent: Boolean = false,
    val preserve: Boolean = true,
    val newOnly: Boolean = false,
    val lockedApps: Set<String> = emptySet(),
    val lockedFolders: Set<String> = emptySet(),
    val assigned: Map<String, String> = emptyMap(),
    val names: Map<String, String> = emptyMap(),
    val groupHunters: Boolean = false
) {
    // An explicit empty assignment means keep this app as a single icon.
    fun automatic(a: LaunchApp): String {
        val category = if (groupHunters && a.isHunters) Groups.HUNTERS else a.category
        return if (category.isBlank()) "" else names[category] ?: category
    }
    fun category(a: LaunchApp) = assigned[a.id] ?: automatic(a)
    fun locked(tile: Tile) = tile.name in lockedFolders || tile.ids.any { it in lockedApps }

    fun encode() = JSONObject().put("surface", surface.name).put("frequent", frequent)
        .put("groupHunters", groupHunters).put("preserve", preserve).put("newOnly", newOnly)
        .put("apps", JSONArray(lockedApps)).put("folders", JSONArray(lockedFolders))
        .put("assigned", JSONObject(assigned)).put("names", JSONObject(names)).toString()

    companion object {
        fun decode(data: String): Rules {
            val j = JSONObject(data)
            fun map(key: String) = j.getJSONObject(key).let { obj ->
                obj.keys().asSequence().associateWith { obj.getString(it) }
            }
            return Rules(Surface.valueOf(j.getString("surface")), j.getBoolean("frequent"),
                j.getBoolean("preserve"), j.getBoolean("newOnly"),
                j.getJSONArray("apps").strings().toSet(), j.getJSONArray("folders").strings().toSet(),
                map("assigned"), map("names"), j.optBoolean("groupHunters", false))
        }
    }
}

private fun JSONArray.strings() = List(length()) { getString(it) }

// A null slot is a deliberate gap before a locked item. A null name is a single icon.
data class Tile(val name: String?, val ids: List<String>) {
    init {
        require(ids.isNotEmpty() && ids.none { it.isBlank() })
        require(if (name == null) ids.size == 1 else name.isNotBlank() && name.length <= 48)
    }
}

data class Board(val slots: List<Tile?>, val processed: Set<String> = emptySet()) {
    val ids get() = slots.filterNotNull().flatMap { it.ids }
    init {
        val all = ids
        require(all.distinct().size == all.size && all.containsAll(processed)) { "Invalid or duplicated app" }
        val folders = slots.mapNotNull { it?.name?.lowercase(Locale.ROOT) }
        require(folders.distinct().size == folders.size) { "Duplicate folder name" }
    }

    // Skip blank pages left by a distant locked tile without rewriting saved slot numbers.
    fun pages(capacity: Int) = slots.chunked(capacity).filter { row -> row.any { it != null } }
        .ifEmpty { listOf(emptyList()) }

    fun append(apps: List<LaunchApp>): Board {
        val known = ids.toHashSet()
        val extra = apps.filter { known.add(it.id) }.sortedWith(
            compareBy<LaunchApp> { it.label.lowercase(Locale.ROOT) }.thenBy { it.id })
        return if (extra.isEmpty()) this else copy(slots = slots + extra.map { Tile(null, listOf(it.id)) })
    }

    fun json(): JSONObject {
        val list = JSONArray()
        for (t in slots) list.put(if (t == null) JSONObject.NULL else
            JSONObject().put("name", t.name ?: JSONObject.NULL).put("ids", JSONArray(t.ids)))
        return JSONObject().put("slots", list).put("processed", JSONArray(processed.sorted()))
    }

    companion object {
        fun read(obj: JSONObject): Board {
            val arr = obj.getJSONArray("slots")
            return Board(List(arr.length()) { i ->
                if (arr.isNull(i)) null else arr.getJSONObject(i).let {
                    Tile(if (it.isNull("name")) null else it.getString("name"), it.getJSONArray("ids").strings())
                }
            }, obj.getJSONArray("processed").strings().toSet())
        }
    }
}

data class Layout(val home: Board = Board(emptyList()), val drawer: Board = Board(emptyList())) {
    init { require(home.ids.toSet() == drawer.ids.toSet()) { "Incomplete layout" } }
    fun append(apps: List<LaunchApp>) = Layout(home.append(apps), drawer.append(apps))
    fun board(surface: Surface) = if (surface == Surface.HOME) home else drawer
    fun encode() = JSONObject().put("format", 1).put("home", home.json()).put("drawer", drawer.json()).toString()
    companion object {
        fun decode(data: String): Layout {
            val obj = JSONObject(data)
            require(obj.getInt("format") == 1)
            return Layout(Board.read(obj.getJSONObject("home")), Board.read(obj.getJSONObject("drawer")))
        }
    }
}

data class Place(val slot: Int, val folder: String?, val order: Int)
fun Board.positions(): Map<String, Place> = buildMap {
    slots.forEachIndexed { index, tile ->
        tile?.ids?.forEachIndexed { order, id -> put(id, Place(index, tile.name, order)) }
    }
}

object Planner {
    fun arrange(base: Layout, apps: List<LaunchApp>, rules: Rules): Layout {
        val available = apps.associateBy { it.id }
        require(base.drawer.ids.containsAll(available.keys))
        fun plan(board: Board): Board {
            val fixed = MutableList<Tile?>(board.slots.size) { null }
            val existing = mutableMapOf<String, Int>()
            val groups = linkedMapOf<String, MutableList<String>>()
            val display = mutableMapOf<String, String>()
            val free = mutableListOf<Tile>()
            val processed = board.processed.toMutableSet()
            board.slots.forEachIndexed { index, tile ->
                if (tile == null) return@forEachIndexed
                val locked = rules.locked(tile) || tile.ids.any { it !in available }
                val previous = rules.newOnly && tile.ids.any { it in board.processed }
                if (locked || previous || (tile.name != null && rules.preserve)) {
                    fixed[index] = tile
                    if (tile.name != null) existing[tile.name.lowercase(Locale.ROOT)] = index
                    if (!locked) processed.addAll(tile.ids)
                    return@forEachIndexed
                }
                for (id in tile.ids) {
                    val name = rules.category(available.getValue(id)).trim()
                    if (name.isEmpty()) free.add(Tile(null, listOf(id)))
                    else {
                        val key = name.lowercase(Locale.ROOT)
                        display.putIfAbsent(key, name)
                        groups.getOrPut(key) { mutableListOf() }.add(id)
                    }
                    processed.add(id)
                }
            }
            val order = compareByDescending<String> { if (rules.frequent) available[it]?.launches ?: 0 else 0 }
                .thenBy { available.getValue(it).label.lowercase(Locale.ROOT) }.thenBy { it }
            for ((key, members) in groups) {
                val sorted = members.sortedWith(order)
                val index = existing[key]
                if (index != null) {
                    val folder = fixed[index]!!
                    if (rules.locked(folder) || folder.ids.any { it !in available }) {
                        sorted.forEach { free.add(Tile(null, listOf(it))) }
                    } else fixed[index] = folder.copy(ids = folder.ids + sorted)
                } else free.add(Tile(if (members.size > 1) display.getValue(key) else null, sorted))
            }
            val ordered = free.sortedWith(compareBy<Tile> { it.name == null }.thenByDescending {
                if (rules.frequent) it.ids.sumOf { id -> available.getValue(id).launches.toLong() } else 0L
            }.thenBy { FolderColors.order(it.name) }.thenBy {
                (it.name ?: available.getValue(it.ids.first()).label).lowercase(Locale.ROOT)
            }.thenBy { it.ids.first() })
            var cursor = 0
            for (tile in ordered) {
                while (cursor < fixed.size && fixed[cursor] != null) cursor++
                if (cursor == fixed.size) fixed.add(tile) else fixed[cursor] = tile
                cursor++
            }
            val result = Board(fixed.dropLastWhile { it == null }, processed)
            check(result.ids.toSet() == board.ids.toSet()) { "Preview did not preserve every app" }
            return result
        }
        return Layout(if (rules.surface == Surface.DRAWER) base.home else plan(base.home),
            if (rules.surface == Surface.HOME) base.drawer else plan(base.drawer))
    }
}
