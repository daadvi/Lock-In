# Lock-In interface

## Approved direction

A pocket control panel for the user's attention. This native Compose implementation follows the approved interactive proposal in outputs/lock-in-live, combining the old app's original padlock/viewfinder logo, squared Chakra Petch type, orange balance and individual app allowances with the newer compact floating navigation and circular progress dots. ENERGY 2 / RHYTHM 2 / MOTION 2.

The home screen's task is to read the remaining balance and each monitored app's allowance. Its order is branding and four real shortcuts, centered balance, focus/adherence pair, individual app cards, installation protection and remaining existing shortcuts. No date or profile avatar. Header shortcuts retain statistics, permission center, account/backup and installation blocking. Extra native controls, rules, warnings and security challenges remain available even where the web proposal had only illustrative panels.

## Typography and color

Chakra Petch regular/semibold/bold files supply the squared wordmark, headings and numeric readings. DM Sans remains the readable body/control face. Doto remains available for existing accent-only typography, but home readings and main screen headings use solid Chakra Petch. Font licenses live in docs/fonts.

Use Material typography roles: primary balance 64sp (52sp on narrow layouts or enlarged text), home app readings 29sp, section headings 19sp, brand 22sp, body 14sp, auxiliary copy 11–12sp and dock labels 10sp. Tabular numeric features stabilize changing balances. Actual remaining seconds and existing quota calculation remain authoritative.

Light canvas #F3F3F0, surface #FFFFFF, text #20211F, secondary #61635D, divider #D3D4CE. Dark canvas #10120F, surface #1C1E1A, text #F4F4EF, secondary #AFB3A7, divider #3C4036, dock #252822. Default orange text/action #AC3A00 in light and #FF965D in dark; graphic orange #DF4B00 and #FF803D; orange container #FFEDE3 and #2D2118. Other saved colors retain contrast correction through readableAccent. Selection also uses shape/check/semantics.

Preserve all eight existing palette choices and saved hex values. Add Oliva (#64813B) from the approved proposal. The same palette component appears in Ajustes and Ilha e cores, backed by the existing preference store. Never replace persisted user choices with preview fixtures.

## Geometry and native adaptations

Compose, Android 24+. Inspect 320dp and approximately 411dp widths, light/dark, normal/130% text, portrait/landscape. Native status/navigation insets remain visible. Content scrolls normally.

LockInDesign owns card radius 20dp, app tile radius 18dp, control radius 12dp, card padding 16dp, tile padding 14dp, section gap 12dp, dock inset 8dp, elevation 2dp and item height 48dp. The balance card uses 20dp inner padding. Ordinary cards have 1dp structural borders and no shadow. Dock and overlay shadows communicate real elevation.

Dock: five destinations in one capsule plus a separate 52dp settings circle (48dp below 360dp width). Main items are 48dp high with 4dp capsule padding; wrapper maximum width 416dp. Selection slides inside the capsule and settings maintains its own selected state for subpages. Labels remain at normal font size, becoming icon-only above 115% scaling with full accessible names. All six destinations retain tab semantics.

Header buttons retain 48dp touch targets. Below 340dp available width or above 115% text scale, the four shortcuts move to a second row instead of shrinking hit targets. App cards show two complete columns per carousel viewport, or one wider card when text/available width requires it. Long names ellipsize; actual app icons, depleted states and video-rule context remain visible.

The exact logo geometry remains in LockInLogoIcon. LockInIcons provides the approved own icon family for home, focus, usage, friends, apps, adjustments, permissions, account/backup and installation blocking. Existing specific feature icons remain where needed to preserve meaning.

## Motion and state

Reuse native Compose ripple, tactilePress, animateColorAsState, interruptible springs and AnimatedContent. Dock uses a no-bounce spring. Balance values crossfade in 160ms/out 80ms; circular progress interpolates in 300ms. Screen navigation crossfades in 180ms. Respect Android animator duration scale. No idle decorative animation or dependency added for motion.

Empty, no-limit, exhausted, active-session, permission-required, loading and error states keep the existing behavior. A depleted shorts quota must not present the whole app as exhausted while its long-video allowance remains. Existing configuration barriers and password/phrase flows are preserved.

## Verification

Build debug and instrumentation APKs, run unit tests and Android lint, install as an update on the test emulator, execute native UI tests and compare actual light/dark screenshots against the approved proposal. Check all six destinations, header actions, editable appearance, font scaling and last scrollable actions. Record observed evidence and limitations in the separate verification report; screenshots and a planned check alone are not proof of every app function.
