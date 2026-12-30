# MLDraft — Soft Sage & Pastel Arch Design System

Inspired directly by calm, airy health & activity instrumentation: a soft mist-sage canvas, crisp rounded white cards with zero heavy borders/shadows, tall pastel arch metric pillars with solid charcoal circular icon badges, circular progress rings, dual-tone capsule bar charts, and pill navigation chrome.

## Color Palettes

### Soft Sage Light (Default)
| Token | Hex | Role |
|---|---|---|
| `bg` | `#DDE6E3` | Mist-sage canvas |
| `surface` | `#FAFCFB` | Rounded card surface (`24.dp`–`28.dp`) |
| `surfaceSubtle` | `#EEF2F1` | Soft circle/pill fills & chart tracks |
| `navBar` | `#FFFFFF` | Bottom navigation bar |
| `ink` | `#111615` | Primary text, active pill & icon badges |
| `onInk` | `#FFFFFF` | Text/icons on charcoal fills |
| `inkMuted` | `#76837F` | Captions, subtitles, inactive labels |
| `divider` | `#E6ECEA` | Subtle internal card dividers |
| `pastelBlue` | `#8BAEC0` | Steel Blue arch / counter chart bars |
| `pastelGreen` | `#6EB082` | Meadow Sage arch / ally / live dot / rings |
| `pastelYellow` | `#E5C366` | Honey Ochre arch / mastered / synergy bars |
| `pastelCoral` | `#DC857C` | Terracotta Coral enemy slots / stop CTA |

### Soft Sage Dark (Optional)
| Token | Hex | Role |
|---|---|---|
| `bg` | `#131918` | Deep sage-charcoal canvas |
| `surface` | `#1B2321` | Rounded card surface |
| `surfaceSubtle` | `#242E2C` | Pill/circle fills & tracks |
| `navBar` | `#18201E` | Bottom navigation bar |
| `ink` | `#EEF3F1` | Primary text |
| `onInk` | `#131918` | Text on inverted fills |
| `inkMuted` | `#8E9D98` | Secondary labels |
| `divider` | `#293431` | Subtle row dividers |

## Performance Rules
- `@Immutable` on all data/UI models; scoring stays on `Dispatchers.Default`.
- Coil `RGB_565`, 25% memory cache, 64 MB disk cache, `crossfade(false)`, explicit pixel decode sizes.
- Zero drop-shadow overdraw (pure tonal elevation), zero `FlowRow` inside scroll lists, stable `key` + `contentType` on all `LazyColumn` items.
- All scroll positions, active filters, and optimistic `StateFlow` preferences persist across tabs and sub-screens.
