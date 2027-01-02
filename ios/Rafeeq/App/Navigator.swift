import RafeeqCore
import SwiftUI
import UIKit

/// The screens pushed over the tabs.
enum Route: Hashable {
    case prayerTimes
    case hijriCalendar
    case ramadan
    case tasbih
    case tasbihInsights
    case khatm
    /// The house of duas, or straight into a part and the paper of a dua there.
    case duas(part: String? = nil, dua: Int? = nil)
    case prayerTracker
    case prayerInsights
    case fasting
    case fastInsights
    case asmaList
    case asmaDetail(refs: [String], index: Int)
    case namaz(tab: Int)
    case namazGuide
    case wudu
    case ayahPicture(surah: Int?, ayah: Int?, look: ShareLook? = nil)
    case pictureSurahPicker
    case pictureAyahPicker
    /// The 16 line Quran's own first page, its reader, and the reader's index.
    case sixteenLineHome
    case sixteenLine
    case sixteenLineIndex(page: Int)
    case notificationEditor(String)
    case insights
    case calculationMethod
    case notificationSettings
    case quranSettings
    case licences
    case licenceDetail(Int)
    case version
    #if DEBUG
    // The Developer screens, in debug builds only: the screen, its stored data, one stored
    // key's value and the pending notifications.
    case developer
    case developerStorage
    case developerValue(String)
    case developerNotifications
    #endif
    case chooseReciter
    case translationPicker(forPicture: Bool)
    /// [ayah] is the surah's own number, or with a juz the ayah's number in the whole Quran.
    case quranReader(surah: Int?, ayah: Int?, juz: Int?)
    case quranSectionPicker(juz: Bool, audio: Bool)
    case quranAyahPicker(audio: Bool)
    case prayerAdvanced
    case feedback
    case customizeToday
}

/// The tab shown and the screens pushed over it.
@MainActor @Observable
final class Navigator {
    static let shared = Navigator()

    /// The tab shown; choosing one leaves a sidebar page (on wide screens) for it.
    var tab = Tab.home { didSet { root = nil } }
    var path: [Route] = []
    /// On wide screens (iPad, Mac) the sidebar can open a page of Explore in place of a tab:
    /// that page, with the screens pushed over it. Nil while a tab is shown.
    var root: Route?
    /// Whether the sidebar stands in for the tab bar (iPad and Mac, when the window is wide).
    var sidebar = false
    /// Asked from the menu (⌘F): Home's search field takes the typing.
    var searchRequests = 0
    /// The Tilawat screen, risen from the mini player over whatever was open.
    private(set) var listening = false
    /// False until onboarding is finished and its film seen; till then it stands in for the tabs.
    var onboarded = RafeeqCore.Settings.shared.flag(onboardingDone) && RafeeqCore.Settings.shared.flag(filmSeen)

    enum Tab: Int, CaseIterable { case home, quran, qibla, settings }

    func push(_ route: Route) { path.append(route) }

    func listen(_ on: Bool = true) {
        withAnimation(UIAccessibility.isReduceMotionEnabled ? .easeOut(duration: 0.2) : .spring(response: 0.46, dampingFraction: 0.9)) { listening = on }
    }

    /// A tab or a sidebar page, as the sidebar shows which one is open.
    enum Place: Hashable {
        case tab(Tab)
        case page(Route)
    }

    var place: Place { root.map { .page($0) } ?? .tab(tab) }

    /// Opens a tab or a sidebar page, from its start.
    func go(_ place: Place) {
        path.removeAll()
        switch place {
        case .tab(let tab):
            self.tab = tab
            root = nil
        case .page(let route):
            root = route
        }
    }

    /// A page Explore opens: with the sidebar, as the sidebar's own page; else over the tab.
    func open(_ route: Route) {
        if sidebar, SidebarPage.all.contains(where: { $0.route == route }) {
            go(.page(route))
        } else {
            push(route)
        }
    }

    /// The window went narrow (Split View, Slide Over, a small Mac window): the tab bar comes
    /// back, and a sidebar page stays open, pushed over Home.
    func leaveSidebar() {
        sidebar = false
        if let root {
            let rest = path
            tab = .home
            path = [root] + rest
        }
    }

    func pop() { if !path.isEmpty { path.removeLast() } }
}

// The app draws its own app bars, so the system bar is hidden; this keeps the
// edge swipe that goes back.
extension UINavigationController: @retroactive UIGestureRecognizerDelegate {
    override open func viewDidLoad() {
        super.viewDidLoad()
        interactivePopGestureRecognizer?.delegate = self
    }

    public func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        guard viewControllers.count > 1 else { return false }
        // The keyboard goes down as the swipe starts, as the back arrow does first.
        view.endEditing(true)
        return true
    }

    /// A touch in the app bar is left to it: there the edge swipe would hold the back arrow's tap
    /// until it had decided it was no swipe, so going back by the arrow could lag.
    public func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        guard gestureRecognizer === interactivePopGestureRecognizer else { return true }
        return touch.location(in: view).y > view.safeAreaInsets.top + 56
    }
}
