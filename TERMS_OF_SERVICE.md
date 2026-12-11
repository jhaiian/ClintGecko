# Terms of Service for Clint Gecko

*Last updated: December 11, 2026*

## 1. What These Terms Cover

These Terms of Service ("Terms") describe the legal relationship between you and the developer of Clint Gecko ("we", "us", or "the developer"). By using Clint Gecko, you agree to these Terms.

If you do not agree, simply uninstall the app.

## 2. What Clint Gecko Is

Clint Gecko is a **free, open‑source Android browser** built around privacy, powered by Mozilla's GeckoView engine. Key facts:

- No backend servers, everything runs on your device.
- Install and manage browser extensions, including from Mozilla's Add-ons site.
- Keep audio and video playing in the background with media controls.
- Play videos in Clint Gecko's own video player.
- Keep separate profiles, each with its own data.
- Protect your settings with a parental password.
- Send downloads to the built-in download manager or to another download manager app you choose.
- Block entire categories of sites at the domain level with Website Blocker.
- Download files and folders from MEGA links.
- Translate web pages on your device with the translation engine built into GeckoView.
- Set your own search engine and search suggestions provider, including fully custom ones you point at any URL.
- Incognito sessions are completely isolated.
- You can view, modify, or share the source code under the GPL‑v3 license.

Your browsing data belongs to you. The developer never sees it.

## 3. Open Source License (GPL‑v3)

The source code of Clint Gecko is licensed under the **GNU General Public License version 3**. You are free to:

- Use the app for any purpose.
- Study how it works.
- Modify the code.
- Share copies with anyone.
- Distribute your modified versions (as long as you also share your changes under GPL‑v3).

A copy of the license is available at [gnu.org/licenses/gpl-3.0.html](https://www.gnu.org/licenses/gpl-3.0.html) and inside the app's repository.

Third-party components, including GeckoView, keep their own licenses. They are listed in `Attribution.md` in the app's repository.

## 4. Trademarks and Branding (Not Open Source)

The name **"Clint Gecko"**, the word "Clint", the logo, icons, screenshots, and all related branding assets are **trademarks and proprietary assets** of the developer. They are **not** covered by the GPL.

You may **not** use, copy, modify, or redistribute these assets without explicit written permission. For example, you cannot create a modified version of Clint Gecko and still call it "Clint Gecko" or use the original logo. Contact `jhaiian@proton.me` for permission.

## 5. Privacy: No Data Collection

Clint Gecko does **not** collect any personal information, browsing history, usage statistics, crash reports, or telemetry of any kind. The app has no analytics, no tracking pixels, no backend servers. Telemetry built into the Gecko engine is switched off.

However, websites you visit may set cookies or collect data according to their own privacy policies, and extensions you install may collect data according to their own developers' policies. Those websites and extensions are not under our control. The Privacy Policy explains in detail what the app does and doesn't send.

## 6. Backups Are Your Responsibility

Clint Gecko lets you create backup files of your browsing data, optionally protected with a password you choose. Because we never see or store that password, we have no way to recover it if you forget it. If that happens, the backup cannot be unlocked by us or by anyone else. Please keep your password somewhere safe.

Backup files are saved wherever you choose to save them, using your device's own file picker. A backup can include things like cookies, history, and installed extensions with their data. Once a backup file exists, keeping it safe (backing it up further, not losing the storage device it's on, not sharing it carelessly) is up to you. We're not responsible for backup files that are lost, deleted, corrupted, or accessed by someone else after they leave the app.

If you've set a parental password and Backup restore is protected, you'll also need that password to restore a backup. The parental password itself isn't saved in your backups.

Before you can back up or restore, the app will also ask you to unlock it with your fingerprint, face unlock, or your device's own PIN/pattern/password. This check happens entirely on your device through Android's own security system; we never see or receive it. It exists so that someone who picks up your unlocked phone can't export or overwrite your data without your say-so. If your device has no lock screen or biometrics set up at all, Backup & Restore won't be available until you set one up in your device settings, since there's simply nothing for Android to check against.

## 7. Custom Search Engines and Search Suggestions

Clint Gecko lets you add your own custom search engines and custom search suggestions providers, each pointed at any URL you enter.

These features send your data (search queries or suggestion text) to whatever destination you configure, whether that's a built in provider or one you typed in yourself. The developer does not run, host, review, or vet any of these destinations. You are solely responsible for what you point them at.

## 8. Extensions

Clint Gecko lets you install browser extensions, from Mozilla's Add-ons site, from an `.xpi` link on a website, or from a file on your device. Extensions are **third-party software**. The developer does not write, host, review, test, vet, or endorse them, and does not control what they do or what they collect.

By installing an extension, you understand and agree that:

- Extensions can be given permission to read and change the pages you visit, see your tabs and browsing activity, and send information over the internet. Clint Gecko shows you the permissions an extension asks for before you approve it, but it can't guarantee that an extension uses them honestly or safely.
- You are solely responsible for deciding which extensions to install, which permissions to grant, and whether to allow an extension in incognito tabs.
- An extension's own developer is responsible for that extension, including its privacy practices, its terms, and any harm it causes. This includes extensions that are malicious, buggy, outdated, or that stop working.
- Extension support is provided by the Gecko engine. Clint Gecko does not support every extension or every extension feature, and an extension that works in Firefox may not work, or may work differently, in Clint Gecko. Mozilla does not provide support for Clint Gecko.
- Extensions can slow the browser down, use more battery or data, conflict with Clint Gecko's own features, or cause crashes. If something goes wrong, turn the extension off or remove it.
- Removing an extension deletes the data it stored in the app, unless you've included it in a backup you made.

Clint Gecko also lets you install extensions that Mozilla hasn't reviewed or signed. Nobody has checked what these extensions do, and they never update on their own. If you install one, you do so entirely at your own risk, and keeping it up to date or removing it is up to you.

During setup, Clint Gecko suggests a few popular add-ons from Mozilla's Add-ons site. These are suggestions to help you get started, not a promise that they're safe, private, or right for you. They're still third-party software covered by everything above, and they're only installed if you choose to add them.

Each profile can have its own set of extensions turned on. This only changes which extensions are active. An extension is installed once, and the data it stores may be shared between profiles.

## 9. Background Playback

Clint Gecko can keep audio and video playing when you leave the app or turn off the screen, and shows a media notification with controls while it does. You can turn this on or off in Settings.

Background playback relies on Android's foreground service and media session features, and on what each website allows. Some websites, devices, or battery settings may stop or limit playback, and the developer does not guarantee that playback will continue without interruption. Playback may use data, battery, and a notification slot on your device. You are responsible for the content you play and for making sure your use follows the terms of the websites you visit and any applicable laws.

## 10. Video Player

Clint Gecko's video player plays videos from websites with its own controls. It relies on what each website allows and doesn't work with every video, for example videos protected with DRM. The developer doesn't guarantee that it will work on every website or keep working when a website changes. You are responsible for the content you play and for making sure your use follows the terms of the websites you visit and any applicable laws.

## 11. Media Capture

Clint Gecko includes Media Capture, a feature that detects media resources used by websites, such as video, audio, subtitles, and streaming formats like HLS/M3U8 and DASH, and lets you download them directly. Where a website provides video and audio as separate streams, Media Capture can, where supported, combine them.

Media Capture works by inspecting webpage content and network requests, and by interacting with Android, the Gecko engine, and other components outside the developer's control. Websites may use their own tracking, DRM, authentication, or other technologies that affect how Media Capture behaves. Media Capture is provided **"as is"**, and the developer does not guarantee that it will detect every type of media, prevent websites from tracking you, or provide complete privacy or security while using the feature.

You are responsible for making sure your use of Media Capture, including any content you download with it, complies with the terms of the websites you visit and any applicable copyright or other laws.

Media Capture can't save YouTube videos. On YouTube pages it can send the page link to YTDLnis, a separate app made by someone else. The developer of Clint Gecko doesn't make, control, or support YTDLnis, and your use of it is covered by its own terms.

## 12. MEGA Downloads

Clint Gecko can download files and folders from MEGA links. MEGA is a separate service, and Clint Gecko isn't affiliated with it. Using MEGA links also means following MEGA's own terms. The developer doesn't control MEGA's servers and doesn't guarantee that MEGA downloads will always work, for example if MEGA changes how its service works or limits how much you can download. You are responsible for making sure you have the right to download what you get from MEGA.

## 13. Third-Party Download Managers

Clint Gecko can hand downloads to another download manager app you choose, including any app you pick with Custom app. When you do, Clint Gecko passes that app the link along with the website's cookies, your browser's User-Agent, and the Referer, so downloads that need your login keep working. Cookies can give whoever has them full access to your account on that website.

These apps are made by third parties. The developer doesn't make, review, or control them, and isn't responsible for what they do with that information or for downloads that fail in them. Only choose a download manager you trust.

## 14. Play with Lucky

Clint Gecko can send a video to Lucky, a separate video player app from the same developer. When you tap Play with Lucky, Clint Gecko passes Lucky the video's link, the page title, your browser's User-Agent, the Referer, the website's cookies, the request headers, and your position in the video, so videos that need your login keep working. Cookies can give whoever has them full access to your account on that website.

Lucky is its own app with its own privacy policy and terms. Videos may not play in it, for example when a website blocks it or when your version of Lucky is too old. Only send it videos you're okay sharing.

## 15. Website Blocker

Website Blocker blocks categories of websites at the domain level, using lists the app downloads from the HaGeZi DNS Blocklists on GitHub, plus any sites you add yourself. These lists are maintained by others, and the categories on offer can change when the sources do. If a category is removed or its source changes, you may need to turn on and download the new lists again before anything is blocked. The developer does not guarantee that they are complete, accurate, or up to date, that a site in a category really belongs there, or that any site you want blocked will be blocked. Website Blocker is not a replacement for security software or other protection.

## 16. Parental Controls

Clint Gecko lets you set a parental password that has to be entered before Website Blocker, extensions, history, or backup restore can be changed in ways that weaken your protection. Without a password, turning off Website Blocker asks for a short wait and a typed code instead.

These features make it harder to undo your protection on a whim, but they can't make it impossible. Someone with access to the device can still, for example, clear the app's data, uninstall the app, or use another browser. They are not a replacement for your device's own parental control or security tools.

The parental password can't be recovered. If you forget it, the developer can't reset it for you, and the only way to remove it is to clear Clint Gecko's data, which also deletes everything else in the app.

## 17. Shortcuts and Widgets

Shortcuts add websites to your home screen, and widgets show parts of your Clint Gecko data there. They depend on your phone's launcher, which the developer doesn't make or control, so they may look different, update late, or stop working on some phones. Some launchers also remove home screen shortcuts when you change the app icon, so you may need to add them again.

Shortcuts open websites made by others, and the Terms about third-party content still apply to them. Each shortcut can have its own custom settings, such as a custom user agent or turned-off extensions. Some of them, like Allow blocked sites, can let a shortcut open sites that Website Blocker would normally block. That setting has no effect while parental controls protect Website Blocker. When you share text or a link to a shortcut, it is sent to that shortcut's website, which handles it under its own terms. Check what you share before you pick a shortcut.

Widgets can show things like your bookmarks, recent pages, and downloads on your home screen, where anyone who can see your screen can read them. You are responsible for choosing which widgets to add and where.

## 18. Translations

Clint Gecko can translate web pages using the translation engine built into GeckoView. Translations are made by a machine and can be wrong, incomplete, or miss the meaning of the original. Don't rely on a translation for anything important, such as legal, medical, financial, or safety information. Check the original page or ask a qualified translator instead.

The translation engine and its language files are made by Mozilla. Not every language or page is supported, and the developer doesn't guarantee that translation will work on your device or that language files will always be available to download.

## 19. Privacy and Security Features

Clint Gecko includes features such as Enhanced Tracking Protection, Cookie protection, fingerprinting protection, Secure DNS, and Website isolation. They make tracking and attacks harder, but they can't stop all of them. Tracker lists are maintained by others, so they may miss some trackers or block things that aren't trackers. Stricter settings can make some websites stop working. If that happens, you can turn protection off for that site or change the setting.

Website isolation is a Gecko engine feature that is off by default. Turning it on may use more memory and may make the app less stable on some devices.

Delete browsing data and Clear data on exit permanently delete the data you choose. Delete browsing data only removes what falls in the time range you pick. Make sure you've picked the right data and time range before you use them. Temporary profiles erase their data on their own, as described in the app.

Let extensions handle popups lets your content blocker decide which pop-ups open, and the ones it doesn't block open without asking. The developer doesn't guarantee that an extension will catch every unwanted pop-up.

Performance boost settings change how the Gecko engine draws pages. They can make some websites look different or stop working, for example 3D maps and browser games when WebGL is off. If that happens, turn the setting back off.

## 20. Gecko Engine and Third-Party Components

Clint Gecko renders web pages with GeckoView, which is made by Mozilla and licensed under the Mozilla Public License 2.0, and relies on other third-party components. Clint Gecko is an independent project. It is not affiliated with, endorsed by, or sponsored by Mozilla. "Mozilla" and "Firefox" are trademarks of the Mozilla Foundation, and are used here only to describe the engine Clint Gecko is built on. The developer doesn't control how they work, and they may contain bugs or security flaws. Browser engines need frequent security updates. We aim to update GeckoView regularly, but we can't promise how quickly a fix will reach you, and you may be exposed to known issues until you update. Keep Clint Gecko up to date.

## 21. No Warranty

Clint Gecko is provided **"as is"** and **"as available"**. To the maximum extent permitted by law, the developer disclaims all warranties, express or implied, including:

- Merchantability
- Fitness for a particular purpose
- Non‑infringement
- Uninterrupted or error‑free operation

You use the app entirely at your own risk.

## 22. Limitation of Liability

In no event shall the developer be liable for any damages arising from your use of Clint Gecko, including but not limited to:

- Data loss or corruption
- Device damage
- Security breaches caused by websites you visit
- Harm caused by extensions you install
- Mistakes in machine translations
- Losing access to settings or data because a parental password was forgotten
- Issues with third‑party services or apps (such as search engines, search suggestions providers, block list sources, MEGA, YTDLnis, or download manager apps)
- Any indirect, incidental, or consequential damages

Some jurisdictions do not allow certain liability exclusions. In those cases, this limitation applies to the fullest extent permitted by law.

## 23. Third‑Party Content

Clint Gecko is a **browser**, it renders content from websites, search engines, extensions, and online services that are completely outside the developer's control. We do not:

- Endorse or guarantee the accuracy, legality, or safety of any website or extension you use
- Take responsibility for what you find on the internet

You are responsible for your own browsing choices.

## 24. Changes to These Terms

These Terms may be updated occasionally. Changes will be posted on the GitHub repository. The app will always link to the latest version. If you continue using Clint Gecko after an update, you accept the new Terms.

## 25. Governing Law

These Terms are governed by the laws of the Philippines. If you live elsewhere, your local consumer rights may also apply.

## 26. Contact

For questions or permission requests:

- Email: `jhaiian@proton.me`
- Discord: [discord.gg/4kUe4yPQ32](https://discord.gg/4kUe4yPQ32)
