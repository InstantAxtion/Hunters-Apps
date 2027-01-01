"""Run from the checkout after building the release candidate."""
import hashlib
import sys
import threading
from pathlib import Path
from zipfile import ZipFile
from playwright.sync_api import sync_playwright
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import serve


def action_colors(page, selector):
    return page.locator(selector).evaluate_all("""buttons =>
        Object.fromEntries(buttons.map(b => [b.dataset.app, getComputedStyle(b).color]))""")


serve.APK = serve.ROOT / "build/Hunters-Everything-App.apk"
server = serve.ThreadingHTTPServer(("127.0.0.1", 0), serve.Catalog)
threading.Thread(target=server.serve_forever, daemon=True).start()
url = f"http://127.0.0.1:{server.server_port}/"
with ZipFile(serve.APK) as apk:
    assert not any(name.lower().endswith(".apk") for name in apk.namelist())
    for name in apk.namelist():
        if name.endswith('.dex'):
            dex = apk.read(name)
            assert b'PackageInstaller' not in dex and b'MANAGE_UNKNOWN_APP_SOURCES' not in dex
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path="/usr/bin/chromium")
    errors = []
    for width in (320, 390, 740, 960, 1360):
        page = browser.new_page(viewport={"width": width, "height": 860})
        page.on("pageerror", lambda err: errors.append(err))
        page.goto(url)
        page.evaluate("document.fonts.ready")
        assert page.locator("article").count() == 2
        assert page.locator('#organize').is_hidden()
        assert page.locator('#notes').is_hidden()
        assert page.locator('#pages').is_hidden()
        assert page.locator("#count").inner_text() == "2"
        assert page.locator("article .art").count() == 2
        assert page.locator("#featured-platforms .platform").inner_text() == "Android"
        assert page.locator("article .platform").all_inner_texts() == ["Android", "Android"]
        assert page.locator("article").get_by_role("group", name="Available on Android").count() == 2
        assert page.locator("#brand-mark .symbol").count() == 1
        assert "Account Security" not in page.locator("body").inner_text()
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
        assert page.evaluate("getComputedStyle(document.documentElement).colorScheme") == "dark"
        accents = action_colors(page, "article button[data-app]")
        assert accents["player"] != accents["bills"]
        feature_color = "getComputedStyle(document.querySelector('#featured button')).backgroundColor"
        assert page.evaluate(feature_color) == accents["player"]
        assert "Stremio" in page.locator("#featured p").inner_text()
        page.get_by_label("Search apps").fill("stremio")
        assert page.locator("article h3").all_inner_texts() == ["Drift Player"]
        assert "video player for Stremio" in page.locator("article p").inner_text()
        page.get_by_label("Search apps").clear()
        page.get_by_label("Next featured app").click()
        assert page.locator("h1").inner_text() == "WIMPD"
        assert page.evaluate(feature_color) == accents["bills"]
        page.get_by_label("Previous featured app").click()
        page.get_by_label("Search apps").fill("bills")
        assert page.locator("article h3").all_inner_texts() == ["WIMPD"]
        page.get_by_label("Search apps").fill("game")
        page.get_by_text("Clear search").click()
        page.get_by_label("Sort apps").select_option("size")
        assert page.locator("article h3").first.inner_text() == "WIMPD"
        assert action_colors(page, "article button[data-app]") == accents
        page.get_by_label("Search apps").fill("security")
        assert page.locator("article").count() == 0
        page.get_by_text("Clear search").click()
        if width == 390:
            page.route("https://github.com/**", lambda r: r.fulfill(
                headers={"Content-Disposition":"attachment"}, body="test"))
            for name, target in (("Drift Player","Drift/raw/refs/heads/downloads/DriftPlayer.apk"),
                                 ("WIMPD","WIMPD/raw/refs/heads/main/downloads/WIMPD.apk"),
                                 ("Hunters Everything App", None)):
                with page.expect_download(timeout=5000) as download:
                    page.get_by_role("button", name=f"Download {name}").first.click()
                if target:
                    assert download.value.url == "https://github.com/InstantAxtion/" + target
                else:
                    assert download.value.suggested_filename == "Hunters-Everything-App.apk"
                    data = download.value.path().read_bytes()
                    assert data == serve.APK.read_bytes()
                    print("Verified download", hashlib.sha256(data).hexdigest())
        page.close()
    page = browser.new_page(viewport={"width": 390, "height": 840})
    page.set_default_timeout(3500)
    page.on("pageerror", lambda err: errors.append(err))
    page.add_init_script("""window.checks = 0;
    window.model = {apps: {
        hunters:{installed:'1.7.0'}, player:{installed:'2.16',version:'2.16'},
        vault:{installed:'1.0.0',downloadable:false}
    }};
    window.Hunters = {
        state: () => JSON.stringify(model),
        select: id => window.selected=id,
        organizer: () => window.openedOrganizer=true,
        notes: () => window.openedNotes=true,
        addIcon: key => window.iconPin=key,
        pageChanged: internal => window.onBuiltins=internal,
        builtInPage: () => !!window.onBuiltins,
        download: id => window.updated=id,
        check: () => { window.checks++; model.checking=true; refresh(); }
    }""")
    page.goto(url)
    page.evaluate("document.fonts.ready")
    assert page.locator('header #organize').count() == 0
    nav = page.get_by_role("navigation", name="Main navigation")
    builtins = page.locator("#builtins")
    external = page.locator("#downloads")
    open_internal = nav.get_by_role("button", name="Built-in apps", exact=True)
    open_external = nav.get_by_role("button", name="Apps", exact=True)
    assert nav.is_visible() and open_external.get_attribute("aria-current") == "page"
    assert external.is_visible() and builtins.is_hidden()
    page.screenshot(path="build/apps-page.png")
    open_internal.click()
    assert builtins.is_visible() and external.is_hidden() and page.locator("#check").is_hidden()
    assert open_internal.get_attribute("aria-current") == "page" and page.evaluate("onBuiltins")
    page.screenshot(path="build/builtins.png")
    builtins.get_by_role("button", name="App Organizer", exact=True).click()
    assert page.evaluate("openedOrganizer")
    builtins.get_by_role("button", name="Notes", exact=True).click()
    assert page.evaluate("openedNotes")
    assert "aren’t backed up" in builtins.inner_text()
    assert builtins.locator(".art .symbol").count() == 2
    for name, key in (("Notes", "notes"), ("App Organizer", "organizer")):
        builtins.get_by_label("Add " + name + " app icon").click()
        assert page.evaluate("iconPin") == key
    assert "widget" not in builtins.inner_text().lower()
    assert builtins.locator("[data-widget]").count() == 0
    assert builtins.locator(".home-actions button").all_inner_texts() == ["Add app icon", "Add app icon"]
    page.evaluate("refresh()")
    assert builtins.is_visible() and external.is_hidden()
    for width in (320, 360, 390, 740, 960):
        page.set_viewport_size({"width": width, "height": 800})
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
        assert page.locator("#notes").bounding_box()["y"] < nav.bounding_box()["y"]
        for action in builtins.locator(".home-actions button").all():
            assert action.bounding_box()["height"] >= 48
            assert action.evaluate("b => b.scrollWidth <= b.clientWidth")
    page.set_viewport_size({"width": 390, "height": 840})
    assert page.evaluate("back()") and external.is_visible() and builtins.is_hidden()
    assert not page.evaluate("back()")
    page.get_by_label("Search apps").fill("bills")
    open_internal.click()
    open_external.click()
    assert page.get_by_label("Search apps").input_value() == "bills"
    page.get_by_label("Search apps").clear()
    assert page.evaluate("checks") == 0 and not page.evaluate("onBuiltins")
    print("Separate pages, navigation, note warning, Android Back and search retention passed.")
    manager = "Hunters Everything App"
    cards = page.locator("article h3")
    title = page.locator("#update-title")
    check = page.locator("#check")
    apply = page.locator("#apply")
    search = page.get_by_label("Search apps")
    assert nav.get_by_role("button").count() == 2
    assert check.inner_text() == "Check updates" and page.locator("#check-bar #check").is_visible()
    assert page.locator("header #check, #settings, #direct").count() == 0
    assert page.locator("#installed-version").inner_text() == "v1.7.0"
    assert page.locator("#updates").is_hidden()
    assert title.inner_text() == "App updates"
    assert page.evaluate("checks") == 0
    assert cards.all_inner_texts() == ["Drift Player", "WIMPD"]
    assert "Account Security" not in page.locator("body").inner_text()
    assert "Connect GitHub" not in page.locator("body").inner_text()
    assert apply.is_hidden()
    page.get_by_label("Open Drift Player").first.click()
    assert page.evaluate("window.selected") == "player"
    assert page.get_by_role("button", name="Settings").count() == 0
    assert page.get_by_role("button", name="Download latest Hunters APK").count() == 0
    # New timestamps, cache state and hidden vault errors must leave the UI in place.
    page.get_by_label("Next featured app").click()
    search.fill("bills")
    page.evaluate("""window.kept=[document.querySelector('article'),document.querySelector('h1'),
        document.querySelector('#check')]; window.topBefore=kept[0].getBoundingClientRect().top""")
    for n in (1, 2):
        check.click()
        assert check.is_disabled() and check.inner_text() == "Checking…"
        assert page.locator("article button").is_disabled()
        page.evaluate("document.querySelector('#check').click()")
        assert page.evaluate("checks") == n
        page.evaluate("""model.checking=false; model.checked=Date.now();
            model.apps.hunters.downloadable=true; model.apps.vault.issue='No release'; refresh()""")
        assert check.is_enabled() and apply.is_hidden()
        assert title.inner_text() == "Up to date"
        assert page.locator("#last-check").is_visible()
        assert "Up to date" in page.locator("#last-check").inner_text()
        assert "Checked" in page.locator("#update-detail").inner_text()
        assert page.evaluate("kept.every(node=>node.isConnected) && kept[0].getBoundingClientRect().top===topBefore")
        assert search.input_value() == "bills"
        assert page.locator("#featured h1").inner_text() == "WIMPD"
    search.clear()
    # A self-update must be actionable without leaving the catalog.
    page.evaluate("""model.apps.hunters={installed:'1.1.3',update:true,version:'1.2.0'}; refresh()""")
    assert title.inner_text() == "1 update available"
    assert manager in page.locator("#update-detail").inner_text()
    assert apply.inner_text() == "Update app"
    assert cards.all_inner_texts() == [manager, "Drift Player", "WIMPD"]
    assert "v1.1.3 → v1.2.0" in page.locator("article").first.inner_text()
    apply.click()
    assert page.evaluate("window.updated") is None
    assert "Play Protect" in page.locator('dialog').inner_text()
    page.locator('dialog .cancel').click()
    assert page.evaluate("window.updated") is None
    apply.click()
    page.locator('[data-download=hunters]').click()
    assert page.evaluate("updated") == "hunters"
    page.evaluate("""model.apps.bills={installed:'1.3.0',version:'1.3.3',update:true};
        model.apps.vault={downloadable:true,version:'1.1.99',size:8650000}; refresh()""")
    assert title.inner_text() == "2 updates available"
    open_internal.click()
    page.evaluate("refresh()")
    assert page.locator("#updates").is_hidden() and page.locator("#catalog").is_hidden()
    open_external.click()
    assert title.inner_text() == "2 updates available"
    assert page.locator("#hero").is_hidden()
    assert page.locator(".upgrade small").all_inner_texts() == ["Update available"] * 2
    assert page.locator(".upgrade button").all_inner_texts() == ["Update app"] * 2
    assert apply.inner_text() == "Review updates"
    assert page.locator("article .platform").all_inner_texts() == ["Android"] * 4 + ["Windows"]
    assert "8+" not in page.locator("body").inner_text()
    page.get_by_label("Download Account Security").click()
    page.locator('[data-download=vault]').click()
    assert page.evaluate("updated") == "vault"
    search.fill("windows")
    assert cards.all_inner_texts() == ["Account Security"]
    assert title.inner_text() == "2 updates available"
    open_internal.click()
    page.evaluate("refresh()")
    assert page.locator("#updates").is_hidden() and page.locator("#catalog").is_hidden()
    open_external.click()
    assert title.inner_text() == "2 updates available"
    search.clear()
    for order in ("name", "size", "default"):
        page.get_by_label("Sort apps").select_option(order)
        assert cards.all_inner_texts()[2:] == ["Drift Player", "Account Security"]
    for name, key in (("WIMPD", "bills"), (manager, "hunters")):
        page.get_by_role("button", name="Update " + name, exact=True).click()
        page.locator(f'[data-download={key}]').click()
        assert page.evaluate("updated") == key
    apply.click()
    assert page.locator("dialog [data-download]").count() == 2
    page.locator("[data-download=bills]").click()
    assert page.evaluate("updated") == "bills"
    assert check.is_enabled() and apply.is_visible()
    page.evaluate("""model.apps.player={};
        model.apps.hunters={installed:'1.2.0'}; model.apps.bills={installed:'1.3.3'};
        model.apps.vault={version:'1.1', installed:'1.0', downloadable:true, update:true}; refresh()""")
    assert cards.all_inner_texts() == ["Account Security", "WIMPD", "Drift Player"]
    assert page.locator("article").get_by_label("Download Drift Player").is_visible()
    # No cached APK or release metadata can make Timer a new install.
    page.evaluate("""model.apps={timer:{version:'2.17',downloadable:true},hunters:{installed:'1.2.1'}};refresh()""")
    assert cards.all_inner_texts() == ["Drift Player", "WIMPD"]
    assert page.locator("[data-app=timer]").count() == 0
    # With only Timer installed, it can open and update, never download.
    page.evaluate("""model.apps.timer={installed:'2.16',version:'2.16'};refresh()""")
    assert cards.all_inner_texts() == ["Drift Player Timer", "WIMPD"]
    assert page.locator("#featured h1").inner_text() == "Drift Player Timer"
    assert page.get_by_label("Download Drift Player Timer").count() == 0
    search.fill("timer")
    assert cards.all_inner_texts() == ["Drift Player Timer"]
    search.clear()
    page.get_by_label("Open Drift Player Timer").first.click()
    assert page.evaluate("selected") == "timer"
    assert apply.is_hidden()
    page.evaluate("""model.apps.timer={installed:'2.16',version:'2.17',update:true};refresh()""")
    assert title.inner_text() == "1 update available"
    assert "v2.16 → v2.17" in page.locator("article").first.inner_text()
    apply.click()
    page.locator('[data-download=timer]').click()
    assert page.evaluate("updated") == "timer"
    page.evaluate("""model.apps.player={installed:'2.16',version:'2.17',update:true};refresh()""")
    assert cards.all_inner_texts() == ["Drift Player", "Drift Player Timer", "WIMPD"]
    for name, key in (("Drift Player", "player"), ("Drift Player Timer", "timer")):
        page.locator("article").get_by_label("Update " + name, exact=True).click()
        page.locator(f'[data-download={key}]').click()
        assert page.evaluate("updated") == key
    assert apply.inner_text() == "Review updates"
    page.evaluate("delete model.apps.timer;refresh()")
    assert page.locator("[data-app=timer]").count() == 0
    page.evaluate("""model.apps.player={installed:'2.15',version:'2.16',update:true};
        model.apps.bills={installed:'1.3.0',version:'1.3.3',update:true}; refresh()""")
    assert cards.all_inner_texts() == ["Drift Player", "WIMPD"]
    assert page.locator("article .meta").all_inner_texts() == ["v2.15 → v2.16", "v1.3.0 → v1.3.3"]
    assert "Drift Player Timer" not in page.locator("body").inner_text()
    for width in (320, 360, 390, 740, 960, 1360):
        page.set_viewport_size({"width": width, "height": 840})
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
        for y in (0, 10000):
            page.evaluate("y => window.scrollTo(0, y)", y)
            bounds = check.bounding_box()
            assert bounds["height"] >= 48
            assert 0 <= nav.bounding_box()["y"] - bounds["y"] - bounds["height"] < 20
            assert check.evaluate("""b => {
                const r = b.getBoundingClientRect()
                return b.contains(document.elementFromPoint(r.x+r.width/2, r.y+r.height/2))
            }""")
        last = page.locator("article").last.bounding_box()
        assert last["y"] + last["height"] <= page.locator("#check-bar").bounding_box()["y"] + 1
    page.evaluate("model.apps.bills={installed:'1.3.3'}; refresh()")
    assert title.inner_text() == "1 update available"
    apply.click()
    page.locator('[data-download=player]').click()
    assert page.evaluate("updated") == "player"
    page.evaluate("model.apps.player={installed:'2.16',issue:'Check failed.'}; refresh()")
    assert title.inner_text() == "Check incomplete"
    assert "Check failed." in page.locator("#cards").inner_text()
    assert apply.is_hidden()
    page.evaluate("delete model.apps.player.issue; refresh()")
    assert title.inner_text() == "Up to date"
    assert page.evaluate("checks") == 2
    # Real browser touch input, including a drag that starts on the install button.
    touch = browser.new_page(viewport={"width": 390, "height": 600}, has_touch=True, is_mobile=True)
    touch.on("pageerror", lambda err: errors.append(err))
    touch.add_init_script("""window.tapped = [];
        window.model = {apps:{player:{installed:'2.17'},timer:{installed:'2.17'}}};
        window.Hunters = {state:()=>JSON.stringify(model), organizer:()=>{},notes:()=>{},select:id=>tapped.push(id)}""")
    touch.goto(url)
    touch.evaluate("document.fonts.ready")
    session = touch.context.new_cdp_session(touch)

    def swipe(x, y, dx, dy=0, cancel=False):
        for n in range(9):
            if n:
                touch.wait_for_timeout(22)
            session.send("Input.dispatchTouchEvent", {
                "type": "touchStart" if n == 0 else "touchMove",
                "touchPoints": [{"x": x + n * dx / 8, "y": y + n * dy / 8, "id": 1}]
            })
        session.send("Input.dispatchTouchEvent", {
            "type": "touchCancel" if cancel else "touchEnd", "touchPoints": []
        })
        touch.wait_for_timeout(260)

    heading = touch.locator("#featured h1")
    swipe(300, 250, -180, 13)
    assert heading.inner_text() == "Drift Player Timer"
    swipe(100, 250, 180)
    assert heading.inner_text() == "Drift Player"
    swipe(260, 245, -24)
    swipe(260, 245, -126, cancel=True)
    assert heading.inner_text() == "Drift Player"
    swipe(85, 250, 215)
    assert heading.inner_text() == "WIMPD"
    assert touch.evaluate("scrollY") == 0
    button = touch.locator("#featured button").bounding_box()
    swipe(button["x"] + 38, button["y"] + 20, 190)
    assert heading.inner_text() == "Drift Player Timer"
    assert touch.evaluate("tapped") == []
    touch.locator("#featured button").tap()
    touch.wait_for_timeout(350)
    assert touch.evaluate("tapped") == ["timer"]
    touch.emulate_media(reduced_motion="reduce")
    swipe(300, 250, -212)
    assert heading.inner_text() == "WIMPD"
    swipe(200, 270, 8, -150)
    assert heading.inner_text() == "WIMPD" and touch.evaluate("scrollY") > 0
    touch.evaluate("window.scrollTo(0,0); delete model.apps.timer; refresh()")
    swipe(300, 250, -195)
    assert heading.inner_text() == "WIMPD"
    swipe(300, 250, -195)
    assert heading.inner_text() == "Drift Player"
    touch.evaluate("delete model.apps.player;refresh()")
    assert touch.locator("#featured button").inner_text() == "Download"
    button = touch.locator("#featured button").bounding_box()
    swipe(button["x"] + 30, button["y"] + 18, 160)
    assert heading.inner_text() == "WIMPD" and touch.evaluate("tapped") == ["timer"]
    touch.evaluate("scrollTo(0, document.body.scrollHeight)")
    assert touch.evaluate("scrollY > 0")
    before = touch.locator("#check").bounding_box()
    touch.evaluate("() => { Hunters.check = () => {model.checking=true;refresh()} }")
    touch.locator("#check").tap()
    assert touch.locator("#check").inner_text() == "Checking…"
    touch.evaluate("model.checking=false;model.checked=Date.now();refresh()")
    assert touch.locator("#check").bounding_box() == before
    touch.locator("#builtins-page").tap()
    assert touch.locator("#check-bar").is_hidden()
    touch.locator("#apps-page").tap()
    assert touch.locator("#check").bounding_box() == before
    touch.close()
    print("Touch navigation, wraparound, cancelled swipes, button taps and vertical scrolling passed.")
    assert not errors, errors
    print("Layout, browsing, downloads, stable manual checks and update controls passed.")
    browser.close()
server.shutdown()
