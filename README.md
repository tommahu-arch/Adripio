# Adripio
Adripio is a personal fork of [HeliBoard](https://github.com/HeliBorg/HeliBoard), a privacy-conscious and customizable
open-source keyboard based on AOSP / OpenBoard. Like HeliBoard it does not use the internet permission, and thus is 100% offline.

Adripio is licensed under GPL-3.0 like HeliBoard. Original copyright and license notices are kept, and modified files are
marked as modified. Everything that is not listed under [Differences from HeliBoard](#differences-from-heliboard) is
HeliBoard, and its documentation (wiki, [layouts.md](layouts.md)) applies.

[<img src="https://user-images.githubusercontent.com/663460/26973090-f8fdc986-4d14-11e7-995a-e7c5e79ed925.png" alt="Get APK from GitHub" height="80">](https://github.com/tommahu-arch/Adripio/releases/latest)

## Table of Contents

- [Differences from HeliBoard](#differences-from-heliboard)
- [Features of HeliBoard](#features-of-heliboard)
- [Building](#building)
- [Contributing](#contributing-)
   * [Reporting Issues](#reporting-issues)
   * [Translations](#translations)
   * [To Community](#to-community)
   * [Code Contribution](CONTRIBUTING.md)
- [Links](#links)
- [License](#license)
- [Credits](#credits)
  * [Funding](#funding)

# Differences from HeliBoard

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/15.png" alt="Adripio floating keyboard with the PC AZERTY layout, function and number rows, and secondary hints" width="700">
</p>

*Floating keyboard on the right-side handle bar, `pcazerty_fr` layout with function and number rows, and secondary hints (top left of the keys).*

**Identity**
- Package `io.adrip.keyboard`, app name "Adripio". It installs next to HeliBoard and does not replace it, and the two do not
  share settings or data. The Kotlin / Java package stays `helium314.keyboard`, so merging upstream stays easy.
- Debug and release builds use the same package, name and signing key, so any APK updates the installed one in place and keeps its data.
- Own icons for Adripio and Adripio Ink (`art/make_icons.py`).

**Languages & Layouts**
- Long press a language to create another layout for it: pick one of the available layouts, or "Custom layout…", which copies
  the layout of that row under a name you choose. Each one is a separate entry with its own on / off switch.
- Long press an entry you added to rename its custom layout, or to delete it (after a confirmation).

**PC AZERTY fr layout (`pcazerty_fr`)**
- Standard, shift and AltGr characters of a French PC keyboard, taken from the xkb `fr` layout. AltGr characters are popups,
  and the small hint on a key shows the shifted (or AltGr) character.
- PC style row offsets: Tab, Caps lock, Backspace and Del keys, with `Q` and `W` offset as on a PC.
- Comes with a PC style functional layout (`functional_keys_pc`), used automatically with this layout: narrow Shift keys,
  Ctrl / Meta / Alt in the bottom row, and `←` `↓` `→` with `↑` above `↓`.
- Add it from the long-press menu of a Latin script language ("Create another layout for this language").

**Per language options** (language settings screen)
- Show the number row for this language only, overriding the general setting.
- Number row per language, as an extra row: "Show number row" (0–9) or "Show number row with dot" (adds a `.` after `0`).
- The default functional keys layout is always the phone one, never the tablet one.
- Optional extra rows above the keyboard: function keys (Esc, F1–F12) and "SSH keys" (Esc, Tab, Ctrl, Alt, Meta, arrows).
  The rows are layout files in `assets/layouts/extra_rows`.
- The "Fn" toolbar key shows or hides the function keys row of the current language.
- The floating key shows what it does: dots to float the keyboard, a down arrow to dock it.
- Step aside from text fields (Settings > Preferences, on by default): a floating keyboard that would cover the text field
  moves above or below it, and returns to your position afterwards. Only in apps that report where the field is.

**Bars above the keys** (Settings > Toolbar)
- Separate suggestion bar: suggestions get their own bar, and the toolbar stays visible.
- Shortcut bar: an extra bar with the keys of your choice, which never changes.
- Bar order: choose the order of the suggestion bar, toolbar and shortcut bar.

**Keys and input**
- Shift + a cursor movement key (arrows, home, end, page up / down) extends the selection while shift is on, like on a hardware keyboard.
- Forward delete: a key with `"code": -9` in a custom layout deletes the character after the cursor.
- The standard number row has a `.` key after `0`.

**Handwriting** (companion app "Adripio Ink" + Settings > Preferences > Handwriting pad)
- Write with a pen (e.g. S Pen) on a pad that replaces the keys, also inside the floating keyboard. The text is recognized on the device
  and typed into the text field a moment after you lift the pen. Fingers and palms are ignored.
- The recognition is done by the separate app **Adripio Ink** (`io.adrip.keyboard.ink`, in the releases, signed with the same key). It uses
  Google ML Kit digital ink recognition and needs the `INTERNET` permission, only to download a language model (about 25 MB per language) once.
  After that it works offline. The keyboard itself has no `INTERNET` permission and does not contain any Google library. Only apps signed with
  the same key can talk to the companion. Install it, open it, and download the languages you want: the pen key appears in the toolbar (pinned,
  and in the toolbar behind the `>` button) as soon as one model is there. While the pad is showing, the key is a keyboard that brings back the keys.
- Alternatives: after each recognition the other candidates are shown (in several rows if needed) and replace the text with a tap. "erase" deletes
  the last recognized text, again and again to step back.
- Sections of the pad, which can be switched on and off and reordered (Settings > Preferences > Handwriting pad): quality of life toolbar
  (keyboard, Del, space with cursor swipe, backspace, enter), punctuation and symbols bar, language bar (separate model per language, not mixed),
  recognition pad. The keyboard key of the toolbar adds the keys below the pad, centered, with their own saved size.
- The pad has its own floating size, separate from the keyboard's. The last input method (pad or keys) is remembered.

**Floating keyboard** (Settings > Preferences > Floating keyboard)
- The handle bar can be at the top, bottom, left or right (default: right). The resize handle is a small square in the chosen
  corner (default: top right) and the rest of the bar moves the keyboard. Resizing keeps the opposite corner fixed.
- A bar at the left or right edge keeps a gap to the screen edge so the system back gesture does not block it.

**Hints and rows**
- "Show secondary hint" (Settings > Preferences): a second small hint in the top left corner of a key, the popup key after the normal
  hint (e.g. `¤` on `$` when `£` is the hint). Not shown on the number, function and SSH rows. Its color can be set separately
  (Settings > Appearance), by default it is the same as the other hints.
- The text of rows lower than a normal row (e.g. the number row at 50%) shrinks with the row.
- The number row shows symbols only on a single shift, caps lock keeps the digits.

**Other**
- Floating button: tap hides or shows the keyboard, double tap switches between fixed and floating, long press opens the keyboard picker
  (Settings > Floating button).

# Features inherited from HeliBoard
<ul>
  <li>Add dictionaries for suggestions and spell check</li>
  <ul>
    <li>build your own, or get them  <a href="https://codeberg.org/Helium314/aosp-dictionaries#dictionaries">here</a> (quality may vary)</li>
    <li>additional dictionaries for emojis or scientific symbols can be used to provide suggestions (similar to "emoji search")</li>
    <li>note that for Korean layouts, suggestions only work using <a href="https://github.com/openboard-team/openboard/commit/83fca9533c03b9fecc009fc632577226bbd6301f">this dictionary</a>, the tools in the dictionary repository are not able to create working dictionaries</li>
  </ul>
  <li>Customize keyboard themes (style, colors and background image)</li>
  <li>Emoji search (inline and separate, requires <a href="https://codeberg.org/Helium314/aosp-dictionaries">emoji dictionary</a>)</li>
  <ul>
    <li>can follow the system's day/night setting on Android 10+ (and on some versions of Android 9)</li>
    <li>can follow dynamic colors for Android 12+</li>
  </ul>
  <li>Customize keyboard <a href="https://github.com/HeliBorg/HeliBoard/blob/main/layouts.md">layouts</a> (only available when disabling <i>use system languages</i>)</li>
  <li>Customize special layouts, like symbols, number,  or functional key layout</li>
  <li>Multilingual typing</li>
  <li>Glide typing (<i>only with closed source library</i> ☹️)</li>
  <ul>
    <li>library not included in the app, as there is no compatible open source library available</li>
    <li>can be extracted from GApps packages ("<i>swypelibs</i>"), or downloaded <a href="https://github.com/erkserkserks/openboard/tree/46fdf2b550035ca69299ce312fa158e7ade36967/app/src/main/jniLibs">here</a> (click on the file and then "raw" or the tiny download button)</li>
  </ul>
  <li>Clipboard history</li>
  <li>One-handed mode</li>
  <li>Split keyboard</li>
  <li>Number pad</li>
  <li>Backup and restore your settings and learned word / history data</li>
</ul>

For [FAQ](https://github.com/HeliBorg/HeliBoard/wiki/FAQ), [hidden features](https://github.com/HeliBorg/HeliBoard/wiki/9.-Hidden-features) and more information about the app and features, please visit the [wiki](https://github.com/HeliBorg/HeliBoard/wiki)

# Building
JDK 17, Android SDK (platform 37) and NDK 28.0.13004108 (native code) are needed.
`./gradlew assembleDebug` or `./gradlew assembleRelease`, the APK ends up in `app/build/outputs/apk/<type>/`.
Release builds are signed with the key from a `keystore.properties` file in the repository root (not part of the repository);
without it the release APK is unsigned and debug builds use the default debug key.
Upstream changes are merged with `git fetch upstream && git merge upstream/main`.

# Contributing ❤

## Reporting Issues

Adripio is a personal fork. Problems with features that come from HeliBoard are best reported to [HeliBoard](https://github.com/HeliBorg/HeliBoard/issues), after checking that they also happen there. For things that are specific to Adripio (see [Differences from HeliBoard](#differences-from-heliboard)) open an issue in the [Adripio repository](https://github.com/tommahu-arch/Adripio/issues).

Before opening a new issue, be sure to check the following:
 - **Does the issue already exist?** Make sure a similar issue has not been reported by browsing [existing issues](https://github.com/HeliBorg/HeliBoard/issues?q=). Please search open and closed issues. In case of feature requests you could also check the [FAQ](https://github.com/HeliBorg/HeliBoard/wiki/FAQ) and [hidden features](https://github.com/HeliBorg/HeliBoard/wiki/9.-Hidden-features).
 - **Is the issue still relevant?** Make sure your issue is not already fixed in the latest version of HeliBoard.
 - **Is it a single topic?** If you want to suggest multiple things, open multiple issues.
 - **Did you use the issue template?** It is important to make life of our kind contributors easier by avoiding issues that miss key information to their resolution.
 - **Is it written by a human?** Do not use LLMs or similar to generate issues. Having LLMs help with translation or similar is acceptable, but must be disclosed. See also [AI_USAGE.md](AI_USAGE.md)
Note that issues that that ignore part of the issue template will likely get treated with very low priority, as often they are needlessly hard to read or understand (e.g. huge screenshots, not providing a proper description, or addressing multiple topics). Blatant violation of the guidelines may result in the issue getting closed.

If you're interested, you can read the following useful text about effective bug reporting (a bit longer read): https://www.chiark.greenend.org.uk/~sgtatham/bugs.html

## Translations
Translations can be added using [Weblate](https://translate.codeberg.org/projects/heliboard/). You will need an account to update translations and add languages. Add the language you want to translate to in Languages -> Manage translated languages in the top menu bar.
Updating translations in a PR will not be accepted, as it may cause conflicts with Weblate translations.

Some notes on translations
* when translating metadata, translating the changelogs is rather useless. It's available as it was requested by translators.
* the `hidden_features_message` is horrible to translate with Weblate, and serves little benefit as it's just a copy of what's already in the wiki: https://github.com/HeliBorg/HeliBoard/wiki/9.-Hidden-features. It's been made available in the app on user request/contribution.

## To Community
There is the [discussions on GitHub](https://github.com/HeliBorg/HeliBoard/discussions), or if you prefer a more open network there is [Lemmy](https://lemmy.world/c/Heliboard).
You can share your themes, layouts and dictionaries with other people:
* Themes can be saved and loaded using the menu on top-right in the _adjust colors_ screen
  * you can share custom colors in a separate [discussion section](https://github.com/HeliBorg/HeliBoard/discussions/categories/custom-colors)
  * there are theme collections available at [Star-Trowa/heliboard-themes](https://github.com/Star-Trowa/heliboard-themes) and [PickleHik3/droid-tings](https://github.com/PickleHik3/droid-tings)
* Custom keyboard layouts are text files whose content you can edit, copy and share
  * this applies to main keyboard layouts and to special layouts adjustable in advanced settings
  * see [layouts.md](layouts.md) for details
  * you can share custom layouts in a separate [discussion section](https://github.com/HeliBorg/HeliBoard/discussions/categories/custom-layout)
  * [Roccobot's Layout Maker](https://roccobot.github.io/HeliBoard-RLM/) is a browser-based editor for json layout files
* Creating dictionaries is a little more work
  * first you will need a wordlist in the format from [here](https://codeberg.org/Helium314/aosp-dictionaries/src/branch/main/wordlists/sample.combined) and in the repository readme
    * you can load the wordlist dictionary directly in HeliBoard like you would load a dictionary, but other AOSP keyboard forks will likely need the .dict file
  * then you need to compile the dictionary using [external tools](https://github.com/remi0s/aosp-dictionary-tools)
    * when you want to add the dictionary to the [repository](https://codeberg.org/Helium314/aosp-dictionaries/), no need to compile to a .dict file
  * the resulting file (and ideally the wordlist too) can be shared with other users
  * note that there will not be any further dictionaries added to this app, but you can add dictionaries to the [dictionaries repository](https://codeberg.org/Helium314/aosp-dictionaries)

## Code Contribution
See [Contribution Guidelines](CONTRIBUTING.md)

# Links
* Info
  * [Wiki](https://github.com/HeliBorg/HeliBoard/wiki), including FAQ, help on customizing layouts, and gesture data gathering
  * [Layout documentation](layouts.md) (more technical info regarding layout customization)
  * [For creating custom dictionaries](https://codeberg.org/Helium314/aosp-dictionaries#wordlist-information) (see also top of the linked readme)
* Community
  * [Lemmy](https://lemmy.world/c/Heliboard)
  * [Reddit](https://www.reddit.com/r/HeliBoard)
  * GitHub [discussions](https://github.com/HeliBorg/HeliBoard/discussions)
* Other
  * [Translations](https://translate.codeberg.org/projects/heliboard/)
  * [Dictionaries](https://codeberg.org/Helium314/aosp-dictionaries)
  * [k3lp](https://codeberg.org/k3lp/k3lp) is a WIP library for keyboard layout parsing that will be implemented in HeliBoard when ready (created by [FlorisBoard](https://github.com/florisboard/florisboard/) maintainers)
  * [swipe-o-scope](https://codeberg.org/eclexic/swipe-o-scope) for visualizing gesture data as created when using gesture data gathering

# License

Adripio (as a fork of HeliBoard, which is a fork of OpenBoard) is licensed under GNU General Public License v3.0.

 > Permissions of this strong copyleft license are conditioned on making available complete source code of licensed works and modifications, which include larger works using a licensed work, under the same license. Copyright and license notices must be preserved. Contributors provide an express grant of patent rights.

See repo's [LICENSE](/LICENSE) file.

Since the app is based on Apache 2.0 licensed AOSP Keyboard, an [Apache 2.0](LICENSE-Apache-2.0) license file is provided.
The icon is licensed under [Creative Commons BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). A [license file](LICENSE-CC-BY-SA-4.0) is also included.

# Credits
- Icon by [Fabian OvrWrt](https://github.com/FabianOvrWrt) with contributions from [The Eclectic Dyslexic](https://github.com/the-eclectic-dyslexic)
- [OpenBoard](https://github.com/openboard-team/openboard)
- [AOSP Keyboard](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/)
- [LineageOS](https://review.lineageos.org/admin/repos/LineageOS/android_packages_inputmethods_LatinIME)
- [Simple Keyboard](https://github.com/rkkr/simple-keyboard)
- [Indic Keyboard](https://gitlab.com/indicproject/indic-keyboard)
- [FlorisBoard](https://github.com/florisboard/florisboard/)
- Our [contributors](https://github.com/HeliBorg/HeliBoard/graphs/contributors)

## Funding

Adripio is a personal project and does not receive any funding.

The upstream project, HeliBoard, is funded through [NGI Mobifree Fund](https://nlnet.nl/mobifree), a fund established by [NLnet](https://nlnet.nl) with financial support from the European Commission's [Next Generation Internet](https://ngi.eu) program (see the [NLnet project page](https://nlnet.nl/project/GestureTyping)), and benefits from donations provided by many of its users. That funding and those donations support HeliBoard, not this fork.
