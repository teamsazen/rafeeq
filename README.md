<div align="center">
  <p><a href="https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"><img src=".github/readme/icon.png" alt="Rafeeq app icon: Arabic calligraphy on an ivory eight-pointed star over teal" width="112" height="112"></a></p>
  <h1>Rafeeq: Quran &amp; Prayer Times</h1>
  <p>Prayer times for your city, the complete Quran with translation and recitation, and the Qibla.<br>One free, open-source app with no ads and no account, in English and Urdu.</p>
  <p>
    <a href="https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"><img src=".github/readme/google-play.svg" alt="Get it on Google Play" width="220" height="72"></a>
    <a href="https://apps.apple.com/app/id6848578331"><img src=".github/readme/app-store.svg" alt="Download on the App Store, for iPhone, iPad and Apple Watch" width="220" height="72"></a>
    <a href="https://apps.apple.com/app/id6848578331?platform=mac"><img src=".github/readme/mac-app-store.svg" alt="Download on the Mac App Store" width="220" height="72"></a>
  </p>
  <p>
    <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0 and up">
    <img src="https://img.shields.io/badge/iPhone%20%26%20iPad-iOS%2017%2B-111113?logo=apple&logoColor=white" alt="iPhone and iPad, iOS and iPadOS 17 and up">
    <img src="https://img.shields.io/badge/Mac-macOS%2014%2B-111113?logo=apple&logoColor=white" alt="Mac, macOS 14 and up">
    <img src="https://img.shields.io/badge/Apple%20Watch-watchOS%2010%2B-111113?logo=apple&logoColor=white" alt="Apple Watch, watchOS 10 and up">
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green" alt="MIT License"></a>
  </p>
</div>

<p align="center">
  <b>Android</b><br><br>
  <img src=".github/readme/screens/android/home.png" alt="Android. Home: the time until the next prayer, the day's prayers, the countdown to Ramadan and Explore" width="19%">
  <img src=".github/readme/screens/android/name-of-the-day.png" alt="Android. The Name of the Day and the ayah of the day on Home" width="19%">
  <img src=".github/readme/screens/android/names.png" alt="Android. The 99 names of Allah in a list, each with its meaning" width="19%">
  <img src=".github/readme/screens/android/name.png" alt="Android. A name on its own page, Al-Fattaah, with its meaning" width="19%">
  <img src=".github/readme/screens/android/home-urdu.png" alt="Android. Home in Urdu, in the dark" width="19%">
</p>

<p align="center">
  <b>iPhone</b><br><br>
  <img src=".github/readme/screens/iphone/home.png" alt="iPhone. Home: the time until the next prayer, the day's prayers, the countdown to Ramadan and Explore" width="19%">
  <img src=".github/readme/screens/iphone/name-of-the-day.png" alt="iPhone. The Name of the Day and the ayah of the day on Home" width="19%">
  <img src=".github/readme/screens/iphone/names.png" alt="iPhone. The 99 names of Allah in a list, each with its meaning" width="19%">
  <img src=".github/readme/screens/iphone/name.png" alt="iPhone. A name on its own page, Al-Fattaah, with its meaning" width="19%">
  <img src=".github/readme/screens/iphone/home-urdu.png" alt="iPhone. Home in Urdu, in the dark" width="19%">
</p>

<p align="center"><sub>This is the new design. It reaches the stores with the next update.</sub></p>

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
- **No account, no ads**, on Android, iPhone, iPad, Mac and Apple Watch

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
- **IndoPak script in the reader**: QUL's DigitalKhatt IndoPak text and font by
  [Tarteel](https://qul.tarteel.ai) and DigitalKhatt, from the work of Ayman Siddiqui and R. Siddiqua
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
