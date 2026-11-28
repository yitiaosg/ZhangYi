package cn.zhangyi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.domain.Cycle
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Palette
import cn.zhangyi.domain.Preferences
import cn.zhangyi.domain.Values
import cn.zhangyi.ui.SubscriptionDetail
import cn.zhangyi.ui.ZhangYiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class SubscriptionUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun endedSubscriptionCanEditOnlyOneHistoricalOrder() {
        val today = LocalDate.of(2026, 11, 28)
        val initial = Ledger.add(
            LedgerData(), Values("测试订阅", 3000, color = Palette.colors.first()), Cycle(),
            today.minusMonths(2), fromFirst = true, enabled = true, today = today
        )
        val id = initial.subscriptions.single().id
        var data by mutableStateOf(Ledger.disable(initial, id, today))
        val prefs = Preferences(dynamicColor = false)

        compose.setContent {
            ZhangYiTheme(prefs) {
                SubscriptionDetail(
                    data = data,
                    views = Ledger.views(data),
                    id = id,
                    today = today,
                    prefs = prefs,
                    busy = false,
                    back = {},
                    editSchedule = {},
                    onBill = {},
                    onLoadMonth = {},
                    onCurrencyUsed = {},
                    onLabelColorAdded = {},
                    change = { _, done, mutation ->
                        data = mutation(data)
                        done()
                    }
                )
            }
        }

        compose.onNodeWithText("已结束").assertExists()
        compose.onNodeWithText("修改订阅").performClick()
        compose.onNodeWithText("修改备注").performClick()
        compose.onNodeWithText("备注").performTextInput("更新后的备注")
        compose.onNodeWithText("选择范围").performClick()
        compose.onNodeWithText("保存").assertIsNotEnabled()
        compose.onNodeWithText("逐笔选择").performClick()
        compose.onNode(hasText(today.toString()) and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("保存").performClick()

        compose.runOnIdle {
            val edited = Ledger.views(data).filter { it.values.note == "更新后的备注" }
            assertEquals(today.toString(), edited.single().bill.due)
        }
    }
}
