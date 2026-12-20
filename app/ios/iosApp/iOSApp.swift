import SwiftUI
import WidgetKit
import app_ios

class AppDelegate: UIResponder, UIApplicationDelegate {
    lazy var applicationComponent: IosApplicationComponent = createApplicationComponent(
        appDelegate: self
    )

    func application(
        _: UIApplication,
        didFinishLaunchingWithOptions _: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
//        if !(FirebaseOptions.defaultOptions()?.apiKey?.isEmpty ?? true) {
//            FirebaseApp.configure()
//        }
        applicationComponent.startupInitializer.initialize()
        return true
    }

    // iOS relaunches or wakes the app to hand over downloads that finished in the background
    func application(
        _: UIApplication,
        handleEventsForBackgroundURLSession identifier: String,
        completionHandler: @escaping () -> Void
    ) {
        _ = BackgroundDownloadsKt.handleEventsForBackgroundURLSession(
            identifier: identifier,
            completionHandler: completionHandler
        )
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

	var body: some Scene {
		WindowGroup {
			let uiComponent = createHomeUiControllerComponent(
                applicationComponent: delegate.applicationComponent
            )
            ContentView(component: uiComponent)
                // A widget was tapped: it says where in the app to go
                .onOpenURL { url in
                    _ = delegate.applicationComponent.systemWidgets.open(url: url.absoluteString)
                }
		}
	}
}

private func createApplicationComponent(
    appDelegate: AppDelegate
) -> IosApplicationComponent {
    var component = IosApplicationComponentKt.createIosApplicationComponent()
    IosComponentHolder().addComponent(component: component)
    // Before anything starts, as restoring the signed-in session is what first feeds the widgets
    component.systemWidgets.host = WidgetCenterHost.shared
    WidgetActionRouter.perform = { action in
        _ = try? await SystemWidgetsKt.performWidgetAction(action: action)
    }
    return component
}

/// Redraws the widgets when Kotlin has written them a new snapshot.
private final class WidgetCenterHost: SystemWidgetsHost {
    static let shared = WidgetCenterHost()

    func reloadTimelines() {
        WidgetCenter.shared.reloadAllTimelines()
    }
}

private func createHomeUiControllerComponent(
    applicationComponent: IosApplicationComponent
) -> HomeUiControllerComponent {
    var component = applicationComponent.createHomeUiControllerComponent()
    IosComponentHolder().addComponent(component: component)
    return component
}
