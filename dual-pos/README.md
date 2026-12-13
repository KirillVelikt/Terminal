# SMART POS Dual Demo

Two separate Android applications are built from this project.

## SMART POS Terminal

- Custom on-screen number pad for demo amounts, pairing code and exit PIN.
- NFC reader-mode detection of compatible NFC objects. It reads only Android technology names; it does not read card numbers, payment applets, PINs or banking data.
- Optional button sounds and vibration.
- Configurable cashier and terminal labels.
- Local history of the last 50 simulated operations.
- Demo receipt that is permanently marked **DEMO — NOT PAID**.
- Pairing gate: the amount keypad stays locked until SMART POS Key confirms the one-time code.
- Exit gate with demo PIN `1234` for the in-app exit and Android Back action.

## SMART POS Key

- Administrator screen protected by demo PIN `1234`.
- Detects the current active Wi-Fi/Ethernet network and displays the phone's local IPv4 address. It does not scan nearby devices or networks.
- Generates a six-digit pairing code valid for five minutes and for one use.
- Local server listens on TCP port `39821`.
- Uses a random challenge and HMAC-SHA256 response. The pairing code itself is not sent over the network.
- Invalidates the pairing code after five failed attempts.
- Shows connection state and incoming demo-operation events.

## Pairing both phones

1. Install both APKs on two Android devices connected to the same trusted Wi-Fi network.
2. Open **SMART POS Key** and enter demo admin PIN `1234`.
3. Press **Create / update code**, then **Start connection server**.
4. Copy the Key phone's local IPv4 address and six-digit code.
5. On **SMART POS Terminal**, open **Connect Key**, enter the IPv4 address and code using its built-in keypad.
6. When paired, a demo-operation event from Terminal appears in the Key app.
7. After a code is used or expires, generate another code before pairing again.

Keep SMART POS Key open while using the demo session. If the Wi-Fi network changes, reconnect using the new IP address.

## Important limitations

This is an offline/local-network demonstration, not an internet cloud service or certified point-of-sale product. It does not connect to banks, request authorisation, accept funds or prove that money was paid. A receipt is only a demonstration screen. Generic NFC detection is not guaranteed to identify every bank card; some payment cards do not expose a tag that a general-purpose Android reader app can inspect. The app deliberately does not read payment-card data.

The PINs `1234` are demonstration values, not production authentication. The terminal PIN protects the in-app exit and Android Back action, but an ordinary app cannot block the system Home gesture or force-stop; full kiosk lockdown requires Android device-owner provisioning. Use only a private Wi-Fi network you control. Do not enter real card details or personal banking credentials.

## Build

Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0, Gradle 8.9.

```bash
gradle --no-daemon -p dual-pos assembleDebug
```

APK outputs:

- `dual-pos/terminal/build/outputs/apk/debug/terminal-debug.apk`
- `dual-pos/key/build/outputs/apk/debug/key-debug.apk`

Or use the GitHub Actions workflow **SMART POS Dual APKs (Build)**. It uploads separate artifacts named `SMART-POS-Terminal-debug-APK` and `SMART-POS-Key-debug-APK`.
