# Mido on your Galaxy Watch 6 Classic

The watch app is one big microphone button. Open it, say the task, it lands in Mido on your phone
(run through the same quick-add parser, so "call the vet tomorrow at 3" gets its date).
If you say just a title, it shows up under **Uncategorized** in the List tab.

## One-time install
1. On the watch: Settings > About watch > Software information > tap **Software version** 5 times (Developer mode).
2. Settings > Developer options > turn on **ADB debugging** and **Wireless debugging**. Watch and phone must be on the same Wi-Fi (or the phone's hotspot).
3. In Android Studio: **Tools > Device Manager > Pair Devices Using Wi-Fi** (or Wireless debugging > Pair new device on the watch, then `adb pair` / `adb connect` with the IP and port shown).
4. When the watch appears as a device, pick the **wear** run configuration (top bar, next to the device list), choose the watch, press Run.
5. Install the phone app (**app** configuration) from the same Android Studio on the same computer, so both are signed with the same debug key. They must match for the two to talk.

## Opening it fast while driving
Watch Settings > Advanced features > Customize keys > **Double press Home key** > choose **Mido**.
Then: double-press, speak, done. The mic opens by itself as soon as the app launches.

## Notes
- Needs the Google voice input that ships on the watch. If it says "No voice input on this watch", tell me.
- If the phone is out of range, the task is held on the watch and delivered when they reconnect.
