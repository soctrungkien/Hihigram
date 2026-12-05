# Standalone MessageObject emoji rendering regressions

Run from the repository root on Windows with PowerShell and a full JDK:

```powershell
.\TMessagesProj\src\test\emoji\run-message-object-emoji.ps1
# If necessary:
.\TMessagesProj\src\test\emoji\run-message-object-emoji.ps1 -JdkHome 'C:\path\to\jdk-21'
# Fail for the separately reported production rendering risks as well:
.\TMessagesProj\src\test\emoji\run-message-object-emoji.ps1 -StrictRisks
```

The runner never invokes Gradle, downloads dependencies, or edits production. It discovers
`javac.exe` in `JDK_HOME`, `JAVA_HOME`, `PATH`, or common JDK locations (including cached
`.gradle/jdks` installations). It uses the matching `java.exe` from that JDK.

## What actually runs

1. `ExtractMessageObjectEmoji.java` reads the working-tree version of
   `src/main/java/org/telegram/messenger/MessageObject.java`.
2. It extracts **verbatim** the `HIHIGRAM_EMOJI_TAG` declaration, the private
   `HihigramEmojiSpan` marker subclass, the three static `replaceAnimatedEmoji` overloads,
   and the private `replaceHihigramEmojiTags` method. Their method bodies, subclass and regex
   are not maintained as test copies. The extractor fails if the expected declarations cannot
   be found, and prints the source SHA-256.
3. Those declarations are compiled in a temporary `MessageObject` wrapper alongside
   `EmojiRenderingStubs.java` and `MessageObjectEmojiRenderingTest.java`.
4. Java assertions/checks run without JUnit. Compilation and regression assertion failures
   fail the script. Generated sources and `.class` files are removed in `finally`.

All generated files are under `%LOCALAPPDATA%/Temp/opencode/message-object-emoji-<guid>`,
not in the checkout. The Java sources in this directory are deliberately outside `src/test/java`:
these default-package Android/Telegram substitutes must not be mixed into the Gradle tests.

## Regression coverage

- Exact retained string, length, and **every UTF-16 code unit**; exact span start/end offsets,
  URL/format entity offsets and lengths, selection/quote ranges, and unrelated span ranges.
  Supplementary characters occur in adjacent pairs before, between, and after markers.
- Retained immutable stored-message string and identical fresh renders from that string.
- Positive IDs, leading zeros, `Long.MAX_VALUE`, and scale/top/font-metrics forwarding.
- Literal zero, negative, signed, overflowing, non-ASCII, overlong, whitespace-containing,
  and otherwise invalid IDs; a later valid marker must still render.
- Incomplete/malformed markers, altered case/attributes, escaped tags, NUL/zero-width characters,
  a 4096-digit ID, 3000 repeated opening tags, adjacent tags, and nested marker behavior.
  The production matcher is inline, not an XML parser: an exact inner marker can render.
- Code/pre/URL/textURL protection for complete, enclosing, and one-character intersections;
  touching endpoints do not suppress a marker; large entity ends are checked without int overflow.
- Existing animated/custom emoji spans suppress intersecting tags, including partial overlap;
  touching spans are allowed. Native entities have priority, use either document constructor,
  and replace intersecting ordinary/animated emoji without accumulating overlapping spans.
- Invalid native entity offsets/lengths cannot crash or consume a slot.
- Low/average device cap 50, high device cap 100, native-only/tag-only/mixed budgets, native
  priority, `minusLimit` including exhausted budgets, existing-span tag budgeting, and skipped
  markers not consuming slots.
- Repeated rendering with the **same entities and budget**: text/ranges/count/IDs remain stable,
  tag span identities are retained, and native span recreation does not cause duplicates.
- Newly protected ranges on reused Spannables remove only tag-created spans, keep unaffected
  tag identities, preserve native/standard spans, and can render again after protection is removed.
- Native insertion into already-full tag/native/standard populations; lower/zero budgets with
  null and non-null entities; higher budgets restoring eligible native entities/tags.
- Same-scale tag identity with refreshed top/metrics, changed scale, malformed/stale tag-span
  ranges, overlapping native entities, duplicate native entities counting once, and negative
  `minusLimit` values (including `Integer.MIN_VALUE`) never enlarging/overflowing the cap.
- Null entity-list members and negative, empty, out-of-bounds, and int-overflowing entity ranges.
- 300 deterministic randomized strings with adjacent surrogate pairs, combining characters,
  valid/invalid markers, protected ranges, and repeat renders; another 150 reused-population
  sequences with seven budget/protection changes each, plus an idempotence check after each change.

## Fixed production risks / regression gates

The three historical risk probes now print `RISK FIXED` in both modes. `-StrictRisks` fails if
any of them reappears. Default mode retains the historical diagnostic reporting behavior, but
new ordinary regression groups also cover these lifecycles and fail normally.

1. **Total cap bypass with existing spans plus new native entities:** fixed by prioritizing current
   native entities, then retaining only affordable nonintersecting existing native/standard spans,
   then rendering tags from the remaining budget. Both 50 and 100 limits cover the entire
   `AnimatedEmojiSpan` population, not only additions. Ordinary `Emoji.EmojiSpan` limits remain
   the responsibility of the existing ordinary emoji renderer.
2. **Stale rendered tags after entity changes on a reused Spannable:** fixed with a private
   `HihigramEmojiSpan` subtype and full tag reconciliation. New code/pre/URL/textURL protection
   removes tag-created spans, without misclassifying unrelated native/standard spans as tags.
   The marker regex and entire UTF-16 text remain unchanged.
3. **Lower budgets do not trim existing spans:** fixed by reconciling both existing animated spans
   and tag spans on every call, including null entities, zero budget and no remaining marker.

Current native entities keep their existing document constructor/top/scale behavior and priority.
They still replace intersecting ordinary/animated emoji; native entities and unrelated spans are
not made literal by tag-only protected-range cleanup. Same-range/ID/scale tags retain identities
and refresh metrics/top. Tag scale changes replace only the affected tag span.

## Boundaries / limitations

This is **not an Android runtime or instrumentation test**. The real parsing/replacement
methods execute on the JVM, but Android `SpannableString`, `TextUtils`, `Paint`,
`AnimatedEmojiSpan`, `SharedConfig`, `Emoji`, `AndroidUtilities`, and TLRPC are lightweight
substitutes. The span stub models UTF-16 indices, nonempty/empty range intersection, span
identity, flags and removal; it does not model layout, drawing, watchers, priority sorting,
paragraph spans, bidi, or Android span-copy/subsequence corner cases.

The full MessageObject constructor, instance `getEntities()` wrapper, message persistence,
translations, networking/document validity, drawable loading, accessibility, selection/copy UI,
and actual `ReplacementSpan` measurement/drawing are not executed. The stored-text check uses
an immutable string holder and the renderer's exact input/output, not a persistence round trip.
A positive but nonexistent Telegram document ID can create a span; this harness cannot establish
whether Android shows a placeholder or blank content. URL/code/pre protection here is exercised
through TLRPC entities, not automatically detected links or preexisting Android URL/style spans.

The private tag subtype identifies spans created directly by this renderer. An external
`AnimatedEmojiSpan.cloneSpan`/`cloneSpans` operation currently creates base spans and loses that
identity; such copies (and unmarked spans from older implementations) are conservatively treated
as native/external spans on re-entry. Tag-only protected-range cleanup cannot safely remove them
without changing that external API or misclassifying native emoji. Real Android clone/copy flows
remain an integration-test follow-up.

Validated locally with the cached Eclipse Adoptium JDK 21: **22 regression groups passed**
(including 300 randomized cases and 150 transition sequences), with **zero reproduced risks**.
Both default and `-StrictRisks` modes pass.
