# Nova-parity changelog

Rules (user, 2026-12-19):
- Every change is recorded in git (commit per feature/fix on branch nova-parity).
- Previous versions are never deleted: each delivered APK is tagged
  (nova-v<N>-<name>) and archived as a versioned APK file with its SHA-256.
  New builds must not overwrite archived APKs.

## nova-v1-subgrid (2026-12-19, commit 7eff05f)
- Nova-style subgrid (half-cell) positioning for icons, folders and widgets.
- Toggle: Settings > Home screen > Layout > Subgrid positioning (default ON).
- APK: Lawnchair-nova-v1-subgrid-debug.apk
  SHA-256 29f8c8f5ebed9f315c6e4457cda5da36389c6c54876b259d315583e31385432a
- User confirmed on device: good (2026-12-19).

## nova-v2-folder-fix (2026-12-19, commit dc9851d)
- Fix: creating a folder could make the foldered icons disappear.
  - Guard empty preview params in createFirstItemAnimation (crash mid
    folder-creation, after dest moved into folder, before source added).
  - Exact-cell priority in getChildAt (straddling half-shifted neighbour
    could become the folder destination).
  - Initialise tmpCell in addInScreen (folder icon created mid-drag could
    render at (0,0) under useTmpCoords).
  - Folder contents persist valid cellX/cellY instead of (-1,-1).
  - Loader: bounds-check precedence fix; a folder/app-pair failing placement
    is relocated to a free cell instead of deleted (deletion orphaned its
    contents, which were then deleted too).
  - Loader rescue: orphaned folder contents whose folder row is gone are
    moved back to the desktop instead of being deleted.
  - Null-parent guard in Launcher.addFolder.
- APK: Lawnchair-nova-v2-folder-fix-debug.apk (51,713,867 bytes)
  SHA-256 8bbea5e01bcd8d404aef8d315e2296f955a3d0de9ae1f17ac1ae3816326430ef
- User confirmed on device: fixed (2026-12-19).

## nova-v3-free-placement (2026-12-19, commit e1cf359)
- Full free placement: desktop icons, folders and widgets drag to arbitrary
  continuous positions (fractional-cell freeX/freeY columns, DB schema 34;
  existing layouts unchanged). Overlap allowed; folder-creation/add-to-folder
  drop takes precedence. Loader never rejects/deletes free items.
- Alignment snapping while dragging: row/column centers and edges of other
  items and of the grid, with guide lines.
- Equal spacing: drag snapping to equal gaps between items and to repeated
  gaps; long-press popup commands on desktop icons: align to row, align to
  column, equal spacing in row, equal spacing in column.
- Toggle: Settings > Home screen > Layout > Free placement (default ON;
  OFF restores subgrid dragging, free items keep their positions).
- Nova backup import maps fractional coordinates to free positions.
- APK: Lawnchair-nova-v3-free-placement-debug.apk (51,738,611 bytes)
  SHA-256 601e7577bf9e9ad1bdf2b556ecc5be180b76b5ed98d515ca4f2d09d5a1683097
- Not yet verified on device; awaiting user retest.

## nova-v4-gridless-free (2026-12-19, commit e1e9ffc)
- Gridless free mode: while free placement is ON, the desktop has no grid.
  - Positions stored normalized to the workspace (normX/normY 0..1, DB
    schema 35). v3 fractional-cell freeX/freeY converted with the grid
    counts in effect at upgrade; freeX/freeY kept as a legacy mirror.
    Changing grid rows/columns does not move free items.
  - Drag snapping only to other items (centers/edges/equal gaps) and
    workspace edges/center; grid row/column snap targets removed.
  - No cell outlines and no reorder pushing while ON, including during
    folder creation/addition; drag outline follows the free rect.
  - On load while ON, grid/subgrid items get a normalized position from
    their current visual position (persisted on next move); loader never
    rejects free items for cell-range/occupancy reasons.
  - Adding items uses the drop point or the first visually free
    normalized position. Folder creation/addition by overlap unchanged.
  - Settings: grid size and subgrid settings hidden while ON with an
    explanation (自由配置中はグリッド設定は無効); OFF restores them and
    grid/subgrid dragging. Persisted free items keep displaying at their
    normalized position while OFF until their next grid drag.
  - Limitation: widget size remains whole-cell span based (position,
    bounds and snapping are gridless; resize never pushes other items).
- APK: Lawnchair-nova-v4-gridless-free-debug.apk (51,741,515 bytes)
  SHA-256 2a6ec63467363634a5236a887dec170df8587942d101c96267f764ee4eb4e011
- Not yet verified on device; awaiting user retest.

## nova-v5-equal-snap (2026-12-19, commit 50d9141)
- Equal-spacing snap strengthened after user screenshot (three icons in a
  row, unequal gaps; v4 snap did not engage). Root causes: gaps were
  measured with whole-cell spans so icons closer than one cell pitch had
  negative gaps and no candidates; snap threshold was 0.18 cells
  (~9-13dp); no cross-axis row/column alignment on equal snap; no
  visible equal-spacing feedback.
- Equal-gap math now uses visual (icon) spans, edge-to-edge for differing
  sizes: between-pair and extension (repeat the pair gap beyond either
  end) candidates, row and column symmetric, same-band tolerance ~0.6
  item height/width, overlap/out-of-bounds candidates filtered.
- Snap threshold 48dp with 64dp hysteresis release; equal snap wins over
  plain alignment (20dp) and aligns to the row/column center; orange
  equal-gap segment markers with end ticks plus guide lines while
  snapped. Folder creation and page-edge scrolling unchanged; still
  gridless (no grid snap targets).
- Popup この行を等間隔 / この列を等間隔 distributes by visual edges
  (outermost fixed) and aligns the band to its cross-axis average.
- APK: Lawnchair-nova-v5-equal-snap-debug.apk (51,741,515 bytes)
  SHA-256 9c8ed1dfe0376647a34bd8d8c4867b0f83b0f160c0d0f884136c6fd456b95c06
- Verified: math harness 32/32 assertions with screenshot-like
  coordinates, spotlessCheck, build. Not yet verified on device.

## nova-v6-no-drag-shrink (2026-12-19, commit 80d9a01)
- User: stop shrinking when moving/dragging (screenshot: page shrank into
  a card, next page peeking, during icon drag).
- Cause: stock SPRING_LOADED drag state scaled the workspace down
  (DeviceProfile.getWorkspaceSpringLoadScale), drew the rounded page-card
  background, dimmed with a 0.2 scrim and zoomed wallpaper depth.
- SpringLoadedState now keeps scale 1.0 / no translation / no scrim /
  no depth / no page-card background; page and icons stay full size for
  all drags (not only free mode). Edit/overview states unchanged.
- DragView keeps original size: no widget shrink to the shrunk
  workspace, no pre-drag icon enlargement. DropTargetBar (削除 /
  アンインストール) still shows at top, overlaying the full-size page;
  its centering assumes scale 1.
- Page change during drag: neighbouring pages no longer peek, so a
  28dp screen-edge hover zone counts as hovering the neighbour page
  (existing 500ms hover alarm snaps to it).
- APK: Lawnchair-nova-v6-no-drag-shrink-debug.apk (51,741,515 bytes)
  SHA-256 c1dfac307420458254289cfb31ec139bca290ac35f4eeed1fdb3d48172b36ac9
- Verified: spotlessCheck, build. Not yet verified on device.

## nova-v7-no-web-search (2026-12-20, commit 7ff631d)
- User screenshots: delete the WEB search function (Web suggestions plus
  アプリストアで検索 / Googleを検索 fallback rows) and the bottom
  Google search bar.
- Web search deleted, not just hidden: provider/web package
  (WebSuggestionProvider, built-in/custom web providers) removed, so no
  network suggestion requests; web/store fallback action rows removed
  from local and app search; ASI/Google search coerced to local search
  and removed from settings; web settings entries and prefs removed
  (cannot be re-enabled). Local search remains: apps, shortcuts,
  contacts, files, settings, calculator. Recent-keyword (web) history
  rows removed. Drawer search input stays, without provider/mic/lens
  web icons; OpenSearch gesture now opens local drawer search.
- Bottom search bar deleted: HotseatMode.fromString always resolves to
  DisabledHotseat (stored lawnchair/google_search values included), so
  the hotseat QSB never renders and DeviceProfile/HotseatProfile reclaim
  its height/space (dock sits at the bottom, no empty gap). Dock search
  settings screens/route removed. User-placed widgets untouched.
- APK: Lawnchair-nova-v7-no-web-search-debug.apk (51,675,979 bytes)
  SHA-256 b36a2ba1bd97e69c2b5d7fb28d9d7f16d32f17ec66253492d58392663e450f42
- Verified: spotlessCheck, build, HTTP 200, SHA256SUMS all versions OK.
  Not yet verified on device.

## nova-v8-release (2026-12-20, commit 7470157)
- User: 「黄色い鳥のleaksなどを削除して、debugをやめて」 — stop debug builds.
- LeakCanary removed entirely (dependency + version catalog entries; it was
  debugImplementation-only with no code references, its yellow-bird
  activity/icon came from the library). Other debugImplementation tooling
  (Compose UI tooling, widgetpicker test manifest) also removed.
- Now shipped as a RELEASE build: debuggable=false, R8 minify +
  shrinkResources (upstream release config), app label "Lawnchair"
  (no "(Debug)"), APK 17,977,232 bytes (was ~51.7 MB debug).
- Continuity: package name stays app.lawnchair.debug and signing cert is
  unchanged (SHA-256 b96db883...afb1bf4, same as v1-v7), solely so v8
  overwrite-installs over v7 and preserves layout/data. The ".debug"
  suffix in the package name is retained only for data continuity; the
  build itself is a non-debuggable release.
- Build from now on:
  JAVA_HOME=~/jdk21 ANDROID_HOME=~/Android/sdk ./gradlew assembleLawnWithQuickstepGithubRelease
- APK: Lawnchair-nova-v8-release.apk (17,977,232 bytes)
  SHA-256 89e2d0fb8f91d0630898c3f17ce0763cbec320797058f82f9f07f512864f5d82
- Verified: spotlessCheck + release build success, aapt package
  app.lawnchair.debug, no debuggable flag, no leakcanary entries/strings
  in APK, apksigner cert digest matches v7, HTTP 200.
- Not yet verified on device; awaiting user retest (yellow bird gone,
  overwrite install keeps layout).

## nova-v9-white-drawer (2026-12-20, commit 2f7a7d9)
- App drawer background is always opaque white (#FFFFFF, alpha 255) in
  light and dark themes. Cause of the One UI ghosting: AllAppsScrimColor
  was 40%-alpha grey and the sheet colour used the drawer-opacity pref
  (default 0.5). Both paths now return white regardless of saved
  opacity/colour prefs; drawer background colour, background opacity and
  search-bar-background settings removed so translucency cannot return.
- Dark-on-white drawer text: app labels, search input/hint, search
  result rows/headers, empty state, fast-scroller track/letters; search
  box and result-group highlights are light grey in both themes.
  Status-bar icons go dark while the drawer is open.
- Delete/uninstall drop-target bar removed: DropTargetBar no longer
  registers as a drag listener/drop target and never shows, so dragging
  to the top cannot delete/uninstall. Long-press menu covers both:
  remove is now always offered for desktop/hotseat/folder items (flag
  gate removed), uninstall was already in the long-press menu.
  Accessibility remove/uninstall actions still reach the target objects.
- APK: Lawnchair-nova-v9-white-drawer.apk (17,973,596 bytes)
  SHA-256 5c3db20b2d2f621d43099af4198c0b6cabc7478e1688b38594a257aad4903b53
- Verified: spotlessCheck + release build success (rebuilt after commit,
  versionName 16.Dev.(2f7a7d9)), aapt package app.lawnchair.debug, no
  debuggable flag, apksigner cert digest matches v8, SHA256SUMS all
  9 versions OK, HTTP 200.
- Not yet verified on device; awaiting user retest (solid white drawer
  on One UI, no top drop-target bar, long-press remove/uninstall).

## nova-v10-widget-subgrid-resize (2026-12-20, commit 94bb116)
- Widgets resize in half-cell (subgrid) steps on all four edges.
  New subSpanX/subSpanY columns (DB schema 35->36, downgrade schema
  updated): effective span = spanX - subSpanX/2, spanX stays the
  ceiling (>=1), so existing widgets are unchanged and old backups
  load with subSpan defaulting to 0. Half-cell size persists.
- Minimum size from the provider minResizeWidth/Height (dp), clamped
  within half a cell of the whole-cell minSpan: 0.5-cell shrink only
  when the declared minimum fits; unlimited-resize pref allows
  0.5-cell minimum. Max keeps whole-cell maxSpan with half steps.
- Free mode: left/top-edge resize shifts origin by the half-cell
  delta, right/bottom keeps origin anchored; no neighbor pushing.
  Grid/subgrid mode reorders by whole cells covered and persists the
  exact half span. Widget size options receive actual half-cell dp.
- APK: Lawnchair-nova-v10-widget-subgrid-resize.apk (17,973,596 bytes)
  SHA-256 b08ab4461276c5b12f2d028dff8f5590e800502178810cb27e183ffecc96f2da
- Verified: math harness 51/51, sqlite migration check,
  spotlessCheck + release build success (rebuilt after commit,
  versionName 16.Dev.(94bb116)), aapt package app.lawnchair.debug,
  no debuggable flag, apksigner cert digest matches v9,
  SHA256SUMS all 10 versions OK, HTTP 200 (download SHA match).
- Not yet verified on device; awaiting user retest (half-cell resize
  feel, persistence across restart, min-size behavior).

## nova-v11-longpress-menu (2026-12-20, commit 7b39a02)
- Widget super-long-press: holding a desktop widget still for about
  6 seconds total (5.5s after long-press recognition, 24dp movement
  slop) cancels the drag cleanly and opens an icon-style popup:
  app info, remove (undo snackbar), and align/distribute in free
  mode. Moving or releasing earlier keeps normal drag/resize.
- Folder long-press popup gains remove and align/distribute next to
  the cover-mode toggle (plain long-press, drag still starts on
  move). Folder removal deletes the folder and its shortcut rows
  only; contained apps are not uninstalled. Undo snackbar included.
- Sync commit 393eebf: protobuf 4.37.1, README fork-notice wording,
  and .github/workflows/nova-release.yml from the GitHub fork branch.
- APK: Lawnchair-nova-v11-longpress-menu.apk (17,973,600 bytes)
  SHA-256 cb59b1eba1a9ff6090ecc311711ac30199b9e23ed4bae7ec414affd6eb1f9d80
- Verified: spotlessCheck + release build success (rebuilt after
  commit, versionName 16.Dev.(7b39a02)), aapt package
  app.lawnchair.debug, no debuggable flag, apksigner cert digest
  matches v10, SHA256SUMS all 11 versions OK, HTTP 200 (download
  SHA match).
- Not yet verified on device; awaiting user retest (6s widget hold
  feel, menu display, widget/folder removal and undo, drag/resize
  and folder creation unaffected).

## nova-v12-folder-drop-json-export (2026-12-20, commits 377f8a1, 001559a, ca4f175)
- Fix: folder creation target fled during drag (user video). Root cause:
  folder judgement was cell-based (nearest cell + distance to that cell's
  center). Free-placed icons are not at their stored cell, so the radius
  was missed; in grid mode reorder pushed the target away before the
  cell-based folder radius was reached. Judgement now uses the target
  icon's visual center (drop radius 0.72x icon size), reorder pushing is
  suppressed while a folder-eligible item approaches a folder target
  (1.05x icon size, below cell pitch so neighbouring-cell drops still
  reorder), and the folder-creation background is drawn at the icon's
  visual position. Widgets are never folder targets; dock unchanged.
- Layout JSON export/import (Settings > Backup and restore): export
  screens/dock/folders (recursive)/widgets with cell, subgrid half-cell
  offset/span, freeX/freeY, normX/normY, intent/component/package,
  widget provider, grid size and free-placement/subgrid settings as
  pretty-printed versioned JSON (schema lawnchair-nova-layout v1) via
  SAF. Import replaces the layout through the staged restored.db +
  RestoreDbTask path (same as Nova backup import) and restarts the
  launcher; widget ids are device-local, widgets are re-created from
  their provider and may need reconfiguration.
- Fixed signing key in repo: keystore/nova-debug.keystore.b64 is the
  standard Android debug key that signed nova-v1..v11 (cert SHA-256
  b96db883...afb1bf4), base64 text so it travels through text-only
  pushes; Gradle decodes it at build time when no keystore.properties
  exists, so local and CI builds share one signature and
  overwrite-install over each other with no workflow change. The key
  is public by design: anyone can sign same-package APKs with it.
  Note: GitHub CI builds up to nova-v11 used ephemeral keys, so moving
  from those to v12+ needs one uninstall; use Create backup in the
  old build first, then Restore backup in v12 (backup zips the whole
  launcher.db, so norm/subgrid positions are preserved exactly).
- APK: Lawnchair-nova-v12-folder-drop-json-export.apk (17,982,052 bytes)
  SHA-256 48f886b98cfa0ad323036279cd532c5c5391e09e62e38f82b6b8c10488a482fc
- Verified: spotlessCheck + release build success (rebuilt after
  commit, versionName 16.Dev.(ca4f175)), aapt package
  app.lawnchair.debug, apksigner cert SHA-256 b96db883...afb1bf4
  (same as v11), decoded keystore hash matches the original debug
  keystore, SHA256SUMS all 12 versions OK on yuta and VM, HTTP 200,
  threshold/JSON-schema harness.
- Not yet verified on device; awaiting user retest (folder creation
  slow/fast, onto folder, free mode on/off; JSON export/import;
  backup migration from GitHub v11).

## nova-v13-moba-launcher (2026-12-21, commit 4e0226f)
- Rename branding to "Moba Launcher" (user request): app label
  (derived_app_name, debug/release), in-app product-name strings in
  all locales (1,311 occurrences, 63 files), backup file prefix
  Moba_Backup, layout JSON file prefix Moba-layout-, README/NOTICE
  fork branding.
- Unchanged for compatibility/compliance: package app.lawnchair.debug
  (overwrite-install keeps layout/data), signing key, DB and backup
  format identifiers (.lawnchairbackup, lawnchair-nova-layout schema),
  class/package names, icon, copyright headers, license texts,
  upstream Lawnchair credit and unofficial-fork notice. The
  sponsored-search revenue-share string still names Lawnchair (it
  describes the upstream agreement). About screen title follows the
  app label automatically.
- APK: MobaLauncher-nova-v13-moba-launcher.apk (17,984,172 bytes)
  SHA-256 f51dbdfa7fdb124cb7be976b5628226b0cc429afb03773e1fa977c979804c9aa
- Verified: spotlessCheck + release build success, aapt
  application-label "Moba Launcher", package app.lawnchair.debug,
  versionName 16.Dev.(4e0226f), apksigner cert SHA-256
  b96db883...afb1bf4 (same as v11/v12), SHA256SUMS all 13 versions OK.
- Not yet verified on device; awaiting user retest (overwrite
  install, label in drawer/settings/About, layout preserved).

## nova-v14-grid-shrink (2026-12-21, commit 5a105fb)
- Spring-loaded workspace shrink restored ONLY when free placement is
  OFF (grid/subgrid mode), per user video/photo + correction
  (2026-12-21: dragging at full size in grid mode is hard to move;
  free-placement drags must NOT shrink). Stock shrink back in grid
  mode: page card background, dimming scrim, wallpaper depth,
  neighbouring pages peek, DragView widget scale-down / icon
  pre-drag enlarge. Free placement ON keeps the nova-v6/v13
  no-shrink drag exactly (scale 1.0, no card/scrim/depth).
- Condition read from the free-placement preference at drag/state
  transition (SpringLoadedState.isShrinkEnabled); toggling mid-drag
  does not affect the current drag.
- Top delete/uninstall drop-target bar stays deleted (nova-v9);
  long-press menu remains the replacement. The bar's reserved band
  above the shrunk page stays empty. Overview/edit-mode shrink
  unchanged. Edge-hover page change (nova-v6) kept.
- Coordinates: stock DragController maps the drag point through the
  workspace scale, so drop/folder visual-center judgement
  (nova-v12) works in unscaled CellLayout coordinates in both modes.
- APK: MobaLauncher-nova-v14-grid-shrink.apk (18,000,616 bytes)
  SHA-256 2684b123b607cae5f850fc968edebaeac62c113b0271fa6b2f9c4571c80ab0dc
- Verified: spotlessCheck + release build success (rebuilt after
  commit), aapt label "Moba Launcher", package app.lawnchair.debug,
  versionName 16.Dev.(5a105fb), apksigner cert SHA-256
  b96db883...afb1bf4 (same as v11-v13), SHA256SUMS all 14 versions
  OK on yuta and VM, HTTP 200.
- Not yet verified on device; awaiting user retest (free OFF drag:
  shrink card appears, drop lands under finger, folder creation,
  page change; free ON drag: no shrink, snap/folder unchanged).
