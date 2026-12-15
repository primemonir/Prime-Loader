# PRIME LOADER — Official Brand Identity & Asset Specification

## 1. Visual Concept & Design Rationale
Adapted directly from the official **PRIME LOADER** emblem reference (`8608.png`), the brand identity balances strong engineering discipline with technical/security authority:
1. **Central Custom Interlocking "P" Monogram (Primary Focus):** Sharp-faceted geometric **P** formed by a brushed **restrained crimson** left bevel spine tapering to a precision point, interlocked with a **metallic titanium silver** cantilevered chevron bow and an inner nested chevron carrying a **controlled blue** inner facet.
2. **Outer Segmented Architectural Ring:** Clean brushed-silver ring arcs accented on the left by restrained crimson and on the right by controlled electric blue, converging into an angular lower cradle. Noisy background circuits and heavy neon bloom from the raw raster concept are deliberately stripped for crisp legibility at all Android sizes.
3. **Secondary Upper Hooded Crown:** Understated peaked geometric silhouette with minimal angled visor slits (blue left, crimson right) — intentionally secondary so the central **P** monogram dominates recognition.
4. **Lower Android Platform Anchor:** Compact Android silhouette centered in the lower cradle between two horizontal micro-bars, communicating Android platform integration without overpowering the mark.

> **Raster vs. Vector Honesty Disclosure:** The supplied reference artwork contains detailed brushed-metal raster shading that cannot be reproduced identically as flat XML paths. Accordingly, this project provides **both** (a) clean, true mathematical vector assets (`.svg` and Android `.xml` VectorDrawables) for launcher icons, splash screens, monochrome themed icons, and Compose UI, **and** (b) high-resolution circular-cropped raster reference exports (`docs/brand/raster/prime-emblem-reference-1024.png` and `512.png`). Raster PNGs are never presented as true vectors.

## 2. Official Color Palette (Exact Hex Values)

| Token | Role | Dark Mode Hex | Light Mode Hex | Usage Discipline |
| :--- | :--- | :---: | :---: | :--- |
| **Obsidian Black** | Dark ground / Light primary ink | `#0B0E14` | `#0B0E14` | Clean neutral dark canvas |
| **Elevated Slate** | Dark surface / Light secondary ink | `#111622` | `#475569` | Card surfaces & structural contrast |
| **Metallic Titanium Silver** | Primary emblem bow & ring arcs | `#E2E8F0` / `#94A3B8` | `#0F172A` / `#475569` | High-contrast neutral metal |
| **Restrained Crimson** | Left P-spine & left rim accent | `#DC2626` | `#B91C1C` | Controlled power/security accent; never neon |
| **Controlled Electric Blue** | Inner P-facet, right rim & primary UI accent | `#3B82F6` | `#2563EB` | AA contrast primary interactive accent |
| **Neutral Light Ground** | Light screen background | `#F4F6F9` | `#F4F6F9` | Low-glare technical daylight surface |

## 3. Complete 12-Variant Asset Family

| # | Variant | File Path(s) | Format |
| :-: | :--- | :--- | :--- |
| 1 | Primary standalone emblem (NO TEXT) | `docs/brand/prime-emblem-primary.svg` | True Vector SVG |
| 2 | Primary brand logo (emblem + `PRIME LOADER`) | `docs/brand/prime-logo-wordmark-dark.svg`, `prime-logo-wordmark-light.svg` | True Vector SVG |
| 3 | Dark-background standalone emblem | `docs/brand/prime-emblem-dark.svg` | True Vector SVG |
| 4 | Light-background standalone emblem | `docs/brand/prime-emblem-light.svg` | True Vector SVG |
| 5 | Monochrome white emblem | `docs/brand/prime-emblem-mono-white.svg` | True Vector SVG |
| 6 | Monochrome black emblem | `docs/brand/prime-emblem-mono-black.svg` | True Vector SVG |
| 7 | Android adaptive icon foreground | `app/src/main/res/drawable/ic_launcher_foreground.xml` | Android VectorDrawable |
| 8 | Android adaptive icon background | `app/src/main/res/drawable/ic_launcher_background.xml` | Android VectorDrawable |
| 9 | Android Material You monochrome icon | `app/src/main/res/drawable/ic_launcher_monochrome.xml` | Android VectorDrawable |
| 10 | Small-size optimized emblem (`16–26dp`) | `docs/brand/prime-emblem-small.svg`, `app/src/main/res/drawable/ic_prime_emblem_small.xml`, `drawable-night/ic_prime_emblem_small.xml` | True Vector (Simplified) |
| 11 | Native Android 12+ SplashScreen assets | `app/src/main/res/drawable/ic_prime_emblem_splash.xml` (unified Obsidian `#0B0E14` launch canvas) | Android VectorDrawable |
| 12 | High-resolution raster reference exports | `docs/brand/raster/prime-emblem-reference-1024.png`, `prime-emblem-reference-512.png` | High-Res Raster PNG |

## 4. Safe Zones, Proportions & Usage Rules
- **Adaptive Icon Safe Zone (`108×108dp`):** All foreground and monochrome vector paths sit within radius **`29.40dp < 33.0dp`** from center `(54, 54)`, guaranteeing zero clipping under circle, squircle, rounded-square, and teardrop launcher masks.
- **Native SplashScreen Safe Zone (`288×288dp`):** All splash vector paths sit within radius **`69.72dp < 80.0dp`** from center `(144, 144)`.
- **Small-Size Rule (`<= 26dp`):** `PrimeLogoMark` automatically switches to optically simplified bold `P` + dual-arc geometry so the mark remains recognizable at toolbar and empty-state sizes (`16–26dp`).
- **Clear Space:** Keep minimum `0.25×` emblem diameter clear on all sides; never place text inside the standalone launcher icon.
- **Hierarchy Rule:** Use standalone `PrimeLogoMark` in headers, lock/guard screens, and empty states; use full `PrimeWordmarkLockup` only in About and dedicated branding surfaces.

## 5. Structural Logo-Reveal Animation (`SplashAndLockScreens.kt`)
- **Native System Splash (`Theme.PrimeLoader.Splash` + `installSplashScreen()`):** Handles cold OS launch immediately with zero artificial delay.
- **Optional In-App Structural Reveal (`AnimatedSplashEntry`, <= 620ms total, one-shot):**
  1. Clean Obsidian Dark canvas (`#0B0E14`).
  2. Outer segmented architectural ring forms (`0–220ms`).
  3. Central custom interlocking `P` monogram assembles (`110–350ms`).
  4. Secondary hooded crown & lower Android anchor reveal (`230–420ms`).
  5. Single restrained metallic reflection sweep passes across the `P` (`380–620ms`) as `PRIME LOADER` wordmark fades in.
  6. Complete emblem settles with **zero infinite loops**.
  7. Lightweight `LinearProgressIndicator` appears **only** while `!ui.env.checked` is genuinely running.
- **Accessibility & Lifecycle:** Automatically snaps to the final stable state when `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` or `SpeedPreset.INSTANT`, observes `Lifecycle.Event.ON_PAUSE`/`ON_RESUME` via `DisposableEffect`, and keeps the app fully usable even if animation is disabled.
