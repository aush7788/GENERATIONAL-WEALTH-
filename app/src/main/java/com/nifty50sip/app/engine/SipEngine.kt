package com.nifty50sip.app.engine

import com.nifty50sip.app.model.NiftyStock
import com.nifty50sip.app.model.SimulationMode
import com.nifty50sip.app.model.SipConfig
import com.nifty50sip.app.model.SipSimulationResult
import com.nifty50sip.app.model.StockBreakdown
import com.nifty50sip.app.model.YearlyRow
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

object SipEngine {

    fun simulate(
        selectedStocks: List<NiftyStock>,
        config: SipConfig
    ): SipSimulationResult {
        val activeStocks = if (selectedStocks.isEmpty()) return emptyResult(config.wholeSharesMode) else selectedStocks
        val totalMonths = config.years * 12
        val monthlyGrowthRate = (1.0 + config.annualGrowthPct / 100.0).pow(1.0 / 12.0) - 1.0
        val monthlyDivRate = (config.dividendYieldPct / 100.0) / 12.0
        val count = activeStocks.size.toDouble()

        val shares = DoubleArray(activeStocks.size) { 0.0 }
        val cashPool = DoubleArray(activeStocks.size) { 0.0 }
        val divEarned = DoubleArray(activeStocks.size) { 0.0 }
        val investedPerStock = DoubleArray(activeStocks.size) { 0.0 }

        val startPrices = DoubleArray(activeStocks.size) { i ->
            val current = activeStocks[i].priceDec2026
            if (config.mode == SimulationMode.BACKTEST) {
                current / (1.0 + monthlyGrowthRate).pow(totalMonths.toDouble())
            } else {
                current
            }
        }

        val cashFlows = mutableListOf<Pair<Double, Double>>()
        val yearlyRows = mutableListOf<YearlyRow>()
        var totalInvested = 0.0
        var totalDividendPayoutCash = 0.0

        for (m in 0 until totalMonths) {
            val yearIdx = m / 12
            val currentMonthlyBudget = config.monthlyAmount * (1.0 + config.stepUpPct / 100.0).pow(yearIdx.toDouble())
            val perStockBudget = currentMonthlyBudget / count

            totalInvested += currentMonthlyBudget
            cashFlows.add(Pair(m.toDouble(), -currentMonthlyBudget))

            for (i in activeStocks.indices) {
                val priceAtMonth = startPrices[i] * (1.0 + monthlyGrowthRate).pow(m.toDouble())

                if (shares[i] > 0.0 && monthlyDivRate > 0.0) {
                    val dividend = shares[i] * priceAtMonth * monthlyDivRate
                    divEarned[i] += dividend
                    if (config.reinvestDividend) {
                        cashPool[i] += dividend
                    } else {
                        totalDividendPayoutCash += dividend
                    }
                }

                investedPerStock[i] += perStockBudget
                val available = cashPool[i] + perStockBudget

                if (config.wholeSharesMode) {
                    val qty = floor(available / priceAtMonth)
                    shares[i] += qty
                    cashPool[i] = available - qty * priceAtMonth
                } else {
                    val qty = available / priceAtMonth
                    shares[i] += qty
                    cashPool[i] = 0.0
                }
            }

            if ((m + 1) % 12 == 0) {
                var endEquity = 0.0
                var endCash = 0.0
                var endShares = 0.0
                var cumDiv = 0.0
                for (i in activeStocks.indices) {
                    val endPrice = startPrices[i] * (1.0 + monthlyGrowthRate).pow((m + 1).toDouble())
                    endEquity += shares[i] * endPrice
                    endCash += cashPool[i]
                    endShares += shares[i]
                    cumDiv += divEarned[i]
                }
                val combined = endEquity + endCash + if (config.reinvestDividend) 0.0 else totalDividendPayoutCash
                yearlyRows.add(
                    YearlyRow(
                        year = yearIdx + 1,
                        investedCumulative = totalInvested,
                        portfolioValue = combined,
                        priceGain = (endEquity + endCash) - totalInvested - if (config.reinvestDividend) cumDiv else 0.0,
                        dividendCumulative = cumDiv,
                        totalSharesHeld = endShares,
                        cashBalance = endCash
                    )
                )
            }
        }

        var finalEquity = 0.0
        var finalCash = 0.0
        var totalDivAll = 0.0
        var totalSharesAll = 0.0
        val breakdowns = mutableListOf<StockBreakdown>()

        for (i in activeStocks.indices) {
            val endPrice = startPrices[i] * (1.0 + monthlyGrowthRate).pow(totalMonths.toDouble())
            val stockVal = shares[i] * endPrice
            finalEquity += stockVal
            finalCash += cashPool[i]
            totalDivAll += divEarned[i]
            totalSharesAll += shares[i]
            breakdowns.add(
                StockBreakdown(
                    symbol = activeStocks[i].symbol,
                    allocatedMonthly = config.monthlyAmount / count,
                    sharesHeld = shares[i],
                    invested = investedPerStock[i],
                    endValue = stockVal + cashPool[i],
                    dividendEarned = divEarned[i],
                    leftoverCash = cashPool[i]
                )
            )
        }

        val combinedValue = finalEquity + finalCash + if (config.reinvestDividend) 0.0 else totalDividendPayoutCash
        val combinedProfit = combinedValue - totalInvested
        val priceOnlyGain = combinedProfit - totalDivAll
        val absReturnPct = if (totalInvested > 0.0) (combinedProfit / totalInvested) * 100.0 else 0.0

        cashFlows.add(Pair(totalMonths.toDouble(), combinedValue))
        val xirr = solveXirr(cashFlows) * 100.0

        return SipSimulationResult(
            totalInvested = totalInvested,
            endPriceValue = finalEquity + finalCash,
            totalDividendEarned = totalDivAll,
            uninvestedCash = finalCash,
            totalCombinedValue = combinedValue,
            priceAppreciationGain = priceOnlyGain,
            combinedProfit = combinedProfit,
            absoluteReturnPct = absReturnPct,
            xirrPct = xirr,
            totalSharesCount = totalSharesAll,
            isWholeShares = config.wholeSharesMode,
            yearlyRows = yearlyRows,
            stockBreakdowns = breakdowns
        )
    }

    private fun solveXirr(flows: List<Pair<Double, Double>>): Double {
        fun npv(rate: Double): Double {
            var sum = 0.0
            for ((month, cf) in flows) {
                sum += cf / (1.0 + rate).pow(month / 12.0)
            }
            return sum
        }

        var low = -0.90
        var high = 2.00
        val fLow = npv(low)
        val fHigh = npv(high)
        if (fLow.isNaN() || fHigh.isNaN() || fLow * fHigh > 0.0) return 0.0

        repeat(80) {
            val mid = (low + high) / 2.0
            val fMid = npv(mid)
            if (abs(fMid) < 1e-6) return mid
            if (fLow * fMid > 0.0) {
                low = mid
            } else {
                high = mid
            }
        }
        return (low + high) / 2.0
    }

    private fun emptyResult(wholeShares: Boolean) = SipSimulationResult(
        0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, wholeShares, emptyList(), emptyList()
    )
}
