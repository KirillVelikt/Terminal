# SMART POS Dual Demo — Device test plan

These checks require two physical Android devices. A successful CI build does not prove Wi-Fi compatibility or NFC behavior on a specific phone.

## Pairing test

1. Connect both devices to the same trusted Wi-Fi network. Disable guest Wi-Fi or AP/client isolation, if enabled.
2. Open **SMART POS Key (DEMO)**, enter the demo PIN, create a fresh pairing code and start the server.
3. Note the Key phone's IPv4 address and six-digit one-time code.
4. On **SMART POS Terminal (DEMO)**, open Connect Key, enter the IPv4 and code using its own on-screen keypad.
5. Expected result: Terminal shows the paired status; Key shows one connected terminal.
6. Generate a demo operation for a small test amount. Expected result: Key receives the demo event and Terminal displays a receipt marked **DEMO — NOT PAID**.
7. Stop the Key server. Expected result: Terminal reports that the session was lost and disables demo operation.
8. Try the used pairing code again. Expected result: pairing is rejected.
9. Generate a new code and enter a wrong code five times. Expected result: the current code is invalidated and a one-minute cooldown begins.
10. Try connecting from two terminals simultaneously. Expected result: only one demo session can be active.

## NFC compatibility test

1. On the Terminal phone, enable NFC in Android Settings.
2. Open Terminal and wait for the NFC status line to say it is ready.
3. Test with a normal NFC tag first, then a bank card only if you are comfortable doing so.
4. Expected result for a compatible tag: Terminal reports a generic NFC object and technology names. It does not display or transmit card numbers, EMV data, or PINs.
5. Some bank cards do not expose a tag to general-purpose Android reader mode. Failure to detect a bank card does not mean the phone's NFC hardware is broken.

## Send back these results

- Phone models and Android versions for both devices.
- Whether both devices were on the same Wi-Fi network.
- Pairing result: connected / refused / timed out.
- Whether Key showed the demo operation.
- NFC result with a regular tag: detected / not detected.
- NFC result with bank card: detected / not detected / not tested.

Do not send card numbers, photos of cards, or any banking credentials.
