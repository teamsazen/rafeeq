<div align="center">
  <p><a href="https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"><img src=".github/readme/icon.png" alt="Rafeeq app icon: green Arabic calligraphy above a mosque, on cream" width="112" height="112"></a></p>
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

<h3 align="center">Android - Kotlin <img src="https://cdn.simpleicons.org/kotlin" alt="Kotlin logo" width="20" height="20"></h3>

<p align="center">
  <img src=".github/readme/screens/android/home.png" alt="Android. Home: the time until the next prayer, the day's prayers, the countdown to Ramadan and Explore" width="24%">
  <img src=".github/readme/screens/android/quran.png" alt="Android. The Quran tab: continue reading, surahs to open quickly and the list of surahs" width="24%">
  <img src=".github/readme/screens/android/sixteen-line.png" alt="Android. The 16 Line IndoPak Quran, a page of Surah Al-Baqara" width="24%">
  <img src=".github/readme/screens/android/prayer-tracker.png" alt="Android. The prayer tracker: the day's five prayers as marble slabs, green once prayed" width="24%">
  <br>
  <img src=".github/readme/screens/android/ramadan.png" alt="Android. The Ramadan page: suhoor and iftar for every day of the month" width="24%">
  <img src=".github/readme/screens/android/tasbih.png" alt="Android. The tasbih: amber beads to count with" width="24%">
  <img src=".github/readme/screens/android/duas.png" alt="Android. The duas, in a house of rooms" width="24%">
  <img src=".github/readme/screens/android/qibla.png" alt="Android. The Qibla, with the Kaaba ahead" width="24%">
</p>

<h3 align="center">iPhone - Swift <img src="https://cdn.simpleicons.org/swift" alt="Swift logo" width="20" height="20"></h3>

<p align="center">
  <img src=".github/readme/screens/iphone/home.png" alt="iPhone. Home: the time until the next prayer, the day's prayers, the countdown to Ramadan and Explore" width="24%">
  <img src=".github/readme/screens/iphone/quran.png" alt="iPhone. The Quran tab: continue reading, surahs to open quickly and the list of surahs" width="24%">
  <img src=".github/readme/screens/iphone/sixteen-line.png" alt="iPhone. The 16 Line IndoPak Quran, a page of Surah Al-Baqara" width="24%">
  <img src=".github/readme/screens/iphone/prayer-tracker.png" alt="iPhone. The prayer tracker: the day's five prayers as marble slabs, green once prayed" width="24%">
  <br>
  <img src=".github/readme/screens/iphone/ramadan.png" alt="iPhone. The Ramadan page: suhoor and iftar for every day of the month" width="24%">
  <img src=".github/readme/screens/iphone/hijri-calendar.png" alt="iPhone. The Hijri calendar, with the moon of each day" width="24%">
  <img src=".github/readme/screens/iphone/duas.png" alt="iPhone. The duas, in a house of rooms" width="24%">
  <img src=".github/readme/screens/iphone/qibla.png" alt="iPhone. The Qibla, with the Kaaba ahead" width="24%">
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
- **Ramadan**: suhoor and iftar for every day, of this year and any other
- **Prayer and fasting trackers**, and **Khatm-e-Quran**, which keeps your place
  through the whole Quran
- **Tasbih** with beads to pull, and **duas** for every part of the day
- **Home screen widgets** on Android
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
- **IndoPak script, in the reader and the 16 Line Quran**: the DigitalKhatt IndoPak text and
  font from [QUL](https://qul.tarteel.ai) by Tarteel and DigitalKhatt, from the work of Ayman
  Siddiqui and R. Siddiqua; the 16 line layout is QUL's too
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
