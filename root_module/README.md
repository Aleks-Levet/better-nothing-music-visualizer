## Root Mode
Root mode enables system-level integration via a root module (compatible with **KernelSU**, **KernelSU Next**, **Magisk**, **BakaSU** and **APatch**), allowing the app to operate without using screen capture.
It also **bypasses spofify's restrictions on audio capture**, so you can make BNMV work with spotify consistently now!

### Prerequisites

- A rooted Android device running **KernelSU**, **KernelSU Next**, **Magisk**, **BakaSU** or **APatch**

- The companion module located in /root-module/module/

### Installation

1. Download the prebuilt `BNMV_priv-app_root_module.zip` inside the latest release.
   
2. Uninstall your previous BNMV installation (`user-app`) to prevent any conflicts (you can save your stats inside BNMV/Settings/Usage Stats).

(You can backup your settings and statistics using apps like Neo Backup etc)

4. Open your root manager (**KernelSU / KernelSU Next**, **Magisk**, **BakaSU** or **APatch**) and go to the `Modules` tab.

5. Tap `Install from storage` and select the module `BNMV_priv-app.zip`.

6. Reboot your device to apply the changes.

7. Grant root access for BNMV in your root manager's Superuser tab.

8. Open BNMV — `Root-Mode` will be detected automatically (you'll see `Audio source: #Root Mode` on the main screen).

9. Press `START` to start the visualization.

### How It Works

- Privileged-App (`priv-app`) Permissions `CAPTURE\\\_AUDIO\\\_OUTPUT` and `MODIFY\\\_AUDIO\\\_ROUTING` permissions granted.

- Systemless Design: All modifications are applied systemlessly through your root manager's mount/overlay mechanism and can be cleanly reverted at any time by disabling or removing the module and rebooting.

### HMA-OSS Compatibility

If you use **HMA-OSS**, do **not** include `com.better.nothing.music.vizualizer` in a blanket root-hide template. Hiding it as a root app can break package visibility and prevent the visualizer from working properly.

- Remove `com.better.nothing.music.vizualizer` from your root-hide template (or any strict blacklist/whitelist template applied to system or music apps).
- If you're still hiding other root apps with a shared template, either create a separate template without this package or exclude it individually.
- Reboot after saving the changes (or force-stop the visualizer and re-trigger it) to verify it's working normally.

### Troubleshooting

- Root mode not detected after reboot: Verify the module is enabled in your root manager and check that the app is actually installed as system. Check if you have uninstalled the BNMV user-app before.

- Reverting changes: Disable or uninstall the module in your root manager and reboot your device.

