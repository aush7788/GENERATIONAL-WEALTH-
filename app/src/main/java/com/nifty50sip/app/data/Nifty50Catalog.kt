package com.nifty50sip.app.data

import com.nifty50sip.app.model.NiftyStock

object Nifty50Catalog {
    val stocks: List<NiftyStock> = listOf(
        NiftyStock("TCS", "Tata Consultancy Services", "IT", 2575.60, 112.00, 4.35, "2026 DPS ₹112 (Upstox)"),
        NiftyStock("INFY", "Infosys Ltd", "IT", 1128.20, 51.00, 4.52, "2026 DPS ₹51 (Upstox)"),
        NiftyStock("HDFCBANK", "HDFC Bank Ltd", "Private Banks", 877.80, 13.00, 1.48, "2026 DPS ₹13 (Upstox)"),
        NiftyStock("ITC", "ITC Ltd", "FMCG", 298.80, 14.50, 4.85, "2026 DPS ₹14.50 (Upstox)"),
        NiftyStock("HCLTECH", "HCL Technologies", "IT", 1472.00, 60.00, 4.08, "2026 DPS ₹60 (Upstox)"),
        NiftyStock("SBIN", "State Bank of India", "PSU Banks", 1079.70, 17.35, 1.61, "2026 DPS ₹17.35 (Upstox)"),
        NiftyStock("BHARTIARTL", "Bharti Airtel Ltd", "Telecom", 2023.00, 24.00, 1.19, "2026 DPS ₹24 (Upstox)"),
        NiftyStock("COALINDIA", "Coal India Ltd", "Metal / Mining", 383.85, 26.50, 6.90, "2026 DPS ₹26.50 (Upstox)"),
        NiftyStock("ONGC", "ONGC Ltd", "Oil & Gas", 215.46, 15.25, 7.08, "2026 DPS ₹15.25 (Upstox)"),
        NiftyStock("RELIANCE", "Reliance Industries", "Oil & Gas", 1246.10, null, 0.47, "Yield 0.47% (Screener)"),
        NiftyStock("ICICIBANK", "ICICI Bank Ltd", "Private Banks", 1640.00, null, 0.0, "Default yield 0%"),
        NiftyStock("LT", "Larsen & Toubro", "Capital Goods", 4291.00, null, 0.0, "Default yield 0%"),
        NiftyStock("AXISBANK", "Axis Bank Ltd", "Private Banks", 1444.40, null, 0.0, "Default yield 0%"),
        NiftyStock("KOTAKBANK", "Kotak Mahindra Bank", "Private Banks", 519.05, null, 0.0, "Default yield 0%"),
        NiftyStock("SUNPHARMA", "Sun Pharma", "Pharma", 2082.70, null, 0.0, "Default yield 0%"),
        NiftyStock("HINDUNILVR", "Hindustan Unilever", "FMCG", 2180.50, null, 0.0, "Default yield 0%"),
        NiftyStock("BAJFINANCE", "Bajaj Finance", "NBFC", 1085.90, null, 0.0, "Default yield 0%"),
        NiftyStock("MARUTI", "Maruti Suzuki", "Auto", 13610.00, null, 0.0, "Default yield 0%"),
        NiftyStock("M&M", "Mahindra & Mahindra", "Auto", 3487.00, null, 0.0, "Default yield 0%"),
        NiftyStock("TITAN", "Titan Company", "Consumer Durables", 4732.50, null, 0.0, "Default yield 0%"),
        NiftyStock("NTPC", "NTPC Ltd", "Power", 318.95, null, 0.0, "Default yield 0%"),
        NiftyStock("POWERGRID", "Power Grid Corp", "Power", 264.60, null, 0.0, "Default yield 0%"),
        NiftyStock("BEL", "Bharat Electronics", "Capital Goods", 424.90, null, 0.0, "Default yield 0%"),
        NiftyStock("TATASTEEL", "Tata Steel", "Metal", 162.35, null, 0.0, "Default yield 0%")
    )
}
