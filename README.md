# Terminal NFC

The original Terminal NFC Android demo is preserved in the repository root.

## SMART POS TERMINAL

A separate Kotlin + Jetpack Compose Android project is published as [SMART-POS-TERMINAL-source.tar.gz](SMART-POS-TERMINAL-source.tar.gz).

SMART POS is an **offline demonstration simulator**. It does not connect to banks, acquire funds, authorize cards, or perform real financial transactions. NFC is used only as a demonstration-tag trigger. Do not enter real card data, card PINs, or banking credentials. This is not a certified POS terminal.

### Build an APK

1. Open the repository's **Actions** tab.
2. Run **SMART POS Android APK** (or wait for the workflow triggered by a source change).
3. Open the completed workflow run.
4. Download the `SMART-POS-TERMINAL-debug-apk` artifact.

The workflow builds a debug APK. It is not a release-signed APK. A release build must be signed separately with a private keystore that must never be committed to this repository.

See the archive's `README.md` and `PROJECT_STATUS.md` for project details and the current implementation checklist. Build and runtime checks are not claimed until the Actions run completes successfully and the app is tested on a device.


## Two-app SMART POS demo (new)

The separate project in [dual-pos](dual-pos/) contains two independent Android apps: [Terminal](dual-pos/terminal/) and [Key](dual-pos/key/). Build them using the **SMART POS Dual APKs** workflow in the Actions tab. It publishes two artifacts: `SMART-POS-Terminal-debug-APK` and `SMART-POS-Key-debug-APK`.

Pairing is limited to a one-time code over a local Wi-Fi network that the user controls. The apps do not scan networks. All operations and receipts are simulation-only; receipts are visibly marked as not paid.


## SMART POS Dual Demo 2.2

The current project in [dual-pos](dual-pos/README.md) provides two separate, clearly branded demo Android apps:

- **SMART POS Terminal (DEMO)** — built-in keypad, local pairing, NFC object detection without reading card data, settings, history and non-payment demo receipts.
- **SMART POS Key (DEMO)** — admin PIN, local Wi-Fi IP display, expiring one-time pairing code, HMAC challenge-response, rate limits and event journal.

Both APKs are built by the **SMART POS Dual APKs (Release build)** workflow. It performs a clean Android build, runs unit-test tasks and verifies APK signatures. Download the two separate artifacts from the successful run. See [setup and limitations](dual-pos/README.md).

This is a local-network simulator, not a cloud payment service. It does not connect to banks, process payments or issue proof of payment. Each receipt is marked **DEMO — NOT PAID**.
