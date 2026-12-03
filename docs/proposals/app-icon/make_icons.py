"""Writes the four Do-day icon directions (and the task-app sibling) as SVGs on Android's
108 x 108 adaptive-icon canvas. Each colour file has a <g id="background"> and a
<g id="foreground">; each -mono file is the Android 13 monochrome layer, drawn as a mask
so the cut-outs are transparent."""
import sys
from pathlib import Path

COOKIE = ("M50.0 0.0 L52.9 0.6 L55.6 2.3 L58.0 4.7 L60.1 7.2 L62.2 9.3 L64.4 10.5 L66.8 10.9 L69.7 10.7 "
          "L73.0 10.2 L76.4 9.9 L79.5 10.3 L82.1 11.7 L83.9 14.0 L84.9 17.1 L85.2 20.4 L85.3 23.7 L85.5 26.6 "
          "L86.4 29.0 L88.0 30.9 L90.4 32.6 L93.2 34.3 L96.0 36.2 L98.1 38.6 L99.2 41.3 L99.1 44.3 L97.9 47.2 "
          "L96.0 50.0 L93.9 52.6 L92.2 54.9 L91.4 57.3 L91.4 59.8 L92.2 62.6 L93.2 65.7 L94.1 69.0 L94.2 72.2 "
          "L93.3 75.0 L91.3 77.2 L88.5 78.7 L85.2 79.6 L82.0 80.2 L79.2 80.9 L77.0 82.2 L75.4 84.1 L74.2 86.8 "
          "L73.0 89.8 L71.5 92.9 L69.6 95.4 L67.1 97.0 L64.2 97.4 L61.1 96.7 L58.0 95.3 L55.1 93.7 L52.5 92.5 "
          "L50.0 92.0 L47.5 92.5 L44.9 93.7 L42.0 95.3 L38.9 96.7 L35.8 97.4 L32.9 97.0 L30.4 95.4 L28.5 92.9 "
          "L27.0 89.8 L25.8 86.8 L24.6 84.1 L23.0 82.2 L20.8 80.9 L18.0 80.2 L14.8 79.6 L11.5 78.7 L8.7 77.2 "
          "L6.7 75.0 L5.8 72.2 L5.9 69.0 L6.8 65.7 L7.8 62.6 L8.6 59.8 L8.6 57.3 L7.8 54.9 L6.1 52.6 L4.0 50.0 "
          "L2.1 47.2 L0.9 44.3 L0.8 41.3 L1.9 38.6 L4.0 36.2 L6.8 34.3 L9.6 32.6 L12.0 30.9 L13.6 29.0 "
          "L14.5 26.6 L14.7 23.7 L14.8 20.4 L15.1 17.1 L16.1 14.0 L17.9 11.7 L20.5 10.3 L23.6 9.9 L27.0 10.2 "
          "L30.3 10.7 L33.2 10.9 L35.6 10.5 L37.8 9.3 L39.9 7.2 L42.0 4.7 L44.4 2.3 L47.1 0.6 L50.0 0.0Z")

# Each shape: (svg element with {fill}/{stroke} placeholders, colour role, mono role)
# mono role: "fg" stays, "cut" is cut out, None is left out of the monochrome layer.
CONCEPTS = {
    "cookie": {
        "bg": "#EFEDF8",
        "shapes": [
            ('<path transform="translate(25 25) scale(0.58)" fill="{c}" d="' + COOKIE + '"/>', "#5B3FD1", "fg"),
            ('<circle cx="52" cy="58" r="8.5" fill="none" stroke="{c}" stroke-width="5.5"/>', "#FFFFFF", "cut"),
            ('<line x1="60.5" y1="42" x2="60.5" y2="66.5" stroke="{c}" stroke-width="5.5" stroke-linecap="round"/>', "#FFFFFF", "cut"),
        ],
    },
    "den": {
        "bg": "#5B3FD1",
        "shapes": [
            ('<rect x="32" y="33" width="44" height="41" rx="9" fill="{c}"/>', "#FFFFFF", "fg"),
            ('<path d="M41 33h26a9 9 0 0 1 9 9v3H32v-3a9 9 0 0 1 9-9z" fill="{c}"/>', "#E6DEFF", "cut"),
            ('<rect x="42" y="28.5" width="4.5" height="9" rx="2.25" fill="{c}"/>', "#C3B8FF", "fg"),
            ('<rect x="61.5" y="28.5" width="4.5" height="9" rx="2.25" fill="{c}"/>', "#C3B8FF", "fg"),
            ('<rect x="38" y="50" width="26" height="7" rx="3.5" fill="{c}"/>', "#D5E3FF", "cut"),
            ('<line x1="38" y1="62" x2="71" y2="62" stroke="{c}" stroke-width="3" stroke-linecap="round"/>', "#E2502A", "cut"),
            ('<circle cx="38" cy="62" r="3.6" fill="{c}"/>', "#E2502A", "cut"),
            ('<rect x="44" y="66.5" width="20" height="5" rx="2.5" fill="{c}"/>', "#CDEFD9", "cut"),
        ],
    },
    "kapsle": {
        "bg": "#5B3FD1",
        "shapes": [
            ('<rect x="30" y="33" width="40" height="12" rx="6" fill="{c}"/>', "#D5E3FF", "fg"),
            ('<rect x="30" y="48" width="48" height="12" rx="6" fill="{c}"/>', "#CDEFD9", "fg"),
            ('<rect x="30" y="63" width="32" height="12" rx="6" fill="{c}"/>', "#FFE0CC", "fg"),
            ('<circle cx="36.5" cy="39" r="4.2" fill="{c}"/>', "#FFFFFF", "cut"),
            ('<circle cx="36.5" cy="54" r="4.2" fill="{c}"/>', "#FFFFFF", "cut"),
            ('<circle cx="36.5" cy="69" r="4.2" fill="{c}"/>', "#FFFFFF", "cut"),
            ('<circle cx="36.5" cy="39" r="1.6" fill="{c}"/>', "#2D5BD7", "fg"),
            ('<circle cx="36.5" cy="54" r="1.6" fill="{c}"/>', "#1E7A47", "fg"),
            ('<circle cx="36.5" cy="69" r="1.6" fill="{c}"/>', "#B5541A", "fg"),
        ],
    },
    "pill": {
        "bg": "#EFEDF8",
        "shapes": [
            ('<rect x="12" y="35" width="22" height="38" rx="11" fill="{c}"/>', "#FFFFFF", None),
            ('<rect x="74" y="35" width="22" height="38" rx="11" fill="{c}"/>', "#FFFFFF", None),
            ('<circle cx="25" cy="54" r="3" fill="{c}"/>', "#C3B8FF", None),
            ('<circle cx="83" cy="54" r="3" fill="{c}"/>', "#C3B8FF", None),
            ('<rect x="38" y="29" width="32" height="50" rx="16" fill="{c}"/>', "#5B3FD1", "fg"),
            ('<rect x="48" y="37" width="12" height="3.5" rx="1.75" fill="{c}" opacity="0.75"/>', "#FFFFFF", "cut"),
            ('<circle cx="52" cy="60" r="7" fill="none" stroke="{c}" stroke-width="4.8"/>', "#FFFFFF", "cut"),
            ('<line x1="59" y1="46.5" x2="59" y2="67" stroke="{c}" stroke-width="4.8" stroke-linecap="round"/>', "#FFFFFF", "cut"),
        ],
    },
    "ukoly-sibling": {
        "bg": "#E2502A",
        "shapes": [
            ('<rect x="32" y="32" width="44" height="44" rx="10" fill="{c}"/>', "#FFFFFF", "fg"),
            ('<rect x="38.5" y="40" width="11" height="11" rx="3.2" fill="{c}"/>', "#E2502A", "cut"),
            ('<path d="M41.2 45.6l2.6 2.6 4.6-5" fill="none" stroke="{c}" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>', "#FFFFFF", "fg"),
            ('<rect x="53.5" y="43.5" width="16" height="4" rx="2" fill="{c}"/>', "#E2DAD0", "cut"),
            ('<rect x="39.5" y="57" width="9" height="9" rx="2.6" fill="none" stroke="{c}" stroke-width="2"/>', "#E2502A", "cut"),
            ('<rect x="53.5" y="59.5" width="12" height="4" rx="2" fill="{c}"/>', "#E2DAD0", "cut"),
        ],
    },
}

HEAD = '<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108">\n'


def colour(name, spec):
    fg = "\n".join("    " + s.replace("{c}", c) for s, c, _ in spec["shapes"])
    return (HEAD + f'  <!-- Do-day icon direction "{name}". Adaptive canvas 108 dp; launchers show the middle 72 dp, keep key shapes inside the 66 dp circle. -->\n'
            f'  <g id="background"><rect width="108" height="108" fill="{spec["bg"]}"/></g>\n'
            f'  <g id="foreground">\n{fg}\n  </g>\n</svg>\n')


def mono(name, spec):
    lines = []
    for s, _, role in spec["shapes"]:
        if role == "fg":
            lines.append("      " + s.replace("{c}", "#FFFFFF"))
        elif role == "cut":
            lines.append("      " + s.replace("{c}", "#000000"))
    body = "\n".join(lines)
    return (HEAD + f'  <!-- Monochrome layer (Android 13 themed icons) for "{name}": alpha only, cut-outs transparent. -->\n'
            f'  <mask id="m" maskUnits="userSpaceOnUse" x="0" y="0" width="108" height="108">\n'
            f'    <rect width="108" height="108" fill="#000000"/>\n    <g>\n{body}\n    </g>\n  </mask>\n'
            f'  <rect width="108" height="108" fill="#000000" mask="url(#m)"/>\n</svg>\n')


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name, spec in CONCEPTS.items():
        (out / f"{name}.svg").write_text(colour(name, spec))
        (out / f"{name}-mono.svg").write_text(mono(name, spec))
        print(name)
