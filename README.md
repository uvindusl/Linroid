<!-- <img width="512" height="512" alt="linroid" src="https://github.com/user-attachments/assets/3238640a-978e-4493-bce5-46870e549bba" /> -->
# Linroid

A modern **Material 3** Android client for **KDE Connect**, built with Kotlin and Jetpack Compose.

<img width="1280" height="720" alt="LINDROID(2)" src="https://github.com/user-attachments/assets/872556e8-64bc-4dfb-9851-48002e3b62f5" />

## Features

- **Device Discovery & Pairing:** Automatic Wi-Fi discovery (`UDP 1716`) and encrypted `TLS` pairing with `kdeconnectd` on Linux.
- **Distro-Aware Home Screen:** Displays your paired Linux PC's details, live connection status, battery percentage (with charging indicator), and terminal-style ASCII art (`Omarchy`, `Arch`, and Tux).
- **Quick Actions:**
  - **Ping:** Send instant desktop notifications.
  - **Clipboard Sync:** Share copied text and URLs between Android and Linux.
  - **Share Files & Links:** Send files/photos from Android or receive files from Linux directly into `Downloads`.
  - **Remote Input:** Touchpad gestures, mouse clicks/scroll, and remote keyboard input.
  - **Media Controls (MPRIS):** Control Linux media players with album art, system master volume slider, and Android system notification/lock-screen controls.
  - **Run Commands:** Trigger configured KDE Connect shell commands on Linux.
- **Background Service:** Keeps your connection alive via an Android Foreground Service (`LinroidService`) for incoming pings, Find My Phone ringing, and file transfers.
- **Material You:** Dynamic Color support on Android 12+, custom `Montserrat` + `Plus Jakarta Sans` typography, and an adaptive themed app icon.
