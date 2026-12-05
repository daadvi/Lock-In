# Lock-In interface

## Direction

A pocket control panel for the user's attention. The supplied smart-home references guide the floating navigation, soft cards, quiet surfaces and clear numeric readings. Orange signals action and remaining time. Existing controls and user data retain their meaning.

The selected direction combines a structural dashboard with a typographic time display. Photography would add no information to the monitoring task. DM Sans is the control and body family. Doto uses its ROND axis at 100 for circular dots in accent typography. The primary balance uses DM Sans with tabular numerals and a horizontal row of 32 circular progress dots. The semicircular gauge has been removed.

## Native Android matrix

Compose, Android 24+. Validate at 320 dp and 411 dp width, normal and 130% font size, light and dark themes. Touch targets are at least 48 dp where space permits. Dock names and selected semantics remain available to accessibility services. Below 360 dp width or above 115% text scaling, the dock shows icons with full accessible names to avoid colliding labels. The dock occupies layout space and stays inside navigation insets.

## Tokens

Code source is `LockInDesign` and MaterialTheme. Card radius is 24 dp, control radius 16 dp and card padding 18 dp. Dock outer inset is 12 dp, elevation 4 dp, minimum item height 56 dp and dock radius 28 dp with a 20 dp sliding selection. Spacing uses 4, 8, 12, 16, 18 and 24 dp. Fine borders are 1 dp only where needed for state or control boundaries.

Light canvas is #F6F5F2 with white cards, #191919 primary text and #585858 secondary text. Dark canvas is #101010 with #1B1B1B cards and #F4F4F4 text. Accent comes from the saved predefined palette. The dock uses the theme surface, secondary text for inactive icons and a tonal accent selection. Orange and its readable tonal variants remain the default accent. Indicator graphics use the saved raw accent while text uses its contrast-adjusted tone. The no-limit state presents a standard action button instead of a decorative dial.

Typography uses the existing Material role scale. Primary balance numerals, headings and explanatory text use DM Sans. Accent dotted typography uses circular dots. Main headings use bold, body uses regular. Labels have no decorative tracking. Cards use tonal separation instead of heavy frames.

## Motion

Controls behave like a pocket remote with immediate ripple and short spring compression. Dock selection retargets a no-bounce sliding spring with medium stiffness. Balance changes crossfade in 160 ms and fade out in 80 ms. Progress dots update over 300 ms. Navigation crossfades in 180 ms. Compose honors the Android animation duration scale. No animation runs solely to decorate an idle screen.

## Verification

Inspect current native captures and real navigation. Check all six dock destinations, scrolling to final actions, theme changes and large text. Web-only motion and DOM tools do not apply to this Compose project. Build, unit tests and Android lint remain the code gates. Record observed results separately from planned checks.
