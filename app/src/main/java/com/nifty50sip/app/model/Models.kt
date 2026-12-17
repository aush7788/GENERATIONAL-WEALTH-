package com.nifty50sip.app.model

data class NiftyStock(
    val symbol: String,
    val name: String,
    val sector: String,
    val priceDec2026: Double,
    val dps2026: Double?,
    val trailingYieldPct: Double,
    val note: String = ""
)

enum class SimulationMode {
    BACKTEST,
    FORECAST
}

data class SipConfig(
    val monthlyAmount: Double,
    val years: Int,
    val annualGrowthPct: Double,
    val dividendYieldPct: Double,
    val stepUpPct: Double,
    val reinvestDividend: Boolean,
    val wholeSharesMode: Boolean,
    val mode: SimulationMode
)

data class YearlyRow(
    val year: Int,
    val investedCumulative: Double,
    val portfolioValue: Double,
    val priceGain: Double,
    val dividendCumulative: Double,
    val totalSharesHeld: Double,
    val cashBalance: Double
)

data class StockBreakdown(
    val symbol: String,
    val allocatedMonthly: Double,
    val sharesHeld: Double,
    val invested: Double,
    val endValue: Double,
    val dividendEarned: Double,
    val leftoverCash: Double
)

data class SipSimulationResult(
    val totalInvested: Double,
    val endPriceValue: Double,
    val totalDividendEarned: Double,
    val uninvestedCash: Double,
    val totalCombinedValue: Double,
    val priceAppreciationGain: Double,
    val combinedProfit: Double,
    val absoluteReturnPct: Double,
    val xirrPct: Double,
    val totalSharesCount: Double,
    val isWholeShares: Boolean,
    val yearlyRows: List<YearlyRow>,
    val stockBreakdowns: List<StockBreakdown>
)

data class RegisteredUserProfile(
    val uid: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val language: String = "gu",
    val role: String = "user",
    val status: String = "active",
    val registeredAt: Long = 0L
)
