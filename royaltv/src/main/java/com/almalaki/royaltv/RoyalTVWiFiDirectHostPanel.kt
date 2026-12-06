package com.almalaki.royaltv

import android.Manifest
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pDevice
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

@Composable
fun RoyalTVWiFiDirectHostPanel(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val controlFontSize = when { screenWidth >= 900 -> 18.sp; screenWidth >= 600 -> 16.sp; else -> 13.sp }

    var status by remember {
        mutableStateOf(
            "جهّز اتصال Wi-Fi Direct لربط شاشة تابعة."
        )
    }

    var address by remember {
        mutableStateOf("")
    }

    val manager = remember(context) {
        RoyalTVWiFiDirectManager(context)
    }

    val listener = remember(manager) {
        object : RoyalTVWiFiDirectManager.Listener {

            override fun onConnectionInfoAvailable(
                info: WifiP2pInfo
            ) {
                if (!info.groupFormed) {
                    address = ""
                    status =
                        "لم يكتمل الاتصال بعد. انتظر أو أعد المحاولة."
                    return
                }

                if (info.isGroupOwner) {
                    val host = info.groupOwnerAddress
                        ?.hostAddress
                        .orEmpty()

                    if (host.isNotBlank()) {
                        address = host
                        status =
                            "شاشة ROYAL TV الأساسية جاهزة لاستقبال الشاشة التابعة."
                    } else {
                        address = ""
                        status =
                            "الشاشة مالكة المجموعة، لكن عنوانها لم يظهر بعد."
                    }
                } else {
                    // لا تعرض عنوان مالك المجموعة على أنه عنوان الشاشة.
                    address = ""
                    status =
                        "تنبيه: الشاشة ليست مالكة مجموعة الاتصال. " +
                        "أوقف الاتصال وأعد تهيئة Wi-Fi Direct " +
                        "على شاشة ROYAL TV ثم أعد المحاولة."
                }
            }

            override fun onOperationResult(
                operation: String,
                success: Boolean,
                reason: String
            ) {
                if (!success) {
                    status =
                        "عملية $operation لم تنجح: $reason"
                } else if (operation == "createGroup") {
                    status =
                        "قُبل طلب إنشاء المجموعة؛ جارٍ انتظار جاهزيتها."
                    manager.requestConnectionInfo()
                }
            }

            override fun onWifiDirectStateChanged(
                enabled: Boolean
            ) {
                if (!enabled) {
                    address = ""
                    status =
                        "فعّل Wi-Fi من إعدادات جهاز الشاشة أولًا."
                }
            }
        }
    }

    fun startHost() {
        address = ""

        if (!manager.initialize(listener)) {
            status =
                "تعذّرت تهيئة Wi-Fi Direct. تحقق من الصلاحيات."
            return
        }

        status = "جارٍ إنشاء اتصال مباشر..."

        if (!manager.createGroup()) {
            status =
                "تعذّر طلب إنشاء المجموعة. تحقق من Wi-Fi Direct."
        }
    }

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startHost()
            } else {
                status =
                    "يجب السماح بصلاحية الأجهزة القريبة أو الموقع حسب إصدار Android."
            }
        }

    DisposableEffect(manager) {
        onDispose {
            manager.release()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    permission
                ) == PackageManager.PERMISSION_GRANTED

                if (granted) {
                    startHost()
                } else {
                    permissionLauncher.launch(permission)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFB99A52))
        ) {
            Text(
                text = "إنشاء مجموعة Wi-Fi Direct للشاشات التابعة",
                fontSize = controlFontSize,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = status,
            color = Color(0xFFDCE5EE),
            fontSize = 13.sp
        )

        if (address.isNotBlank()) {
            Text(
                text = "عنوان مجموعة الاستقبال: $address",
                color = Color(0xFFB99A52),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = "منفذ اقتران الشاشات: 39875 • استقبال الفيديو: 39872",
            color = Color(0xFFDCE5EE),
            fontSize = 12.sp
        )
    }
}


@Composable
internal fun RoyalTVPeerWiFiDirectClientPanel(
    onConnected: (host: String, deviceName: String) -> Unit
) {
    val context = LocalContext.current
    val latestOnConnected by rememberUpdatedState(onConnected)
    var status by remember { mutableStateOf("ابحث عن الشاشة الأساسية عبر Wi-Fi Direct.") }
    var devices by remember { mutableStateOf<List<WifiP2pDevice>>(emptyList()) }
    var selectedDeviceName by remember { mutableStateOf("") }
    var connectedHost by remember { mutableStateOf("") }
    val manager = remember(context) { RoyalTVWiFiDirectManager(context) }

    val listener = remember(manager) {
        object : RoyalTVWiFiDirectManager.Listener {
            override fun onPeersAvailable(peers: Collection<WifiP2pDevice>) {
                devices = peers.toList()
                status = if (devices.isEmpty()) {
                    "لم يتم العثور على شاشة. تأكد أن الشاشة الأساسية أنشأت مجموعة Wi-Fi Direct."
                } else {
                    "اختر شاشة ROYAL TV الأساسية من القائمة."
                }
            }

            override fun onConnectionInfoAvailable(info: WifiP2pInfo) {
                if (!info.groupFormed) {
                    status = "لم يكتمل اتصال Wi-Fi Direct بعد."
                    return
                }
                if (info.isGroupOwner) {
                    status = "هذا الجهاز أصبح مالك المجموعة. يجب أن تكون الشاشة الأساسية هي مالكة المجموعة."
                    return
                }
                val host = info.groupOwnerAddress?.hostAddress.orEmpty()
                if (host.isBlank()) {
                    status = "اتصلت المجموعة لكن عنوان الشاشة الأساسية غير متاح."
                    return
                }
                if (host != connectedHost) {
                    connectedHost = host
                    status = "تم الاتصال المباشر. جارٍ بدء اقتران ROYAL TV الآمن..."
                    latestOnConnected(host, selectedDeviceName.ifBlank { "الشاشة الأساسية عبر Wi-Fi Direct" })
                }
            }

            override fun onOperationResult(operation: String, success: Boolean, reason: String) {
                if (!success) {
                    status = "تعذرت عملية $operation: $reason"
                } else if (operation == "connect") {
                    status = "قُبل طلب الاتصال. جارٍ التحقق من المجموعة..."
                    manager.requestConnectionInfo()
                }
            }

            override fun onWifiDirectStateChanged(enabled: Boolean) {
                if (!enabled) status = "فعّل Wi-Fi من إعدادات الجهاز أولاً."
            }
        }
    }

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }

    fun discover() {
        if (!manager.initialize(listener)) {
            status = "تعذرت تهيئة Wi-Fi Direct. تحقق من الصلاحيات."
            return
        }
        status = "جارٍ البحث عن الشاشات القريبة..."
        manager.discoverPeers()
        manager.requestPeers()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) discover()
        else status = "يجب السماح بصلاحية الأجهزة القريبة أو الموقع لاستخدام Wi-Fi Direct."
    }

    DisposableEffect(manager) {
        onDispose { manager.release() }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Button(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) discover() else permissionLauncher.launch(permission)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("البحث عن الشاشة الأساسية عبر Wi-Fi Direct")
        }
        devices.forEach { device ->
            TextButton(
                onClick = {
                    selectedDeviceName = device.deviceName
                    connectedHost = ""
                    status = "جارٍ الاتصال بـ ${device.deviceName}..."
                    if (!manager.connect(device)) {
                        status = "تعذر بدء الاتصال بهذا الجهاز."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    device.deviceName.ifBlank { "جهاز Wi-Fi Direct" } +
                        "  •  " + device.deviceAddress.takeLast(5),
                    color = Color(0xFFE6D8B7),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(status, color = Color(0xFF40D5C1), fontSize = 12.sp)
    }
}
