package com.example.domain.content

import com.example.data.local.NodeEntity
import org.json.JSONArray
import java.text.DecimalFormat

data class NodeMathSummary(
    val ownValue: Double?,
    val totalValue: Double,
    val hasAnyNumeric: Boolean,
    val unit: String,
) {
    fun formattedTotal(): String {
        val fmt = DecimalFormat("#,##0.##")
        val num = fmt.format(totalValue)
        return if (unit.isNotBlank()) "$num $unit" else num
    }
}

object NodeMathHelper {

    /**
     * Computes hierarchical numbering ("1", "1.1", "1.2", "2", ...) for non-floating tree nodes.
     */
    fun computeAutoNumbers(nodes: List<NodeEntity>): Map<Long, String> {
        if (nodes.isEmpty()) return emptyMap()
        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .filter { !it.isFloating }
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }

        val result = mutableMapOf<Long, String>()
        val roots = nodes
            .filter { !it.isFloating && (it.parentId == null || it.parentId !in nodeById) }
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })

        val visited = mutableSetOf<Long>()
        fun visitChildren(parentId: Long, prefix: String) {
            val kids = childrenByParent[parentId].orEmpty()
            kids.forEachIndexed { idx, child ->
                if (!visited.add(child.id)) return@forEachIndexed
                val number = if (prefix.isEmpty()) "${idx + 1}" else "$prefix.${idx + 1}"
                result[child.id] = number
                visitChildren(child.id, number)
            }
        }

        roots.forEach { root ->
            if (visited.add(root.id)) {
                visitChildren(root.id, "")
            }
        }
        return result
    }

    /**
     * Recursively calculates descendant SUM roll-ups for nodes carrying optional numeric values.
     */
    fun computeSumRollups(nodes: List<NodeEntity>): Map<Long, NodeMathSummary> {
        if (nodes.isEmpty()) return emptyMap()
        val childrenByParent = nodes.groupBy { it.parentId }
        val memo = mutableMapOf<Long, NodeMathSummary>()

        fun compute(node: NodeEntity, visiting: MutableSet<Long>): NodeMathSummary {
            memo[node.id]?.let { return it }
            if (!visiting.add(node.id)) {
                val own = node.numericValue
                return NodeMathSummary(own, own ?: 0.0, own != null, node.numericUnit)
            }
            var total = node.numericValue ?: 0.0
            var hasAny = node.numericValue != null
            var detectedUnit = node.numericUnit.trim()

            childrenByParent[node.id].orEmpty().forEach { child ->
                val sub = compute(child, visiting)
                if (sub.hasAnyNumeric) {
                    total += sub.totalValue
                    hasAny = true
                    if (detectedUnit.isEmpty() && sub.unit.isNotEmpty()) {
                        detectedUnit = sub.unit
                    }
                }
            }
            visiting.remove(node.id)
            return NodeMathSummary(
                ownValue = node.numericValue,
                totalValue = total,
                hasAnyNumeric = hasAny,
                unit = detectedUnit,
            ).also { memo[node.id] = it }
        }

        nodes.forEach { compute(it, mutableSetOf()) }
        return memo
    }
}

object NodeGroupIdsCodec {
    fun encode(ids: Collection<Long>): String {
        val arr = JSONArray()
        ids.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    fun decode(json: String?): List<Long> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    add(arr.optLong(i))
                }
            }
        }.getOrDefault(emptyList())
    }
}
