import Foundation
import Testing
@testable import RafeeqCore

/// The Quran text, the 16 line mushaf and the IndoPak text, over the whole Quran,
/// as the Android app's QuranTextTest, SixteenLineIndexTest and IndoPakTextTest.
struct QuranTests {
    static let quran = try! QuranText.load(from: Paths.assets.appendingPathComponent("quran.json"))
    static let indoPak = try! IndoPakText.load(from: Paths.assets.appendingPathComponent("quran_indopak.json"))
    static let sixteen = try! SixteenLineQuran.load(from: Paths.assets.appendingPathComponent("quran_16_line.json"), text: indoPak)

    @Test func theWholeQuranLoads() {
        let q = Self.quran
        #expect(q.surahs.count == 114)
        #expect(q.ayahs.count == 6236)
        #expect(q.juzStarts.count == 30)
        #expect(q.surah(2).ayahs.count == 286)
        #expect(q.ayahs.first?.text.unicodeScalars.first != "\u{FEFF}")
    }

    @Test func bismillahLeavesEveryFirstAyahButFatihaAndTawbah() {
        var stripped = 0
        for surah in 1...114 {
            let first = Self.quran.surah(surah).ayahs[0]
            let text = first.withoutBismillah
            if text != first.text { stripped += 1 }
            if surah != 1 {
                #expect(letters(String(text.split(separator: " ").first ?? "")) != "بسم", "Surah \(surah) still starts with Bismillah")
            }
        }
        #expect(stripped == 112)
        #expect(Self.quran.surah(2).ayahs[0].withoutBismillah == "الٓمٓ")
        #expect(Self.quran.surah(1).ayahs[0].withoutBismillah.hasPrefix("بِسْمِ"))
        #expect(Self.quran.surah(9).ayahs[0].withoutBismillah == Self.quran.surah(9).ayahs[0].text)
    }

    @Test func thePagesHoldTheWholeTextInOrder() {
        var words: [Int: [PageWord]] = [:]
        var order: [Int] = []
        for case .ayahs(let line) in Self.sixteen.pages.joined() {
            for word in line.words {
                if order.last != word.ayah { order.append(word.ayah) }
                words[word.ayah, default: []].append(word)
            }
        }
        #expect(order.count == 6236 && order == order.sorted())
        for (key, its) in words {
            #expect(its.dropLast().map(\.text) == Self.indoPak[key]?.words, "\(key)")
            #expect(its.last!.end && its.filter(\.end).count == 1, "\(key) has one end mark, its last word")
            #expect(its.last!.text.unicodeScalars.reversed().starts(with: Self.indoPak[key]!.signs.unicodeScalars.reversed()), "\(key) keeps its signs")
        }
    }

    @Test func everySurahOpensUnderItsBanner() {
        var surah = 0
        for line in Self.sixteen.pages.joined() {
            switch line {
            case .surahName(let number):
                surah += 1
                #expect(number == surah)
            case .ayahs(let line): #expect(line.words.allSatisfy { $0.ayah / 1000 == surah })
            case .bismillah: break
            }
        }
        #expect(surah == 114)
    }

    @Test func everySurahButTwoHasItsBismillahOnce() {
        for (p, lines) in Self.sixteen.pages.enumerated() {
            for (i, line) in lines.enumerated() {
                guard case .surahName(let surah) = line else { continue }
                let own = lines.indices.contains(i + 1) && lines[i + 1] == .bismillah
                let inBanner = Self.sixteen.bismillahInBanner(p + 1, i)
                #expect([own, inBanner].count { $0 } == (surah == 1 || surah == 9 ? 0 : 1), "surah \(surah)")
            }
        }
    }

    @Test func ayahsAreFoundOnTheirPages() {
        #expect(Self.sixteen.pageCount == 548)
        #expect(Self.sixteen.ayahPages[1001] == 1)
        #expect(Self.sixteen.ayahPages[114006] == Self.sixteen.pageCount)
        // A surah starts at its banner, which can close the page before its first ayah.
        for surah in 1...114 { #expect((0...1).contains(Self.sixteen.ayahPages[surah * 1000 + 1]! - Self.sixteen.surahStartPages[surah - 1]), "surah \(surah)") }
    }

    @Test func pagesKnowTheirSurahAndJuz() {
        let q = Self.sixteen
        #expect(q.surahForPage(1) == 1)
        #expect(q.juzForPage(1) == 1)
        #expect(q.surahStart(2).page == q.surahStartPages[1])
        #expect(q.surahStart(2).line != nil)
        #expect(q.juzForPage(q.pageCount) == 30)
        #expect(q.surahForPage(q.pageCount) == 114 || q.surahForPage(q.pageCount) > 100)
    }

    @Test func indoPakTextHasEveryAyahWithoutItsNumber() throws {
        let text = Self.indoPak
        #expect(text.count == 6236)
        for (key, ayah) in text {
            #expect(ayah.words.allSatisfy { $0.unicodeScalars.contains { (0x0600...0x06FF).contains($0.value) } }, "\(key) has an empty word")
            #expect(!(ayah.text + ayah.signs).unicodeScalars.contains { $0.value == 0x06DD || (0x0660...0x0669).contains($0.value) }, "\(key) keeps its number")
        }
        #expect(text[1001]!.text.hasPrefix("بِسْمِ"))
        #expect(text[1002]!.text.hasPrefix("اَلْحَمْدُ"))
        #expect(text[1007]!.text.hasPrefix("صِرَاطَ"))
        #expect(!text[2001]!.text.isEmpty)
        #expect(!text[114006]!.text.isEmpty)
        // Al-Baqarah's second ayah ends on لا, and Al-Fatiha on a ruku.
        #expect(text[2002]!.signs == "\u{06D9}")
        #expect(text[1007]!.signs == "\u{08D6}")
    }

    @Test func bundledEditionsHaveEveryAyah() async {
        let editions = Editions(assets: Paths.assets, cache: FileManager.default.temporaryDirectory)
        for id in Editions.bundledIDs {
            #expect(await editions.bundled(id)?.count == 6236, "\(id)")
        }
        let surah = try! await editions.surah(1, "en.asad", quran: Self.quran)
        #expect(surah.count == 7)
        #expect(surah.keys.sorted() == Array(1...7))
        #expect(await editions.bundled("en.sahih") == nil)
    }

    @Test func namesAndReciters() {
        #expect(SurahNames.urdu.count == 115 && SurahNames.urdu[1] == "الفاتحہ")
        #expect(SurahNames.urduMeanings.count == 115)
        #expect(JuzNames.english.count == 30 && JuzNames.arabic.count == 30)
        #expect(Reciter.of(nil) == .abdullahbasfar)
        #expect(Reciter.alafasy.ayahLink(ayah: 1, surah: 1, ayahInSurah: 1).absoluteString == "https://cdn.islamic.network/quran/audio/64/ar.alafasy/1.mp3")
        #expect(Reciter.yasserAlDousaryAyahs.ayahLink(ayah: 8, surah: 2, ayahInSurah: 1).absoluteString == "https://the-quran-project.github.io/Quran-Audio/Data/4/2_1.mp3")
        #expect(Bookmark.of("2:255") == Bookmark(surah: 2, ayah: 255))
        #expect(Bookmark.of("2:x") == nil)
    }
}
