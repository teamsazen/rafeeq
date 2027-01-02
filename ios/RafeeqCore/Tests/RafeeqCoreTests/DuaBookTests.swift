import Foundation
import Testing
@testable import RafeeqCore

/// The same as Android's DuaBookTest.
struct DuaBookTests {
    private let book: DuaBook

    init() throws {
        let file = URL(filePath: #filePath).deletingLastPathComponent().appending(path: "../../../../android/app/src/main/assets/duas.json")
        book = try DuaBook(json: Data(contentsOf: file))
    }

    @Test func everyDuaIsInAPartOnce() {
        #expect(book.count == 121)
        #expect(book.parts.reduce(0) { $0 + $1.duas.count } == 121)
        #expect(DuaBook.rooms.allSatisfy { book.part($0) != nil })
        for hour in 0..<24 { #expect(book.part(DuaBook.part(at: hour)) != nil) }
    }

    @Test func whatIsWrittenIsWhole() {
        for dua in book.parts.flatMap(\.duas) {
            #expect(!dua.arabic.isEmpty && !dua.transliteration.isEmpty && !dua.english.isEmpty && dua.times > 0)
            #expect([true, false].allSatisfy { !dua.title(urdu: $0).isEmpty && !dua.reference(urdu: $0).isEmpty })
            // An Urdu meaning always says who it is by.
            #expect((dua.urdu != nil) == (dua.source != nil))
        }
    }

    @Test func searchFindsThem() {
        #expect(book.search("ayat al kursi").first?.id == 13)
        #expect(book.search("آیت الکرسی").first?.id == 13)
        #expect(book.search("allahumma laka sumtu").contains { $0.id == 65 })
        #expect(book.search("travel").contains { book.part(of: $0.id)?.id == "travel" })
        #expect(book.search("zzqx").isEmpty)
    }
}
