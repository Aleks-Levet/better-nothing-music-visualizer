## Root Mode
Root mode enables system-level integration via a root module (compatible with **KernelSU**, **KernelSU Next**, **Magisk**, **BakaSU** and **APatch**), allowing the app to operate without using screen capture.
It also **bypasses spofify's restrictions on audio capture**, so you can make BNMV work with spotify consistently now!

### Prerequisites

- A rooted Android device running **KernelSU**, **KernelSU Next**, **Magisk**, **BakaSU** or **APatch**

- The companion module located in /root-module/module/

### Installation

1. Download the prebuilt `BNMV_priv-app_root_module.zip` inside the lates release (or download and pack the module files from /root_module/source/ into a flashable Zip-archive ***not recommended as the version will not match***) .

   Don't forget to put the latest BNMV.apk (Root supported since 4.3) inside /root_module/source/system/priv-app/ and also keep the exact folder structure inside /root_module/source intact the zip archive should only include module.prop along the system folder containing BNMV.apk and permissions xml).
   
2. Uninstall your previous BNMV installation (`user-app`) to prevent any conflicts (you can save your stats inside BNMV/Settings/Usage Stats).

   You can backup your setting and statistics using apps like Neo Backup etc.

3. Open your root manager (**KernelSU / KernelSU Next**, **Magisk**, **BakaSU** or **APatch**) and go to the `Modules` tab.

4. Tap `Install from storage` and select the module `BNMV_priv-app.zip`.

5. Reboot your device to apply the changes.

6. Grant root access for BNMV in your root manager's Superuser tab.

7. Open BNMV — `Root-Mode` will be detected automatically (you'll see `Audio source: #Root Mode` on the main screen).

8. Press `START` to start the visualization.

### How It Works

- Privileged-App (`priv-app`) Permissions `CAPTURE\\\_AUDIO\\\_OUTPUT` and `MODIFY\\\_AUDIO\\\_ROUTING` permissions granted.

- Systemless Design: All modifications are applied systemlessly through your root manager's mount/overlay mechanism and can be cleanly reverted at any time by disabling or removing the module and rebooting.


### Troubleshooting

- Root mode not detected after reboot: Verify the module is enabled in your root manager and check that the app is actually installed as system. Check if you have uninstalled the BNMV user-app before.

- Reverting changes: Disable or uninstall the module in your root manager and reboot your device.

