# The editor sheet, dressed like the rest of the app — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the new-event sheet so every field wears an icon in a soft circle, the calendar
sits second, and Uložit is visible without scrolling — changing nothing about what any field does.

**Architecture:** The gutter is one new composable, `FieldIcon`, and the rows that need one take
it through a `leading` slot rather than through three colour parameters. `Picked` and `WhenRow`
grow that slot; Settings passes nothing and is untouched. The sheet's own pieces — the big title
field, the two inline text rows, the quick-add capsule — come out of `EditorSheet.kt` into two
small files, which is also how a 485-line file stops growing.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, `Icons.Rounded.*` (already used by the app).

**Spec:** `docs/superpowers/specs/2026-12-06-editor-look-design.md`

## Global Constraints

- Colours, type and radii come from `docs/design.md` → Look. No new ones.
- Code identifiers in English; user-facing text only in `res/values/strings.xml`, in Czech.
- No new library and no new permission.
- **Every `testTag` the sheet has today survives**: `editor-line`, `editor-title`, `editor-start`,
  `editor-start-date`, `editor-start-time`, `editor-end`, `editor-end-date`, `editor-end-time`,
  `editor-allday`, `editor-repeat`, `editor-reminder`, `editor-calendar`, `editor-place`,
  `editor-notes`, `editor-save`, `editor-scrim`, `screen-editor`, `chip-<KIND>`.
- No field may cost more taps than it does today.
- Motion unchanged: the sheet's growth, the chip pop and `imePadding` stay as they are.
- Device tests: `./gradlew.bat connectedDebugAndroidTest`; unit: `./gradlew.bat testDebugUnitTest`.

## Review Focus

1. **Text at 2×** — a row of circle + label + value must wrap rather than push the value off the
   edge. `EditorBigFontTest` already opens the sheet at twice the font; it gains an assertion on
   the calendar row. *(Task 3)*
2. **A long calendar name or a long place** — the value must not shove the label out of the row.
   *(Task 3)*
3. **Uložit, pinned** — it must not travel with the fields. The keyboard half of this cannot be
   tested: instrumentation never raises the IME, so the footer riding `imePadding` is checked by
   hand on the phone. *(Task 3)*
4. **Editing rather than creating** — no quick-add line, a header that must say Upravit (today it
   says Nová událost on both, which is the bug this header fixes), and the same order. *(Task 3)*
5. **A calendar chosen and then removed in Android's settings** — `colorFor` returns null and the
   circle must fall back to the accent rather than crash. *(Task 3)*

---

### Task 1: The icon gutter

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/common/FieldIcon.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/common/Picked.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/WhenRow.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/common/FieldIconTest.kt`

**Interfaces:**
- Produces: `FieldIconSize: Dp` (28.dp); `@Composable fun FieldIcon(icon: ImageVector?, fill: Color? = null, glyph: Color? = null, modifier: Modifier = Modifier)` — a 28 dp circle filled `fill ?: colors.accentSoft` with a 16 dp glyph in `glyph ?: colors.accent`; `icon == null` draws an empty 28 dp box, which is how a row sharing the gutter above it stays aligned.
- Produces: `Picked(..., leading: (@Composable () -> Unit)? = null, choices: @Composable () -> Unit)` — when `leading` is null the row draws no gutter at all, so Settings is unmoved; when it is not, the slot sits first with 10 dp after it.
- Produces: `WhenRow(..., leading: (@Composable () -> Unit)? = null, onPick: (LocalDateTime) -> Unit)` — same rule.

- [ ] **Step 1: Write the failing test** in `FieldIconTest.kt`

```kotlin
@Test fun aRowWithAnIconIndentsItsLabelAndOneWithoutDoesNot() {
    rule.setContent {
        DoDayTheme {
            Column {
                Picked(label = "S ikonou", value = "a", tag = "with",
                    open = false, onOpen = {},
                    leading = { FieldIcon(Icons.Rounded.CalendarMonth) }) {}
                Picked(label = "Bez ikony", value = "b", tag = "without",
                    open = false, onOpen = {}) {}
            }
        }
    }

    val with = rule.onNodeWithText("S ikonou", useUnmergedTree = true).getUnclippedBoundsInRoot()
    val without = rule.onNodeWithText("Bez ikony", useUnmergedTree = true).getUnclippedBoundsInRoot()

    assertTrue("the gutter indents the label", with.left > without.left)
}

@Test fun anEmptyGutterTakesTheSameWidthAsAFullOne() {
    rule.setContent {
        DoDayTheme {
            Column {
                Picked(label = "Plná", value = "a", tag = "full", open = false, onOpen = {},
                    leading = { FieldIcon(Icons.Rounded.Schedule) }) {}
                Picked(label = "Prázdná", value = "b", tag = "empty", open = false, onOpen = {},
                    leading = { FieldIcon(null) }) {}
            }
        }
    }

    val full = rule.onNodeWithText("Plná", useUnmergedTree = true).getUnclippedBoundsInRoot()
    val empty = rule.onNodeWithText("Prázdná", useUnmergedTree = true).getUnclippedBoundsInRoot()

    assertEquals(full.left, empty.left)
}

@Test fun aRowWithAnIconStillOpensItsList() {
    var opened = 0
    rule.setContent {
        DoDayTheme {
            Picked(label = "Kalendář", value = "Práce", tag = "picked",
                open = false, onOpen = { opened++ },
                leading = { FieldIcon(Icons.Rounded.CalendarMonth) }) {}
        }
    }

    rule.onNodeWithTag("picked").performClick()

    assertEquals(1, opened)
}
```

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.common.FieldIconTest"`
Expected: FAIL to compile — `FieldIcon` unresolved, `leading` is not a parameter of `Picked`.

- [ ] **Step 3: Write `FieldIcon` and add the `leading` slot to `Picked` and `WhenRow`**

`FieldIcon` uses `Box` + `clip(CircleShape)` + `background`, `Icon` at 16 dp with
`contentDescription = null` — the row's merged semantics already say what it is, and a second
voice on every row is noise to a screen reader.

- [ ] **Step 4: Run it and watch it pass**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.common.FieldIconTest"`
Expected: PASS, 3 tests.

- [ ] **Step 5: Run the Settings tests, which must be unmoved**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.settings.*"`
Expected: PASS, no change.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/common/FieldIcon.kt app/src/main/java/cz/olda/doday/ui/common/Picked.kt app/src/main/java/cz/olda/doday/ui/editor/WhenRow.kt app/src/androidTest/java/cz/olda/doday/ui/common/FieldIconTest.kt
git commit -m "feat: a row can wear an icon in a soft circle"
```

---

### Task 2: The pieces that take text

**Files:**
- Create: `app/src/main/java/cz/olda/doday/ui/editor/EditorFields.kt`
- Create: `app/src/main/java/cz/olda/doday/ui/editor/QuickAddLine.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt` (the quick-add block moves out)
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorFieldsTest.kt`

**Interfaces:**
- Consumes: `FieldIcon`, `FieldIconSize` from Task 1.
- Produces: `@Composable fun TitleField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier)` — `DoDayType.title` text on no box, a `colors.lines` hairline under it that turns `colors.accent` while focused, placeholder `R.string.editor_name` in `colors.quietInk`. Tag `editor-title` is applied by the caller.
- Produces: `@Composable fun InlineField(icon: ImageVector, value: String, onValueChange: (String) -> Unit, placeholder: String, tag: String, singleLine: Boolean = true)` — `FieldIcon`, 10 dp, then a `BasicTextField` with no box, `DoDayType.body` in `colors.ink`, cursor `colors.accent`.
- Produces: `@Composable fun SwitchRow(icon: ImageVector, label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, tag: String)` — the switch in `SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)`.
- Produces: `@Composable fun QuickAddLine(state: EditorState, focusRequester: FocusRequester, modifier: Modifier = Modifier)` — the capsule, the chips and the pop animation, moved out of `EditorSheet` whole and unchanged in behaviour. The field is a `BasicTextField` on a `colors.accentSoft` capsule (`DoDayShape.chip`) with `Icons.Rounded.AutoAwesome` in `colors.accent` at its start; tag `editor-line` stays on the field.

- [ ] **Step 1: Write the failing test** in `EditorFieldsTest.kt`

```kotlin
@Test fun typingIntoAnInlineFieldReportsIt() {
    var typed = ""
    rule.setContent {
        DoDayTheme {
            InlineField(icon = Icons.Rounded.Place, value = typed, onValueChange = { typed = it },
                placeholder = "Místo", tag = "field")
        }
    }

    rule.onNodeWithTag("field").performTextInput("Brno")

    assertEquals("Brno", typed)
}

@Test fun anEmptyInlineFieldShowsItsPlaceholder() {
    rule.setContent {
        DoDayTheme {
            InlineField(icon = Icons.Rounded.Place, value = "", onValueChange = {},
                placeholder = "Místo", tag = "field")
        }
    }

    rule.onNodeWithText("Místo").assertIsDisplayed()
}

@Test fun theSwitchRowReportsBothWays() {
    var on = false
    rule.setContent {
        DoDayTheme {
            SwitchRow(icon = Icons.Rounded.WbSunny, label = "Celý den", checked = on,
                onCheckedChange = { on = it }, tag = "allday")
        }
    }

    rule.onNodeWithTag("allday").performClick()

    assertTrue(on)
}

@Test fun theTitleFieldShowsItsPlaceholderAndTakesText() {
    var title = ""
    rule.setContent { DoDayTheme { TitleField(value = title, onValueChange = { title = it },
        modifier = Modifier.testTag("editor-title")) } }

    rule.onNodeWithText("Název").assertIsDisplayed()
    rule.onNodeWithTag("editor-title").performTextInput("Porada")

    assertEquals("Porada", title)
}
```

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.editor.EditorFieldsTest"`
Expected: FAIL to compile — none of the four exist.

- [ ] **Step 3: Write `EditorFields.kt` and move the quick-add block into `QuickAddLine.kt`**

The move is a move: the `seen` / `popped` / `pop` state, the `LaunchedEffect` and the
`visualTransformation` go across as they stand. Only the box becomes a capsule.

- [ ] **Step 4: Run it and watch it pass**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.editor.EditorFieldsTest"`
Expected: PASS, 4 tests.

- [ ] **Step 5: Run the quick-add tests, which prove the move changed nothing**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.editor.QuickAddColourTest" --tests "cz.olda.doday.ui.editor.EditorSheetTest"`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/editor/ app/src/androidTest/java/cz/olda/doday/ui/editor/EditorFieldsTest.kt
git commit -m "feat: the editor's own fields, out of the sheet"
```

---

### Task 3: The sheet, reassembled

**Files:**
- Modify: `app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt`
- Modify: `app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt:1183` (pass `choices`)
- Modify: `app/src/main/res/values/strings.xml` (add `editor_title_edit`, `editor_close`)
- Modify: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorBigFontTest.kt`
- Test: `app/src/androidTest/java/cz/olda/doday/ui/editor/EditorLayoutTest.kt`

**Interfaces:**
- Consumes: everything Tasks 1 and 2 produce.
- Produces: `EditorSheet(..., choices: CalendarChoices = CalendarChoices.none, ...)` — the new
  parameter, used only to tint the calendar row's circle.

**The order, top to bottom:** header (`editor_title_new` or `editor_title_edit`, with a × tagged
`editor-close` at the right) · `QuickAddLine` when `editing == null` · `TitleField` ·
**Kalendář** (`CalendarMonth`) · **Od** (`Schedule`) · **Do** (empty gutter) · **Celý den**
(`WbSunny`) · **Opakování** (`Repeat`) · **Připomenutí** (`Notifications`) · **Místo** (`Place`) ·
**Poznámka** (`Notes`). Uložit sits below the scrolling column, inside the sheet's `imePadding`.

The calendar circle's colours are `choices.colorFor(state.calendarId)`, whose `capsule(dark)` is
the fill and `strong(dark)` the glyph; null — nothing chosen, or a calendar since removed — falls
back to `FieldIcon`'s own defaults.

New strings: `editor_title_edit` = "Upravit událost", `editor_close` = "Zavřít".

- [ ] **Step 1: Write the failing test** in `EditorLayoutTest.kt`

```kotlin
@Test fun theCalendarSitsAboveTheTimes() {
    sheet()

    val calendar = rule.onNodeWithTag("editor-calendar").getUnclippedBoundsInRoot()
    val start = rule.onNodeWithTag("editor-start").getUnclippedBoundsInRoot()

    assertTrue("the calendar is above Od", calendar.bottom <= start.top)
}

/** Pinned, not scrolled to: the old sheet put Uložit under the fold on every opening. */
@Test fun theSaveButtonIsVisibleWithoutScrolling() {
    sheet()

    rule.onNodeWithTag("editor-save").assertIsDisplayed()
}

@Test fun theCrossClosesTheSheet() {
    var dismissed = 0
    sheet(onDismiss = { dismissed++ })

    rule.onNodeWithTag("editor-close").performClick()

    assertEquals(1, dismissed)
}

/** Today both say "Nová událost", which is wrong on the way in from Upravit. */
@Test fun editingSaysUpravit() {
    sheet(editing = draft)

    rule.onNodeWithText(context.getString(R.string.editor_title_edit)).assertIsDisplayed()
    rule.onNodeWithTag("editor-line").assertDoesNotExist()
}

/** Review Focus 2: a value that long must not push the label off its own row. */
@Test fun aLongCalendarNameLeavesTheLabelWhereItIs() {
    sheet(calendars = listOf(writable(1, "Pracovní kalendář s velmi dlouhým názvem 2026")))
    rule.onNodeWithTag("editor-calendar").performClick()
    rule.onNodeWithTag("calendar-choice-1").performClick()

    rule.onNodeWithText(context.getString(R.string.editor_calendar), useUnmergedTree = true)
        .assertIsDisplayed()
}

/** Review Focus 5: the calendar is gone from the phone, the row still draws. */
@Test fun aCalendarNoLongerOnThePhoneStillDraws() {
    sheet(choices = CalendarChoices.none, calendars = listOf(writable(1, "Práce")))
    rule.onNodeWithTag("editor-calendar").performClick()
    rule.onNodeWithTag("calendar-choice-1").performClick()

    rule.onNodeWithTag("editor-calendar").assertIsDisplayed()
}

/** Review Focus 3: pinned means pinned — scrolling the fields must not move it. */
@Test fun theSaveButtonDoesNotMoveWithTheFields() {
    sheet()
    val before = rule.onNodeWithTag("editor-save").getUnclippedBoundsInRoot()

    rule.onNodeWithTag("editor-notes").performScrollTo()

    assertEquals(before.top, rule.onNodeWithTag("editor-save").getUnclippedBoundsInRoot().top)
}
```

- [ ] **Step 2: Add the assertion for Review Focus 1** to `EditorBigFontTest.kt`

```kotlin
@Test fun theCalendarRowSurvivesTwiceTheFont() {
    bigFontSheet()

    rule.onNodeWithTag("editor-calendar").assertIsDisplayed()
    rule.onNodeWithText(context.getString(R.string.editor_calendar), useUnmergedTree = true)
        .assertIsDisplayed()
}
```

- [ ] **Step 3: Run both and watch them fail**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.editor.EditorLayoutTest" --tests "cz.olda.doday.ui.editor.EditorBigFontTest"`
Expected: FAIL — `editor-close` does not exist, `editor_title_edit` is not a string, the calendar
row is below Od, and `editor-save` is not displayed.

- [ ] **Step 4: Rebuild the sheet in the order above, add the two strings, pass `choices` from the shell**

The scroll is the column of rows; Uložit and the failure line sit under it in the same
`imePadding`/`navigationBarsPadding` box, so the button rides the keyboard rather than hiding
behind it.

- [ ] **Step 5: Run them and watch them pass**

Run: `./gradlew.bat connectedDebugAndroidTest --tests "cz.olda.doday.ui.editor.*"`
Expected: PASS — the seven new ones, the big-font one, and every editor test that existed before.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/cz/olda/doday/ui/editor/EditorSheet.kt app/src/main/java/cz/olda/doday/ui/shell/DoDayApp.kt app/src/main/res/values/strings.xml app/src/androidTest/java/cz/olda/doday/ui/editor/
git commit -m "feat: the editor wears the app's own face"
```

---

### Task 4: Written down, and proved

**Files:**
- Modify: `docs/design.md` (the Screens table's Editor sheet row, and a new dated section)

- [ ] **Step 1: Run the whole unit suite**

Run: `./gradlew.bat testDebugUnitTest`
Expected: PASS, 576 or more, 0 failures.

- [ ] **Step 2: Run the whole device suite**

Run: `./gradlew.bat connectedDebugAndroidTest`
Expected: PASS, 540 or more, 0 failures. A scatter of "no compose hierarchies found" is the
phone dozing, not the code: re-run those classes alone before believing them.

- [ ] **Step 3: Write the design.md section**

A dated section, "## The editor dressed like the rest of the app, 6 December": the five layouts
drawn, why the third, why the calendar moved second, and the five calls made for him. The Screens
table's Editor sheet row gains the icons and the pinned button.

- [ ] **Step 4: Commit and push**

```bash
git add docs/design.md
git commit -m "docs: the editor's new face, and the calendar that moved up"
git push
```

- [ ] **Step 5: Install the release on the phone**

Run: `./gradlew.bat installRelease`
Expected: BUILD SUCCESSFUL, "Installed on 1 device."
