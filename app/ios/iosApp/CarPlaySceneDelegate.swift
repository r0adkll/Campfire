import CarPlay
import app_ios

/// The CarPlay scene, named in Info.plist. The car's screen is built from templates rather than
/// views, and Kotlin fills them in (`app.campfire.ios.carplay`).
class CarPlaySceneDelegate: UIResponder, CPTemplateApplicationSceneDelegate {
    func templateApplicationScene(
        _: CPTemplateApplicationScene,
        didConnect interfaceController: CPInterfaceController
    ) {
        CarPlayKt.carPlayDidConnect(interfaceController: interfaceController)
    }

    func templateApplicationScene(
        _: CPTemplateApplicationScene,
        didDisconnectInterfaceController _: CPInterfaceController
    ) {
        CarPlayKt.carPlayDidDisconnect()
    }
}
