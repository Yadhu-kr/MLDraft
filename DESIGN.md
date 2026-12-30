# DraftForge — Espresso Matrix Design System

Shared directly with Bubble's precision dot-matrix instrument language: open negative space, subtle warm-espresso coordinate grid, open corner reticles, dotted-leader rows, and segmented block meters — built for **zero-jank 60/120fps scrolling** with **no nested cards**, **no glowing AI gradients**, and **no decorative ASCII gibberish**.

## Color Palettes

### Espresso Matrix (Default Dark)
| Token | Hex | Role |
|---|---|---|
| `bg` | `#140E0E` | Primary warm espresso-black canvas |
| `gridLine` | `#211818` | Faint 24 dp background hairline grid |
| `surface` | `#1C1515` | Elevated layer (bottom bar, inputs, active slot) |
| `surfaceAlt` | `#261D1C` | Subtle secondary fill |
| `border` | `#362A29` | Hairline rules and row dividers |
| `borderStrong` | `#524341` | Open corner reticles and control edges |
| `ink` | `#E6DDD3` | Primary bone-parchment text & bright cells |
| `inkMuted` | `#8C7E77` | Secondary metadata & dotted leaders |
| `inkSubtle` | `#4F4440` | Inactive dots & unfilled meter cells |
| `accent` | `#E6DDD3` | Primary action fill & active indicator |
| `onAccent` | `#140E0E` | Text on filled primary buttons |
| `ok` | `#8AC492` | Positive counter / ally / live status |
| `warn` | `#D9A760` | Mastered / core item / pending status |
| `err` | `#D96B5E` | Enemy / weakness / destructive status |

### Parchment Matrix (Optional Light)
| Token | Hex | Role |
|---|---|---|
| `bg` | `#F2EDE6` | Warm paper canvas |
| `gridLine` | `#E4DDD3` | Faint hairline grid |
| `surface` | `#E8E1D7` | Bottom bar & inputs |
| `surfaceAlt` | `#DDD4C7` | Secondary fill |
| `border` | `#C4B9AC` | Hairline rules |
| `borderStrong` | `#8A7F74` | Corner reticles & outlines |
| `ink` | `#1A1414` | Primary espresso ink |
| `inkMuted` | `#6B605A` | Secondary text & leaders |
| `inkSubtle` | `#B5ABA0` | Unfilled cells & dim dots |
| `accent` | `#1A1414` | Primary action fill |
| `onAccent` | `#F2EDE6` | Text on primary buttons |
| `ok` | `#2E7D44` | Positive counter / ally / live status |
| `warn` | `#A16614` | Mastered / core item / pending status |
| `err` | `#B8392E` | Enemy / weakness / destructive status |

## Typography
- Single crisp `FontFamily.Monospace` family throughout with tabular numerals (`fontFeatureSettings = "tnum"`).
- All sizes in `sp` for system font scaling.

## Performance Rules
- `@Immutable` on all UI state, domain models, and recommendation models.
- All hero/item scoring runs on `Dispatchers.Default` via `.flowOn(Dispatchers.Default)`.
- Coil uses `RGB_565`, 25% memory cache, 64 MB disk cache, `crossfade(false)`, `respectCacheHeaders(false)`, and explicit pixel sizing on avatars.
- Flat unboxed `LazyColumn` rows with stable `key` and `contentType`. Zero `FlowRow` inside scroll lists, zero nested scroll containers, zero closed boxy card grids.
- Directional `AnimatedContent` transitions (`180ms` enter / `130ms` exit, `FastOutSlowInEasing`, `8%` slide) with zero `navigation-compose` overhead.
