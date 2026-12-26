import XCTest

/// 10.10: what the Classic player's comment button does, song by song. For each song: search, play it from the
/// Songs filter, open the full player, tap "Comments", screenshot, dismiss. The first round taps it on the song
/// restored at launch, before anything is played. `LIMUSIC_COMMENTS_SONGS` = "query|title;query|title".
final class CommentsUITests: XCTestCase {
    private var app: XCUIApplication!

    private func shot(_ name: String, wait: TimeInterval = 2) {
        Thread.sleep(forTimeInterval: wait)
        let a = XCTAttachment(screenshot: app.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    private func any(_ format: String, _ arg: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: format, arg)).firstMatch
    }

    /// Taps the full player's comment button, screenshots the result, then closes whatever opened.
    private func tapComments(_ name: String) {
        let button = app.buttons["Comments"].firstMatch
        if !button.waitForExistence(timeout: 5) {
            shot("\(name)-no-button", wait: 0)
            return
        }
        button.tap()
        shot("\(name)-1s", wait: 1)
        shot("\(name)-6s", wait: 5)
        // A tap above the sheet lands in the status bar and doesn't close it (10.10b): drag it down by its handle.
        // With no sheet the drag goes from the player's top bar down over the cover.
        let handle = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.09))
        handle.press(forDuration: 0.1, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.95)))
        Thread.sleep(forTimeInterval: 3)
        shot("\(name)-closed", wait: 0)
    }

    func testCommentButton() {
        continueAfterFailure = true
        let env = ProcessInfo.processInfo.environment
        let songs = (env["LIMUSIC_COMMENTS_SONGS"]
            ?? "Baby Shark Pinkfong|Baby Shark;Billie Jean Michael Jackson|Billie Jean")
            .split(separator: ";").map { $0.split(separator: "|").map(String.init) }

        // One launch per song: a fresh queue from search, then Next within that queue.
        for (i, song) in songs.enumerated() {
            let (query, title) = (song[0], song[1])
            app = XCUIApplication()
            app.launchEnvironment["LIMUSIC_ENGINE"] = env["LIMUSIC_ENGINE"] ?? "standard"
            app.launch()
            Thread.sleep(forTimeInterval: 8)
            app.staticTexts["Search"].firstMatch.tap()
            let field = app.textViews.firstMatch
            if field.waitForExistence(timeout: 5) {
                field.tap()
                field.typeText(query + "\n")
            }
            Thread.sleep(forTimeInterval: 6)
            app.buttons["Songs"].firstMatch.tap()
            Thread.sleep(forTimeInterval: 5)
            app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", title)).firstMatch.tap()
            Thread.sleep(forTimeInterval: 10)
            any("label BEGINSWITH %@", title).tap()
            Thread.sleep(forTimeInterval: 4)
            shot("\(i + 1)a-player", wait: 0)
            tapComments("\(i + 1)a-comments")
            // Next (402 x 874 pt screen): the following song is in the queue already.
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.778, dy: 0.799)).tap()
            Thread.sleep(forTimeInterval: 8)
            shot("\(i + 1)b-player", wait: 0)
            tapComments("\(i + 1)b-comments")
            app.terminate()
        }
    }
}
