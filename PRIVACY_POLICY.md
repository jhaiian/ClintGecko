# Privacy Policy for Clint Gecko

*Last updated: December 12, 2026*

## Overview

Clint Gecko is an open-source Android web browser built with privacy in mind. This policy explains what data is collected, what isn't, and how the app handles your information.

---

## Gecko Engine

Clint Gecko renders web pages with **GeckoView**, the engine from Mozilla that powers Firefox. GeckoView is bundled inside the app, so the engine is updated whenever Clint Gecko is updated.

GeckoView is made by Mozilla and is licensed under the Mozilla Public License 2.0. Clint Gecko is an independent project and is not affiliated with, endorsed by, or sponsored by Mozilla. "Firefox" is a trademark of the Mozilla Foundation.

Because GeckoView handles page rendering, JavaScript execution, and much of the networking at a level below the app itself, some behavior is part of the engine and not something Clint Gecko controls. What Clint Gecko does control on top of it:

- **Engine telemetry is turned off.** Clint Gecko switches off Gecko's telemetry, health report upload, usage data upload, ping reporting, and unsubmitted-crash-report prompts and auto-submission. The telemetry server address is replaced with an empty placeholder so nothing can be sent even if a setting is missed.
- **Mozilla studies and experiments are turned off.** Normandy, Shield studies, and the messaging experiment loader are disabled.
- **Network connectivity checks are turned off.** Gecko's captive portal detection and connectivity service are disabled, so the engine doesn't make background requests just to test your connection.
- **`about:config` is off by default, and remote debugging is disabled.** Nobody can attach a debugger from outside the app. You can choose to turn on `about:config` in Settings. While it's on, you can change any engine setting, including privacy-related ones such as telemetry, and a wrong change can cause severe crashes. Leave it off unless you know exactly what you're doing.
- **Incognito tabs use Gecko's private mode.** Cookies, cache, and site storage from incognito tabs aren't saved to disk.
- **Website isolation is off by default.** You can turn it on in Settings under Privacy and Security. It runs each site in its own process, which makes it harder for one site to get at another site's data. It doesn't send anything anywhere, and the app needs to restart before the change takes effect.
- **Performance boost is off by default.** Its switches (reduce blur effects, turn off WebGL, limit to 30 frames per second, reduce animations, and stop animated images) only change engine settings on your device. Websites may be able to tell when some of them are on, for example that WebGL isn't available or that you prefer reduced motion, the same as with any browser that has these settings. Nothing is sent to the developer.
- **Clint Gecko adds its own tracking protection settings on top of the engine.** These are described in the Tracking Protection section below. Clint Gecko adds no Safe Browsing controls of its own. Any such features that are part of the GeckoView version you have installed are governed by Mozilla's engine defaults, and may involve the engine contacting Mozilla or its partners' servers to update lists. See Mozilla's privacy notices for details.

---

## Data We Do Not Collect

Clint Gecko does not collect, store, transmit, or share any personal data. There are no analytics, no crash reporting services, no advertising SDKs, and no backend servers. The developer has no access to your browsing activity, search history, or any other information generated while using the app.

---

## Browsing Data

All browsing data, including history, cookies, cached content, and site storage, is stored locally on your device only. Your browsing history has no size limit and is kept until you delete it. You can clear this data at any time through your device's app settings. Incognito tabs do not save cookies, cached content, or browsing history to your device. Downloads you finish in Incognito tabs still show up in your Downloads list unless you turn that off, as explained in the Downloads section below.

**Incognito notification.** While Incognito tabs are open, Clint Gecko shows a notification. Tapping it closes all of your Incognito tabs without opening the app. The notification is handled by your device and nothing is sent anywhere.

**Remember browsing mode.** This is off by default. When you turn it on, Clint Gecko remembers whether you were last using Incognito or normal mode and opens in that mode next time. Only that choice is saved on your device. Your Incognito tabs are not saved.

**Copy and paste.** When you long press the address bar, you can copy the page link or paste from your clipboard. The search screen and the find bar can also show a Paste or Paste & Go button. To decide whether to show it, Clint Gecko only checks whether your clipboard has text in it. It only reads what's in your clipboard when you tap Paste or Paste & Go.

**Tab groups and pinned tabs.** Group names, colors, which tabs belong to each group, and which tabs are pinned are stored locally on your device along with your open tabs. Incognito groups are kept in memory only and are gone when you close the app.

**Recently closed tabs.** When you close tabs, Clint Gecko briefly keeps them in memory so you can tap Undo and bring them back. Your last 25 closed tabs are also saved on your device so you can reopen them from Recently closed in the tab manager. Only each tab's address, title, profile, group, position, and whether it was pinned are saved. The list is cleared when you delete your browsing history, remove a profile, or exit with Clear data on exit turned on, and you can clear it yourself at any time. Tabs closed by Delete browsing data are never added to it. Incognito tabs are never kept for undo or saved to the list.

**Find in page.** What you search for with Find in page is matched on your device and never sent anywhere. Your recent searches are saved on your device so they show up when the find bar is empty. Nothing is saved from private tabs. You can turn saving off or clear the list in the Find in page settings under Browser.

**Delete browsing data.** You can delete your browsing history, cookies and site data, cached images and files, open tabs, and site settings from History or from Settings under Privacy and Security. Everything you pick is deleted only for the time range you choose. Browsing history and cookies from that range are removed. Any site you visited in that range has its cached files and stored data removed completely. Site settings you changed in that range are removed, and only tabs you used in that range are closed. Deleted data can't be recovered, except for closed tabs, which you can bring back with Undo right after. The time range and items you pick are remembered on your device.

Clint Gecko includes a **Cookie protection** setting, described in the Tracking Protection section below, and an optional **Do Not Track** signal. These are requests and restrictions applied inside your browser. Websites are free to ignore a Do Not Track request. More protections are described in the Tracking Protection and Data and Device Protection sections below.

---

## Tracking Protection

Clint Gecko includes settings that limit how much websites can learn about you. Each one can be changed in Settings under Privacy and Security.

- **Enhanced Tracking Protection.** Blocks known trackers using the Gecko engine's tracker lists. **Standard** (the default) blocks cryptominers and social media tracking cookies in every tab, and also blocks tracking content and email trackers in incognito tabs. **Strict** also blocks tracking content and social media trackers in every tab, which may break some sites. **Off** turns tracker blocking off. The tracker lists come from Mozilla, and the engine may download updates to them from Mozilla's servers. When it does, your IP address is visible to Mozilla for that request, the same as visiting any website. No browsing history or identifiers from Clint Gecko are sent along with it.
- **Turning protection off for a site.** If a site doesn't work right, you can turn Enhanced Tracking Protection off for just that site from the site information sheet. This exception is stored by the engine on your device. Exceptions made in incognito tabs are forgotten when the incognito session ends.
- **Cookie protection.** Controls whether websites can use cookies from other sites. **Total Cookie Protection** (the default) gives each site its own separate cookie jar, so cookies can't be used to follow you from one site to another. **Block third-party cookies** blocks cookies from other sites completely, which may break some sites. **Allow all cookies** lets them through in normal tabs. Incognito tabs always use at least Total Cookie Protection.
- **Strip tracking parameters.** Removes tracking parameters such as `utm_` and `fbclid` from links before the page loads. This happens on your device. Nothing is sent anywhere to do it.
- **Fingerprinting protection.** Makes it harder for sites to identify you by your browser and device traits. Some sites may look or behave differently when it's on.
- **Send Global Privacy Control.** Sends a signal asking websites not to sell or share your data. Websites may choose to ignore it.
- **WebRTC leak protection.** Stops websites from finding your real IP address through video call features. Some calls may not connect when it's on.

These are requests and restrictions applied inside your browser. They reduce tracking but cannot guarantee that you won't be tracked, and websites may use other techniques that these settings don't cover.

---

## Site Information

Tapping the lock icon in the address bar opens a sheet with information about the site you're on.

- **Connection and certificate details** come from the Gecko engine for the page that's already loaded. Nothing extra is requested to show them.
- **Blocked trackers** are read from the engine's own log for the current page when you open the sheet. This list isn't saved anywhere, and Clint Gecko doesn't keep a history of blocked trackers.
- **Permissions** shown on the sheet are the same site permissions described in the Website Permissions section below. Changing them here is the same as changing them in Site Settings.

---

## Data and Device Protection

These optional settings help protect your data on your device. All of them are local features, and none of them send anything to the developer or to any server.

- **App lock.** Asks for your fingerprint, face, or screen lock before the app opens, and again after the delay you choose (immediately, 1, 5, or 15 minutes). Android performs the check on your device and only tells Clint Gecko whether it succeeded. Clint Gecko never receives or stores your fingerprint, face data, PIN, pattern, or password. App lock controls access to the app. It does not encrypt the data stored on your device.
- **Block screenshots.** Prevents screenshots and screen recording inside the app and hides the app preview in recent apps. It can't stop someone from photographing your screen with another device.
- **Incognito keyboard.** Asks your keyboard not to learn from what you type in incognito tabs. Your keyboard app decides whether to honor this request, and Clint Gecko has no control over what it does.
- **Auto-clear clipboard.** Clears the clipboard after the delay you choose (30 seconds, 1 minute, or 5 minutes). Clipboard contents are not sent anywhere.
- **Clear data on exit.** Deletes the data you select when you close the app. You can choose any of browsing history, cookies and site data, cache, and open tabs. Your recently closed tabs and HTTP sign-in sessions are cleared too. Open tabs is off by default. When it's on, your saved tabs and their thumbnails are deleted when you exit. If the app is closed another way, such as being swiped away from recent apps, they're deleted the next time you open Clint Gecko. Choosing Exit Clint in the browser menu closes the app completely and then deletes this data the same way. Deleted data can't be recovered.
- **Strict certificate checking.** Never lets you continue to a site with an invalid security certificate.
- **Parental controls.** You can set a parental password that has to be entered before Website Blocker, extensions, history, or backup restore can be changed in ways that weaken your protection. The password is never stored as plain text. Only a salted, one-way hash of it is kept on your device, along with a count of wrong attempts so Clint Gecko can lock you out for a while after too many. The password isn't included in backups, it's never sent anywhere, and the developer can't recover it if you forget it.
- **Website Blocker protection.** Without a parental password, turning off Website Blocker or deleting its protected lists asks you to wait 30 seconds and type a random code. The code is made on your device and isn't sent anywhere. While parental controls protect Website Blocker, a shortcut's Allow blocked sites setting has no effect.

---

## Secure DNS

Before a website loads, your device has to look up its address using DNS. Normally this lookup goes to your network's default resolver, which is usually run by your internet provider. Secure DNS lets the Gecko engine send these lookups over HTTPS (DNS over HTTPS, or DoH) to a provider you choose instead.

You can choose one of three modes in Settings:

- **Off.** Uses your network's default DNS resolver.
- **Increased protection.** Uses DoH when available and falls back to regular DNS if the provider is unavailable. When it falls back, your lookups go to your network's default resolver.
- **Maximum protection.** Uses DoH exclusively. Websites won't load if the DNS provider is unavailable.

**DNS provider.** You can choose Cloudflare, Google, Quad9, or a custom provider. With a custom provider, you enter the address of a DNS-over-HTTPS endpoint yourself.

**What this means for your privacy:**
- When Secure DNS is on, the domain names of the sites you visit are sent to the DNS provider you selected, along with your IP address, the same as any request over the internet. Clint Gecko includes no accounts or personal identifiers in these requests.
- DoH hides your lookups from your network and internet provider, but not from the DNS provider you pick. Choose a provider you trust.
- If you configure a custom provider, Clint Gecko has no way to know what that service does with your lookups. Review its privacy policy before using it.
- Secure DNS applies to lookups made by the Gecko engine. Other requests made by the app itself, such as update checks and Website Blocker list downloads, may use your device's regular DNS resolver.
- Your choices are stored locally on your device.

You can review Cloudflare's privacy information at https://developers.cloudflare.com/1.1.1.1/privacy/public-dns-resolver/, Google's at https://developers.google.com/speed/public-dns/privacy, and Quad9's at https://quad9.net/privacy/policy/

---

## Profiles

Profiles let you keep separate browsing identities on one device. Each profile has its own tabs, cookies, site storage, bookmarks, history, downloads list, site permissions, and set of turned-on extensions, and it can have its own homepage and favorites. A profile's name, color, and settings are stored locally on your device. Profiles are never uploaded or synced anywhere.

- **Switching profiles happens on your device.** Websites only see the cookies and site storage of the profile you're using.
- **Extensions are installed once for the whole app.** Each profile only decides which of them are turned on, so the data an extension stores may be shared between profiles.
- **Temporary profiles are erased.** A temporary profile's tabs, cookies, site data, bookmarks, history, and downloads list are deleted when its last tab closes or when you close the app. If the app is closed another way, they're deleted the next time you open Clint Gecko. Files you already downloaded stay on your device.
- **Deleting a profile** removes its tabs, cookies, site data, bookmarks, history, site permissions, and shortcuts. Its downloads move to the Default profile so you don't lose track of the files.

---

## Search History

When you perform searches in the address or search bar, Clint Gecko saves your search history locally to improve your experience. Each profile has its own history. **All search history data is stored exclusively on your local device using SQLite**, a lightweight file-based database. This data never leaves your device. It is not uploaded to any server, shared with any third party, or transmitted anywhere else.

You can clear your search history at any time through the app's settings or by clearing the app's storage from your device settings.

---

## Search Engine

You can choose which search engine handles the searches you type in the address or search bar, in Settings:

- **DuckDuckGo** (default)
- **Brave Search**
- **Ecosia**
- **Google**
- **Custom**, any number of URL templates you add yourself

When you search, your query is sent as part of the request URL to whichever engine you've selected. If you configure a custom engine, your query is sent to whatever URL you entered, since the app has no way to know what that service does with it. Review that service's own privacy policy before using it.

**Incognito search engine.** You can pick a different search engine for Incognito tabs. By default Incognito uses the same engine as normal browsing. If you pick a different one, your Incognito searches go to that engine instead.

**Searching once with another engine.** The engine button in the search field lets you send a single search to a different engine, including your custom ones. That search goes only to the engine you picked, and your default engine stays the same.

---

## Search Suggestions

When you type in the address or search bar, Clint Gecko shows real-time search suggestions to help you find what you're looking for faster.

You can choose which provider these suggestions come from in Settings:

- **DuckDuckGo** (default), fetched from `https://duckduckgo.com/ac/?q=`
- **Google**, fetched from `https://www.google.com/complete/search?client=firefox&q=`
- **Custom**, any number of URL templates you add yourself

**What this means for your privacy:**
- The text you type is sent only to whichever suggestion provider you've selected, and only to retrieve suggestion results
- Suggestions from your history, bookmarks, open tabs, and homepage favorites are found on your device and never sent anywhere
- No search history, cookies, or personal identifiers from Clint Gecko are included
- Neither provider receives requests associated with your Clint Gecko identity, since the app has none to send
- If you configure a custom suggestions provider, each keystroke you type may be sent to that URL as you type, so only point this at a service you trust

You can also pick a different suggestions provider for Incognito tabs. By default Incognito uses the same provider as normal browsing. If you pick a different one, what you type in Incognito tabs goes to that provider instead.

Your saved search history is completely separate and never sent to DuckDuckGo, Google, or any other service.

You can review DuckDuckGo's privacy policy at https://duckduckgo.com/privacy and Google's privacy policy at https://policies.google.com/privacy

---

## Favicons

Website icons (favicons) are loaded to help identify sites in tabs, history, and bookmarks.

- First, Clint Gecko tries to load the favicon directly from the website
- If unavailable, it falls back to DuckDuckGo's favicon service

When using the fallback service, only the domain name is sent to retrieve the icon. No personal data or browsing history is included.

**High-resolution icons.** Favicons in tabs, the tab strip, history, bookmarks, and suggestions, as well as homepage favorites and home screen shortcuts, use larger icons when available. Incognito tabs never look up high-resolution icons, and favicons from Incognito pages are never saved on your device. To find one, Clint Gecko first checks the website itself for its larger icons and web app manifest. If the site doesn't offer a large enough icon, Clint Gecko asks Google's favicon service (`t3.gstatic.com`) and then DuckDuckGo's favicon service. Only the site's address without any page path (for example, `https://example.com`) is sent to Google, and only the domain name is sent to DuckDuckGo. Found icons are cached on your device.

If you turn off favicons in Data Saver, none of these requests are made.

You can review DuckDuckGo's privacy policy at https://duckduckgo.com/privacy and Google's privacy policy at https://policies.google.com/privacy

---

## Translations

Clint Gecko can translate web pages using the translation engine built into GeckoView, the same one Firefox uses.

- **Translation happens on your device.** The text of the page is translated locally. It's never sent to Mozilla, the developer, or any other translation service.
- **Some files are downloaded from Mozilla.** The engine needs a few files to detect a page's language and to translate it. They're downloaded from Mozilla's servers when they're first needed, or when you download a language yourself in Settings. Your IP address is visible to Mozilla for that request, the same as visiting any website. These requests don't include the page you're translating, your browsing history, or any identifiers from Clint Gecko.
- **Your choices are stored locally.** Your target language, your Always translate and Never translate choices, and the sites you never want translated are kept on your device. Never translate this site isn't available in incognito tabs.
- **You're in control.** You can turn off translation offers, and delete downloaded language files at any time, in the Translations settings under Browser.

You can review Mozilla's privacy notices at https://www.mozilla.org/privacy/

---

## Extensions

Clint Gecko supports browser extensions through Gecko's WebExtensions system. Extensions are optional. None are installed for you, and the app works the same way without them.

**Where extensions come from.**
- You can browse and install extensions from Mozilla's Add-ons site (`https://addons.mozilla.org/android/`), by opening an `.xpi` link on a website, or by installing an `.xpi` file from your device.
- Clint Gecko does not host, review, vet, or endorse any extension. Extensions are written by third parties.

**What you see before installing.**
- Before an extension is installed, Clint Gecko shows the permissions it requests, including which websites it can access and any data collection it declares, and asks you to approve or cancel. Extensions can also ask for extra permissions later, and you'll be asked again.
- You can turn an extension off, remove it, or change its optional permissions at any time from the Extensions screen.
- Gecko may periodically contact Mozilla's Add-ons servers to check for updates to extensions you've installed from there. When it does, your IP address is visible to Mozilla for that request, the same as visiting any website.
- Auto-update is on by default. About every 12 hours, Clint Gecko checks for new versions of your extensions and installs them in the background, and an update that asks for new permissions waits for your approval. You can turn it off, or limit it to Wi-Fi, on the Extensions screen.

**Unverified extensions.** You can also install an extension that Mozilla hasn't reviewed or signed. Clint Gecko warns you first and only installs it if you tap Install anyway. A copy of the extension file is kept inside the app and loaded again every time Clint Gecko starts. Unverified extensions never update on their own, so nobody is contacted to check for updates. Since nobody has checked what an unverified extension does, it carries more risk than one from Mozilla's Add-ons site. Only install one if you trust where it came from.

**Incognito.** Extensions do not run in incognito tabs unless you allow it for that specific extension. You can change this at any time.

**What extensions can do with your data.** Depending on the permissions you grant, an extension can read or change the pages you visit, see your tabs and browsing activity, and send that information over the internet to its own servers. Once you grant a permission, what that extension does with the data is governed by that extension's developer and their privacy policy, not by Clint Gecko and not by this policy. Only install extensions you trust, and only grant permissions you're comfortable with.

**Downloads from extensions.** When an extension starts a download, Clint Gecko handles it with its own download manager, the same as any other download, and the file is saved on your device.

**Where extension data lives.** Installed extensions and the data they store (such as their settings) are kept locally on your device. Clint Gecko does not upload or sync them.

**Different extensions for each profile.** Each profile can have its own set of extensions turned on. This only changes which extensions are active. An extension is installed once, and the data it stores may be shared between profiles.

**Add-on suggestions in setup.** The add-ons step in setup suggests a few popular add-ons from Mozilla's Add-ons site. To show their icons, Clint Gecko loads them from `addons.mozilla.org` when you reach that step and keeps them in the app's cache. An add-on is only downloaded and installed if you tap Add. Your IP address is visible to Mozilla for these requests, the same as visiting any website. No browsing history or identifiers from Clint Gecko are sent along with them.

**Clint Engine Bridge.** Clint Gecko includes one built-in extension, the Clint Engine Bridge, that is part of the app itself. It connects the Gecko engine to Clint Gecko's own features, including Media Capture, Website Blocker, Data Saver, Do Not Track, and popup handling. Because those features need to see page requests, it has broad access to the pages you load, but it only communicates with the app on your device. It does not send anything to the developer or to any server.

---

## Custom Themes

The custom theme editor lets you change the colors used throughout the app. Your themes, including their names and colors, are stored locally on your device. The live preview is drawn on your device as you change colors. Themes are never uploaded, synced, or shared by Clint Gecko. Deleting a theme removes it from the app.

---

## Homepage

You can set a custom URL as your homepage, or customize how the Clint homepage looks, including its header, greeting, quick actions, widgets, tiles, and background. Each profile can have its own homepage settings and favorites. These choices are stored locally on your device.

**Background images.** If you pick your own photo, or a separate photo for the dark theme, Android's photo picker gives Clint Gecko only the image you chose, and a copy is saved inside the app.

**Widgets.** The clock uses your device's time, Continue where you left off shows a tab you already have open, and Active downloads shows your own downloads. They only use data already on your device and make no network requests.

**Favorites.** The tiles and folders in the homepage's Favorites section, their order, and any custom images you pick for them are stored locally on your device. When you pick a custom image, Android's photo picker gives Clint Gecko only the image you chose, and a copy is saved inside the app. Favorites are never uploaded or synced, and they are only included in a backup if you create one yourself. How tile icons are fetched is described in the Favicons section above.

When you open the homepage, Clint Gecko connects to the address you entered the same way visiting any website would, so that site can see your IP address and may use its own cookies and tracking. Only use a homepage you trust.

---

## Long Shot

Long Shot is a small game on the offline page and at `clint://longshot`. It runs entirely inside the app and makes no network requests. Your best score and sound setting are stored on your device. Websites can't open the game or change your score.

---

## Bookmarks

Bookmarks are stored locally on your device only using SQLite. Each profile has its own bookmarks, and exporting them only includes the profile you're using. They are never synced, uploaded, or shared. You can delete them at any time through the app or by clearing app storage.

---

## Backup & Restore

Clint Gecko lets you back up your data into a single file you keep for yourself. You choose which categories to include. Depending on what you select, a backup can contain settings, open tabs and tab groups, homepage favorites and their custom images, downloads, Website Blocker data, cookies, profiles, bookmarks, search history, site permissions, shortcuts, installed extensions along with the data they store, and update settings. Here's how it actually works, in plain terms:

- **You choose where it goes.** When you create a backup, Android's own file picker opens and you pick the folder: your device storage, an SD card, wherever. Clint Gecko doesn't send the file anywhere on its own, and there's no cloud sync tied to it.
- **Password protection is optional, and it's real encryption.** If you set a password, the backup is locked with AES‑256‑GCM, the same kind of encryption used by banks and messaging apps. Your password itself is never used directly. It's run through Argon2id first, which is specifically designed to make password-guessing slow and expensive, even for someone with serious hardware. If you leave the password blank, the backup is saved without encryption, which is convenient but means anyone with the file can read it, so treat it like any other unprotected file.
- **We can't help you recover a lost password.** Because the encryption key comes entirely from your password, and we never store or see that password, there's no "forgot password" option and no backdoor. If it's lost, the backup is gone. Please choose something you'll remember, or write it down somewhere safe.
- **Restoring works the same way in reverse.** You pick a backup file, enter the password if it has one, and everything gets read and restored locally on your device. Nothing is uploaded to check the password or verify the file. It either decrypts correctly or it doesn't.

In short: your backups never leave your control unless you move them somewhere yourself.

**Why we ask for your phone's password or biometric unlock first.** Before you can create or restore a backup, Clint Gecko asks you to confirm it's really you, using your fingerprint, face unlock, or your device PIN/pattern/password, whichever you already use to unlock your phone. This isn't sent anywhere or stored by us; Android checks it locally and just tells the app "yes, this is the device owner." We added this step because a backup can contain sensitive stuff, like saved history and cookies that keep you logged into sites, and we didn't want someone who picks up your unlocked phone to be able to quietly export all of that or overwrite it with a restore in a few taps. It's an extra lock on top of the backup password, not a replacement for it.

---

## Downloads

Files you download are saved directly to your device. Clint Gecko does not upload or transmit downloaded files.

To give a file the right name and extension, Clint Gecko may read the server's response headers and the first few bytes of the file. This check happens on your device and nothing is sent anywhere.

The download manager can split a download into segments, such as the pieces of a streaming video, and fetch them from the website. The website's server sees those requests and your IP address, the same as any download. The progress, segment counts, and average segment size shown in a download's Properties are kept on your device, and so is the download history. When a download needs to be combined into one file, this is done locally on your device, and its progress is tracked on your device.

**Auto mode.** When the number of connections or segments is set to Auto, Clint Gecko remembers the number that worked best for each server, so the next download from it starts at the right speed. It remembers up to 100 servers. Server names are stored as a one-way hash instead of plain text, and this data never leaves your device.

**Download history.** Finished downloads are kept in your Downloads list so you can find them later. You can turn this off for normal tabs and for Incognito tabs separately in the download settings. Both are on by default. When one is off, finished downloads from that mode aren't kept in the list. The files themselves stay on your device either way.

**Download page.** Each download remembers the page it was started from, so you can go back there later if you need a fresh link. This is saved on your device with the rest of your download history. When you update a download's link, Clint Gecko checks the new link using the same browser details, Referer, and cookies the download already uses. The website sees that request the same way it saw the original download.

**Saved locations.** The download folders you save are remembered on your device, along with the access Android gave Clint Gecko to write to them.

**Gallery and other apps.** When a download finishes, Clint Gecko asks Android to add it to the device's media index, the same as other apps that save files. This makes pictures, videos, and music show up in your gallery and in other apps that are allowed to see your media. This also applies to downloads from Incognito tabs. If you don't want a file to show up there, move or delete it after it finishes.

**Notifications and live updates.** Download notifications can show the file name and progress. On Android 16 and newer, active downloads can also show as a live update, with the file name, progress, speed, and time left, in the status bar, on the lock screen, or in the island on supported phones. Live updates are off by default, and you can turn them on in Customize downloads. What shows on your lock screen depends on your phone's lock screen notification settings.

**Playing a video before you download it.** The Play button in the download dialog streams the video from the website using the same browser details, Referer, and cookies as the download. The website sees that request the same way it would see the download.

**Links from other apps.** When another app sends a link to Clint Gecko's download manager, it can include cookies, a browser User-Agent, a Referer, and a file name. Clint Gecko uses them only to download that file from its website and saves them with the download, like any other download.

**Third-party download managers.** You can choose to send downloads to another download manager app instead, such as 1DM or ADM, or any app you pick with Custom app. When you do, Clint Gecko passes that app the link along with the website's cookies, your browser's User-Agent, and the Referer, so downloads that need your login keep working. Cookies can give full access to your account on that website. Once they're passed on, what that app does with them is covered by that app's own privacy policy, not this one. Clint Gecko warns you about this when you pick a download manager, so only choose one you trust. The built-in download manager is the default and doesn't share anything with other apps.

---

## MEGA Downloads

When you open a MEGA file or folder link, Clint Gecko shows a Download from MEGA button. Nothing is sent to MEGA until you tap it. This is on by default, and you can turn it off with Detect MEGA links in the download settings.

- **What MEGA sees.** To read the link, Clint Gecko asks MEGA's servers (`g.api.mega.co.nz`) for the file or folder details using the ID in the link. The files are then downloaded from MEGA's storage servers. MEGA can see your IP address and which file or folder you're getting, the same as when you open the link on their website.
- **The key stays on your device.** The key at the end of a MEGA link is what unlocks the files. It's never sent to MEGA or anywhere else. File names and file contents are decrypted on your device.
- **No account and no uploads.** Clint Gecko doesn't sign you in to MEGA and doesn't upload anything to it.

You can review MEGA's privacy policy at https://mega.io/privacy

---

## Media Capture

Media Capture detects media resources used by websites, such as video, audio, subtitles, and streaming formats like HLS/M3U8 and DASH, and lets you download them directly. For example, when a page plays a video, Media Capture inspects the page and its network requests to find available media streams and lists them as downloadable options. When Media Capture is turned on, it also reads the page's content, such as media players, links, and player settings, to find every available quality and subtitle, not just the one that is playing. Clint Gecko may contact the website to check a found link's size and format, the same way the page itself would. Some sites serve video and audio as separate streams, and where supported, Media Capture can combine a video that has no sound with a separate audio track into a single playable file. Combining happens entirely on your device.

**YouTube.** YouTube protects its videos in a way Media Capture can't save. If you open Media Capture on a YouTube page and the YTDLnis app is installed, Clint Gecko sends the page link to YTDLnis so you can download the video there. Only the link is shared, and what YTDLnis does with it is covered by that app's own privacy policy. If YTDLnis isn't installed, Clint Gecko explains why and can open the YTDLnis download page on GitHub.

All of this detection happens locally on your device, and so does the size filter. Selecting several items and downloading them at once works the same as downloading them one by one. Clint Gecko does not intentionally upload captured media, browsing data, or any information about detected media to an external server.

That said, this privacy statement is not an absolute guarantee of privacy or security. Media Capture works by interacting with webpage content, network requests, Android, the Gecko engine, and other components outside Clint Gecko's control. Websites may use their own tracking, DRM, authentication, or other technologies that affect how Media Capture behaves. Media Capture is provided as-is, and Clint Gecko does not guarantee that it will detect every type of media, prevent websites from tracking you, or provide complete privacy or security while using the feature.

---

## Grabber

Grabber lists the files on a web page so you can download several at once. When you open it from the browser menu, Clint Gecko reads the links on the page you're viewing. For a deeper scan, or when you type a page address, Clint Gecko loads that page and, for scan depths above 1, other pages on the same website, up to 50 pages, to find more files. These requests are sent from your device straight to the website, the same way the page itself would load, and they include your user agent and the cookies of the profile or Incognito session you opened Grabber from. Clint Gecko may also contact a website to check the size of a file and to show a preview of an image, video, audio, or subtitle file. Sites blocked by Website Blocker are skipped.

The file types you choose, your custom extensions, and your view and filter choices are saved on your device. The results of a scan stay on your device and are not saved after you close Grabber. Files you download follow the rules in the Downloads section above. Clint Gecko does not send scan results or page addresses to any server of its own.

---

## Video Player

Clint Gecko's video player shows its own controls over videos on websites.

- **The video still comes from the website.** The player works with the video the page is already playing. It doesn't record, copy, or upload it.
- **Switching quality or audio.** If Media Capture found other versions of a video, picking one loads that stream straight from the website. The website sees that request the same way it would see the page loading it.
- **Your settings stay on your device.** Your player settings, the screen fit you picked, and the brightness and volume you last set (if you turn on Remember brightness and volume) are stored locally.
- **Picture-in-picture uses Android's own feature.** Its controls are handled by your device, and nothing is sent anywhere.

---

## Play with Lucky

Lucky is a separate video player app from the same developer. Clint Gecko can send a video to it when you tap Play with Lucky.

- **Nothing is sent until you tap.** Clint Gecko only passes a video to Lucky when you choose Play with Lucky from Media Capture or its video preview, the download dialog, a finished download, or a video link's menu.
- **What Lucky receives.** Clint Gecko passes Lucky the video's link, the page title, your browser's User-Agent, the Referer, the website's cookies, the request headers, and your position in the video, so Lucky can play it the way the page did. Cookies can give full access to your account on that website, so only send videos you're okay sharing with Lucky.
- **After that, it's Lucky's job.** What Lucky does with this information is covered by Lucky's own privacy policy, not this one. Lucky is free and open source.
- **Checking if Lucky is installed.** Clint Gecko looks on your device for the Lucky app to decide whether to show the install prompt. Nothing about it is sent anywhere.
- **Getting Lucky.** The Get Lucky and Update Lucky buttons open Lucky's releases page on GitHub in your browser. Your IP address is visible to GitHub for that request, the same as visiting any website.

---

## Custom Tabs

Other apps can ask Clint Gecko to open a link inside the app you're using, through Android's Custom Tabs.

- **The page loads like a normal tab.** It uses your Default profile's cookies and site data. It isn't Incognito.
- **Nothing is sent back to the other app.** Clint Gecko doesn't preload links an app says you might open, and it doesn't send the app any information about the pages you visit.
- **The other app knows the link it opened**, since it's the one that sent it to Clint Gecko.
- **Downloads, file uploads, and Desktop site work like in a normal tab.** Downloads go through Clint Gecko's download manager and are saved where you choose. Files you pick to upload go only to the website that asked for them. Your Desktop site choice is saved on your device for that site.

---

## Pop-ups

When a website tries to open a pop-up to another site, Clint Gecko can ask you first with the popup alert.

- **Let extensions handle popups** is on by default. If you have an extension that can block web requests installed, such as uBlock Origin, a pop-up to another site starts loading in the background first so the extension can decide whether to block it. If it isn't blocked, it opens without asking. This means the pop-up's website can be contacted before you see it, the same as in Firefox.
- **Without such an extension, or with this setting off,** the popup alert asks you first, and nothing loads until you allow it.
- **Pop-ups open in the window the website created,** so the page that opened a pop-up can still talk to it. This is how sign-in pop-ups like Sign in with Google work, and it's the normal behavior of web browsers.

---

## Background Playback

Background playback keeps audio and video playing when you leave Clint Gecko, switch to another app, or turn off the screen. You can turn it on or off in Settings.

- **A media notification appears while something plays.** It shows playback controls and, when the page provides them, details about what's playing, such as the title, artist, album, and artwork. In incognito tabs, the notification shows a generic title instead of what you're playing.
- **Those details are shared with Android only.** They are passed to Android's media system so your notification shade, lock screen, headphones, car, or watch can show and control playback. Depending on your device, other apps or connected devices that Android allows to read media sessions may be able to see them too. Clint Gecko doesn't send them anywhere else.
- **Nothing is recorded or uploaded.** Clint Gecko doesn't capture, store, or transmit the audio or video being played. The page streams it to your device the same way it would with the app open.
- **It runs as a foreground service.** This is how Android allows media to keep playing while the app isn't on screen. Websites keep loading and may keep communicating with their own servers while media plays in the background, exactly as they would in the foreground.

---

## Background Behavior and Memory Management

To save battery and memory, Clint Gecko pauses pages when you switch to another app or turn off the screen, and resumes them when you return. Tabs that are playing audio or video stay active so playback continues, and they pause again when the media finishes.

- **Tabs may be hibernated.** When your device is low on memory, background tabs, and in severe cases the active tab while the app is in the background, are put into hibernation to free memory. Pinned tabs are kept loaded longer than other tabs. A hibernated tab reloads when you return to it, so the website may be contacted again at that point.
- **Tabs load when you open them.** Tabs you haven't opened since the app started don't load in the background at startup. No requests are made for them until you open them.
- **Cached images may be cleared.** When memory becomes critically low, cached images are cleared.
- **All of this happens on your device.** Nothing about your tabs or memory use is sent to the developer or to any server.

---

## Website Blocker

Website Blocker lets you block entire categories of sites (gambling, malware, piracy, pornography, scams, and social media) at the domain level.

- **Downloading category lists requires network access.** When you enable a category, Clint Gecko downloads that category's host list directly from the HaGeZi DNS Blocklists on GitHub (`raw.githubusercontent.com`). This means your device's IP address is visible to GitHub for that request, the same as visiting any website. No personal data, browsing history, or identifiers from Clint Gecko are sent along with it.
- **Everything else happens locally.** Once downloaded, host lists are compiled into a local blocking engine entirely on your device. Checking whether a site should be blocked never involves a network request or a third-party server.
- **Custom websites you add yourself** are stored locally on your device and are never uploaded anywhere.
- **Older lists are removed when the sources change.** When an update moves a category to a new source, Clint Gecko turns the old categories off, deletes the old downloaded lists and the blocking data compiled from them, and shows you a one-time message about it. Nothing is downloaded again until you turn a category on and apply it.
- You can review exactly which sources are used in `Attribution.md` in the app's repository.

Website Blocker works at the domain level. It is not a full ad and tracker filtering system, and it doesn't inspect page content or hide page elements.

---

## Update Checks

The GitHub build of Clint Gecko can check for new versions. By default it checks each time the app starts, and you can turn that off or skip the check on mobile data in Settings.

- **What's requested.** The app downloads a small file from `raw.githubusercontent.com` that lists the latest stable or beta version. Your IP address is visible to GitHub for that request, the same as visiting any website. No personal data, browsing history, or identifiers from Clint Gecko are sent along with it.
- **Updates are your choice.** If a new version is found, you decide whether to download it. Before an update can be installed, Clint Gecko checks on your device that the downloaded file is a valid APK and discards it if it isn't. Installing it uses Android's own installer.
- **The FOSS build has no update checker** and makes no update requests.

Similarly, the app's pages that show this policy, the Terms of Service, the changelog, supporters, and attributions load the latest copy of those documents from the project's GitHub repository when you open them.

---

## Shortcuts

Shortcuts let you add a website to your home screen. Here's how they handle your data:

- **Shortcut data is local.** A shortcut's name, URL, icon, frameless setting, profile, folder, custom settings, and how often and when you last opened it are stored on your device. They are never uploaded or synced anywhere by Clint Gecko.
- **Shortcut icons may be fetched in high resolution.** When you add a shortcut, Clint Gecko looks for a sharper icon as described in the Favicons section above.
- **Shortcuts can use the website's app details.** When you create a shortcut, Clint Gecko uses the website's web app manifest, which the page already offers to your browser, to pick the site's name, best icon, theme color, and share address. If you set your own icon, it's stored on your device and nothing about it is uploaded.
- **Custom settings stay with the shortcut.** Settings such as a custom user agent, text size, screen orientation, separate notifications, or turned-off extensions apply only while that shortcut is open. The website sees a custom user agent the same way it sees any other.
- **Require unlock and Block screenshots work on your device.** Require unlock uses the same Android check as App lock, and Clint Gecko only receives a yes or no.
- **Share to a shortcut.** Shortcuts appear as targets in Android's share sheet. When you pick one, the text or link you shared is placed in the shortcut's share address and opened in that shortcut, so that website receives it. Nothing is sent until you pick the shortcut.
- **Shortcuts in your launcher and share sheet.** Your most used shortcuts, along with New tab and New incognito tab, are shown to Android so your launcher can list them when you long press the Clint icon, and so the share sheet can offer them. Your launcher and Android handle them from there.
- **The home screen icon belongs to your launcher.** Clint Gecko asks Android to place the icon, and your launcher handles it from there.
- **Opening a shortcut loads the website.** It connects to the site the same way visiting the page normally would.
- **Deleting a shortcut removes its data from the app.** Its icon may stay on your home screen until you remove it yourself.

---

## Home Screen Widgets

Clint Gecko offers widgets for your home screen: a search bar, a search bar with actions, bookmarks, downloads, quick actions, recent pages, and shortcuts.

- **Widgets are built on your device.** They show information Clint Gecko already keeps locally, such as your bookmarks, homepage favorites, recent history, active downloads, and shortcuts. Nothing is uploaded or sent anywhere to fill a widget.
- **Your launcher shows them.** Android and your launcher draw widgets on your home screen, so anyone who can see your home screen can see what they show, like page titles or file names. Only add widgets you're comfortable showing there.
- **Each widget remembers its own settings.** A bookmarks widget remembers which folder or favorites it shows and whether it's a list or a grid. These choices are stored on your device.
- **Icons in widgets** come from the favicons Clint Gecko has already saved, or are looked up as described in the Favicons section above.
- **Incognito and parental controls.** Incognito tabs never appear in widgets. The recent pages widget stays empty while parental controls lock History.
- **The search bar widgets** open Clint Gecko with what you type, and voice search uses the microphone only after you tap it, as described under App Permissions.

---

## App Icon

You can choose a different icon for Clint Gecko in the look and feel settings. Your choice is stored on your device, and Android and your launcher handle how the icon is shown.

---

## Autofill

Clint Gecko can work with the Android autofill service you've chosen on your device, such as a password manager, to fill in forms. Any saved passwords or form data live in that autofill service, not in Clint Gecko. Clint Gecko does not store, read, or transmit them, and what that service does with your data is covered by its own privacy policy. You can turn autofill off in Settings.

---

## Website Permissions

Clint Gecko allows websites to request access to certain device features. These permissions are fully controlled by you and can be configured in **Site Settings**.

When a website requests access, you can choose how the browser handles it:

- **Ask first.** The browser shows a prompt every time a website asks for access. This is the default.
- **Always deny.** Every request for that permission is blocked automatically without asking you.
- **Always allow.** Every request for that permission is granted automatically without asking you.

### Available Website Permissions

Websites may request access to:

- **Camera** for taking photos or recording video directly from websites
- **Microphone** for voice input, calls, or audio recording on websites
- **Location** for location based services such as maps or nearby results
- **Notifications** so websites can send you push notifications if you allow them
- **Clipboard** when a website wants to read text from your clipboard, for example to let you paste into a form with one tap

### Site Exceptions

You can define site-specific exceptions that override the default behavior.

- Each website can have its own permission rule
- These overrides take priority over global settings
- If you select "Don't ask again" when responding to a prompt, the website is automatically added to Site Exceptions
- Each profile keeps its own site exceptions

You can manage or remove these exceptions anytime from Site Settings or from the site information sheet.

---

## App Permissions

Clint Gecko requests the following permissions:

## Internet & Network
- **INTERNET** – Lets the app load websites, download files, install extensions, and check for updates.
- **ACCESS_NETWORK_STATE** – Checks if you're connected to the internet (Wi‑Fi or mobile data) so downloads can pause when offline and resume when reconnected.

## Storage & Downloads
- **WRITE_EXTERNAL_STORAGE** – Saves downloaded files to your Downloads folder. *(Android 9 and below only)*
- **POST_NOTIFICATIONS** – Shows download progress, completion, and failure alerts, the media controls for background playback, and the notification that closes your Incognito tabs, in your notification bar.
- **POST_PROMOTED_NOTIFICATIONS** – Lets active downloads show as a live update in the status bar, on the lock screen, or in the island on Android 16 and newer.
- **REQUEST_INSTALL_PACKAGES** – Installs APK files downloaded from the download screen and installing updates from GitHub.
- **SCHEDULE_EXACT_ALARM** – Download Scheduler
- **MANAGE_EXTERNAL_STORAGE** – Allow the download manager to write directly to a custom location without requiring SAF (exclusively available in the GitHub Release).

## Camera & Audio
- **CAMERA** – Used when a website asks you to upload a photo and you choose to take one with your camera, or when a website requests camera access for video calls.
- **RECORD_AUDIO** – Used for the voice search button in the browser, and when a website requests microphone access for voice or video calls.
- **MODIFY_AUDIO_SETTINGS** – Required for WebRTC voice/video calls on websites. The engine needs this to manage audio routing during a call.

## Location
- **ACCESS_FINE_LOCATION** – Used when a website asks for your precise location, e.g., to show nearby places or get directions.
- **ACCESS_COARSE_LOCATION** – Same as above, but used as a fallback when only approximate location is available.

## App & System Integration
- **QUERY_ALL_PACKAGES** – Detects which apps on your device can handle special links, like opening a phone number in your dialer or a store link in the Play Store, and finds download manager apps you can send downloads to.
- **FOREGROUND_SERVICE** – Keeps downloading files and playing media even when you switch to another app.
- **FOREGROUND_SERVICE_DATA_SYNC** – Works with `FOREGROUND_SERVICE` to tell Android the background activity is a file download.
- **FOREGROUND_SERVICE_MEDIA_PROCESSING** – Works with `FOREGROUND_SERVICE` to tell Android the background activity is processing a downloaded video stream, such as combining its segments into a single file.
- **FOREGROUND_SERVICE_MEDIA_PLAYBACK** – Works with `FOREGROUND_SERVICE` to tell Android the background activity is audio or video playback, so background playback keeps running with the app closed or the screen off.
- **RUN_USER_INITIATED_JOBS** – Lets downloads you start run as user-initiated data transfers on Android 14 and newer, which Android lets run longer than other background work.

## Security
- **USE_BIOMETRIC** – Lets App lock and the backup confirmation ask Android to verify you with your fingerprint, face, or screen lock. Android does the check, and Clint Gecko only receives a yes or no.

## Power & Background
- **REQUEST_IGNORE_BATTERY_OPTIMIZATIONS** – Prevents Android from pausing downloads when the device is in battery saver or Doze mode.
- **WAKE_LOCK** – Prevents your device from sleeping while a download is in progress so files don't get stuck halfway.
- **RECEIVE_BOOT_COMPLETED** – Checks for unfinished downloads after your device restarts and resumes them automatically.

No permission is used for tracking or data collection.

---

## Crash Logs

If the app crashes, Clint Gecko saves a crash log on your device so you can look at it in Debug & Crash Reports. This includes crashes caused by the Gecko engine. Engine crashes are saved locally in the same way, and the engine's own crash reporting to Mozilla stays turned off. These logs stay on your device. Nothing is sent automatically. If you want to report a bug, you choose whether to copy a log and share it on GitHub or with the developer. Crash logs can include technical details about your device and the app's state, so look through a log before sharing it. You can delete saved logs at any time from Settings.

---

## Data Retention and Deletion

Since no personal data is collected by the developer, there is nothing to delete on our servers. All local data (history, bookmarks, downloads, extensions and their data, etc.) is stored on your device. This includes your custom themes, homepage choices, shortcuts and their custom settings, widget settings, privacy settings, recently closed tabs, recent Find in page searches, and parental controls settings. You can delete any or all of it at any time through the app's settings, with Delete browsing data, with Clear data on exit, or by clearing the app's storage in your device settings.

---

## Children's Privacy

Clint Gecko does not knowingly collect any personal information from anyone, including children under the age of 13. The app has no accounts, no sign‑ins, and no data transmission to the developer. If you are a parent or guardian and believe your child has used the app in a way that concerns you, you may contact us, but note that no data has been collected by us.

---

## Third-Party Services

Clint Gecko does not include analytics, advertising, or tracking SDKs.

However, the search engine or services you choose (such as DuckDuckGo, Brave Search, Ecosia, Google, or a custom one you configure) may collect data according to their own privacy policies. Clint Gecko has no control over those services. Additionally:

- The search suggestions feature uses DuckDuckGo's or Google's public suggestion API, or a custom one you configure, depending on which provider you've selected.
- The favicon fallback feature uses DuckDuckGo's public API, and high-resolution icons may also use Google's favicon service, as described above.
- If you turn on Secure DNS, the domain names of the sites you visit are sent to the DNS provider you choose (Cloudflare, Google, Quad9, or a custom one), as described above.
- Translation files are downloaded from Mozilla, as described above. Pages are always translated on your device.
- The tracker lists used by Enhanced Tracking Protection may be updated from Mozilla's servers, as described above.
- Website Blocker list downloads and update checks are fetched from GitHub, as described above.
- MEGA downloads contact MEGA's servers, as described above.
- If you tap Play with Lucky, the Lucky app receives the video's link, cookies, and headers, as described above. It has its own privacy policy.
- If you choose a third-party download manager, it receives the link, cookies, User-Agent, and Referer for each download you send it, as described above. That app has its own privacy policy.
- The add-ons step in setup loads add-on icons from Mozilla's Add-ons site, as described above.
- Apps that open links in Clint Gecko through Custom Tabs know which link they sent, as described above.
- On YouTube pages, Media Capture can pass the page link to the YTDLnis app, which has its own privacy policy.
- Extensions you install, and Mozilla's Add-ons site when you browse it, are run by third parties with their own privacy policies.
- The GeckoView engine is developed by Mozilla and may contact Mozilla's servers for engine features Clint Gecko doesn't disable, as described above.

---

## Changes to This Policy

Any updates to this privacy policy will be reflected in this document on the GitHub repository. The app always links to the latest version. Your continued use of the app after changes means you accept the updated policy.

---

## Open Source

Clint Gecko is fully open source. You can review the source code to verify how the app works at:
https://github.com/jhaiian/ClintGecko

---

## Contact

If you have questions about this privacy policy, you can reach the developer at `jhaiian@proton.me` or through the community Discord at https://discord.gg/4kUe4yPQ32
