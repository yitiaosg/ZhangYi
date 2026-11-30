@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package cn.zhangyi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import cn.zhangyi.domain.*
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ZhangYiApp(vm: LedgerViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    val prefs by vm.settings.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val fatal by vm.fatalError.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) { today = LocalDate.now(); vm.refresh() } }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { while (true) { delay(60_000); val now = LocalDate.now(); if (today != now) { today = now; vm.refresh() } } }
    val views = remember(data) { Ledger.views(data) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.events.collect { snackbar.showSnackbar(it) } }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val onHome = route == "home"
    // The four main pages sit in one pager, so swipes and tab changes slide with the finger.
    val pages = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    val rootIndex = pages.targetPage
    val pagesDragged by pages.interactionSource.collectIsDraggedAsState()
    fun selectRoot(index: Int) {
        if (index !in 0 until pages.pageCount || (index == pages.currentPage && !pages.isScrollInProgress)) return
        scope.launch { pages.animateScrollToPage(index) }
    }
    BackHandler(enabled = onHome && pages.currentPage != 0) { selectRoot(0) }
    val onBill: (BillView) -> Unit = { nav.navigate("bill/${it.bill.id}") }
    val onSubscription: (String) -> Unit = { nav.navigate("sub/$it") }
    val back: () -> Unit = { nav.popBackStack() }
    ZhangYiTheme(prefs) {
        // The dock refracts the pages recorded into this layer (AndroidLiquidGlass backdrop).
        val pageBackdrop = rememberLayerBackdrop()
        Scaffold(contentWindowInsets = WindowInsets(0), snackbarHost = { SnackbarHost(snackbar) }, bottomBar = {
            if (onHome && ready && fatal == null) LiquidTabBar(
                listOf("看板", "日历", "订阅", "设置"),
                listOf(Icons.Outlined.Home, Icons.Outlined.DateRange, Icons.AutoMirrored.Outlined.List, Icons.Outlined.Settings),
                rootIndex,
                pageBackdrop,
                position = { if (pagesDragged) pages.currentPage + pages.currentPageOffsetFraction else pages.targetPage.toFloat() },
                onSelect = ::selectRoot,
            )
        }) { padding ->
            // Scroll ends and action buttons leave room for the dock that overlays the screen.
            val dockClearance = padding.calculateBottomPadding()
            Box(Modifier.fillMaxSize().layerBackdrop(pageBackdrop)) {
                if (!ready || fatal != null) {
                    Scaffold(topBar = { PageBar("账易") }, contentWindowInsets = PageInsets) { inset ->
                        Column(Modifier.padding(inset)) {
                            if (fatal == null) { LinearProgressIndicator(Modifier.fillMaxWidth()); EmptyState("正在读取本地账本", "数据仅保存在设备上") }
                            else EmptyState("账本暂时无法打开", fatal ?: "", "重试", vm::refresh)
                        }
                    }
                } else NavHost(nav, startDestination = "home") {
                    composable("home") {
                        HorizontalPager(pages, Modifier.fillMaxSize(), key = { it }) { page ->
                            when (page) {
                                0 -> DashboardScreen(views, today, { nav.navigate("new") }, onBill, prefs, vm::rememberCurrency, dockClearance)
                                1 -> CalendarScreen(
                                    views, today, vm::ensureMonth, onBill,
                                    onAdd = { selected -> nav.navigate("new?date=$selected") },
                                    groupByCategory = prefs.groupByCategory,
                                    dockClearance = dockClearance,
                                )
                                2 -> SubscriptionsScreen(data, views, today, prefs, { nav.navigate("new?recurring=true") }, onSubscription, dockClearance)
                                else -> SettingsScreen(vm, prefs, data, dockClearance)
                            }
                        }
                    }
                    composable(
                        "new?recurring={recurring}&date={date}",
                        arguments = listOf(
                            navArgument("recurring") { type = NavType.BoolType; defaultValue = false },
                            navArgument("date") { type = NavType.StringType; nullable = true; defaultValue = null }
                        )
                    ) { e ->
                        SubscriptionForm(
                            data, prefs, null, today, busy, back, vm::change, vm::rememberCurrency,
                            startRecurring = e.arguments?.getBoolean("recurring") == true,
                            startDate = e.arguments?.getString("date")?.let(::date) ?: today,
                            onLabelColorAdded = vm::rememberLabelColor
                        )
                    }
                    composable("edit/{id}") { e ->
                        SubscriptionForm(data, prefs, e.arguments?.getString("id"), today, busy, back, vm::change)
                    }
                    composable("sub/{id}") { e ->
                        SubscriptionDetail(
                            data, views, e.arguments?.getString("id").orEmpty(), today, prefs, busy,
                            back, { nav.navigate("edit/$it") }, onBill, vm::ensureMonth,
                            vm::rememberCurrency, vm::rememberLabelColor, vm::change
                        )
                    }
                    composable("bill/{id}") { e ->
                        BillDetail(
                            views, e.arguments?.getString("id").orEmpty(), today, busy, back,
                            { nav.navigate("billEdit/$it") }, onSubscription, vm::ensureMonth, vm::change
                        )
                    }
                    composable("billEdit/{id}") { e ->
                        BillEditScreen(
                            data, views, e.arguments?.getString("id").orEmpty(), prefs, today, busy, back,
                            vm::ensureMonth, vm::rememberLabelColor, vm::change
                        )
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
}
