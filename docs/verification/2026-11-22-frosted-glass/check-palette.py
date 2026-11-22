from pathlib import Path
import re

base = Path('app/src/main/java/com/thesis/garby')
kit = (base / 'ui/glass/GlassKit.kt').read_text()
dock = (base / 'ui/BottomBar.kt').read_text()
colors = (base / 'ui/theme/Color.kt').read_text()
controls = (base / 'ControlsScreen.kt').read_text()


def rgba(argb):
    a, r, g, b = bytes.fromhex(argb)
    return (r / 255, g / 255, b / 255), a / 255


def over(fg, bg):
    rgb, alpha = fg
    return tuple(c * alpha + d * (1 - alpha) for c, d in zip(rgb, bg))


def luminance(value):
    linear = (c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in value)
    return sum(c * weight for c, weight in zip(linear, (0.2126, 0.7152, 0.0722)))


def check(label, foreground, background, minimum=4.5):
    fg, bg = sorted((luminance(foreground), luminance(background)))
    ratio = (bg + 0.05) / (fg + 0.05)
    print(f'{label}: {ratio:.2f}:1 (target {minimum}:1)')
    return ratio >= minimum


def color(source, pattern):
    return rgba(re.search(pattern, source).group(1))


white = (1.0, 1.0, 1.0)
floating = color(kit, r'Floating\(Color\(0x([A-Fa-f0-9]{8})')
thick = color(kit, r'Thick\(Color\(0x([A-Fa-f0-9]{8})')
reflection = color(kit, r'glassReflection\(\): Brush = Brush.verticalGradient\(\s*0f to Color\(0x([A-Fa-f0-9]{8})')
selection = color(kit, r'glassSelectionFill\(\): Brush = Brush.verticalGradient\(\s*0f to Color\(0x([A-Fa-f0-9]{8})')
muted = color(colors, r'TextMuted = Color\(0x([A-Fa-f0-9]{8})')
tab = over(reflection, over(floating, white))
tab = over(color(dock, r'fill = SolidColor\(Color\(0x([A-Fa-f0-9]{8})'), tab)
red, _ = color(dock, r'else Color\(0x([A-Fa-f0-9]{8})')
stop_top = over((white, 0.10), red)
shutdown, _ = color(colors, r'Danger = Color\(0x([A-Fa-f0-9]{8})')
shutdown_text = over((white, 0.26), shutdown)
dialog = over((shutdown, 0.21), over(reflection, over(thick, white)))
body, _ = color(controls, r'Secondary = Color\(0x([A-Fa-f0-9]{8})')
assert all((
    check('Unselected tab label over white underlay', over(muted, tab), tab),
    check('Selected tab label over white underlay', white, over(selection, tab)),
    check('Emergency stop detail at the light end of the button', over((white, 0.9), stop_top), stop_top),
    check('Shutdown heading over the brightest glass tint', shutdown_text, dialog, 3.0),
    check('Shutdown body over the brightest glass tint', body, dialog),
))
