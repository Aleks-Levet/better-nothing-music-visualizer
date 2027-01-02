# BNMV app usage guide

This guide covers setting up the Android app, choosing an audio source, enabling visual outputs, using the full-screen visualizer, and connecting multiple devices. For a concise feature index, see the [project README](../README.md).

## 1. Install and grant access

Install the latest APK from the [GitHub Releases page](https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases/latest), open BNMV, and follow the welcome tour. Android prompts for access when you enable a feature that needs it.

| Access | Used for |
| --- | --- |
| Media Projection (system screen/audio capture prompt) | Capturing eligible apps' internal audio. The screen is not recorded. Android may ask again when a new capture session starts. |
| Microphone | The microphone audio source. |
| Camera/flashlight | The flashlight visualizer only; BNMV does not take photos or videos. |
| Display over other apps | On-screen visualizer overlays. |
| Usage Access | Automatically hiding overlays while selected apps are active. This is optional and only needed for the app blacklist. |
| Notification access | Reading current media artwork for album-art overlay colors. Solid and gradient colors do not require this. |
| Local network | Discovering, receiving from, or broadcasting to BNMV devices on supported Android versions. |
| Notifications | Showing the foreground-service notification and its controls while visualization runs. |

Bluetooth access may be requested for audio-route detection and latency assistance. Shizuku and root-based capture are optional advanced setups; use them only if you understand and have configured the corresponding device-level access. Without them, the regular Media Projection source is the typical way to capture phone audio.

## 2. Choose audio and outputs

On the **Audio** screen, choose one capture source:

- **Media Projection / Internal:** Captures system audio from apps that allow Android audio playback capture. Approve Android's capture prompt when starting.
- **Microphone:** Captures sound around the phone. Grant microphone permission, then choose a microphone mode in the audio adjustments. The unprocessed mode can be useful for music, depending on the device.
- **Visualizer:** Uses Android's legacy visualizer stream. It avoids the screen-capture prompt but is generally lower quality.
- **Root:** Appears when privileged capture is available on the device.
- **Network:** Receives audio analysis data from another BNMV device. Select a discovered host when prompted.

Under **Output Selection**, enable any available combination:

- **Glyphs:** Use on Nothing phones with supported Glyph hardware.
- **Haptics:** Choose bass-amplitude or beat-detection behavior and tune intensity, frequency range, and response.
- **Flashlight:** Choose amplitude or beat detection; supported multi-level flashlights can use an adjustable intensity.
- **Overlays:** Show visualizations on screen. Enable the overlay permission when prompted, then configure them on the **Visuals** screen.

Start the visualizer from the app's main control. Use the audio adjustment card to tune sensitivity and, for high-quality analysis, background-noise and punchiness controls. If audio and output are out of sync, adjust latency for the active audio route where available.

## 3. Configure Glyphs and on-screen visuals

On the **Glyphs** screen, select a preset for the detected phone and adjust brightness or the additional controls available for that preset. BNMV's presets map frequency ranges to individual Glyph zones. Advanced users can edit or import configuration files; see the [`zones.config` guide](ZONES_CONFIG.md).

On the **Visuals** screen, enable and tune navigation-bar, edge, or front-camera-area overlays. Available controls include position, size, sensitivity, opacity/style, and color. Color can be solid, gradient, or derived from current album artwork; album-art colors require Notification access. The app blacklist can hide overlays while chosen apps are in use and requires Usage Access.

## 4. Use the full-screen visualizer

Start an audio session, then open **Full-screen visualizer** from the Audio screen. The first launch displays a screen-flicker warning; read it and continue only if you are comfortable with the display behavior. BNMV downloads the MilkDrop preset pack the first time it is needed.

In the full-screen ProjectM visualizer:

- Tap to show or hide the on-screen controls.
- Swipe left/right to switch presets.
- Swipe up to favorite or unfavorite the current preset.
- Swipe down to exit.
- If enabled, shake the device to switch to a random preset.
- A keyboard, D-pad, or compatible remote can navigate presets and controls.

Use the adjacent settings control on the Audio screen to configure rendering resolution and frame rate, screen brightness behavior, keeping the display awake, preset filters and favorites, automatic switching, shake-to-switch, and preset synchronization with connected devices. Some settings, such as auto-switching and shake-to-switch, are optional.

## 5. Connect multiple devices

Connect the devices to the same local Wi-Fi network. On the device capturing audio, start BNMV and enable **Enable BNMV broadcast** on the Audio screen. On each receiving phone, choose **Network** as the capture source and select the host from the discovered-device list. Grant local-network access if Android asks. The host shows its connected clients.

This mode sends visualization/audio-analysis data to clients only while broadcast is enabled. Full-screen preset synchronization can also be toggled in the full-screen visualizer settings. For computer audio, use the matching companion app:

- [Windows PC streamer](../Windows2BNMV/README.md)
- [Linux PC streamer](../Linux2BNMV/README.md)

For building an integration that sends FFT data directly, see the [UDP Integration Guide](UDP%20Integration%20Guide.md). Other app controls and automation actions are documented in [Intents and integrations](Intents%20and%20integrations%20of%20BNMV.md).

## 6. Idle breathing and other controls

On compatible Nothing phones, open **Idle Breathing** in Settings to enable an animation when music visualization is not running. Choose a pattern and adjust its brightness and speed. The screen also offers to add an Idle Breathing Quick Settings tile; after adding it, use the tile to start or stop the idle animation without opening BNMV.

BNMV also provides home-screen widgets, visualization controls in the ongoing notification, and public intents for automation. Settings include themes, fonts, language, statistics, and **Backup & Restore**. A backup includes app settings, usage statistics, and favorited MilkDrop presets; store it somewhere safe before changing or reinstalling the app.

## Troubleshooting

- **No internal audio:** Confirm the source is set to Media Projection/Internal, approve Android's capture prompt, and try an app that allows playback capture. Some apps block capture.
- **No microphone response:** Grant microphone permission, check the selected microphone mode, and make sure the microphone can hear the audio clearly.
- **Glyphs do not light:** Confirm Glyphs are enabled, check that the phone is supported, and look for a preset/configuration update in Settings.
- **Overlays are missing:** Enable Overlays on the Audio screen and grant Display over other apps. Grant Usage Access only if you use the automatic app blacklist.
- **Devices are not found:** Confirm both devices are on the same local network, allow local-network access, and leave broadcast enabled on the source device. Guest Wi-Fi or router isolation can prevent discovery.
- **Audio feels delayed:** Use the latency adjustment for the active route; Bluetooth devices often need a different delay from the phone speaker.

If the problem persists, share the phone model, Android version, selected source and output, and steps to reproduce it in the [issue tracker](https://github.com/Aleks-Levet/better-nothing-music-visualizer/issues).
