package cn.zhangyi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData

internal fun LedgerData.categoryNames(): List<String> =
    subscriptions.mapNotNull { it.category }.distinct().sorted()

@Composable
internal fun CategoryField(value: String?, names: List<String>, onChange: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("分类")
        Text(
            value ?: "未分类", Modifier.weight(1f).padding(start = 12.dp),
            textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    if (!open) return
    var input by rememberSaveable { mutableStateOf("") }
    val result = runCatching { Ledger.normalizeCategory(input) }
    val error = result.exceptionOrNull()?.message
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("选择分类") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(Modifier.heightIn(max = 180.dp)) {
                    item {
                        TextButton(onClick = { onChange(null); open = false }) { Text("未分类") }
                    }
                    items(names) { name ->
                        TextButton(onClick = { onChange(name); open = false }) { Text(name) }
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("新分类名称") },
                    supportingText = error?.let { message -> { Text(message) } },
                    isError = error != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = result.getOrNull() != null,
                onClick = { onChange(result.getOrThrow()); open = false },
            ) { Text("使用新分类") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } },
    )
}

internal fun <T> LazyListScope.categoryItems(
    entries: List<T>,
    enabled: Boolean,
    key: (T) -> String,
    category: (T) -> String?,
    content: @Composable (T) -> Unit,
) {
    if (!enabled) {
        items(entries, key = key) { content(it) }
        return
    }
    val groups = entries.groupBy(category).entries.sortedWith(
        compareBy<Map.Entry<String?, List<T>>> { it.key == null }.thenBy { it.key },
    )
    for ((name, group) in groups) {
        item {
            Text(
                name ?: "未分类",
                Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(group, key = key) { content(it) }
    }
}
