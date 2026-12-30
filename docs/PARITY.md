# Desktop parity matrix

Target: Blender 5.3. Statuses: Not investigated, Investigated, In development,
Implemented, Tested, Verified, Blocked. "Investigated" means source or docs were
read; nothing has been run. This is a seed list; it must be expanded from the
desktop release before it counts as complete.

No row is Implemented, Tested or Verified by this project. Notes that mention
"fork config" come from older build files that may not match the shipped APK.

| Feature | Status | Notes | Evidence |
|---|---|---|---|
| Interface, editors, workspaces | Not investigated |  | none |
| Open/save .blend | Investigated | Opening from other apps copies the file in | none |
| 3D viewport | Investigated | Vulkan only | none |
| Modeling | Not investigated |  | none |
| Sculpting | Not investigated | Needs bundled essentials assets | none |
| UV and texturing | Not investigated |  | none |
| Materials and EEVEE | Investigated | Driver-specific fallbacks | none |
| Cycles | Investigated | CPU only in fork config | none |
| OSL shaders | Investigated | Off in fork config | none |
| Geometry Nodes | Not investigated |  | none |
| Animation, rigging, shape keys | Not investigated |  | none |
| Video sequencer | Investigated | FFmpeg on in fork full config | none |
| Compositing | Not investigated |  | none |
| Motion tracking | Investigated | LIBMV on in fork full config | none |
| Fluid and ocean simulation | Investigated | On in fork full config | none |
| Physics and particles | Not investigated |  | none |
| Python API and scripts | Investigated | Cannot spawn bundled Python | none |
| File browser, preferences | Not investigated |  | none |
| Import/export | Investigated | USD and Alembic on in fork full config | none |
| Asset Browser | Not investigated |  | none |
| Extensions and add-ons | Investigated | Platform-specific ones expected to fail | none |
| Official MCP | Investigated | Add-on source not read | none |
| Touch, stylus, keyboard, mouse | Investigated | Fork has touch gestures and pen mode | none |
| External display, multiple windows | Not investigated |  | none |
| Autosave and crash recovery | Investigated | Fork writes a session file on backgrounding | none |
| XR, NDOF devices | Investigated | Off in fork config | none |

Build status (2026-12-30): the APK builds in CI and its signature verifies.
This says nothing about whether any feature works; nothing has run on a device.
