# Design direction — Habit Tracker V1

Locked by the project creator on 2026-11-13, after the flow was locked on 2026-10-11. This
records the visual direction that the handoff left open (HANDOFF.md § 7 Theme). The behavior and
screen flow in HANDOFF.md are unchanged.

## Decision

Green Material 3 palette replacing the Android Studio template's purple. The feel is growth,
improvement and personal development. Both light and dark schemes are in scope. Components stay
Material 3 baseline (HANDOFF.md § 6).

## Reference renders

Mockups of S1 and S2 only; they are an interpretation of the sketch, not pixel specs. Other
screens follow the same tokens and are designed as they are built.

- [m3-mockup-s1-s2.png](../exports/m3-mockup-s1-s2.png): S1 and S2, light and dark.
- [m3-mockup-s1-s2.html](../exports/m3-mockup-s1-s2.html): source of that render.
- [sketch-S1-overview-empty.png](../exports/sketch-S1-overview-empty.png) and
  [sketch-S2-create-habit-daily.png](../exports/sketch-S2-create-habit-daily.png): the original
  hand-drawn pages.

## Colour tokens (starting point)

| Role | Light | Dark |
| --- | --- | --- |
| primary | `#2C6E3F` | `#97D5A0` |
| onPrimary | `#FFFFFF` | `#003919` |
| primaryContainer | `#B2F1BB` | `#1B5330` |
| onPrimaryContainer | `#00210C` | `#B2F1BB` |
| surface | `#F7FBF3` | `#101410` |
| onSurface | `#191D18` | `#E0E4DB` |
| onSurfaceVariant | `#414941` | `#C1C9BF` |
| outline | `#717970` | `#8B9389` |
| outlineVariant | `#C1C9BF` | `#414941` |
| surfaceContainer | `#EBEFE8` | `#1C201B` |

These are a hand-picked tonal set for the mockup. Verify contrast, and fill in the remaining
Material 3 roles (secondary, tertiary, error and the other surface containers), when the theme is
implemented.

## Choices made in the S1 and S2 mockup

- S1 empty state uses a leaf icon in a primaryContainer circle; the sketch has no icon.
- S1 "Global points" is a surfaceContainer card.
- S2 uses a single top app bar with a back arrow, not the sketch's second in-body heading.
- The frequency card is a plain card in S2; it becomes a picker with the schedule screens (S9–S19).
- The sketch's yellow notes are review markup and are not product copy.

## Increment 1 review decisions

- Dynamic colour is off on all supported devices, as approved in the increment plan and confirmed in
  the [Increment 1 review](../../implementation/increment-1-review.md).
- Use a floating **Create habit** action on a populated Overview with a screen-reader label. Non-Daily
  cards show the date range and explicit end date and time. A failed create offers **Retry** with the draft intact.
- Final copy and localization remain draft (HANDOFF.md § 8).

## Record progress (Increment 2)

Approved by the project creator on 2026-12-02 with the [Increment 2 plan](../../implementation/increment-2-plan.md),
which owns the full decision table.

- Record progress is a modal bottom sheet over a visible Overview. Swipe, outside tap, Back and Close share the
  unsaved-changes check.
- When the period has ended, the sheet shows a banner, the final result and the retained total as read-only text.
- The green tokens above apply; dynamic colour stays off.
- Reference render of S4, S56 and S61, light and dark: [image](../exports/m3-mockup-record-progress.png),
  [source](../exports/m3-mockup-record-progress.html). It is an interpretation, not a pixel specification.
