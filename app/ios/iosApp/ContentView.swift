import SwiftUI
import app_ios

struct ContentView: View {
    private let component: HomeUiControllerComponent

    init(component: HomeUiControllerComponent) {
        self.component = component
    }

    var body: some View {
        ComposeView(component: self.component)
            .ignoresSafeArea(.all, edges: .all)
    }
}

struct ComposeView: UIViewControllerRepresentable {
    private let component: HomeUiControllerComponent

    init(component: HomeUiControllerComponent) {
        self.component = component
    }

    func makeUIViewController(context _: Context) -> UIViewController {
        // The iPad keeps Campfire's own rail, and before iOS 26 the system bars aren't glass
        if #available(iOS 26.0, *), UIDevice.current.userInterfaceIdiom == .phone {
            return CampfireTabBarController(component: component)
        }
        return component.uiViewControllerFactory()
    }

    func updateUIViewController(_: UIViewController, context _: Context) {}
}

/// Draws the app's tabs with the system tab bar, which iOS moves to the side of the iPhone Duo.
///
/// Every tab shows the same Compose view controller, which does its own navigation. UIKit wants a
/// view controller per tab, so each tab gets an empty slot and the selected one holds Compose.
@available(iOS 26.0, *)
private final class CampfireTabBarController: UITabBarController, UITabBarControllerDelegate, SystemTabBarHost {
    private let systemTabBar: SystemTabBar
    private var compose: UIViewController!
    private var tabIds: [String] = []

    init(component: HomeUiControllerComponent) {
        systemTabBar = component.systemTabBar
        super.init(nibName: nil, bundle: nil)
        // Compose reads the host when it's created
        systemTabBar.host = self
        compose = component.uiViewControllerFactory()
        delegate = self
        // Signing in happens before there are any tabs to show
        tabs = [makeTab(id: "signed-out", title: "", symbol: "house")]
        setTabBarHidden(true, animated: false)
    }

    @available(*, unavailable)
    required init?(coder _: NSCoder) {
        fatalError("init(coder:) is not supported")
    }

    func update(tabs: [SystemTab], selectedIndex: Int32, isHidden: Bool, selectedColor: UIColor?) {
        if !tabs.isEmpty {
            let ids = tabs.map(\.id)
            if ids != tabIds {
                tabIds = ids
                self.tabs = tabs.map { makeTab(id: $0.id, title: $0.title, symbol: $0.symbol) }
            }
            let tab = self.tabs[Int(selectedIndex)]
            if selectedTab !== tab { selectedTab = tab }
        }
        // The iPhone Duo's side bar takes the view's tint, not the tab bar's
        tabBar.tintColor = selectedColor
        view.tintColor = selectedColor
        if isTabBarHidden != isHidden { setTabBarHidden(isHidden, animated: true) }
    }

    func tabBarController(_: UITabBarController, shouldSelectTab tab: UITab) -> Bool {
        if let index = tabIds.firstIndex(of: tab.identifier) {
            systemTabBar.select(index: Int32(index))
        }
        return true
    }

    private func makeTab(id: String, title: String, symbol: String) -> UITab {
        UITab(title: title, image: UIImage(systemName: symbol), identifier: id) { [compose] _ in
            ComposeSlot(compose: compose!)
        }
    }
}

@available(iOS 26.0, *)
private final class ComposeSlot: UIViewController {
    private let compose: UIViewController

    init(compose: UIViewController) {
        self.compose = compose
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder _: NSCoder) {
        fatalError("init(coder:) is not supported")
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        guard compose.parent !== self else { return }
        compose.willMove(toParent: nil)
        compose.view.removeFromSuperview()
        compose.removeFromParent()
        addChild(compose)
        compose.view.frame = view.bounds
        compose.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(compose.view)
        compose.didMove(toParent: self)
    }
}
