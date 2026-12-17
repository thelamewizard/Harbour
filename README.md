# Harbour for Android

**Version 0.3 • Experimental source release**

Harbour runs Discord’s web interface in a single Android app. Sign in with the account you already use. Your servers, text conversations, voice rooms and moderator controls come from that session. No bot, app registration, personal token, developer secret, separate browser window or Discord APK is required by this build.

**Compatibility is unverified.** Discord does not officially support mobile browsers. Sign-in, verification, calls, encrypted audio, screen-off audio and context menus can fail in Android WebView. This release depends on Discord’s web client for those features. It does not implement a native Discord voice engine. Battery savings have not been measured. Do not rely on this release as your only way to manage a server until you have verified the workflows you need.

## Build on Linux

Use JDK 17 or 21, Android SDK Platform 36, Android SDK Build Tools 35.0.0, Bash, curl, unzip and sha256sum. In Android Studio the SDK Manager can install the platform and build tools. The build script looks in `ANDROID_HOME`, then `ANDROID_SDK_ROOT`, then `$HOME/Android/Sdk`.

Run from the extracted Harbour folder.

```bash
bash build.sh
```

On first use the script downloads Gradle 8.11.1 over HTTPS, checks the [published checksum](https://gradle.org/release-checksums/), and lets Gradle fetch the Android Gradle plugin. The app uses platform APIs. The script runs offline checks and builds a locally signed test APK at `app/build/outputs/apk/debug/app-debug.apk`. It does not install the APK or change the phone. Android 8 or newer is required. Use an up-to-date Android System WebView.

The Android SDK was unavailable in the preparation environment. The APK build and on-device tests remain outstanding. The source was checked with `bash check.sh`, which requires only the JDK and standard shell utilities. The script parses all four Java sources, runs 74 offline assertions on the platform-independent code, and checks for unwanted external launches and page access. It does not validate the Android SDK bindings.

## Use Harbour

1. Open Harbour. **Request desktop site** starts enabled so Discord can offer the desktop layout. Turn it off on the welcome screen if the layout does not work on your phone. Pinch to zoom or rotate to landscape.
2. Select **Open discord.com**. The site inside Harbour handles sign-in and two-factor authentication. Leave image loading enabled for visual verification. There is no native password entry form.
3. Use the server list inside the site to navigate. **Menu → Open channel or message link** accepts a Discord server link with a channel ID and optional message ID. It keeps the exact message location and drops query parameters and fragments. Using the site’s own navigation during a call avoids a full page reload.
4. For a call, join a voice room in the site. When discord.com requests audio input, Harbour asks whether to allow voice. Accept the Android microphone prompt if you want to speak. Notifications are optional and make the End control accessible with the app in the background. Camera access is unavailable.
5. **Voice on** indicates microphone permission for this session. It does not guarantee a connected call. Verify that both people can hear each other before and after locking the phone. Discord handles audio processing and encryption. Bluetooth routing, audio in the background and encrypted voice support depend on WebView and the device.
6. Use **End** in the top bar or **End session** in the notification to release the microphone and close the web page. The notification action closes the page immediately, including any unsent work. Leaving a room in Discord alone may leave the voice service enabled. On the home screen you can reopen the site without deliberately signing out.

## Moderate with your own account

Use Discord's member or message menu inside Harbour. For a desktop layout, scroll to the target first, tap **Mod → Right-click**, then tap a member or message. The next stationary touch is translated to a secondary mouse click. A drag or Cancel disarms the tool. WebView may ignore a secondary click on some devices. Discord’s own menu controls are also available wherever the site displays them.

| Action | Select in Discord | Permission required |
| --- | --- | --- |
| Server mute or unmute | A connected member | Mute Members |
| Server deafen or undeafen | A connected member | Deafen Members |
| Disconnect from voice | A connected member | Move Members |
| Time out or remove timeout | A member in the server | Time Out Members |
| Delete another member’s message | The exact message | Manage Messages |

The tool only requests a context menu. It never chooses an action or changes a server automatically. Confirm the account, server and target before using Discord’s controls. An action may take effect as soon as you select it. Message deletion is permanent. Server permissions, channel rules and role hierarchy still apply.

## Power and privacy

- **Menu → Reduce image loading** disables automatic loading of new images. Existing images may remain visible. Re-enable images for verification, server icons and image-heavy conversations.
- A hidden idle page pauses WebView processing and JavaScript timers. It resumes on return. Messages and notifications may be delayed. There is no independent push notification service.
- During an approved voice session Harbour keeps the page running and starts Android’s microphone foreground service. It does not hold a wake lock, continuously poll Discord or prevent the display from turning off.
- For a full stop, use **Menu → Close web session** or **End**. This destroys the active page. Discord may retain its sign-in in WebView storage. Use **Log Out** inside Discord when you want to sign out.
- Harbour saves only its two display preferences in Android preferences. The website uses its own cookies, storage and network services. Harbour does not extract credentials, inject JavaScript, expose a native bridge or collect analytics. Main-page navigation is restricted to HTTPS on discord.com. The site can still load third-party resources such as verification frames and media.
- External links, pop-ups, downloads, camera and screen sharing are unavailable in this trial. Some verification and login methods can require those features. If sign-in fails, there is no token-paste workaround.

## Source map

| File | Purpose |
| --- | --- |
| MainActivity.java | Site view, native controls, permission prompts and lifecycle |
| SiteView.java | User-triggered secondary mouse click |
| VoiceService.java | Microphone foreground service and End notification |
| WebPolicy.java | Origin checks, URL validation, idle state and moderator guidance |
| checks/PolicyTest.java | Offline test cases |

## Documentation

- [Discord supported platforms](https://support.discord.com/hc/en-us/articles/213491697-What-are-the-OS-system-requirements-for-Discord)
- [Discord voice client requirements](https://support.discord.com/hc/en-us/articles/38025123604631-Minimum-Client-Version-Requirements-for-Voice-Chat)
- [Discord moderation permissions](https://discord.com/community/permissions-on-discord-discord) and [timeouts](https://support.discord.com/hc/en-us/articles/4413305239191-Time-Out-FAQ)
- [Android WebView](https://developer.android.com/reference/android/webkit/WebView), [media permission requests](https://developer.android.com/reference/android/webkit/PermissionRequest) and [foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
