# RestoKu Listener

Companion Android app for forwarding successful payment notifications to a RestoKu POS server on the same local network. The app keeps a small persistent queue and retries delivery when the server becomes reachable again.

## Build the APK with GitHub Actions

1. Create a separate GitHub repository using the contents of this `restoku-listener` folder as its root. Do not upload the parent RestoKu workspace, which may contain the local POS database and uploaded files.
2. Push to `main` or run **Build Android APK** manually from the **Actions** tab. No keystore or GitHub Secrets are required; Android Gradle Plugin signs the debug APK automatically.
3. Download the `RestoKu-Listener.apk` artifact. It contains the debug-built APK.
4. To distribute it through the POS server, copy the APK to `static/downloads/RestoKu-Listener.apk`. The download URL is `http://<IP-komputer>:8080/downloads/RestoKu-Listener.apk`.

The workflow builds with JDK 17, Gradle 8.2.1, and Android SDK 34. No Android Studio is needed on the PC. Debug signing is intended for sideload testing, not Play Store distribution. A new GitHub runner may sign with a different debug key; if Android rejects an update due to a signature mismatch, uninstall the old app and install the new one. Uninstalling clears saved settings, so re-enter the endpoint and Secret Token.

## Set up on Android

1. Install `RestoKu-Listener.apk` on an Android 7.0+ device.
2. Start the RestoKu server on the cashier PC. In Owner **Pengaturan**, copy **URL Endpoint RestoKu Listener** and paste it into the app. The current installation defaults to `http://192.168.8.3:8080/api/webhook-notif`; if the PC's IP changes or the app is used on another network, use the copied endpoint. RestoKu defaults to port `8080`.
3. In RestoKu Owner settings, click **Buat Secret Baru** if you need to rotate the key, then click **Simpan Semua Pengaturan**. Use **Salin Secret** to copy the saved **Webhook Secret** into the app's **Secret Token** field. The value stays in the app's private preferences; do not share it in chat.
4. Tap **Simpan Pengaturan**, then **Buka Izin Akses Notifikasi** and enable RestoKu Listener.
5. Allow RestoKu Listener to run without battery optimization. On many phones: **Settings → Apps → RestoKu Listener → Battery → Unrestricted**. Menu names differ between manufacturers.
6. Keep the phone and cashier PC on the same trusted Wi-Fi network. Tap **Tes Koneksi**; its test request is safe and does not change an order's payment status.

The app posts to `/api/webhook-notif` with the `X-Restoku-Token` header. The RestoKu server accepts this alias and validates the token against its configured Webhook Secret. The server's built-in port is `8080`; update the endpoint if `RESTO_PORT` is configured to another port. The APK route prefers `static/downloads/RestoKu-Listener.apk` and falls back to `static/downloads/app-debug.apk`.

Notifications are only auto-confirmed when their amount matches exactly one pending QRIS/transfer order. Because unique amount codes remain disabled, matching duplicate totals are rejected for manual checking. Keep the POS endpoint on the private LAN; do not expose it directly to the public internet.

## Notification filter

The package-name allowlist and payment-received phrases are in `NotificationPayload.kt`. Add only verified merchant-app package names there; customer wallet apps are intentionally not pre-approved. Text matching also supports ShopeePay, GoPay, DANA Bisnis, and OVO Merchant notifications.
