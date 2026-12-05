# Lock-In interface

## Direction

A pocket control panel for the user's attention. The supplied smart-home references guide the floating dark capsule navigation, soft cards, quiet surfaces and large dotted numeric readings. Orange signals action and remaining time. Existing controls and user data retain their meaning.

The selected direction combines a structural dashboard with a typographic time display. Photography would add no information to the monitoring task. Barlow remains the readable control and body family. Doto is reserved for time readings. Chakra Petch was considered for headings, but Barlow better matches the rounded reference and existing Portuguese labels.

## Native Android matrix

Compose, Android 24+. Validate at 320 dp and 411 dp width, normal and 130% font size, light and dark themes. Touch targets are at least 48 dp where space permits. Dock names and selected semantics remain available to accessibility services. Below 360 dp width or above 115% text scaling, the dock shows icons with full accessible names to avoid colliding labels. The dock occupies layout space and stays inside navigation insets.

## Tokens

Code source is `LockInDesign` and MaterialTheme. Card radius is 24 dp, control radius 16 dp and card padding 18 dp. Dock outer inset is 12 dp, elevation 4 dp, minimum item height 56 dp and capsule radius 50%. Spacing uses 4, 8, 12, 16, 18 and 24 dp. Fine borders are 1 dp only where needed for state or control boundaries.

Light canvas is #F6F5F2 with white cards, #191919 primary text and #585858 secondary text. Dark canvas is #101010 with #1B1B1B cards and #F4F4F4 text. Accent comes from the saved predefined palette. The dark dock uses #191919, #BDBDBD inactive ink and a white selected capsule with dark ink. Orange and its readable tonal variants remain the default accent. Indicator graphics use the saved raw accent while text uses its contrast-adjusted tone. The no-limit state presents a standard action button instead of a decorative dial.

Typography uses the existing Material role scale. Dotted numerals are emphasized, while headings and explanatory text use Barlow. Main headings use bold, body uses regular. Labels have no decorative tracking. Cards use tonal separation instead of heavy frames.

## Motion

Controls behave like a pocket remote with immediate ripple and short spring compression. Dock selection retargets its color transition. Navigation crossfades in 180 ms. Compose honors the Android animation duration scale. No animation runs solely to decorate an idle screen.

## Verification

Inspect current native captures and real navigation. Check all six dock destinations, scrolling to final actions, theme changes and large text. Web-only motion and DOM tools do not apply to this Compose project. Build, unit tests and Android lint remain the code gates. Record observed results separately from planned checks.
