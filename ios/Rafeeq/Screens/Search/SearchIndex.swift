import RafeeqCore
import SwiftUI

/*
 * The app-wide search: it finds everything the app holds, as the Android app's
 * AppSearch.kt: screens, tabs and settings, prayer times, surahs, juz and ayah
 * numbers, Allah's and the Prophet's names, and ayahs by their Arabic, English,
 * Urdu or transliteration.
 *
 * Every new feature, screen, tab or setting must be added to appEntries().
 */

/// What an entry's action can use.
@MainActor
struct SearchGo {
    let nav: Navigator
    let sheet: (SettingSheet) -> Void
    let open: (String) -> Void

    /// Opens a screen over search; back comes back to search.
    func push(_ route: Route) { nav.push(route) }

    /// Opens a tab: search and anything under it go.
    func tab(_ tab: Navigator.Tab) {
        nav.path.removeAll()
        nav.tab = tab
    }
}

/// A screen, tab, setting or action of the app that search can open.
struct AppEntry: Sendable {
    let title: Bi
    let place: Bi
    let icon: Glyph
    let keys: String
    let go: @MainActor @Sendable (SearchGo) -> Void
}

/// Everything in the app a person might look for. Add every new feature here.
@MainActor
func appEntries() -> [AppEntry] {
    let tab = Bi("Tab", "ٹیب"), namaz = Bi("Namaz", "نماز"), explore = Bi("Explore", "دریافت کریں")
    let general = Bi("Settings › General", "ترتیبات › عمومی"), prayer = Bi("Settings › Prayer Times", "ترتیبات › نماز کے اوقات"), settings = Bi("Settings", "ترتیبات")
    let quran = Bi("Settings › Qur'an", "ترتیبات › قرآن"), quranTab = Bi("Qur'an", "قرآن"), support = Bi("Settings › Support", "ترتیبات › مدد")
    let info = Bi("Settings › App info", "ترتیبات › ایپ")
    var entries = [
        // Tabs
        AppEntry(title: Bi("Home", "ہوم"), place: tab, icon: .mosque, keys: "home rafeeq countdown ramadan eid events main ہوم") { $0.tab(.home) },
        AppEntry(title: Bi("Qur'an", "قرآن"), place: tab, icon: .quranSolid, keys: "quran koran surah juz para read tilawat قرآن سورت پارہ") { $0.tab(.quran) },
        AppEntry(title: Bi("Qibla", "قبلہ"), place: tab, icon: .kaabaSolid, keys: "qibla kaaba kabah direction compass قبلہ کعبہ") { $0.tab(.qibla) },
        AppEntry(title: Bi("How to use the compass", "کمپاس کیسے استعمال کریں"), place: Bi("Qibla", "قبلہ"), icon: .qibla, keys: "compass calibrate calibration figure 8 eight accuracy wrong direction qibla guide help info کمپاس درست سمت قبلہ رہنمائی") {
            $0.tab(.qibla)
            QiblaGuide.shared.visible = true
        },
        AppEntry(title: Bi("Compass style", "کمپاس کا انداز"), place: Bi("Qibla", "قبلہ"), icon: .qibla, keys: "compass style look design view saf rows horizon halo dial theme کمپاس انداز افق ہالہ") { $0.tab(.qibla) },
        AppEntry(title: Bi("Settings", "ترتیبات"), place: tab, icon: .settings, keys: "settings options preferences ترتیبات") { $0.tab(.settings) },
        // Explore
        AppEntry(title: Bi("Namaz", "نماز"), place: namaz, icon: .menuBookRounded, keys: "namaz salah salat prayer rakat rakaat نماز") { $0.push(.namaz(tab: 0)) },
        AppEntry(title: Bi("Janaza", "جنازہ"), place: namaz, icon: .menuBookRounded, keys: "namaz salah janaza janazah funeral dua mayyit نماز جنازہ میت") { $0.push(.namaz(tab: 1)) },
        AppEntry(title: Bi("Eid ul-Fitr", "عید الفطر"), place: namaz, icon: .menuBookRounded, keys: "namaz salah eid ul fitr choti eid sadqa fitr نماز عید الفطر") { $0.push(.namaz(tab: 2)) },
        AppEntry(title: Bi("Eid ul-Adha", "عید الاضحیٰ"), place: namaz, icon: .menuBookRounded, keys: "namaz salah eid ul adha bakra eid qurbani tashreeq نماز عید الاضحی قربانی") { $0.push(.namaz(tab: 3)) },
        AppEntry(title: Bi("Complete Namaz Guide", "مکمل نماز گائیڈ"), place: namaz, icon: .menuBook, keys: "namaz guide how to pray method tashahhud darood sana نماز کا طریقہ") { $0.push(.namazGuide) },
        AppEntry(title: Bi("Wudu", "وضو"), place: namaz, icon: .menuBook, keys: "wudu wuzu ablution وضو") { $0.push(.wudu) },
        AppEntry(title: Bi("Islamic calendar", "اسلامی کیلنڈر"), place: explore, icon: .islamicCalendar, keys: "calendar hijri islamic date month events ramadan eid ashura arafah shab e barat rabi ul awwal new year moon phase chand tonight کیلنڈر ہجری چاند") { $0.push(.hijriCalendar) },
        AppEntry(title: Bi("Ramadan calendar", "رمضان کیلنڈر"), place: Bi("Explore", "دریافت کریں"), icon: .nightlight, keys: "ramadan ramzan ramadhan calendar timetable suhoor sehri sahur iftar iftari times fast fasting roza year past next 1447 1448 1449 laylatul qadr odd nights رمضان کیلنڈر سحری افطار روزہ اوقات شب قدر طاق راتیں") { $0.push(.ramadan) },
        AppEntry(title: Bi("Suhoor and iftar duas", "سحری اور افطار کی دعائیں"), place: Bi("Ramadan calendar", "رمضان کیلنڈر"), icon: .menuBook, keys: "dua duas suhoor sehri niyyah niyat intention fast fasting roza iftar iftari breaking break ramadan ramzan سحری افطار دعا دعائیں نیت روزہ رمضان") { $0.push(.ramadan) },
        AppEntry(title: Bi("Tasbih", "تسبیح"), place: Bi("Explore", "دریافت کریں"), icon: .apps, keys: "tasbih tasbeeh tasbeh counter count digital beads misbaha subha dhikr zikr azkar free mode تسبیح ذکر گنتی کاؤنٹر دانے") { $0.push(.tasbih) },
        AppEntry(title: Bi("Tasbih Fatimah", "تسبیح فاطمہ"), place: Bi("Tasbih", "تسبیح"), icon: .apps, keys: "tasbih fatimah fatima tasbihat zahra 33 33 34 after namaz salah bed dhikr zikr تسبیح فاطمہ تسبیحات زہرا نماز کے بعد") {
            TasbihStore.shared.choose(.fatimah)
            $0.push(.tasbih)
        },
        AppEntry(title: Bi("SubhanAllah, Alhamdulillah, Allahu Akbar", "سبحان اللہ، الحمد للہ، اللہ اکبر"), place: Bi("Tasbih", "تسبیح"), icon: .apps, keys: "subhanallah subhan allah alhamdulillah alhamdu lillah allahu akbar allah hu akbar takbir tahmid dhikr zikr سبحان اللہ الحمد للہ اللہ اکبر") { $0.push(.tasbih) },
        AppEntry(title: Bi("La hawla wa la quwwata", "لا حول ولا قوۃ"), place: Bi("Tasbih", "تسبیح"), icon: .apps, keys: "la hawla haula wala quwwata illa billah lahaula dhikr zikr لا حول ولا قوۃ الا باللہ") {
            TasbihStore.shared.choose(.lahawla)
            $0.push(.tasbih)
        },
        AppEntry(title: Bi("First Kalima", "پہلا کلمہ"), place: Bi("Tasbih", "تسبیح"), icon: .apps, keys: "first pehla kalma kalima tayyiba tayyab la ilaha illallah muhammadur rasulullah dhikr zikr پہلا کلمہ طیبہ لا الہ الا اللہ") {
            TasbihStore.shared.choose(.kalima)
            $0.push(.tasbih)
        },
        AppEntry(title: Bi("Tasbih beads", "تسبیح کے دانے"), place: Bi("Tasbih", "تسبیح"), icon: .palette, keys: "tasbih beads style stone colour color amber jade lapis carnelian turquoise tiger eye rose quartz pearl onyx olive wood vertical horizontal haptics vibration count 33 100 تسبیح دانے پتھر عنبر یشب لاجورد عقیق فیروزہ موتی زیتون انداز") { $0.push(.tasbih) },
        AppEntry(title: Bi("Khatm-e-Quran", "ختم قرآن"), place: Bi("Explore", "دریافت کریں"), icon: .apps, keys: "khatm khatam khatme quran complete finish para juz surah mark as read tracker marker progress mushaf ختم قرآن پارہ جز سورت نشانی پڑھا ہوا") { $0.push(.khatm) },
        AppEntry(title: Bi("Prayer tracker", "نماز ٹریکر"), place: Bi("Explore", "دریافت کریں"), icon: .apps, keys: "prayer tracker namaz salah salat mark prayed five fajr dhuhr jumma asr maghrib isha streak missed qaza نماز ٹریکر پڑھی پڑھ لی نشان پانچ نمازیں فجر ظہر عصر مغرب عشاء") { $0.push(.prayerTracker) },
        AppEntry(title: Bi("Prayer insights", "نماز کا جائزہ"), place: Bi("Insights", "جائزہ"), icon: .tag, keys: "prayer insights namaz salah streak days month calendar statistics stats total نماز جائزہ اعداد و شمار مہینہ سلسلہ") { $0.push(.prayerInsights) },
        AppEntry(title: Bi("Pause prayers", "نمازوں میں وقفہ"), place: Bi("Prayer tracker", "نماز ٹریکر"), icon: .apps, keys: "pause prayers period menses women haiz days off streak excused وقفہ حیض ایام خواتین نماز") { $0.push(.prayerTracker) },
        AppEntry(title: Bi("Fasting tracker", "روزہ ٹریکر"), place: Bi("Explore", "دریافت کریں"), icon: .apps, keys: "fasting tracker fast fasts roza rozay sawm siyam ramadan ramzan kept missed make up qaza lantern voluntary nafl روزہ ٹریکر روزے رمضان قضا نفلی فانوس") { $0.push(.fasting) },
        AppEntry(title: Bi("Fasts to make up", "قضا روزے"), place: Bi("Fasting tracker", "روزہ ٹریکر"), icon: .apps, keys: "qaza roza make up missed fasts owed count قضا روزے باقی گنتی") { $0.push(.fasting) },
        AppEntry(title: Bi("Duas at home", "گھر کی دعائیں"), place: Bi("Home", "ہوم"), icon: .menuBook, keys: "dua duas dua'a supplication supplications masnoon hisnul muslim fortress adhkar azkar house rooms دعا دعائیں مسنون حصن المسلم اذکار گھر") { $0.push(.duas()) },
        AppEntry(title: Bi("Morning duas", "صبح کی دعائیں"), place: Bi("Duas", "دعائیں"), icon: .twilight, keys: "morning adhkar azkar subh dua duas fajr صبح کے اذکار دعا") { $0.push(.duas(part: "morning")) },
        AppEntry(title: Bi("Evening duas", "شام کی دعائیں"), place: Bi("Duas", "دعائیں"), icon: .nightlight, keys: "evening adhkar azkar shaam dua duas asr maghrib شام کے اذکار دعا") { $0.push(.duas(part: "evening")) },
        AppEntry(title: Bi("Saved duas", "محفوظ دعائیں"), place: Bi("Duas", "دعائیں"), icon: .favorite, keys: "saved favourite favorite duas dua heart محفوظ پسندیدہ دعائیں") { $0.push(.duas(part: "saved")) },
        AppEntry(title: Bi("Fasting insights", "روزوں کا جائزہ"), place: Bi("Insights", "جائزہ"), icon: .tag, keys: "fasting insights roza every ramadan monday thursday white days ashura arafah statistics روزے جائزہ پیر جمعرات ایام بیض عاشورہ عرفہ") { $0.push(.fastInsights) },
        AppEntry(title: Bi("Ask about today's fast", "آج کے روزے کا پوچھیں"), place: Bi("Notifications", "اطلاعات"), icon: .tag, keys: "ramadan fasting question silent notification reminder time iftar roza رمضان روزہ سوال اطلاع") { $0.push(.notificationSettings) },
        AppEntry(title: Bi("Ask if I prayed", "پوچھیں کہ نماز پڑھی یا نہیں"), place: Bi("Notifications", "اطلاعات"), icon: .tag, keys: "did you pray ask question prayed notification reminder silent نماز پڑھی سوال اطلاع") { $0.push(.notificationSettings) },
        AppEntry(title: Bi("Tasbih insights", "تسبیح کا جائزہ"), place: Bi("Insights", "جائزہ"), icon: .tag, keys: "tasbih insights total count counter all time today streak best day rounds statistics stats dhikr تسبیح کل گنتی اعداد و شمار آج") { $0.push(.tasbihInsights) },
        AppEntry(title: Bi("Asma ul Husna", "اسماء الحسنیٰ"), place: Bi("99 names of Allah ﷻ", "اللہ ﷻ کے 99 نام"), icon: .allahSolid, keys: "asma ul husna asmaul allah names 99 beautiful meaning favourite share اسماء الحسنی اللہ نام معنی") { $0.push(.asmaList) },
        AppEntry(title: Bi("Ayah picture", "آیت کی تصویر"), place: explore, icon: .photoOnRectangle, keys: "ayah picture image photo share wallpaper quran verse card آیت تصویر قرآن story status whatsapp instagram post square wide size شیئر اسٹیٹس") { $0.push(.ayahPicture(surah: nil, ayah: nil)) },
        AppEntry(title: Bi("Ayah picture designs", "آیت کی تصویر کے ڈیزائن"), place: Bi("Explore › Ayah Picture", "دریافت کریں › آیت کی تصویر"), icon: .palette, keys: "share ayah design customize style pattern safha jali mehrab zellige sona gold multani kashi ajrak chandni raat night shamsa saada plain dark light surah name calligraphy translation text size شیئر ڈیزائن نقش صفحہ جالی محراب زلیج سونا ملتانی اجرک چاندنی شمسہ سادہ") { $0.push(.ayahPicture(surah: nil, ayah: nil)) },
        AppEntry(title: Bi("16 Line Quran", "16 سطری قرآن"), place: explore, icon: .quranBookSolid, keys: "16 line quran hafizi mushaf page sixteen juz para surah سطری حافظی صفحہ پارہ") { $0.push(.sixteenLineHome) },
        AppEntry(title: Bi("Continue reading", "پڑھنا جاری رکھیں"), place: Bi("Qur'an", "قرآن"), icon: .quranSolid, keys: "continue reading resume last read ayah where i left off quran tilawat پڑھنا جاری آخری آیت") { go in
            guard let place = LastRead.shared.place else { return go.tab(.quran) }
            Task { if let quran = try? await AppData.shared.quran() { go.push(place.route(quran)) } }
        },
        AppEntry(title: Bi("Continue the 16 Line Quran", "16 سطری قرآن جاری رکھیں"), place: Bi("16 Line Quran", "16 سطری قرآن"), icon: .quranBookSolid, keys: "continue reading resume last read page 16 line sixteen hafizi mushaf پڑھنا جاری آخری صفحہ سطری") { $0.push(.sixteenLine) },
        AppEntry(title: Bi("Prayer Times & More", "نماز کے اوقات اور مزید"), place: Bi("Prayer", "نماز"), icon: .accessTime, keys: "prayer times timings schedule namaz waqt sunrise noon sunset tahajjud suhoor iftar tomorrow yesterday another day sky sun moon اوقات کل") { $0.push(.prayerTimes) },
        AppEntry(title: Bi("Bottom bar", "نیچے کی پٹی"), place: general, icon: .apps, keys: "bottom bar tab bar tabs icons names labels navigation نیچے ٹیب") { $0.sheet(.tabBar) },
        AppEntry(title: Bi("App icon", "ایپ کا آئیکن"), place: general, icon: .apps, keys: "app icon logo change home screen light medium dark calligraphy full moon classic آئیکن لوگو بدلیں ہلکا درمیانہ گہرا خطاطی چاند") { $0.sheet(.appIcon) },
        AppEntry(title: Bi("Haptics", "ہیپٹکس"), place: general, icon: .vibration, keys: "haptics haptic vibration vibrate feedback tap buzz ہیپٹکس تھرتھراہٹ وائبریشن") { $0.tab(.settings) },
        // Settings
        AppEntry(title: Bi("Language", "زبان"), place: general, icon: .translate, keys: "language english urdu زبان اردو") { $0.sheet(.language) },
        AppEntry(title: Bi("Location", "مقام"), place: settings, icon: .location, keys: "location city country gps مقام شہر") { _ in LocationSheet.shared.show() },
        AppEntry(title: Bi("App theme", "ایپ تھیم"), place: general, icon: .palette, keys: "theme dark light mode night تھیم") { $0.sheet(.theme) },
        AppEntry(title: Bi("Arrange Explore", "دریافت کی ترتیب"), place: Bi("Home › Hold a card, then drag it", "ہوم › کارڈ دبا کر رکھیں، پھر کھینچیں"), icon: .apps, keys: "arrange rearrange reorder swap move explore cards customize home layout order ہوم ترتیب دریافت کارڈ") { $0.tab(.home) },
        AppEntry(title: Bi("Customize Today", "آج کو ترتیب دیں"), place: Bi("Home › Prayer card", "ہوم › نماز کارڈ"), icon: .tune, keys: "customize today times sunrise noon sunset tahajjud suhoor sehri iftar show hide آج طلوع غروب تہجد سحری افطار") { $0.push(.customizeToday) },
        AppEntry(title: Bi("Advanced options", "ایڈوانس آپشنز"), place: settings, icon: .tune, keys: "advanced options prayer calculation juristic high latitude ایڈوانس") { $0.push(.prayerAdvanced) },
        AppEntry(title: Bi("Calculation method", "حساب کا طریقہ"), place: prayer, icon: .clock, keys: "calculation method karachi isna mwl umm al qura حساب") { $0.push(.calculationMethod) },
        AppEntry(title: Bi("Juristic method", "فقہی طریقہ"), place: prayer, icon: .layers, keys: "juristic method hanafi shafi asr fiqh فقہی حنفی") { $0.sheet(.juristic) },
        AppEntry(title: Bi("High latitude rule", "اعلی عرض البلد کا قاعدہ"), place: prayer, icon: .public, keys: "high latitude rule angle seventh night") { $0.sheet(.highLatitude) },
        AppEntry(title: Bi("Hijri correction", "ہجری کورکشن"), place: general, icon: .calendar, keys: "hijri correction date adjust moon ہجری") { $0.sheet(.hijriCorrection) },
        AppEntry(title: Bi("Time format", "وقت کا فارمیٹ"), place: general, icon: .schedule, keys: "time format 12 24 hour clock وقت") { $0.sheet(.timeFormat) },
        AppEntry(title: Bi("Notifications", "اطلاعات"), place: settings, icon: .notifications, keys: "notification azan adhan alarm reminder sound tone silent next reminder اذان اطلاع آواز") { $0.push(.notificationSettings) },
        AppEntry(title: Bi("Name of the Day", "آج کا نام"), place: Bi("Home", "ہوم"), icon: .allahSolid, keys: "name of the day daily allah asma ul husna روزانہ نام اللہ اسماء الحسنی") { go in
            go.tab(.home)
            NameOfDay.shared.request()
        },
        AppEntry(title: Bi("Ayah of the Day", "آج کی آیت"), place: Bi("Home", "ہوم"), icon: .quranSolid, keys: "daily ayah verse of the day random quote translation روزانہ آیت ترجمہ") { go in
            go.tab(.home)
            DailyAyah.shared.request()
        },
        AppEntry(title: Bi("Ayah of the Day notification", "آج کی آیت کی اطلاع"), place: Bi("Settings › Notifications", "ترتیبات › اطلاعات"), icon: .notifications, keys: "daily ayah notification 9 am morning reminder verse روزانہ آیت اطلاع صبح") { $0.push(.notificationSettings) },
        AppEntry(title: Bi("Notification time", "اطلاع کا وقت"), place: Bi("Settings › Notifications", "ترتیبات › اطلاعات"), icon: .schedule, keys: "notification time early before minutes reminder timing اطلاع وقت پہلے منٹ") { $0.sheet(.notificationTiming) },
        AppEntry(title: Bi("Quran view settings", "قرآن کی ترتیبات"), place: quran, icon: .formatSize, keys: "quran settings font size arabic translation transliteration view ayah end mark sign number zoom bismillah bismillah style thuluth nastaleeq kashida calligraphy بسم اللہ") { $0.push(.quranSettings) },
        AppEntry(title: Bi("Insights", "جائزہ"), place: Bi("Home", "ہوم"), icon: .search, keys: "insights stats statistics time spent listening reading azan streak usage five weeks stars days active جائزہ اعداد") { $0.push(.insights) },
        AppEntry(title: Bi("Transliteration", "تلفظ (رومن)"), place: quran, icon: .translateRounded, keys: "transliteration roman english pronunciation phonetic latin تلفظ") { $0.push(.quranSettings) },
        AppEntry(title: Bi("Quran reader (ayah by ayah)", "قرآن ریڈر (آیت بہ آیت)"), place: quranTab, icon: .quranSolid, keys: "quran read reader ayah by ayah detail view translation tilawat open surah fatiha قرآن پڑھیں آیت ترجمہ") { $0.push(.quranReader(surah: 1, ayah: nil, juz: nil)) },
        AppEntry(title: Bi("Surah list", "سورتوں کی فہرست"), place: quranTab, icon: .quranSolid, keys: "quran surah list surahs index chapters all 114 قرآن سورتیں فہرست") { go in
            go.tab(.quran)
            QuranTabPage.shared.page = .surahs
        },
        AppEntry(title: Bi("Open quickly", "جلدی کھولیں"), place: quranTab, icon: .quranSolid, keys: "open quickly quick surahs yaseen yasin kahf mulk rahman friday jumma قرآن جلدی یٰس کہف ملک رحمن") { $0.tab(.quran) },
        AppEntry(title: Bi("Juz (para) list", "پاروں کی فہرست"), place: quranTab, icon: .quranBookSolid, keys: "quran juz para sipara list index all 30 قرآن پارے سپارہ فہرست") { go in
            go.tab(.quran)
            QuranTabPage.shared.page = .juz
        },
        AppEntry(title: Bi("Bookmarks", "بک مارکس"), place: quranTab, icon: .bookmark, keys: "quran bookmarks bookmark saved ayahs favourite favorite قرآن بک مارک محفوظ") { go in
            go.tab(.quran)
            QuranTabPage.shared.page = .bookmarks
        },
        AppEntry(title: Bi("Listen to a surah", "سورت سنیں"), place: quranTab, icon: .recordVoice, keys: "quran listen audio recitation play surah tilawat qari قرآن سنیں تلاوت") { $0.push(.quranSectionPicker(juz: false, audio: true)) },
        AppEntry(title: Bi("Tilawat (now playing)", "تلاوت (اب چل رہا ہے)"), place: quranTab, icon: .recordVoice, keys: "quran player now playing recitation audio ayah focus listening listen full screen قرآن تلاوت پلیئر") { _ in Navigator.shared.listen() },
        AppEntry(title: Bi("Repeat each ayah", "ہر آیت دہرائیں"), place: quranTab, icon: .recordVoice, keys: "repeat ayah loop again hifz memorise memorize learn by heart times recitation دہرائیں حفظ بار بار") { _ in Navigator.shared.listen() },
        AppEntry(title: Bi("Choose reciter", "قاری منتخب کریں"), place: quran, icon: .recordVoice, keys: "reciter qari audio recitation sudais alafasy قاری تلاوت") { $0.push(.chooseReciter) },
        AppEntry(title: Bi("Sleep timer", "سلیپ ٹائمر"), place: quran, icon: .nightlight, keys: "sleep timer stop recitation player audio end of surah juz نیند ٹائمر") { _ in Navigator.shared.listen() },
        AppEntry(title: Bi("Translation", "ترجمہ"), place: quran, icon: .translateRounded, keys: "translation tarjuma asad jalandhari ترجمہ") { $0.push(.translationPicker(forPicture: false)) },
        AppEntry(title: Bi("Feedback", "فیڈبیک"), place: support, icon: .chatBubble, keys: "feedback suggestion contact report mistake error wrong ghalti feature request bug issue email support تبصرہ غلطی فیچر") { $0.push(.feedback) },
        AppEntry(title: Bi("Share this app", "ایپ شیئر کریں"), place: support, icon: .share, keys: "share app friends family download link شیئر") { $0.open(Links.download) },
        AppEntry(title: Bi("Contribute", "تعاون کریں"), place: support, icon: .code, keys: "contribute github code open source") { $0.open(Links.repository) },
        AppEntry(title: Bi("Rate this app", "اس ایپ کو درجہ دیں"), place: support, icon: .starBorder, keys: "rate review stars app store rating feedback love ریٹ ریویو درجہ") { $0.open((Links.appStore ?? "") + "?action=write-review") },
        AppEntry(title: Bi("Privacy policy", "رازداری کی پالیسی"), place: info, icon: .privacyTip, keys: "privacy policy data رازداری") { $0.open(Links.privacy) },
        AppEntry(title: Bi("Terms and conditions", "شرائط و ضوابط"), place: info, icon: .gavel, keys: "terms conditions شرائط") { $0.open(Links.terms) },
        AppEntry(title: Bi("Licences", "لائسنس"), place: info, icon: .description, keys: "licence license open source credits لائسنس") { $0.push(.licences) },
        AppEntry(title: Bi("Website", "ویب سائٹ"), place: info, icon: .public, keys: "website official site sazen other apps games about ویب سائٹ") { $0.open(Links.sazen) },
        AppEntry(title: Bi("Version", "ورژن"), place: info, icon: .tag, keys: "version what's new update ورژن") { $0.push(.version) },
    ] + otherAppEntries
    // Rate this app opens the App Store, so not before Rafeeq is on it.
    if Links.appStore == nil { entries.removeAll { $0.title.en == "Rate this app" } }
    // The bottom bar's style and haptics are the iPhone's (and the iPad's tabs'): not on the Mac.
    return entries.filter { entry in
        switch entry.title.en {
        case "Bottom bar": !isMac
        case "Haptics": Haptics.available
        case "App icon": AppIcons.offered
        default: true
        }
    }
}

/// The day's times that search can show.
enum PrayerKind: CaseIterable {
    case fajr, sunrise, noon, dhuhr, asr, sunset, maghrib, isha, sehri, iftar, tahajjud

    var title: Bi {
        switch self {
        case .fajr: Bi("Fajr", "فجر")
        case .sunrise: Bi("Sunrise", "طلوعِ آفتاب")
        case .noon: Bi("Noon", "نصف النہار")
        case .dhuhr: Bi("Dhuhr", "ظہر")
        case .asr: Bi("Asr", "عصر")
        case .sunset: Bi("Sunset", "غروب آفتاب")
        case .maghrib: Bi("Maghrib", "مغرب")
        case .isha: Bi("Isha", "عشاء")
        case .sehri: Bi("Sehri ends", "سحری کا اختتام")
        case .iftar: Bi("Iftar", "افطار")
        case .tahajjud: Bi("Tahajjud", "تہجد")
        }
    }

    var keys: String {
        switch self {
        case .fajr: "fajr fajar subh morning فجر صبح"
        case .sunrise: "sunrise tulu ishraq shuruq طلوع اشراق"
        case .noon: "noon zawal zenith midday nisf nahar زوال نصف النہار دوپہر"
        case .dhuhr: "dhuhr zuhr zohar duhr jumma ظہر"
        case .asr: "asr asar afternoon عصر"
        case .sunset: "sunset ghuroob ghurub sundown غروب"
        case .maghrib: "maghrib magrib مغرب"
        case .isha: "isha esha night عشاء"
        case .sehri: "sehri suhoor suhur sahur fast roza سحری"
        case .iftar: "iftar iftari roza fast افطار"
        case .tahajjud: "tahajjud qiyam night prayer تہجد"
        }
    }

    var icon: Glyph {
        switch self {
        case .fajr, .maghrib, .sehri: .twilight
        case .isha, .tahajjud: .nightlight
        default: .sunny
        }
    }
}

enum Hit: Sendable {
    case feature(AppEntry)
    case prayer(PrayerKind)
    case surah(Surah, why: Bi?)
    case juz(Int)
    /// An ayah found by its numbers (index into the Quran), and where its card says it is.
    case quranAyah(Int, AyahPlace)
    case name(AsmaName)
    case dua(Dua)
    case verse(Int, QuranSearch.Field)

    var key: String {
        switch self {
        case .feature(let e): e.title.en
        case .prayer(let k): "\(k)"
        case .surah(let s, _): "s\(s.number)"
        case .juz(let n): "j\(n)"
        case .quranAyah(let i, let place): "q\(i)-\(place)"
        case .name(let n): n.ref
        case .dua(let d): "d\(d.id)"
        case .verse(let i, _): "v\(i)"
        }
    }
}

struct ResultSection: Sendable, Identifiable {
    let title: Bi
    var id: String { title.en }
    let hits: [Hit]
    var total: Int

    init(_ title: Bi, _ hits: [Hit], total: Int? = nil) {
        self.title = title
        self.hits = hits
        self.total = total ?? hits.count
    }
}

// ---------- Finding ----------

func searchEverything(
    _ query: String, _ entries: [AppEntry], _ quran: QuranText?, _ texts: QuranSearch.Texts?, _ allah: [AsmaName], _ duas: DuaBook?
) -> [ResultSection] {
    let q = query.trimmingCharacters(in: .whitespacesAndNewlines)
    let numbers = QuranNumberQuery.parse(q) ?? surahNameAndAyah(q, quran)
    let number = numbers.flatMap { $0.second == nil && $0.kind == .any ? $0.first : nil }
    var out: [ResultSection] = []

    // Prayer times.
    if numbers == nil {
        let prayers = PrayerKind.allCases.map { ($0, Fuzzy.score(q, $0.title.en, $0.title.ur, $0.keys)) }
            .filter { $0.1 >= 64 }.sorted { $0.1 > $1.1 }
        if !prayers.isEmpty { out.append(ResultSection(Bi("Prayer times today", "آج کے اوقاتِ نماز"), prayers.map { .prayer($0.0) })) }
    }

    // The app's screens and settings.
    let features = entries.map { ($0, Fuzzy.score(q, $0.title.en, $0.title.ur, $0.keys)) }
        .filter { $0.1 >= 64 }.sorted { $0.1 > $1.1 }.prefix(12)
    let featureSection = features.isEmpty ? nil : ResultSection(Bi("Screens and settings", "اسکرینز اور ترتیبات"), features.map { .feature($0.0) })

    if let quran, let numbers {
        // A place in the Quran by its numbers: what it can be, most exact first.
        out += quranNumberSections(numbers, quran)
    } else if let quran {
        // Surahs by name and meaning in any spelling.
        let surahs: [Hit] = quran.surahs
            .map { s in (s, Fuzzy.score(q, s.englishName, s.englishNameTranslation, SurahNames.urdu[s.number], s.name, "surah \(s.englishName)")) }
            .filter { $0.1 >= 64 }.sorted { $0.1 > $1.1 }.prefix(8)
            .map { .surah($0.0, why: nil) }
        if !surahs.isEmpty { out.append(ResultSection(Bi("Surahs", "سورتیں"), surahs)) }

        // Juz by name.
        let juz = Array((1...30).filter { j in
            Fuzzy.score(q, JuzNames.urdu[j - 1], j - 1 < JuzNames.english.count ? JuzNames.english[j - 1] : "") >= 75
        }.prefix(4))
        if !juz.isEmpty { out.append(ResultSection(Bi("Juz (para)", "پارے"), juz.map { .juz($0) })) }
    }

    // Allah's and the Prophet's names (by name, meaning or a lone number).
    if !q.isEmpty && (numbers == nil || number != nil) {
        let a = AsmaSearch.search(allah, q)
        if !a.isEmpty { out.append(ResultSection(Bi("Asma ul Husna ﷻ", "اسماء الحسنیٰ ﷻ"), a.prefix(6).map { .name($0) }, total: a.count)) }
    }

    // Duas by their names, or the words in them.
    if numbers == nil, let found = duas?.search(q), !found.isEmpty {
        out.append(ResultSection(Bi("Duas", "دعائیں"), found.prefix(8).map { .dua($0) }, total: found.count))
    }

    if let featureSection {
        // A feature that matches well leads; a loose one, or any after numbers, follows the Quran.
        if features[features.startIndex].1 >= 82 && numbers == nil {
            let at = out.first?.title.en == "Prayer times today" ? 1 : 0
            out.insert(featureSection, at: min(out.count, at))
        } else {
            out.append(featureSection)
        }
    }

    // Ayahs by their words.
    if let texts {
        for found in QuranSearch.find(texts, q) {
            let title: Bi = switch found.field {
            case .arabic: Bi("Ayahs with these Arabic words", "یہ عربی الفاظ والی آیات")
            case .urdu: Bi("Ayahs whose Urdu translation says this", "اردو ترجمے میں ملنے والی آیات")
            case .english: Bi("Ayahs whose English translation says this", "انگریزی ترجمے میں ملنے والی آیات")
            case .transliteration: Bi("Ayahs that sound like this (transliteration)", "رومن عربی (تلفظ) میں ملنے والی آیات")
            }
            out.append(ResultSection(title, found.ayahs.map { .verse($0, found.field) }, total: found.total))
        }
    }
    return out
}

/// "yasin 12", "al baqarah 255", "kahf:10": a surah by its name and an ayah in it.
private func surahNameAndAyah(_ q: String, _ quran: QuranText?) -> QuranNumberQuery? {
    guard let quran else { return nil }
    var name = Substring(q)
    var digits = ""
    while let last = name.last, last.isNumber, let v = last.wholeNumberValue {
        digits = String(v) + digits
        name = name.dropLast()
    }
    let words = name.trimmingCharacters(in: CharacterSet(charactersIn: " :.-,"))
    guard let ayah = Int(digits), ayah > 0, words.count >= 3, !words.contains(where: \.isNumber) else { return nil }
    let best = quran.surahs.map { s in (s, Fuzzy.score(words, s.englishName, SurahNames.urdu[s.number], s.name, "surah \(s.englishName)")) }
        .max { $0.1 < $1.1 }
    guard let best, best.1 >= 82, ayah <= best.0.ayahs.count else { return nil }
    return QuranNumberQuery(kind: .surah, first: best.0.number, second: ayah)
}

/// The links the app opens outside itself.
enum Links {
    static let repository = "https://github.com/teamsazen/Rafeeq"
    static let website = "https://rafeeq.teamsazen.com"
    static let privacy = "\(website)/privacy"
    static let terms = "\(website)/terms"
    /// The page that sends each phone to its store; what Share this app shares.
    static let download = "https://rafeeq.teamsazen.com/download"
    /// Who made the app, whose website Settings opens.
    static let sazen = "https://teamsazen.com"
    static let supportEmail = "support@teamsazen.com"
    /// Where feedback goes: to us.
    static let feedbackEmails = [supportEmail]
    /// Rafeeq on the App Store (iPhone, iPad and Mac).
    static let appStore: String? = "https://apps.apple.com/app/id6848578331"
    static var store: String { appStore ?? download }
}

// ---------- The Settings tab's search ----------

/// A setting the Settings tab's search found.
struct SettingsHit: Identifiable {
    let id: String
    let title: String
    let place: String
    let icon: Glyph
    let open: @MainActor (SearchGo) -> Void
}

/// The Settings tab's search: its settings only, found in loose spellings ("notifcation",
/// "langauge"); when the words together find nothing, what each finds on its own.
@MainActor
func settingsHits(_ query: String) -> [SettingsHit] {
    let entries = appEntries().filter { $0.place.en.hasPrefix("Settings") }
    func scored(_ q: String) -> [(AppEntry, Int)] {
        entries.map { ($0, Fuzzy.score(q, $0.title.en, $0.title.ur, $0.keys)) }.filter { $0.1 >= 64 }
    }
    var hits = scored(query)
    let words = query.split(whereSeparator: \.isWhitespace).map(String.init)
    if hits.isEmpty && words.count > 1 {
        for word in words {
            for hit in scored(word) where !hits.contains(where: { $0.0.title.en == hit.0.title.en }) { hits.append(hit) }
        }
    }
    return hits.sorted { $0.1 > $1.1 }.map { entry, _ in
        SettingsHit(id: entry.title.en, title: entry.title.get, place: entry.place.get, icon: entry.icon, open: entry.go)
    }
}
