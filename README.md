# RestoKu Listener

Companion Android app for forwarding successful payment notifications to a RestoKu POS server on the same local network. The app keeps a small persistent queue and retries delivery when the server becomes reachable again.

## Build the APK with GitHub Actions

1. Create a separate GitHub repository using the contents of this `restoku-listener` folder as its root. Do not upload the parent RestoKu workspace, which may contain the local POS database and uploaded files.
2. Push the project to the repository's `main` branch, or run **Build Android APK** manually from the **Actions** tab.
3. Open the completed workflow run and download the `app-debug.apk` artifact.

The workflow builds with JDK 17, Gradle 8.2.1, and Android SDK 34. No Android Studio is needed on the PC.

## Set up on Android

1. Install `app-debug.apk` on an Android 8.0+ device.
2. Start the RestoKu server on the cashier PC. Use the PC's LAN IP shown on the server console in the line `Akses HP/Kiosk`. RestoKu defaults to port `8080`; the app's example `192.168.1.10` must be replaced with the actual PC IP.
3. In RestoKu Owner settings, copy the **Webhook Secret** into the app's **Secret Token** field. The value stays in the app's private preferences; do not share it in chat.
4. Tap **Simpan Pengaturan**, then **Buka Izin Akses Notifikasi** and enable RestoKu Listener.
5. Allow RestoKu Listener to run without battery optimization. On many phones: **Settings → Apps → RestoKu Listener → Battery → Unrestricted**. Menu names differ between manufacturers.
6. Keep the phone and cashier PC on the same trusted Wi-Fi network. Tap **Tes Koneksi**; its test request is safe and does not change an order's payment status.

The app posts to `/api/webhook-notif` with the `X-Restoku-Token` header. The RestoKu server accepts this alias and validates the token against its configured Webhook Secret. The server's built-in port is `8080`; update the endpoint if `RESTO_PORT` is configured to another port.

Notifications are only auto-confirmed when their amount matches exactly one pending QRIS/transfer order. Because unique amount codes remain disabled, matching duplicate totals are rejected for manual checking. Keep the POS endpoint on the private LAN; do not expose it directly to the public internet.

## Notification filter

The package-name allowlist and payment-received phrases are in `NotificationPayload.kt`. Add only verified merchant-app package names there; customer wallet apps are intentionally not pre-approved. Text matching also supports ShopeePay, GoPay, DANA Bisnis, and OVO Merchant notifications.
