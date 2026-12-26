# AuraEdge

Open-source edge lighting for Android 9+. Music-reactive glow, notification alerts, a camera cutout pill and a charging wheel.

## Features

- **5 edge styles:** Neon Loop, Dual Chasing Comets, Side Bass Equalizer, Breathing Aura, Spark Edge
- **Bass-reactive glow** with adjustable sensitivity and softness
- **Album art colors** matched to the playing track
- **Camera cutout pill** for track info and notifications
- **App-matched alert colors** for WhatsApp, Telegram, Instagram, YouTube, Gmail, calls and Snapchat
- **Charging wheel** with custom label and lock screen view
- **Extras:** wake sweep, quiet hours, low-battery pulse, landscape auto-hide, Quick Settings tile, start on boot

## Install

Download the latest `AuraEdge-*.apk` from [Releases](https://github.com/visweshkudipudi/AuraEdge/releases).

If you are upgrading from a v3.5 build, uninstall it first. This is needed once.

## Permissions and privacy

AuraEdge does not request internet access.

| Permission | Why |
|---|---|
| Display over other apps | Draws the edge glow |
| Microphone (Record audio) | Android requires it to read the audio output for visuals. Nothing is recorded or saved |
| Notification access | Alert colors, pill text and media album art. Processed on the device only |
| Notifications | Shows the service status notification |
| Foreground service, boot, wake lock | Keeps the effect running and restarts it after reboot |

## "Restricted setting" on Android 13+ (including ColorOS)

If a permission toggle is greyed out after installing the APK:

1. Tap the greyed toggle once and close the warning.
2. Open **Settings → Apps → AuraEdge**.
3. Tap **⋮** (top right) → **Allow restricted settings**.
4. Return to AuraEdge and enable the permission.

## Keep it running in the background

Menu names vary by software version.

| Brand | What to change |
|---|---|
| Realme, Oppo, OnePlus | App info → Battery usage → allow background activity and auto launch |
| Samsung | App info → Battery → Unrestricted. Keep AuraEdge out of Sleeping apps |
| Xiaomi, Redmi, POCO | App info → enable Autostart, Battery saver → No restrictions, allow "Show on Lock screen" |
| Vivo, iQOO | Enable Autostart and allow high background power use |
| Motorola, Pixel | App info → App battery usage → Unrestricted |

## Build

GitHub Actions builds the APK with JDK 17 and Gradle 8.7.

## License

MIT. See [LICENSE](LICENSE).