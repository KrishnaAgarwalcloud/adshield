package com.Archit.adshield

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.Archit.adshield.ui.theme.AdshieldTheme

// ---------- Colours used by the whole design ----------
private val GradientTop = Color(0xFFD2EBF1)
private val GradientBottom = Color(0xFFEAF5F8)
private val Ink = Color(0xFF0B3C4F)          // dark text
private val Muted = Color(0xFF4F7A89)        // softer text (a bit darker than before for readability)
private val Primary = Color(0xFF0B6B8F)
private val StopRed = Color(0xFFE5533F)
private val OffGrey = Color(0xFF6F93A4)
private val RingColor = Color(0xFF9CCADB)
private val CardColor = Color(0xFFF8FCFD)
private val DividerColor = Color(0xFFDCEAEE)
private val IconBox = Color(0xFFD6EBF1)
private val ChipIdle = Color(0xFFE3EDF0)
private val ChipActive = Color(0xFFD6EBF1)
private val DotActive = Color(0xFF5F808F)
private val DotIdle = Color(0xFFC3D3D9)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // lets our gradient draw behind the status and navigation bars
        setContent {
            AdshieldTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current

    // These three values come straight from the service and update the screen automatically
    val running by AdShieldVpnService.runningState.collectAsState()
    val blockedTotal by AdShieldVpnService.blockedTotal.collectAsState()
    val recent by AdShieldVpnService.recentBlocked.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* we don't need to react to the answer */ }

    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpn(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Both the power button and the Start/Stop button use this same action
    val onToggle: () -> Unit = {
        if (running) {
            stopVpn(context)
        } else {
            val permissionIntent = VpnService.prepare(context)
            if (permissionIntent != null) {
                vpnLauncher.launch(permissionIntent)
            } else {
                startVpn(context)
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { 2 })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GradientTop, GradientBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                if (page == 0) {
                    HomePage(running, blockedTotal, recent, onToggle)
                } else {
                    DomainsPage(recent)
                }
            }
            PagerFooter(pagerState)
        }
    }
}

// ---------- Page 1: the home screen ----------

@Composable
private fun HomePage(
    running: Boolean,
    blockedTotal: Int,
    recent: List<String>,
    onToggle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        AppHeader()

        Spacer(Modifier.height(24.dp))
        Text(
            text = if (running) "Protection is on" else "Protection is off",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = Ink,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (running) "Blocking ads and trackers on this phone."
            else "Ads and trackers can load right now.",
            fontSize = 17.sp,
            color = Muted,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )

        Spacer(Modifier.height(20.dp))
        PowerButton(running = running, onClick = onToggle)

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth(0.7f).height(60.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) StopRed else Primary,
                contentColor = Color.White
            )
        ) {
            Text(
                text = if (running) "Stop" else "Start",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(24.dp))
        CounterCard(blockedTotal, running)

        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            RecentCard(recent.take(3), running)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AppHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Primary),
            contentAlignment = Alignment.Center
        ) {
            ShieldIcon(iconSize = 20.dp, color = Color.White, showCheck = false)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "AdShield",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
    }
}

@Composable
private fun PowerButton(running: Boolean, onClick: () -> Unit) {
    // A slow "breathing" pulse on the outer ring, only while protection is on
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (running) 1.06f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val buttonColor by animateColorAsState(
        targetValue = if (running) Primary else OffGrey,
        label = "buttonColor"
    )

    Box(
        modifier = Modifier.size(260.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(260.dp)
                .scale(pulse)
                .clip(CircleShape)
                .background(RingColor.copy(alpha = 0.35f))
        )
        Box(
            Modifier
                .size(200.dp)
                .clip(CircleShape)
                .background(RingColor.copy(alpha = 0.5f))
        )
        Box(
            modifier = Modifier
                .size(144.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(buttonColor)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (running) {
                ShieldIcon(iconSize = 60.dp, color = Color.White, showCheck = true)
            } else {
                PowerIcon(iconSize = 60.dp, color = Color.White)
            }
        }
    }
}

@Composable
private fun CounterCard(blockedTotal: Int, running: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardColor)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$blockedTotal",
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = "requests\nblocked",
            fontSize = 16.sp,
            color = Muted,
            modifier = Modifier.weight(1f)
        )
        StatusChip(text = if (running) "Live" else "Paused", active = running)
    }
}

@Composable
private fun StatusChip(text: String, active: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) ChipActive else ChipIdle)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Primary else Muted
        )
    }
}

@Composable
private fun RecentCard(domains: List<String>, running: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardColor)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent activity",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
            if (running) {
                Text(text = "Live", fontSize = 15.sp, color = Muted)
            }
        }
        Spacer(Modifier.height(8.dp))
        domains.forEachIndexed { index, domain ->
            if (index > 0) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(DividerColor))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(IconBox),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(Primary))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = domain,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = "Blocked", fontSize = 14.sp, color = Muted)
                }
            }
        }
    }
}

// ---------- Page 2: all blocked domains ----------

@Composable
private fun DomainsPage(recent: List<String>) {
    // rememberSaveable keeps the search text and sort choice when you swipe away and back
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("Latest") }

    val shown = remember(recent, query, sort) {
        val filtered = recent.filter { it.contains(query.trim(), ignoreCase = true) }
        if (sort == "A–Z") filtered.sorted() else filtered
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        AppHeader()

        Spacer(Modifier.height(24.dp))
        Text(
            text = "All blocked domains",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Text(
            text = "${recent.size} domains this session",
            fontSize = 17.sp,
            color = Muted,
            modifier = Modifier.padding(top = 6.dp)
        )

        Spacer(Modifier.height(20.dp))
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search domains") },
            leadingIcon = { SearchIcon() },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = CardColor,
                unfocusedContainerColor = CardColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
                unfocusedLeadingIconColor = Muted,
                focusedLeadingIconColor = Primary,
                unfocusedPlaceholderColor = Muted,
                focusedPlaceholderColor = Muted
            )
        )

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SortChip("Latest", selected = sort == "Latest") { sort = "Latest" }
            SortChip("A–Z", selected = sort == "A–Z") { sort = "A–Z" }
        }

        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(CardColor)
        ) {
            if (shown.isEmpty()) {
                Text(
                    text = if (recent.isEmpty()) "Nothing blocked yet" else "No matching domains",
                    color = Muted,
                    fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    items(shown) { domain ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Primary))
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = domain,
                                fontSize = 17.sp,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Primary else CardColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Muted
        )
    }
}

// ---------- Footer with page dots ----------

@Composable
private fun PagerFooter(pagerState: PagerState) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp, top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row {
            repeat(2) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(10.dp)
                        .width(if (selected) 40.dp else 10.dp)
                        .clip(CircleShape)
                        .background(if (selected) DotActive else DotIdle)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (pagerState.currentPage == 0) "Swipe left to see all domains"
            else "Swipe right to go back",
            fontSize = 15.sp,
            color = Muted
        )
    }
}

// ---------- Icons drawn by hand (so no extra libraries are needed) ----------

@Composable
private fun SearchIcon() {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val stroke = w * 0.1f
        drawCircle(
            color = Muted,
            radius = w * 0.32f,
            center = Offset(w * 0.42f, w * 0.42f),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = Muted,
            start = Offset(w * 0.66f, w * 0.66f),
            end = Offset(w * 0.9f, w * 0.9f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun PowerIcon(iconSize: Dp, color: Color) {
    Canvas(Modifier.size(iconSize)) {
        val stroke = size.width * 0.1f
        // The circle with a gap at the top
        drawArc(
            color = color,
            startAngle = -50f,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - 2 * stroke, size.height - 2 * stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // The vertical line in the middle
        drawLine(
            color = color,
            start = Offset(size.width / 2, stroke),
            end = Offset(size.width / 2, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun ShieldIcon(iconSize: Dp, color: Color, showCheck: Boolean) {
    Canvas(Modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.04f)
            lineTo(w * 0.9f, h * 0.2f)
            lineTo(w * 0.9f, h * 0.5f)
            cubicTo(w * 0.9f, h * 0.75f, w * 0.7f, h * 0.9f, w * 0.5f, h * 0.97f)
            cubicTo(w * 0.3f, h * 0.9f, w * 0.1f, h * 0.75f, w * 0.1f, h * 0.5f)
            lineTo(w * 0.1f, h * 0.2f)
            close()
        }
        drawPath(
            path = shield,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        if (showCheck) {
            val check = Path().apply {
                moveTo(w * 0.34f, h * 0.5f)
                lineTo(w * 0.46f, h * 0.62f)
                lineTo(w * 0.68f, h * 0.38f)
            }
            drawPath(
                path = check,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

// ---------- Starting and stopping the VPN service (unchanged) ----------

private fun startVpn(context: Context) {
    ContextCompat.startForegroundService(
        context, Intent(context, AdShieldVpnService::class.java)
    )
}

private fun stopVpn(context: Context) {
    val intent = Intent(context, AdShieldVpnService::class.java)
        .setAction(AdShieldVpnService.ACTION_STOP)
    context.startService(intent)
}