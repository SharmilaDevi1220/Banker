package com.sharmila.banker.ui.openui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharmila.banker.ui.theme.BankerDanger
import com.sharmila.banker.ui.theme.BankerEmerald
import com.sharmila.banker.ui.theme.BankerGold
import com.sharmila.banker.ui.theme.BankerNavy
import com.sharmila.banker.ui.theme.LocalBankerColors

/**
 * OpenUI Lang (thesysdev/openui) Jetpack Compose Renderer for Banker.
 * Parses compact OpenUI Lang declarative statements:
 *   header  = CardHeader("Title", "Subtitle")
 *   callout = Callout("info|success|warning|danger", "Title", "Body")
 *   list    = ListBlock("Heading", ["Item 1", "Item 2"])
 *   steps   = Steps("Heading", ["Step 1", "Step 2"])
 *   tags    = TagBlock(["Tag 1", "Tag 2"])
 *   root    = Card([header, callout, list, steps, tags])
 */
sealed class OpenUiNode {
    data class Card(val children: List<OpenUiNode>) : OpenUiNode()
    data class CardHeader(val title: String, val subtitle: String) : OpenUiNode()
    data class Callout(val variant: String, val title: String, val body: String) : OpenUiNode()
    data class ListBlock(val heading: String, val tone: String, val items: List<String>) : OpenUiNode()
    data class Steps(val heading: String, val items: List<String>) : OpenUiNode()
    data class TagBlock(val tags: List<String>) : OpenUiNode()
    data class TextBlock(val text: String) : OpenUiNode()
}

object OpenUiLangParser {

    fun parse(program: String): OpenUiNode {
        val symbols = linkedMapOf<String, OpenUiNode>()
        val lines = program.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

        for (line in lines) {
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val name = line.substring(0, eqIdx).trim()
            val expr = line.substring(eqIdx + 1).trim()
            parseExpression(expr, symbols)?.let { symbols[name] = it }
        }

        return symbols["root"]
            ?: if (symbols.isNotEmpty()) OpenUiNode.Card(symbols.values.toList())
            else OpenUiNode.TextBlock(program)
    }

    private fun parseExpression(expr: String, symbols: Map<String, OpenUiNode>): OpenUiNode? {
        val openIdx = expr.indexOf('(')
        val closeIdx = expr.lastIndexOf(')')
        if (openIdx <= 0 || closeIdx <= openIdx) return null
        val component = expr.substring(0, openIdx).trim()
        val argsRaw = expr.substring(openIdx + 1, closeIdx).trim()

        return when (component) {
            "Card" -> {
                val refs = extractIdentifierList(argsRaw)
                OpenUiNode.Card(refs.mapNotNull { symbols[it] })
            }
            "CardHeader" -> {
                val strings = extractQuotedStrings(argsRaw)
                OpenUiNode.CardHeader(
                    title = strings.getOrElse(0) { "" },
                    subtitle = strings.getOrElse(1) { "" }
                )
            }
            "Callout" -> {
                val strings = extractQuotedStrings(argsRaw)
                OpenUiNode.Callout(
                    variant = strings.getOrElse(0) { "info" },
                    title = strings.getOrElse(1) { "" },
                    body = strings.getOrElse(2) { "" }
                )
            }
            "ListBlock" -> {
                val strings = extractQuotedStrings(argsRaw)
                val heading = strings.getOrElse(0) { "" }
                val tone = strings.getOrElse(1) { "neutral" }
                val items = if (strings.size > 2) strings.drop(2) else emptyList()
                OpenUiNode.ListBlock(heading, tone, items)
            }
            "Steps" -> {
                val strings = extractQuotedStrings(argsRaw)
                val heading = strings.getOrElse(0) { "Action Plan" }
                val items = if (strings.size > 1) strings.drop(1) else emptyList()
                OpenUiNode.Steps(heading, items)
            }
            "TagBlock" -> {
                OpenUiNode.TagBlock(extractQuotedStrings(argsRaw))
            }
            else -> null
        }
    }

    private fun extractIdentifierList(raw: String): List<String> {
        val cleaned = raw.removePrefix("[").removeSuffix("]").trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun extractQuotedStrings(raw: String): List<String> {
        val results = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var escaped = false
        for (ch in raw) {
            if (escaped) {
                sb.append(if (ch == 'n') '\n' else ch)
                escaped = false
            } else if (ch == '\\' && inQuotes) {
                escaped = true
            } else if (ch == '"') {
                if (inQuotes) {
                    results.add(sb.toString())
                    sb.clear()
                    inQuotes = false
                } else {
                    inQuotes = true
                }
            } else if (inQuotes) {
                sb.append(ch)
            }
        }
        return results
    }
}

@Composable
fun OpenUiRenderer(
    openUiLang: String,
    modifier: Modifier = Modifier
) {
    val parsed = remember(openUiLang) { OpenUiLangParser.parse(openUiLang) }
    var showSource by remember(openUiLang) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RenderNode(parsed)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rendered via OpenUI Lang",
                fontSize = 10.sp,
                color = Color(0xFF64748B),
                fontWeight = FontWeight.Medium
            )
            TextButton(
                onClick = { showSource = !showSource },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (showSource) "Hide OpenUI Lang" else "View OpenUI Lang",
                    fontSize = 11.sp,
                    color = LocalBankerColors.current.textPrimary
                )
            }
        }
        if (showSource) {
            Surface(
                color = Color(0xFF0F172A),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = openUiLang,
                    color = Color(0xFF93C5FD),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun RenderNode(node: OpenUiNode) {
    when (node) {
        is OpenUiNode.Card -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    node.children.forEach { child -> RenderNode(child) }
                }
            }
        }
        is OpenUiNode.CardHeader -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = node.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF0F172A)
                )
                if (node.subtitle.isNotBlank()) {
                    Text(
                        text = node.subtitle,
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
        is OpenUiNode.Callout -> {
            val accent = when (node.variant) {
                "success" -> BankerEmerald
                "warning" -> BankerGold
                "danger" -> BankerDanger
                else -> BankerNavy
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (node.title.isNotBlank()) {
                        Text(
                            text = node.title,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = accent
                        )
                    }
                    Text(
                        text = node.body,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFF1E293B)
                    )
                }
            }
        }
        is OpenUiNode.ListBlock -> {
            val dotColor = when (node.tone) {
                "danger" -> BankerDanger
                "warning" -> BankerGold
                "success" -> BankerEmerald
                else -> BankerNavy
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = node.heading,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = dotColor
                )
                node.items.forEach { item ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(6.dp)
                                .background(dotColor, CircleShape)
                        )
                        Text(
                            text = item,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFF334155)
                        )
                    }
                }
            }
        }
        is OpenUiNode.Steps -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = node.heading,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = LocalBankerColors.current.textPrimary
                )
                node.items.forEachIndexed { idx, step ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(20.dp)
                                .background(BankerEmerald.copy(alpha = 0.14f), CircleShape)
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BankerEmerald
                            )
                        }
                        Text(
                            text = step,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFF1E293B),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        is OpenUiNode.TagBlock -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                node.tags.take(3).forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Text(
                            text = tag,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF334155),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        is OpenUiNode.TextBlock -> {
            Text(text = node.text, fontSize = 13.sp, color = Color(0xFF1E293B))
        }
    }
}
