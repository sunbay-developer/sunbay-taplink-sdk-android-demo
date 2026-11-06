package com.sunmi.tapro.taplink.demo.ui
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.sunmi.tapro.taplink.demo.ui.theme.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal
import com.sunmi.tapro.taplink.demo.model.*
import com.sunmi.tapro.taplink.demo.ui.components.*
import com.sunmi.tapro.taplink.demo.ui.screens.list.*
import com.sunmi.tapro.taplink.demo.ui.screens.list.components.FilterType
import com.sunmi.tapro.taplink.demo.ui.screens.detail.*
import com.sunmi.tapro.taplink.demo.ui.screens.progress.*
import com.sunmi.tapro.taplink.demo.ui.screens.progress.table.*
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistoryState
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryPage

@RunWith(Parameterized::class)
class OrangeHistoryVisualTest(val label: String, val page: String, val width: Int, val height: Int, val dark: Boolean, val fontScale: Float) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig(
        screenWidth = width, screenHeight = height, density = Density.MEDIUM,
        xdpi = 160, ydpi = 160, fontScale = fontScale,
        orientation = if (width > height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        softButtons = false), theme = "android:Theme.Material.Light.NoActionBar")
    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun render() {
        val tx = Transaction("demo-request-1042", referenceOrderId="ORDER-1042", type=TransactionType.SALE,
            amount=BigDecimal("40.88"), totalAmount=BigDecimal("40.88"), currency="USD",
            status=TransactionStatus.SUCCESS, timestamp=1793926800000, connectionMode=ConnectionMode.CABLE)
        val orders = (0..7).map { i -> val t = tx.copy(transactionRequestId="demo-request-$i", referenceOrderId="ORDER-$i",
            status=if(i==1) TransactionStatus.PROCESSING else if(i==2) TransactionStatus.FAILED else TransactionStatus.SUCCESS)
            OrderGroup("ORDER-$i",listOf(t),t,t.amount,t.timestamp) }
        val selected = if(width >= 840 || page=="detail") "demo-request-0" else null
        val state = TransactionProgressState(transactionId=tx.transactionRequestId, transaction=tx.copy(status=TransactionStatus.PENDING,progressStatus="READY_TO_PAY"),
            transactionType="Sale", amount=tx.amount, status=TransactionStatus.PENDING, progressStatus="READY_TO_PAY",isLoading=false,
            orderItems=listOf(OrderItem(Product("p1","Classic Burger",BigDecimal("18.00")),2)),
            isSplitMode=page=="split", splitLines=if(page=="split") listOf(SplitLine(amountInput="20.44"),SplitLine(amountInput="20.44")) else emptyList())
        paparazzi.snapshot(label) { CompositionLocalProvider(LocalInspectionMode provides true) { TaplinkTheme(darkTheme=dark) {
            val twoPanes=useHistoryTwoPanes()
            Scaffold(topBar={ if(selected==null || twoPanes) TopAppBar(title={Text(if(page in listOf("settle","split")) "Settle" else "Orders")}, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.brandSurface, titleContentColor = MaterialTheme.colorScheme.brandEmphasis)) }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding)) {
                    if(page in listOf("settle","split")) {
                        TransactionProgressTableScreen(state,false,false,{},{},{},{},{},{},{},{},{},{_,_->},{_,_->},{},{},false,{},false)
                    } else {
                        if(selected==null || twoPanes) TransactionListControls(if(page=="active") ConnectionMode.CLOUD else null,false,null,FilterType.ALL,CloudHistoryState(CloudQueryRequest(), page=CloudQueryPage(emptyList(), if(page=="active") "next" else null)),{_,_->},{},{},{})
                        HistoryWorkspace(selected,
                            listContent={ LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                items(orders) { order -> OrderCard(order,{},order.primaryTransaction.transactionRequestId==selected) }
                            } },
                            detailContent={ Column {
                                if(!twoPanes) TopAppBar(title={Text("Order Details")},windowInsets=WindowInsets(0,0,0,0))
                                TransactionDetailContent(TransactionDetailState(transaction=orders.first().primaryTransaction,isLoading=false,availableOperations=listOf(TransactionType.REFUND,TransactionType.VOID)),{},{},{},{},{},onCloseDetail=if(twoPanes) ({}) else null)
                            } },
                        )
                    }
                }
            }
        } } }
    }
    companion object { @JvmStatic @Parameterized.Parameters(name="{0}") fun configs(): List<Array<Any>> {
        return listOf(
            arrayOf("cloud-wide","cloud",1280,720,false,1f),
            arrayOf("cloud-tablet","cloud",1024,720,false,1f),
            arrayOf("cloud-short","cloud",640,360,false,1f),
            arrayOf("cloud-phone","cloud",360,800,false,1f),
            arrayOf("cloud-large","cloud",320,640,false,1.5f),
            arrayOf("cloud-wide-large","cloud",1280,800,false,1.5f),
            arrayOf("cloud-dark","cloud",1280,720,true,1f),
            arrayOf("active-mode","active",1280,720,false,1f),
            arrayOf("standalone-detail","detail",360,800,false,1f),
        )
    } }
}
