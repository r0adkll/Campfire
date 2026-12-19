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

/// Draws the app's tabs and its pages' buttons with the system bars, which iOS moves to the side of
/// the iPhone Duo.
///
/// Every tab shows the same Compose view controller, which does its own navigation. UIKit wants a
/// view controller per tab, so each tab gets an empty slot and the selected one holds Compose.
@available(iOS 26.0, *)
private final class CampfireTabBarController: UITabBarController, UITabBarControllerDelegate, SystemTabBarHost,
    SystemPageBarHost
{
    private let systemTabBar: SystemTabBar
    private let systemPageBar: SystemPageBar
    private var compose: UIViewController!
    private var tabIds: [String] = []
    private var navigationButtons: [SystemPageButton] = []
    private var actionButtons: [SystemPageButton] = []
    private var styleRegistration: UITraitChangeRegistration?
    private var tabletopObserver: AnyObject?

    init(component: HomeUiControllerComponent) {
        systemTabBar = component.systemTabBar
        systemPageBar = component.systemPageBar
        super.init(nibName: nil, bundle: nil)
        // Compose reads the host when it's created
        systemTabBar.host = self
        systemPageBar.host = self
        compose = component.uiViewControllerFactory()
        delegate = self
        #if compiler(>=6.4)
            if #available(iOS 27.1, *) {
                tabletopObserver = TabletopObserver(view: compose.view, fold: component.systemFold)
            }
        #endif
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

    func updateStyle(isDark: KotlinBoolean?) {
        // On the view, as SwiftUI resets the controller's own
        view.overrideUserInterfaceStyle = isDark.map { $0.boolValue ? .dark : .light } ?? .unspecified
        passSystemStyleToCompose()
    }

    /// The app can be set to follow the system, so Compose still has to see the system's own style.
    private func passSystemStyleToCompose() {
        guard let window = view.window else { return }
        compose.overrideUserInterfaceStyle = window.traitCollection.userInterfaceStyle
    }

    override func viewIsAppearing(_ animated: Bool) {
        super.viewIsAppearing(animated)
        passSystemStyleToCompose()
        guard styleRegistration == nil, let window = view.window else { return }
        styleRegistration = window.registerForTraitChanges([UITraitUserInterfaceStyle.self]) {
            [weak self] (_: UIWindow, _: UITraitCollection) in self?.passSystemStyleToCompose()
        }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        // The fold moves in the window as the phone turns
        #if compiler(>=6.4)
            if #available(iOS 27.1, *) { (tabletopObserver as? TabletopObserver)?.report() }
        #endif
    }

    func updatePage(navigation: [SystemPageButton], actions: [SystemPageButton]) {
        navigationButtons = navigation
        actionButtons = actions
        (selectedTab?.viewController as? PageNavigationController).map(showButtons)
    }

    fileprivate func showButtons(in page: PageNavigationController) {
        page.show(navigation: navigationButtons, actions: actionButtons)
    }

    private func makeTab(id: String, title: String, symbol: String) -> UITab {
        UITab(title: title, image: UIImage(systemName: symbol), identifier: id) { [compose, systemPageBar] _ in
            PageNavigationController(content: ComposeSlot(compose: compose!), pageBar: systemPageBar)
        }
    }
}

/// Shows the page's buttons in a navigation bar over Compose. The pages draw their own titles and
/// do their own navigation, so this only ever has the one view controller.
@available(iOS 26.0, *)
private final class PageNavigationController: UINavigationController {
    private let pageBar: SystemPageBar

    init(content: UIViewController, pageBar: SystemPageBar) {
        self.pageBar = pageBar
        super.init(navigationBarClass: PassthroughNavigationBar.self, toolbarClass: nil)
        viewControllers = [content]
        let appearance = UINavigationBarAppearance()
        appearance.configureWithTransparentBackground()
        navigationBar.standardAppearance = appearance
        navigationBar.scrollEdgeAppearance = appearance
        setNavigationBarHidden(true, animated: false)
        #if compiler(>=6.4)
            if #available(iOS 27.1, *) {
                registerForTraitChanges(UITraitCollection.systemTraitsAffectingVerticalBarEdge) {
                    (controller: PageNavigationController, _: UITraitCollection) in controller.reportPlacement()
                }
            }
        #endif
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        // Compose handles the swipe back, and these would take it first
        interactivePopGestureRecognizer?.isEnabled = false
        interactiveContentPopGestureRecognizer?.isEnabled = false
    }

    @available(*, unavailable)
    required init?(coder _: NSCoder) {
        fatalError("init(coder:) is not supported")
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        (tabBarController as? CampfireTabBarController)?.showButtons(in: self)
    }

    override func viewIsAppearing(_ animated: Bool) {
        super.viewIsAppearing(animated)
        reportPlacement()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        // The pages leave room for the bar themselves, so take back what it adds to their insets.
        // Along the side it still adds a margin to the top.
        let extra = isNavigationBarHidden ? 0 : max(0, navigationBar.frame.maxY - view.safeAreaInsets.top)
        if let content = viewControllers.first, content.additionalSafeAreaInsets.top != -extra {
            content.additionalSafeAreaInsets.top = -extra
        }
        reportPlacement()
    }

    func show(navigation: [SystemPageButton], actions: [SystemPageButton]) {
        let item = viewControllers.first?.navigationItem
        let navigationItems = navigation.enumerated().map { index, button in
            makeItem(button, onMenuItem: { _ in }) { [pageBar] in pageBar.selectNavigation(index: Int32(index)) }
        }
        let actionItems = actions.enumerated().map { index, button in
            makeItem(button, onMenuItem: { [pageBar] menuIndex in
                pageBar.selectMenuItem(actionIndex: Int32(index), index: Int32(menuIndex))
            }, onClick: { [pageBar] in pageBar.selectAction(index: Int32(index)) })
        }
        item?.leftBarButtonItems = navigationItems
        // These run from the trailing edge
        item?.rightBarButtonItems = actionItems.reversed()
        // The iPhone Duo only moves the buttons of a visible bar to its side
        setNavigationBarHidden(navigation.isEmpty && actions.isEmpty, animated: false)
    }

    private func makeItem(
        _ button: SystemPageButton,
        onMenuItem: @escaping (Int) -> Void,
        onClick: @escaping () -> Void
    ) -> UIBarButtonItem {
        let image = UIImage(systemName: button.symbol)
        let item: UIBarButtonItem
        if button.menu.isEmpty {
            item = UIBarButtonItem(image: image, primaryAction: UIAction { _ in onClick() })
        } else {
            item = UIBarButtonItem(image: image, menu: makeMenu(button.menu, onSelect: onMenuItem))
        }
        item.accessibilityLabel = button.label
        item.isEnabled = button.isEnabled
        item.isSelected = button.isSelected
        #if compiler(>=6.4)
            if #available(iOS 27.1, *) { item.axisBehavior = .verticalPreferred }
        #endif
        return item
    }

    private func makeMenu(_ items: [SystemPageMenuItem], onSelect: @escaping (Int) -> Void) -> UIMenu {
        let actions = items.enumerated().map { index, item in
            UIAction(
                title: item.label,
                image: item.color.flatMap {
                    UIImage(systemName: "circle.fill")?.withTintColor($0, renderingMode: .alwaysOriginal)
                } ?? item.symbol.flatMap { UIImage(systemName: $0) },
                attributes: item.isDestructive ? .destructive : []
            ) { _ in onSelect(index) }
        }
        let areSwatches = items.allSatisfy { $0.color != nil }
        return UIMenu(options: areSwatches ? .displayAsPalette : [], children: actions)
    }

    private func reportPlacement() {
        #if compiler(>=6.4)
            if #available(iOS 27.1, *), traitCollection.verticalBarEdge != .unspecified {
                pageBar.placeAtSide(isTrailing: traitCollection.verticalBarEdge == .trailing)
                return
            }
        #endif
        let height = navigationBar.intrinsicContentSize.height
        pageBar.placeAtTop(height: height > 0 ? height : 54)
    }
}

/// Only its buttons take touches. The rest of the bar lies over the page's title.
@available(iOS 26.0, *)
private final class PassthroughNavigationBar: UINavigationBar {
    override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
        let hit = super.hitTest(point, with: event)
        var view = hit
        while let current = view, current !== self {
            if current is UIControl { return hit }
            view = current.superview
        }
        return nil
    }
}

@available(iOS 26.0, *)
private final class ComposeSlot: UIViewController {
    private let compose: UIViewController

    private let menuShield = MenuShield()

    init(compose: UIViewController) {
        self.compose = compose
        super.init(nibName: nil, bundle: nil)
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        menuShield.frame = view.bounds
        menuShield.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(menuShield)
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
        view.insertSubview(compose.view, belowSubview: menuShield)
        compose.didMove(toParent: self)
    }
}

/// Lies over Compose, and takes touches only while a menu is open. The touch that closes a menu
/// reaches what's under it too, where Compose would take it as a tap on the page.
@available(iOS 26.0, *)
private final class MenuShield: UIView {
    override func point(inside _: CGPoint, with _: UIEvent?) -> Bool { isMenuOpen }

    /// UIKit only tells the bar button itself about its menu, so look for the menu's own view
    private var isMenuOpen: Bool {
        window?.subviews.contains { String(describing: type(of: $0)).contains("ContextMenu") } == true
    }
}

/// Tells Compose when the iPhone Duo stands half open with its fold across the window, so the app
/// can put the player below the fold as it does on a half-open Android foldable. Compose's window
/// posture can't see the Duo's hinge. Whether it's half open comes from a hinge interaction, and
/// where the fold lies from the view's division region.
#if compiler(>=6.4)
    @available(iOS 27.1, *)
    private final class TabletopObserver {
        private weak var view: UIView?
        private let systemFold: SystemFold
        private var isPartlyOpen = false
        private var fold: CGRect?

        /// `view` is the Compose controller's, whose coordinates are Compose's window coordinates.
        init(view: UIView, fold systemFold: SystemFold) {
            self.view = view
            self.systemFold = systemFold
            view.addInteraction(
                UIHingeInteraction { [weak self] _, update in
                    guard let self else { return }
                    self.isPartlyOpen = update.hinge?.status == .partiallyOpen
                    self.report()
                })
        }

        func report() {
            guard let view else { return }
            var fold: CGRect?
            if isPartlyOpen {
                fold = view.reservedRegions(kind: .division)
                    .first { $0.isActive && $0.frame.width > $0.frame.height }?.frame
            }
            guard fold != self.fold else { return }
            self.fold = fold
            if let fold {
                systemFold.showTabletop(
                    left: Double(fold.minX), top: Double(fold.minY), right: Double(fold.maxX),
                    bottom: Double(fold.maxY))
            } else {
                systemFold.clearTabletop()
            }
        }
    }
#endif
