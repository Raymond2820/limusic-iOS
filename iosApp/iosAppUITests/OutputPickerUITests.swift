import XCTest

/// 11.3: the players' headphones button on iOS. Plays a song from search, opens the full player (in the stored
/// style), taps the button at `LIMUSIC_OUTPUT_BUTTON` ("x,y" in points on a 402 x 874 screen; Classic's is 355,94;
/// without it, only the player is captured), and screenshots what opens. The simulator never shows Apple's route
/// picker, not even for a real tap on a visible AVRoutePickerView, so here this only shows that no sheet opens and
/// app.log says `route picker opened`; the picker itself is checked on the iPhone.
final class OutputPickerUITests: XCTestCase {
    private var app: XCUIApplication!

    private func shot(_ name: String, wait: TimeInterval = 2) {
        Thread.sleep(forTimeInterval: wait)
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    private func dump(_ name: String) {
        let a = XCTAttachment(string: app.debugDescription)
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    private func tap(_ x: Double, _ y: Double) {
        app.coordinate(withNormalizedOffset: CGVector(dx: x / 402.0, dy: y / 874.0)).tap()
    }

    func testOutputButton() {
        continueAfterFailure = true
        let env = ProcessInfo.processInfo.environment
        app = XCUIApplication()
        app.launchEnvironment["LIMUSIC_ENGINE"] = env["LIMUSIC_ENGINE"] ?? "advanced"
        app.launch()
        Thread.sleep(forTimeInterval: 8)

        app.staticTexts["Search"].firstMatch.tap()
        let field = app.textViews.firstMatch
        if field.waitForExistence(timeout: 5) {
            field.tap()
            field.typeText((env["LIMUSIC_OUTPUT_QUERY"] ?? "Billie Jean Michael Jackson") + "\n")
        }
        Thread.sleep(forTimeInterval: 6)
        app.buttons["Songs"].firstMatch.tap()
        Thread.sleep(forTimeInterval: 5)
        let title = env["LIMUSIC_OUTPUT_TITLE"] ?? "Billie Jean"
        app.staticTexts.matching(NSPredicate(format: "label == %@", title)).firstMatch.tap()
        Thread.sleep(forTimeInterval: 10)
        app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", title)).firstMatch.tap()
        Thread.sleep(forTimeInterval: 4)
        shot("1-player", wait: 0)
        dump("1-player-tree")

        guard let point = env["LIMUSIC_OUTPUT_BUTTON"]?.split(separator: ",").compactMap({ Double($0) }), point.count == 2 else { return }
        tap(point[0], point[1])
        shot("2-picker-1s", wait: 1)
        shot("3-picker-3s", wait: 2)
        dump("3-picker-tree")
        // The picker is a system view: what iOS shows, and whether it lists "iPhone".
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        let a = XCTAttachment(string: springboard.debugDescription)
        a.name = "3-springboard-tree"
        a.lifetime = .keepAlways
        add(a)
        // Close it the way a person would: a tap outside it, at the top of the screen.
        tap(201, 120)
        shot("4-closed", wait: 2)
        // A second time: the picker view is reused.
        tap(point[0], point[1])
        shot("5-again", wait: 2)
        tap(201, 120)
        shot("6-closed", wait: 2)
    }
}
