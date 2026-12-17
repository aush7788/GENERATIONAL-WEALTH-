package com.nifty50sip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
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

private fun applyLanguageTag(tag: String) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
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
                onClick = {
                    onSelect(tag)
                    applyLanguageTag(tag)
                },
                label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RootApp() {
    val scope = rememberCoroutineScope()
    val currentAppLocale = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    var langTag by remember {
        mutableStateOf(
            when {
                currentAppLocale.startsWith("hi") -> "hi"
                currentAppLocale.startsWith("en") -> "en"
                else -> "gu"
            }
        )
    }

    var checkingSession by remember { mutableStateOf(true) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var isAdmin by remember { mutableStateOf(false) }
    var blockedNotice by remember { mutableStateOf<String?>(null) }

    val blockedMsg = stringResource(R.string.err_account_blocked)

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
        return
    }

    if (!isAuthenticated) {
        AuthScreen(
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

@Composable
private fun AuthScreen(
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

    val errFill = stringResource(R.string.err_fill_fields)
    val errConsent = stringResource(R.string.err_consent)
    val errBlocked = stringResource(R.string.err_account_blocked)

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
                    Text(stringResource(R.string.app_name), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.auth_subtitle), color = Color(0xFFB7E4D3), fontSize = 13.sp)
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
                    label = { Text(stringResource(R.string.mode_login)) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isRegisterMode,
                    onClick = { isRegisterMode = true; errorMsg = null },
                    label = { Text(stringResource(R.string.mode_register)) },
                    modifier = Modifier.weight(1f)
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.auth_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text(stringResource(R.string.full_name_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(stringResource(R.string.phone_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(stringResource(R.string.email_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.password_label)) },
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
                                text = stringResource(R.string.consent_text),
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
                                text = if (isRegisterMode) stringResource(R.string.btn_register) else stringResource(R.string.btn_login),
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
                        Text(stringResource(R.string.app_name), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.subtitle_demo), color = Color(0xFFB7E4D3), fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(stringResource(R.string.logout), fontSize = 12.sp)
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
                        label = { Text(stringResource(R.string.tab_sip)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text(stringResource(R.string.tab_admin)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isAdmin && activeTab == 1) {
                AdminUsersSection()
            } else {
                SipSimulatorSection()
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AdminUsersSection() {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var users by remember { mutableStateOf<List<RegisteredUserProfile>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val csvCopiedMsg = stringResource(R.string.csv_copied)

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
            Text(stringResource(R.string.admin_title), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF0F4C3A))
            Text(stringResource(R.string.admin_subtitle), fontSize = 12.sp, color = Color(0xFF64748B))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.total_users_fmt, users.size), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(stringResource(R.string.active_users_fmt, activeCount), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF0F7B55))
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text(stringResource(R.string.search_users_label)) },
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
                    Text(stringResource(R.string.export_csv), fontSize = 12.sp)
                }
            }

            if (statusBanner != null) {
                Text(statusBanner!!, fontSize = 12.sp, color = Color(0xFF0F7B55), fontWeight = FontWeight.SemiBold)
            }

            if (loading) {
                CircularProgressIndicator(color = Color(0xFF0F4C3A), modifier = Modifier.padding(8.dp))
            } else if (filtered.isEmpty()) {
                Text(stringResource(R.string.no_users_found), fontSize = 13.sp, color = Color(0xFF64748B))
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
                                    text = if (isBlocked) stringResource(R.string.status_blocked) else stringResource(R.string.status_active),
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
                                Text(stringResource(R.string.toggle_status), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SipSimulatorSection() {
    val allStocks = Nifty50Catalog.stocks
    val selectedSymbols = remember { mutableStateListOf("TCS", "HDFCBANK", "ITC") }
    var monthlyText by remember { mutableStateOf("10000") }
    var years by remember { mutableIntStateOf(7) }
    var mode by remember { mutableStateOf(SimulationMode.BACKTEST) }
    var annualGrowthPct by remember { mutableDoubleStateOf(12.0) }
    var customYieldOverride by remember { mutableStateOf(false) }
    var manualYieldPct by remember { mutableDoubleStateOf(3.0) }
    var stepUpPct by remember { mutableDoubleStateOf(0.0) }
    var reinvestDividend by remember { mutableStateOf(true) }
    var wholeSharesMode by remember { mutableStateOf(true) }
    var showStockPicker by remember { mutableStateOf(false) }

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
        "${result.totalSharesCount.toInt()} ${stringResource(R.string.shares_suffix)}"
    } else {
        "${String.format("%.2f", result.totalSharesCount)} ${stringResource(R.string.units_suffix)}"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.data_disclaimer),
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
            val label = if (m == SimulationMode.BACKTEST) stringResource(R.string.mode_backtest) else stringResource(R.string.mode_forecast)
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
                    stringResource(R.string.est_value_past, years)
                else
                    stringResource(R.string.est_value_future, years),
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
                MiniKpi(stringResource(R.string.total_invested), formatInr(result.totalInvested))
                MiniKpi(stringResource(R.string.total_profit), formatInr(result.combinedProfit), Color(0xFF0F7B55))
                MiniKpi("XIRR", String.format("%.1f%%", result.xirrPct), Color(0xFF0F7B55))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniKpi(stringResource(R.string.price_gain), formatInr(result.priceAppreciationGain))
                MiniKpi(stringResource(R.string.dividend_pretax), formatInr(result.totalDividendEarned), Color(0xFF1D4ED8))
                MiniKpi(stringResource(R.string.total_return_pct), String.format("%.1f%%", result.absoluteReturnPct))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.holdings_fmt, sharesFormatted), fontSize = 12.sp, color = Color(0xFF4A6158))
                Text(stringResource(R.string.leftover_cash_fmt, formatInr(result.uninvestedCash)), fontSize = 12.sp, color = Color(0xFF4A6158))
            }
        }
    }

    if (result.yearlyRows.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.chart_title), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(10.dp))
                GrowthChart(rows = result.yearlyRows)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(Color(0xFF0F4C3A), stringResource(R.string.legend_total_val))
                    LegendDot(Color(0xFF94A3B8), stringResource(R.string.legend_invested))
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
            Text(stringResource(R.string.sip_settings), fontWeight = FontWeight.Bold, fontSize = 15.sp)

            OutlinedTextField(
                value = monthlyText,
                onValueChange = { if (it.all(Char::isDigit)) monthlyText = it },
                label = { Text(stringResource(R.string.monthly_sip_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 7, 10, 15).forEach { yr ->
                    FilterChip(
                        selected = years == yr,
                        onClick = { years = yr },
                        label = { Text(stringResource(R.string.years_fmt, yr)) }
                    )
                }
            }

            Text(stringResource(R.string.est_growth_fmt, String.format("%.1f%%", annualGrowthPct)), fontSize = 13.sp)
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
                    stringResource(R.string.custom_div_fmt, String.format("%.2f%%", avgRefYield)),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = customYieldOverride, onCheckedChange = { customYieldOverride = it })
            }
            if (customYieldOverride) {
                Text(stringResource(R.string.manual_div_fmt, String.format("%.1f%%", manualYieldPct)), fontSize = 13.sp)
                Slider(
                    value = manualYieldPct.toFloat(),
                    onValueChange = { manualYieldPct = it.toDouble() },
                    valueRange = 0f..10f
                )
            }

            Text(stringResource(R.string.step_up_fmt, String.format("%.0f%%", stepUpPct)), fontSize = 13.sp)
            Slider(
                value = stepUpPct.toFloat(),
                onValueChange = { stepUpPct = it.roundToInt().toDouble() },
                valueRange = 0f..20f
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.drip_toggle), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = reinvestDividend, onCheckedChange = { reinvestDividend = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.whole_shares_toggle), fontSize = 13.sp, modifier = Modifier.weight(1f))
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
                Text(stringResource(R.string.selected_stocks_fmt, selectedStocks.size), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Button(
                    onClick = { showStockPicker = !showStockPicker },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C3A))
                ) {
                    Text(if (showStockPicker) stringResource(R.string.close) else stringResource(R.string.change_stocks))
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
                allStocks.forEach { stockItem ->
                    val isSelected = selectedSymbols.contains(stockItem.symbol)
                    val noteText = if (stockItem.dps2026 == null && stockItem.trailingYieldPct == 0.0) {
                        stringResource(R.string.set_div_manually)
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
                Text(stringResource(R.string.stock_breakdown_title), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                result.stockBreakdowns.forEach { bd ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(bd.symbol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = if (wholeSharesMode) stringResource(R.string.shares_cash_fmt, bd.sharesHeld.toInt(), formatInr(bd.leftoverCash))
                                else stringResource(R.string.units_fmt, String.format("%.2f", bd.sharesHeld)),
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(bd.endValue), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F4C3A))
                            Text(stringResource(R.string.div_short_fmt, formatInr(bd.dividendEarned)), fontSize = 11.sp, color = Color(0xFF1D4ED8))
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
