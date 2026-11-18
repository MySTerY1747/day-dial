import QuietIntervalKit
import SwiftUI
import UserNotifications

@main
struct QuietIntervalApp: App {
    @UIApplicationDelegateAdaptor(IntervalDelegate.self) private var delegate

    var body: some Scene {
        WindowGroup {
            IntervalController().ignoresSafeArea(.container)
        }
    }
}

struct IntervalController: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosPlatformKt.mainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

final class IntervalDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completion: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completion(notification.request.content.sound == nil ? [.banner] : [.banner, .sound])
    }
}
