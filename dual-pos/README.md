# SMART POS Dual Demo

Two independent Android applications:

- **Terminal** — demo amount keypad, simulated operation history, exit PIN gate and a clearly marked demo receipt.
- **Key** — administrator demo screen, one-time pairing code and a local TCP pairing server.

## Pairing

1. Install both APKs on Android devices connected to the same trusted Wi-Fi network.
2. Open SMART POS Key and enter the demo administrator password: `1234`.
3. Generate a code and start the local server. The app displays its IP address and port `39821`.
4. On SMART POS Terminal open **Подключение / настройки**, enter the Key device IP and the one-time code.
5. The terminal displays the connected demo state after the Key app confirms the code.

The apps do not scan other devices or networks. Use only a Wi-Fi network you control. The demo password and terminal exit PIN are intentionally simple and are not suitable for production security.

## Demo-only behavior

No real payment is processed. No bank card number, track data, PIN, EMV data, or banking credentials are read or transmitted. The receipt says **ДЕМО — НЕ ОПЛАЧЕНО** and must not be presented as proof of payment. The pairing code only links the two demo apps.

## Build locally

Requires JDK 17, Android SDK Platform 35 and Gradle 8.9:

```bash
gradle --no-daemon -p dual-pos assembleDebug
```

APK outputs:

- `dual-pos/terminal/build/outputs/apk/debug/terminal-debug.apk`
- `dual-pos/key/build/outputs/apk/debug/key-debug.apk`

GitHub Actions builds both APKs in separate artifacts under the workflow **SMART POS Dual APKs**.
