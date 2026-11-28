package cn.zhangyi.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun InfoAction(title: String, details: String, modifier: Modifier = Modifier) {
    var shown by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { shown = true }, modifier = modifier) {
        Icon(Icons.Outlined.Info, contentDescription = title)
    }
    if (shown) {
        AlertDialog(
            onDismissRequest = { shown = false },
            title = { Text(title) },
            text = { Text(details, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { shown = false }) { Text("关闭") } }
        )
    }
}
