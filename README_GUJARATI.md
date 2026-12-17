# Nifty 50 Equity SIP (v2.0 — ગુજરાતી, હિન્દી, English + Firebase Admin)

આ ZIP માં **3 ભાષા (ગુજરાતી, હિન્દી, English)**, **Firebase રજીસ્ટ્રેશન**, **ફક્ત એડમિનને જ દેખાય તેવું Admin ડેશબોર્ડ** (`FJrLtTcltaSA2WRvrxC0D5g2fog1`) અને **GitHub Actions APK Builder** સામેલ છે.

## APK બનાવવાની રીત (કોઈ ખર્ચ વગર)

1. આ ZIP ને Extract કરો.
2. તમે Firebase માંથી ડાઉનલોડ કરેલી **`google-services.json`** ફાઇલને **`app/google-services.json`** તરીકે અંદર મૂકો.
3. GitHub પર Public Repository બનાવી બધી ફાઇલો અપલોડ કરો (`.github/workflows/build-apk.yml` સાથે).
4. **Actions** ટેબમાં `Build Android Debug APK` ચાલશે -> પૂરું થાય એટલે **Artifacts** માંથી `Nifty50-SIP-Test-APK` ડાઉનલોડ કરી `app-debug.apk` ફોનમાં ઇન્સ્ટોલ કરો.
