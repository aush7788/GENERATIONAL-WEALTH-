package com.nifty50sip.app

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nifty50sip.app.data.FirebaseAuthRepository
import com.nifty50sip.app.data.Nifty50Catalog
import com.nifty50sip.app.engine.SipEngine
import com.nifty50sip.app.model.RegisteredUserProfile
import com.nifty50sip.app.model.SimulationMode
import com.nifty50sip.app.model.SipConfig
import com.nifty50sip.app.model.YearlyRow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val AppColors = lightColorScheme(
    primary = Color(0xFF0F4C3A),
    onPrimary = Color.White,
    secondary = Color(0xFF1E8E6E),
    background = Color(0xFFF4F7F5),
    surface = Color.White,
    onSurface = Color(0xFF13221C)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = AppColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    RootApp()
                }
            }
        }
    }
}

@Composable
private fun LocalizedContextWrapper(
    langTag: String,
    content: @Composable (android.content.Context) -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val localizedContext = remember(langTag, baseContext, baseConfig) {
        val locale = Locale(langTag)
        Locale.setDefault(locale)
        val cfg = Configuration(baseConfig).apply {
            setLocale(locale)
        }
        baseContext.createConfigurationContext(cfg)
    }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration
    ) {
        content(localizedContext)
    }
}

private fun tr(ctx: android.content.Context, resId: Int, vararg args: Any): String {
    return try {
        val raw = ctx.resources.getString(resId)
        if (args.isEmpty()) raw else String.format(Locale.getDefault(), raw, *args)
    } catch (_: Exception) {
        ""
    }
}

private fun formatInr(value: Double): String {
    val nf = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 0
    return nf.format(value.roundToInt())
}

@Composable
private fun LanguageSelectorBar(
    selectedTag: String,
    onSelect: (String) -> Unit
) {
    val langs = listOf(
        "gu" to "ગુજરાતી",
        "hi" to "हिन्दी",
        "en" to "English"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        langs.forEach { (tag, label) ->
            FilterChip(
                selected = selectedTag == tag,
                onClick = { onSelect(tag) },
                label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RootApp() {
    val scope = rememberCoroutineScope()
    var langTag by remember { mutableStateOf("gu") }

    LocalizedContextWrapper(langTag = langTag) { ctx ->
        var checkingSession by remember { mutableStateOf(true) }
        var isAuthenticated by remember { mutableStateOf(false) }
        var isAdmin by remember { mutableStateOf(false) }
        var blockedNotice by remember { mutableStateOf<String?>(null) }

        val blockedMsg = tr(ctx, R.string.err_account_blocked).ifBlank { "Account is blocked." }

        LaunchedEffect(Unit) {
            val uid = FirebaseAuthRepository.currentUid()
            if (uid == null) {
                isAuthenticated = false
                isAdmin = false
                checkingSession = false
            } else if (FirebaseAuthRepository.isAdminUid(uid)) {
                isAuthenticated = true
                isAdmin = true
                checkingSession = false
            } else {
                val profRes = FirebaseAuthRepository.getUserProfile(uid)
                val prof = profRes.getOrNull()
                if (prof != null && prof.status == "blocked") {
                    FirebaseAuthRepository.signOut()
                    isAuthenticated = false
                    isAdmin = false
                    blockedNotice = blockedMsg
                } else {
                    isAuthenticated = true
                    isAdmin = false
                }
                checkingSession = false
            }
        }

        if (checkingSession) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF0F4C3A))
            }
        } else if (!isAuthenticated) {
            AuthScreen(
                ctx = ctx,
                langTag = langTag,
                onLangChange = { langTag = it },
                externalError = blockedNotice,
                onAuthenticated = { adminFlag ->
                    blockedNotice = null
                    isAdmin = adminFlag
                    isAuthenticated = true
                }
            )
        } else {
            MainSipWorkspace(
                ctx = ctx,
                langTag = langTag,
                onLangChange = { langTag = it },
                isAdmin = isAdmin,
                onLogout = {
                    scope.launch {
                        FirebaseAuthRepository.signOut()
                        isAuthenticated = false
                        isAdmin = false
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthScreen(
    ctx: android.content.Context,
    langTag: String,
    onLangChange: (String) -> Unit,
    externalError: String?,
    onAuthenticated: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isRegisterMode by remember { mutableStateOf(true) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var consentChecked by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf(externalError) }

    LaunchedEffect(externalError) {
        if (externalError != null) errorMsg = externalError
    }

    Scaffold { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F4C3A)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr(ctx, R.string.app_name), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(tr(ctx, R.string.auth_subtitle), color = Color(0xFFB7E4D3), fontSize = 13.sp)
                }
            }

            LanguageSelectorBar(selectedTag = langTag, onSelect = onLangChange)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !isRegisterMode,
                    onClick = { isRegisterMode = false; errorMsg = null },
                    label = { Text(tr(ctx, R.string.mode_login)) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isRegisterMode,
                    onClick = { isRegisterMode = true; errorMsg = null },
                    label = { Text(tr(ctx, R.string.mode_register)) },
                    modifier = Modifier.weight(1f)
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr(ctx, R.string.auth_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text(tr(ctx, R.string.full_name_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(tr(ctx, R.string.phone_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(tr(ctx, R.string.email_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(tr(ctx, R.string.password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isRegisterMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = consentChecked,
                                onCheckedChange = { consentChecked = it }
                            )
                            Text(
                                text = tr(ctx, R.string.consent_text),
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = Color(0xFFB91C1C), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            errorMsg = null
                            val errFill = tr(ctx, R.string.err_fill_fields)
                            val errConsent = tr(ctx, R.string.err_consent)
                            val errBlocked = tr(ctx, R.string.err_account_blocked)

                            if (email.isBlank() || password.length < 6 || (isRegisterMode && (fullName.isBlank() || phone.trim().length < 6))) {
                                errorMsg = errFill
                                return@Button
                            }
                            if (isRegisterMode && !consentChecked) {
                                errorMsg = errConsent
                                return@Button
                            }
                            loading = true
                            scope.launch {
                                val res = if (isRegisterMode) {
                                    FirebaseAuthRepository.register(fullName, phone, email, password, langTag)
                                } else {
                                    FirebaseAuthRepository.login(email, password)
                                }
                                loading = false
                                if (res.isSuccess) {
                                    val prof = res.getOrNull()
                                    if (prof != null && prof.status == "blocked") {
                                        FirebaseAuthRepository.signOut()
                                        errorMsg = errBlocked
                                    } else {
                                        val adminFlag = FirebaseAuthRepository.isAdminUid(FirebaseAuthRepository.currentUid())
                                        onAuthenticated(adminFlag)
                                    }
                                } else {
                                    errorMsg = res.exceptionOrNull()?.localizedMessage ?: errFill
                                }
                            }
                        },
                        enabled = !loading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C3A)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                text = if (isRegisterMode) tr(ctx, R.string.btn_register) else tr(ctx, R.string.btn_login),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainSipWorkspace(
    ctx: android.content.Context,
    langTag: String,
    onLangChange: (String) -> Unit,
    isAdmin: Boolean,
    onLogout: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }

    Scaffold { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F4C3A)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr(ctx, R.string.app_name), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(tr(ctx, R.string.subtitle_demo), color = Color(0xFFB7E4D3), fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(tr(ctx, R.string.logout), fontSize = 12.sp)
                    }
                }
            }

            LanguageSelectorBar(selectedTag = langTag, onSelect = onLangChange)

            if (isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text(tr(ctx, R.string.tab_sip)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text(tr(ctx, R.string.tab_admin)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isAdmin && activeTab == 1) {
                AdminUsersSection(ctx = ctx)
            } else {
                SipSimulatorSection(ctx = ctx)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AdminUsersSection(ctx: android.content.Context) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var users by remember { mutableStateOf<List<RegisteredUserProfile>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val csvCopiedMsg = tr(ctx, R.string.csv_copied)

    fun reload() {
        loading = true
        scope.launch {
            val res = FirebaseAuthRepository.fetchAllUsersForAdmin()
            users = res.getOrDefault(emptyList())
            if (res.isFailure) {
                statusBanner = res.exceptionOrNull()?.localizedMessage
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    val filtered = remember(users, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) users
        else users.filter {
            it.fullName.lowercase(Locale.ROOT).contains(q) ||
                it.phone.lowercase(Locale.ROOT).contains(q) ||
                it.email.lowercase(Locale.ROOT).contains(q)
        }
    }

    val activeCount = users.count { it.status != "blocked" }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr(ctx, R.string.admin_title), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF0F4C3A))
            Text(tr(ctx, R.string.admin_subtitle), fontSize = 12.sp, color = Color(0xFF64748B))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr(ctx, R.string.total_users_fmt, users.size), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(tr(ctx, R.string.active_users_fmt, activeCount), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF0F7B55))
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text(tr(ctx, R.string.search_users_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val sb = StringBuilder("Full Name,Phone,Email,Language,Status,Registered At\n")
                        filtered.forEach { u ->
                            val dt = if (u.registeredAt > 0) fmt.format(Date(u.registeredAt)) else ""
                            sb.append("\"${u.fullName.replace("\"", "")}\",\"${u.phone}\",\"${u.email}\",${u.language},${u.status},\"$dt\"\n")
                        }
                        clipboard.setText(AnnotatedString(sb.toString()))
                        statusBanner = csvCopiedMsg
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C3A))
                ) {
                    Text(tr(ctx, R.string.export_csv), fontSize = 12.sp)
                }
            }

            if (statusBanner != null) {
                Text(statusBanner!!, fontSize = 12.sp, color = Color(0xFF0F7B55), fontWeight = FontWeight.SemiBold)
            }

            if (loading) {
                CircularProgressIndicator(color = Color(0xFF0F4C3A), modifier = Modifier.padding(8.dp))
            } else if (filtered.isEmpty()) {
                Text(tr(ctx, R.string.no_users_found), fontSize = 13.sp, color = Color(0xFF64748B))
            } else {
                filtered.forEach { u ->
                    val isBlocked = u.status == "blocked"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isBlocked) Color(0xFFFEF2F2) else Color(0xFFF8FAFC)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(u.fullName.ifBlank { "-" }, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = if (isBlocked) tr(ctx, R.string.status_blocked) else tr(ctx, R.string.status_active),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isBlocked) Color(0xFFB91C1C) else Color(0xFF0F7B55)
                                )
                            }
                            Text("📞 ${u.phone.ifBlank { "-" }}  •  🌐 ${u.language.uppercase(Locale.ROOT)}", fontSize = 12.sp, color = Color(0xFF334155))
                            Text("✉️ ${u.email}", fontSize = 12.sp, color = Color(0xFF334155))
                            if (u.registeredAt > 0) {
                                Text("🕒 ${fmt.format(Date(u.registeredAt))}", fontSize = 11.sp, color = Color(0xFF64748B))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val r = FirebaseAuthRepository.toggleUserStatus(u)
                                        if (r.isSuccess) reload()
                                    }
                                }
                            ) {
                                Text(tr(ctx, R.string.toggle_status), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SipSimulatorSection(ctx: android.content.Context) {
    val allStocks = Nifty50Catalog.stocks
    val selectedSymbols = remember { mutableStateListOf("RELIANCE", "TCS", "HDFCBANK", "ICICIBANK", "INFY") }
    var monthlyText by remember { mutableStateOf("25000") }

    var startYear by remember { mutableIntStateOf(2022) }
    var startMonth by remember { mutableIntStateOf(3) } // 0-indexed: 3 = April
    var startDay by remember { mutableIntStateOf(5) }

    var endYear by remember { mutableIntStateOf(2040) }
    var endMonth by remember { mutableIntStateOf(2) } // 2 = March
    var endDay by remember { mutableIntStateOf(31) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val totalMonthsToEnd = ((endYear - startYear) * 12 + (endMonth - startMonth)).coerceAtLeast(1)
    val years = (totalMonthsToEnd / 12.0).roundToInt().coerceAtLeast(1)

    var mode by remember { mutableStateOf(SimulationMode.FORECAST) }
    var annualGrowthPct by remember { mutableDoubleStateOf(15.0) }
    var customYieldOverride by remember { mutableStateOf(false) }
    var manualYieldPct by remember { mutableDoubleStateOf(1.5) }
    var stepUpPct by remember { mutableDoubleStateOf(0.0) }
    var reinvestDividend by remember { mutableStateOf(false) }
    var wholeSharesMode by remember { mutableStateOf(true) }
    var showStockPicker by remember { mutableStateOf(true) }
    var stockSearch by remember { mutableStateOf("") }

    val selectedStocks = allStocks.filter { selectedSymbols.contains(it.symbol) }
    val avgRefYield = if (selectedStocks.isNotEmpty()) {
        selectedStocks.map { it.trailingYieldPct }.average()
    } else 0.0
    val activeYield = if (customYieldOverride) manualYieldPct else avgRefYield
    val monthlyAmount = monthlyText.toDoubleOrNull()?.coerceAtLeast(100.0) ?: 1000.0

    val result = SipEngine.simulate(
        selectedStocks = selectedStocks,
        config = SipConfig(
            monthlyAmount = monthlyAmount,
            years = years,
            annualGrowthPct = annualGrowthPct,
            dividendYieldPct = activeYield,
            stepUpPct = stepUpPct,
            reinvestDividend = reinvestDividend,
            wholeSharesMode = wholeSharesMode,
            mode = mode
        )
    )

    val sharesFormatted = if (result.isWholeShares) {
        "${result.totalSharesCount.toInt()} ${tr(ctx, R.string.shares_suffix)}"
    } else {
        "${String.format("%.2f", result.totalSharesCount)} ${tr(ctx, R.string.units_suffix)}"
    }

    if (showStartPicker) {
        val initMillis = remember(startYear, startMonth, startDay) {
            java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(startYear, startMonth, startDay, 12, 0, 0)
            }.timeInMillis
        }
        val dpState = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        AlertDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { ms ->
                        val cal = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = ms
                        }
                        startYear = cal.get(java.util.Calendar.YEAR)
                        startMonth = cal.get(java.util.Calendar.MONTH)
                        startDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
                    }
                    showStartPicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) {
                    Text("Cancel")
                }
            },
            text = { DatePicker(state = dpState) }
        )
    }

    if (showEndPicker) {
        val initMillis = remember(endYear, endMonth, endDay) {
            java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(endYear, endMonth, endDay, 12, 0, 0)
            }.timeInMillis
        }
        val dpState = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        AlertDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { ms ->
                        val cal = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = ms
                        }
                        endYear = cal.get(java.util.Calendar.YEAR)
                        endMonth = cal.get(java.util.Calendar.MONTH)
                        endDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
                    }
                    showEndPicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) {
                    Text("Cancel")
                }
            },
            text = { DatePicker(state = dpState) }
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = tr(ctx, R.string.data_disclaimer),
            fontSize = 12.sp,
            color = Color(0xFF6B4F00),
            modifier = Modifier.padding(12.dp)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SimulationMode.entries.forEach { m ->
            val label = if (m == SimulationMode.BACKTEST) tr(ctx, R.string.mode_backtest) else tr(ctx, R.string.mode_forecast)
            FilterChip(
                selected = mode == m,
                onClick = { mode = m },
                label = { Text(label, fontSize = 12.sp) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (mode == SimulationMode.BACKTEST)
                    tr(ctx, R.string.est_value_past, years)
                else
                    tr(ctx, R.string.est_value_future, years),
                fontSize = 13.sp,
                color = Color(0xFF4A6158)
            )
            Text(
                text = formatInr(result.totalCombinedValue),
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F4C3A)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniKpi(tr(ctx, R.string.total_invested), formatInr(result.totalInvested))
                MiniKpi(tr(ctx, R.string.total_profit), formatInr(result.combinedProfit), Color(0xFF0F7B55))
                MiniKpi("XIRR", String.format("%.1f%%", result.xirrPct), Color(0xFF0F7B55))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniKpi(tr(ctx, R.string.price_gain), formatInr(result.priceAppreciationGain))
                MiniKpi(tr(ctx, R.string.dividend_pretax), formatInr(result.totalDividendEarned), Color(0xFF1D4ED8))
                MiniKpi(tr(ctx, R.string.total_return_pct), String.format("%.1f%%", result.absoluteReturnPct))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr(ctx, R.string.holdings_fmt, sharesFormatted), fontSize = 12.sp, color = Color(0xFF4A6158))
                Text(tr(ctx, R.string.leftover_cash_fmt, formatInr(result.uninvestedCash)), fontSize = 12.sp, color = Color(0xFF4A6158))
            }
        }
    }

    if (result.yearlyRows.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(ctx, R.string.chart_title), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                GrowthChart(rows = result.yearlyRows)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(Color(0xFF0F4C3A), tr(ctx, R.string.legend_total_val))
                    LegendDot(Color(0xFF94A3B8), tr(ctx, R.string.legend_invested))
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Text(
                    text = "Year-wise Investment & Return Table",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF0F4C3A)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Year", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(0.7f))
                    Text("Invested", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                    Text("Return", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                    Text("Value", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                }
                result.yearlyRows.forEach { yrRow ->
                    val yrReturn = yrRow.portfolioValue - yrRow.investedCumulative
                    val calYr = if (mode == SimulationMode.BACKTEST) startYear + yrRow.year - 1 else endYear - years + yrRow.year
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(0.7f)) {
                            Text("Y${yrRow.year}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("$calYr", fontSize = 10.sp, color = Color(0xFF64748B))
                        }
                        Text(formatInr(yrRow.investedCumulative), fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                        Text(
                            text = formatInr(yrReturn),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (yrReturn >= 0) Color(0xFF0F7B55) else Color(0xFFB91C1C),
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = formatInr(yrRow.portfolioValue),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F4C3A),
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr(ctx, R.string.sip_settings), fontWeight = FontWeight.Bold, fontSize = 15.sp)

            OutlinedTextField(
                value = monthlyText,
                onValueChange = { if (it.all(Char::isDigit)) monthlyText = it },
                label = { Text(tr(ctx, R.string.monthly_sip_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Start: %02d/%02d/%d".format(startDay, startMonth + 1, startYear),
                        fontSize = 11.sp
                    )
                }
                OutlinedButton(
                    onClick = { showEndPicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "End: %02d/%02d/%d".format(endDay, endMonth + 1, endYear),
                        fontSize = 11.sp
                    )
                }
            }

            Text(
                text = "Period: $totalMonthsToEnd months (~$years yrs)",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF0F4C3A)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 7, 10, 15).forEach { yr ->
                    FilterChip(
                        selected = years == yr,
                        onClick = {
                            endYear = startYear + yr
                            endMonth = startMonth
                            endDay = startDay
                        },
                        label = { Text(tr(ctx, R.string.years_fmt, yr)) }
                    )
                }
            }

            Text(tr(ctx, R.string.est_growth_fmt, String.format("%.1f%%", annualGrowthPct)), fontSize = 13.sp)
            Slider(
                value = annualGrowthPct.toFloat(),
                onValueChange = { annualGrowthPct = it.toDouble() },
                valueRange = 0f..25f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(ctx, R.string.custom_div_fmt, String.format("%.2f%%", avgRefYield)),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = customYieldOverride, onCheckedChange = { customYieldOverride = it })
            }
            if (customYieldOverride) {
                Text(tr(ctx, R.string.manual_div_fmt, String.format("%.1f%%", manualYieldPct)), fontSize = 13.sp)
                Slider(
                    value = manualYieldPct.toFloat(),
                    onValueChange = { manualYieldPct = it.toDouble() },
                    valueRange = 0f..10f
                )
            }

            Text(tr(ctx, R.string.step_up_fmt, String.format("%.0f%%", stepUpPct)), fontSize = 13.sp)
            Slider(
                value = stepUpPct.toFloat(),
                onValueChange = { stepUpPct = it.roundToInt().toDouble() },
                valueRange = 0f..20f
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(tr(ctx, R.string.drip_toggle), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = reinvestDividend, onCheckedChange = { reinvestDividend = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(tr(ctx, R.string.whole_shares_toggle), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = wholeSharesMode, onCheckedChange = { wholeSharesMode = it })
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${tr(ctx, R.string.selected_stocks_fmt, selectedStocks.size)} / ${allStocks.size}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Button(
                    onClick = { showStockPicker = !showStockPicker },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C3A))
                ) {
                    Text(if (showStockPicker) tr(ctx, R.string.close) else tr(ctx, R.string.change_stocks))
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                selectedStocks.forEach { stockItem ->
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFE6F4EE), RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("${stockItem.symbol} • ₹${String.format("%.0f", stockItem.priceDec2026)}", fontSize = 12.sp, color = Color(0xFF0F4C3A))
                    }
                }
            }

            if (showStockPicker) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                OutlinedTextField(
                    value = stockSearch,
                    onValueChange = { stockSearch = it },
                    label = { Text("NSE / BSE Top 200 Search (Symbol / Sector)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val q = stockSearch.trim().lowercase(Locale.ROOT)
                val visibleStocks = if (q.isEmpty()) allStocks else allStocks.filter {
                    it.symbol.lowercase(Locale.ROOT).contains(q) ||
                        it.name.lowercase(Locale.ROOT).contains(q) ||
                        it.sector.lowercase(Locale.ROOT).contains(q)
                }
                visibleStocks.forEach { stockItem ->
                    val isSelected = selectedSymbols.contains(stockItem.symbol)
                    val noteText = if (stockItem.dps2026 == null && stockItem.trailingYieldPct == 0.0) {
                        tr(ctx, R.string.set_div_manually)
                    } else {
                        stockItem.note
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isSelected) Color(0xFF0F4C3A) else Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFFF0FAF5) else Color.White, RoundedCornerShape(10.dp))
                            .clickable {
                                if (isSelected && selectedSymbols.size > 1) {
                                    selectedSymbols.remove(stockItem.symbol)
                                } else if (!isSelected) {
                                    selectedSymbols.add(stockItem.symbol)
                                }
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${stockItem.symbol} — ${stockItem.name}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${stockItem.sector} • $noteText", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("₹${String.format("%.2f", stockItem.priceDec2026)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (stockItem.trailingYieldPct > 0.0) {
                                Text("Div: ${String.format("%.2f%%", stockItem.trailingYieldPct)}", fontSize = 11.sp, color = Color(0xFF1D4ED8))
                            }
                        }
                    }
                }
            }
        }
    }

    if (result.stockBreakdowns.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(ctx, R.string.stock_breakdown_title), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                result.stockBreakdowns.forEach { bd ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(bd.symbol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = if (wholeSharesMode) tr(ctx, R.string.shares_cash_fmt, bd.sharesHeld.toInt(), formatInr(bd.leftoverCash))
                                else tr(ctx, R.string.units_fmt, String.format("%.2f", bd.sharesHeld)),
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(bd.endValue), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F4C3A))
                            Text(tr(ctx, R.string.div_short_fmt, formatInr(bd.dividendEarned)), fontSize = 11.sp, color = Color(0xFF1D4ED8))
                        }
                    }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                }
            }
        }
    }
}

@Composable
private fun MiniKpi(label: String, value: String, color: Color = Color(0xFF13221C)) {
    Column {
        Text(label, fontSize = 11.sp, color = Color(0xFF64748B))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(10.dp).height(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text, fontSize = 11.sp, color = Color(0xFF475569))
    }
}

@Composable
private fun GrowthChart(rows: List<YearlyRow>) {
    val maxVal = rows.maxOf { maxOf(it.portfolioValue, it.investedCumulative) }.coerceAtLeast(1.0)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        val w = size.width
        val h = size.height
        val count = rows.size
        val stepX = if (count > 1) w / (count - 1) else w

        val invPath = Path()
        val valPath = Path()
        rows.forEachIndexed { idx, row ->
            val x = if (count > 1) idx * stepX else w / 2f
            val yInv = h - ((row.investedCumulative / maxVal) * h).toFloat()
            val yVal = h - ((row.portfolioValue / maxVal) * h).toFloat()
            if (idx == 0) {
                invPath.moveTo(x, yInv)
                valPath.moveTo(x, yVal)
            } else {
                invPath.lineTo(x, yInv)
                valPath.lineTo(x, yVal)
            }
            drawCircle(Color(0xFF0F4C3A), radius = 5f, center = Offset(x, yVal))
        }
        drawPath(invPath, color = Color(0xFF94A3B8), style = Stroke(width = 5f, cap = StrokeCap.Round))
        drawPath(valPath, color = Color(0xFF0F4C3A), style = Stroke(width = 7f, cap = StrokeCap.Round))
    }
}
