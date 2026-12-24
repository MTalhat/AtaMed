package com.talha.atamed.domain

data class DerivedClassGroups(
    val classCode: String,
    val language: String,
    val allGroups: List<String>,
    val leafGroups: List<String>,
    val requiresSubGroup: Boolean,
    val childrenByParent: Map<String, Set<String>>,
)

object GroupMatcher {
    private val SUBGROUP_CHILD_REGEX = Regex("^([A-Za-z]+)\\d+$")
    private val CLASS_ORDER = listOf("1TR", "2TR", "3TR", "1EN", "2EN", "3EN")

    fun deriveClassGroups(rawGroupsByClass: Map<String, Set<String>>): List<DerivedClassGroups> {
        val orderedKeys = buildList {
            CLASS_ORDER.forEach { if (it in rawGroupsByClass) add(it) }
            rawGroupsByClass.keys.filter { it !in CLASS_ORDER }.sorted().forEach { add(it) }
        }
        return orderedKeys.map { classCode ->
            val atomicTokens = sortedSetOf<String>()
            rawGroupsByClass[classCode].orEmpty().forEach { rawGroup ->
                rawGroup.split('-')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { atomicTokens.add(it) }
            }

            val childrenByParent = mutableMapOf<String, MutableSet<String>>()
            atomicTokens.forEach { token ->
                val match = SUBGROUP_CHILD_REGEX.matchEntire(token)
                if (match != null) {
                    childrenByParent.getOrPut(match.groupValues[1]) { mutableSetOf() }.add(token)
                }
            }

            val parentTokens = childrenByParent.filterValues { it.isNotEmpty() }.keys
            val leafGroups = atomicTokens.filter { it !in parentTokens }
            DerivedClassGroups(
                classCode = classCode,
                language = if (classCode.endsWith("EN")) "EN" else "TR",
                allGroups = atomicTokens.toList(),
                leafGroups = leafGroups,
                requiresSubGroup = parentTokens.isNotEmpty(),
                childrenByParent = childrenByParent.mapValues { it.value.toSet() },
            )
        }
    }

    fun collapseGroup(rawGroup: String, classInfo: DerivedClassGroups?): String {
        val cleaned = SlotKeyFactory.normalizeText(rawGroup)
        if (cleaned.isEmpty()) return "ALL"
        if (classInfo == null) return cleaned

        val tokens = cleaned.split('-').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return "ALL"

        val expanded = mutableSetOf<String>()
        tokens.forEach { token ->
            val children = classInfo.childrenByParent[token]
            if (children != null) {
                expanded.addAll(children)
            } else {
                expanded.add(token)
            }
        }
        val leafSet = classInfo.leafGroups.toSet()
        return if (leafSet.isNotEmpty() && expanded == leafSet) {
            "ALL"
        } else {
            tokens.toSortedSet().joinToString("-")
        }
    }

    /**
     * Sub-group leaf inheritance: selecting `D1` inherits `D`, `C-D`, `A-B-C-D`, and `ALL`/blank,
     * while strictly excluding sibling `D2`.
     */
    fun matchesGroup(
        selectedLeafGroup: String,
        rawGroup: String,
        collapsedGroup: String = "",
    ): Boolean {
        if (collapsedGroup == "ALL") return true
        val cleanedRaw = SlotKeyFactory.normalizeText(rawGroup)
        if (cleanedRaw.isEmpty() || cleanedRaw == "ALL") return true

        val leaf = SlotKeyFactory.normalizeText(selectedLeafGroup)
        if (leaf.isEmpty()) return false
        val parent = SUBGROUP_CHILD_REGEX.matchEntire(leaf)?.groupValues?.get(1)

        val tokens = cleanedRaw.split('-').map { it.trim() }.filter { it.isNotEmpty() }
        return tokens.any { token ->
            token == leaf || (parent != null && token == parent)
        }
    }
}
