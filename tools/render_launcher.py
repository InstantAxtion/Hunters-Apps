"""Render our SVG marks at Android xxxhdpi. Hunters and its two built-in app widgets share the same artwork as the catalog."""
from pathlib import Path
from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1]
exports = root / 'build/artwork'
with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path='/usr/bin/chromium')
    # At xxxhdpi each adaptive layer is 108 dp. Reserve the outer 18 dp
    # for launcher motion and keep the artwork inside the 66 dp safe zone.
    page = browser.new_page(viewport={'width': 432, 'height': 432})
    page.set_content('<body style="margin:0">')
    page.add_script_tag(path=root / 'app/assets/icons.js')
    page.add_script_tag(path=root / 'tools/monochrome.js')
    for app in ('hunters', 'player', 'bills'):
        out = root / 'app/res/drawable-xxxhdpi' if app == 'hunters' else exports / app
        out.mkdir(parents=True, exist_ok=True)
        for layer in ('sky', 'symbol', 'mono'):
            page.evaluate("""([app,layer]) => {
                document.body.innerHTML = artwork(app);
                const icon = document.querySelector('svg');
                icon.setAttribute('viewBox', '-25 -25 150 150');
                icon.querySelector('[clip-path]').removeAttribute('clip-path');
                icon.querySelector('.rim').remove();
                icon.querySelector(layer === 'sky' ? '.symbol' : '.sky').remove();
                if (layer === 'mono') {
                    const symbol = icon.querySelector('.symbol');
                    symbol.removeAttribute('style');
                    symbol.innerHTML = monochrome(app);
                }
            }""", [app, layer])
            page.screenshot(path=out / f'launcher_{layer}.png', omit_background=True)
    # Render the resizable home screen icons at 144 dp on xxxhdpi.
    page.set_viewport_size({'width': 576, 'height': 576})
    for app in ('organizer', 'notes'):
        page.evaluate("id => {document.body.innerHTML = artwork(id)}", app)
        page.screenshot(path=root / 'app/res/drawable-xxxhdpi' / f'builtin_{app}.png', omit_background=True)
    # Export the native app headers alongside the layers for their own repositories.
    page.set_viewport_size({'width': 192, 'height': 192})
    page.evaluate("document.body.innerHTML = artwork('player')")
    page.screenshot(path=exports / 'player/drift_badge.png', omit_background=True)
    svg = page.evaluate("artwork('bills','wimpd').replace('class=\"art\"', 'width=\"36\" height=\"36\"')")
    (exports / 'bills/wimpd.svg').write_text(svg)
    browser.close()
