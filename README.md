<div align="center">
  <p><a href="https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"><img src=".github/readme/icon.png" alt="Rafeeq app icon: Arabic calligraphy on an ivory eight-pointed star over teal" width="112" height="112"></a></p>
  <h1>Rafeeq: Quran &amp; Prayer Times</h1>
  <p>Prayer times for your city, the complete Quran with translation and recitation, and the Qibla.<br>One free, open-source app with no ads and no account, in English and Urdu.</p>
  <p><a href="https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"><img src=".github/readme/google-play.svg" alt="Get it on Google Play" width="220" height="60"></a></p>
</div>

<p align="center" id="screenshots"><a href="store/appstore/iphone/01.png"><img src=".github/readme/row/01.jpg" alt="Never miss a prayer again: Rafeeq's Home in a hand, with the Ramadan countdown, the time until Maghrib and the day's prayers." width="25%" align="middle"></a><a href="store/appstore/iphone/02.png"><img src=".github/readme/row/02.jpg" alt="Prayer times for Lahore, from Fajr to Isha, with a bell beside each." width="25%" align="middle"></a><a href="store/appstore/iphone/03.png"><img src=".github/readme/row/03.jpg" alt="Surah Yaseen in the reader, with a play button and a translation under every ayah." width="25%" align="middle"></a><a href="store/appstore/iphone/04.png"><img src=".github/readme/row/04.jpg" alt="A page of the 16 line IndoPak Quran, as it is printed." width="25%" align="middle"></a><br><a href="store/appstore/iphone/05.png"><img src=".github/readme/row/05.jpg" alt="The Qibla compass says how far to turn to face the Kaaba." width="25%" align="middle"></a><a href="store/appstore/iphone/06.png"><img src=".github/readme/row/06.jpg" alt="The Namaz guide, with the rakats of the daily prayers." width="25%" align="middle"></a><a href="store/appstore/iphone/07.png"><img src=".github/readme/row/07.jpg" alt="Searching for fajr finds the prayer time, the surah and ayahs." width="25%" align="middle"></a><a href="store/appstore/iphone/09.png"><img src=".github/readme/row/09.jpg" alt="Home in Urdu, in Nastaleeq." width="25%" align="middle"></a><br><a href="https://rafeeq.teamsazen.com"><img src=".github/readme/banner.jpg" alt="Never miss a prayer again: five of Rafeeq's screens side by side, with the Qibla, the Quran, prayer times, the 16 line Quran and Namaz." width="100%"></a></p>

<p align="center"><sub>The screens above are from the iPhone app. Rafeeq is on the <a href="https://apps.apple.com/app/id6848578331">App Store</a> for iPhone, iPad and Apple Watch, and on <a href="https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp">Google Play</a> for Android.</sub></p>

## Features

- **Prayer times** for your city, by the calculation method your mosque follows,
  with the adhan or a gentle reminder set for each prayer
- **The complete Quran** with English or Urdu translation, recited ayah by ayah
  even with the screen off, with bookmarks and an ayah of the day
- **16 Line IndoPak Quran**, as printed in Pakistan and India: tap any ayah to
  hear it, highlighted as it plays
- **Qibla compass** that says how far to turn, and when you face the Kaaba
- **Namaz & Wudu guide**: every step in Arabic with its meaning
- **Hijri calendar**, with a countdown to Ramadan, Eid and the other Islamic days on Home
- **99 Names of Allah** with their meanings
- **Ayah pictures**: turn any ayah into a picture to share
- **One search** for prayer times, surahs, ayahs, settings and every screen,
  forgiving about spelling
- **English or Urdu** (in Nastaleeq), **light or dark**
- **No account, no ads** · Android 7.0 and up

## How it is built

Two native apps, with no shared framework between them:

| Folder | What is in it |
| --- | --- |
| [`android/`](android) | The Android app, in Kotlin and Jetpack Compose |
| [`ios/`](ios) | The app for iPhone, iPad, Mac and Apple Watch, in Swift and SwiftUI |
| [`ios/RafeeqCore/`](ios/RafeeqCore) | The iOS app's logic as a Swift package: prayer times, Hijri dates, the Quran text and search |
| [`website/`](website) | [rafeeq.teamsazen.com](https://rafeeq.teamsazen.com), made with Astro |
| [`store/`](store) | The store screenshots, and the pages that make them |

Prayer times, the Qibla and the Hijri date are worked out on the phone. To build
the apps yourself, see [CONTRIBUTING.md](CONTRIBUTING.md#building-the-app).

## Sources

- **Quran text, translations and recitations**: [alquran.cloud](https://alquran.cloud)
- **Names of Allah**: [UmmahAPI](https://ummahapi.com); the Urdu meanings are from
  Jami' at-Tirmidhi 3507
- **16 Line Quran**: text and font are QuranWBW's IndoPak v5.4, used with their
  permission; the page layout is from [QUL](https://qul.tarteel.ai) by Tarteel
- **Reciters' photos**: Wikimedia Commons

<sub>In the app, see Settings → Licenses for every font and library.</sub>

## Website

[rafeeq.teamsazen.com](https://rafeeq.teamsazen.com) shows what the app does, on
every device it is made for.

## Privacy

No account is needed. Your location is used on your phone for prayer times and
the Qibla. Release builds use Firebase Analytics and Crashlytics to see which
features are used and to fix crashes. See the
[privacy policy](https://rafeeq.teamsazen.com/privacy/).

## License & Branding

The source code is licensed under [MIT](LICENSE): use, modify, and share all or part of it, including commercially, while keeping the required copyright and license notices.

The **Rafeeq name, logos, app icons, and branded artwork are not licensed for reuse as your own app branding**. Published forks should use their own identity unless permission is granted. See the [branding policy](BRANDING.md); third-party content retains its own terms.

Rafeeq is fully free. To improve the official app under the Rafeeq name, contributions here are always welcome.

## Contributing

Contributions that make the app better are welcome: a correction with a reliable
source, a tested fix, or a clear improvement. Please read
[CONTRIBUTING.md](CONTRIBUTING.md) first; it explains how to build the app, what
to send and what to write in your pull request.
