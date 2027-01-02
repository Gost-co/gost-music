# Ghost Music — attribution and licensing

Ghost Music is a fork of the Gost Music player, carrying its own audio engine,
data layer and feature set. Its interface, starting with version **B 1.1.1.1**,
is a port of **BitChord**.

## BitChord

The interface port brings BitChord's source with it. BitChord is licensed under
the **GNU General Public License v3.0**, so Ghost Music — which now contains
that code — is distributed under the same licence. The full text is in
[LICENSE](LICENSE).

    BitChord — https://github.com/TeamBitChord/BitChord
    Copyright (c) 2024-2026 the BitChord contributors

What was ported, and from where:

| What | Upstream file | Licence |
| --- | --- | --- |
| Continuous corner shape (Apple's squircle) | `ui/components/ContinuousCornerShape.kt` | GPL-3.0 |
| Squircle pill shape | `ui/components/SquirclePillShape.kt` | GPL-3.0 |
| Floating glass tab bar | `ui/components/FloatingBottomBar.kt` | GPL-3.0 |
| Expandable travelling selection pill | `ui/components/floatingtabbar/FloatingTabBar.kt` | GPL-3.0 |
| Glass selection pill (lens refraction) | `ui/components/floatingtabbar/GlassSelectionPill.kt` | GPL-3.0 |
| Haptic vocabulary | `sharedUi/.../ui/haptics/` | GPL-3.0 |
| Colour palette and type ramp | `ui/theme/Theme.kt` | GPL-3.0 |

## Vendored libraries

| Library | Where | Licence |
| --- | --- | --- |
| [Kyant0/backdrop](https://github.com/Kyant0/MaterialYouBackground) v2.0.0 | `app/src/main/java/com/example/ui/components/backdrop/` | Apache-2.0 |
| [Inter](https://rsms.me/inter/) (typeface) | `app/src/main/res/font/` | SIL Open Font License 1.1 |

The backdrop library is vendored as source under `app/src/main/java/com/example/ui/components/backdrop/`,
with its Apache-2.0 notice retained in `app/src/main/java/com/example/ui/components/backdrop/LICENSE`.
The Inter licence is retained at `licenses/Inter-LICENSE.txt`.

SF Pro Display, which BitChord sets its own type in, is Apple's typeface and
its licence does not allow redistribution. Inter stands in for it here — the
same substitution BitChord's own website makes on the web.

## Acknowledged projects

Ghost Music's audio engine and data layer were written for Gost Music and are
released here under the GPL-3.0 as part of this work. They draw on:

- **Nuclear** — https://github.com/nukeop/nuclear (GPL-3.0) — the plugin and
  lyrics model the app's sources and lyrics handling follow.
- **Spotube** — https://github.com/team-spotube/spotube (GPL-3.0) — the
  playlist-to-open-audio import workflow.

Ghost Music is not affiliated with, endorsed by, sponsored by or connected to
BitChord, Nuclear, Spotube, or any of the services the app talks to.
