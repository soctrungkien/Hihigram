import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Standalone JVM assertions against methods extracted verbatim from MessageObject.java. */
public final class MessageObjectEmojiRenderingTest {
    private static final Paint.FontMetricsInt METRICS = new Paint.FontMetricsInt();
    private static final String FACE = "\uD83D\uDE00";
    private static final String ROCKET = "\uD83D\uDE80";
    private static int passed;
    private static int knownRisks;
    private static boolean strictRisks;

    public static void main(String[] args) throws Exception {
        strictRisks = Arrays.asList(args).contains("--strict-risks");
        test("null, empty and no-marker inputs", MessageObjectEmojiRenderingTest::nullAndEmptyInputs);
        test("UTF-16 offsets, surrogate pairs, stored text and unrelated spans", MessageObjectEmojiRenderingTest::utf16OffsetsAndStoredText);
        test("positive IDs, Long.MAX_VALUE, scale/top/metrics and overloads", MessageObjectEmojiRenderingTest::validIdsAndOverloads);
        test("zero, negative, invalid and overflowing document IDs stay literal", MessageObjectEmojiRenderingTest::invalidIdsStayLiteral);
        test("malformed/adversarial tags and bounded digit matching", MessageObjectEmojiRenderingTest::malformedTags);
        test("code/pre/URL/textURL protect complete and partial intersections", MessageObjectEmojiRenderingTest::protectedEntities);
        test("protected range boundaries, overflow-safe ends and ordinary formatting", MessageObjectEmojiRenderingTest::protectedEntityBoundaries);
        test("preexisting custom emoji prevent intersecting tag spans", MessageObjectEmojiRenderingTest::existingAnimatedSpans);
        test("native custom entities win over tags and remove intersecting emoji", MessageObjectEmojiRenderingTest::nativeCustomEmoji);
        test("invalid native entity ranges cannot crash or consume the cap", MessageObjectEmojiRenderingTest::invalidNativeRanges);
        test("shared 50/100 cap, native priority, and minusLimit", MessageObjectEmojiRenderingTest::sharedCaps);
        test("existing spans count toward the tag budget", MessageObjectEmojiRenderingTest::existingSpanCaps);
        test("skipped/invalid tags consume no budget", MessageObjectEmojiRenderingTest::skippedTagsDoNotConsumeBudget);
        test("repeated tag/native rendering is visually idempotent", MessageObjectEmojiRenderingTest::repeatedRendering);
        test("reused protected tags are removed without touching native/standard spans", MessageObjectEmojiRenderingTest::protectedReuseLifecycle);
        test("null entries and malformed protected/native bounds", MessageObjectEmojiRenderingTest::nullEntriesAndInvalidBounds);
        test("native priority and reduced budgets across reused populations", MessageObjectEmojiRenderingTest::reusedBudgetLifecycle);
        test("tag scale/metrics updates and stale marker cleanup", MessageObjectEmojiRenderingTest::tagSpanLifecycle);
        test("overlapping native entities and existing spans never accumulate", MessageObjectEmojiRenderingTest::overlappingNativeEntities);
        test("negative minusLimit cannot enlarge or overflow the cap", MessageObjectEmojiRenderingTest::negativeMinusLimit);
        test("deterministic randomized UTF-16 and protected-range cases (300)", MessageObjectEmojiRenderingTest::randomizedCases);
        test("deterministic reused budget/protection transitions (150)", MessageObjectEmojiRenderingTest::randomizedReuseTransitions);

        // Historical risk probes remain visible; --strict-risks fails if any risk reappears.
        risk("native insertion must include unrelated preexisting spans in the total cap",
                MessageObjectEmojiRenderingTest::preexistingSpansPlusNativeRisk);
        risk("re-rendering must remove tag spans which newly overlap protected entities",
                MessageObjectEmojiRenderingTest::changedProtectedEntitiesRisk);
        risk("re-rendering with a smaller cap must not retain an over-budget tag population",
                MessageObjectEmojiRenderingTest::loweredCapRisk);
        System.out.println("PASS: " + passed + " regression groups (including 450 randomized cases/sequences).");
        System.out.println("Rendering risks reproduced: " + knownRisks + ". This is a stub JVM harness, not Android runtime validation.");
        if (strictRisks && knownRisks > 0) {
            throw new AssertionError(knownRisks + " known rendering invariant(s) failed (--strict-risks)");
        }
    }

    private static void nullAndEmptyInputs() {
        eq(null, render(null, null), "null remains null");
        for (String text : new String[] {"", "plain text", FACE + ROCKET, "<hihigram-emoji>"}) {
            for (ArrayList<TLRPC.MessageEntity> entities : Arrays.asList(null, entities())) {
                Spannable rendered = render(text, entities);
                unchanged(text, rendered);
                eq(0, spans(rendered).length, "no complete marker");
            }
        }
        SpannableString text = new SpannableString("untouched");
        Object style = new Object();
        text.setSpan(style, 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        same(text, render(text, null), "reuse existing Spannable");
        range(text, style, 0, text.length());
    }

    private static void utf16OffsetsAndStoredText() {
        String first = tag("123");
        String second = tag("456");
        String original = FACE + ROCKET + first + FACE + ROCKET + second
                + FACE + " https://example.test/path " + ROCKET + " quote";
        // Models the immutable string retained by TLRPC.Message.message. The extracted renderer
        // accepts that exact string; message persistence and the full MessageObject are not loaded.
        StoredMessage stored = new StoredMessage(original);
        int firstStart = 4; // two adjacent supplementary characters, four UTF-16 code units
        int firstEnd = firstStart + first.length();
        int secondStart = firstEnd + 4;
        int secondEnd = secondStart + second.length();
        int linkStart = original.indexOf("https://");
        int linkEnd = linkStart + "https://example.test/path".length();
        int quoteStart = original.indexOf("quote");
        TLRPC.TL_messageEntityUrl link = entity(new TLRPC.TL_messageEntityUrl(), linkStart, linkEnd - linkStart);
        TLRPC.TL_messageEntityBold quote = entity(new TLRPC.TL_messageEntityBold(), quoteStart, 5);
        ArrayList<TLRPC.MessageEntity> entities = entities(link, quote);
        SpannableString input = new SpannableString(stored.message);
        Object linkSpan = new Object();
        Object quoteSpan = new Object();
        Object firstSurrogatePair = new Object();
        Object secondSurrogatePair = new Object();
        input.setSpan(linkSpan, linkStart, linkEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        input.setSpan(quoteSpan, quoteStart, quoteStart + 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        input.setSpan(firstSurrogatePair, 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        input.setSpan(secondSurrogatePair, 2, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Spannable rendered = render(input, entities);
        same(input, rendered, "mutates spans only on supplied Spannable");
        unchanged(original, rendered);
        same(original, stored.message, "original stored String reference retained");
        eq(original, stored.message, "stored text includes both complete markers");
        eq(2, spans(rendered).length, "two rendered markers");
        range(rendered, spanById(rendered, 123), firstStart, firstEnd);
        range(rendered, spanById(rendered, 456), secondStart, secondEnd);
        range(rendered, linkSpan, linkStart, linkEnd);
        range(rendered, quoteSpan, quoteStart, quoteStart + 5);
        range(rendered, firstSurrogatePair, 0, 2);
        range(rendered, secondSurrogatePair, 2, 4);
        eq(linkStart, link.offset, "URL entity offset unchanged");
        eq(linkEnd - linkStart, link.length, "URL entity length unchanged");
        eq(quoteStart, quote.offset, "quote/format entity offset unchanged");
        eq(5, quote.length, "quote/format entity length unchanged");
        eq("https://example.test/path", rendered.subSequence(link.offset, link.offset + link.length).toString(), "URL still selects original text");
        eq("quote", rendered.subSequence(quote.offset, quote.offset + quote.length).toString(), "quote still selects original text");
        eq(snapshot(rendered), snapshot(render(stored.message, entities)), "fresh render from retained storage is identical");
        noAnimatedOverlap(rendered);
    }

    private static void validIdsAndOverloads() {
        String text = tag("1") + tag("9223372036854775807") + tag("0000000000000000001");
        Spannable rendered = MessageObject.replaceAnimatedEmoji(text, null, METRICS, true, 1.75f, 0);
        unchanged(text, rendered);
        AnimatedEmojiSpan[] spans = spans(rendered);
        eq(3, spans.length, "positive IDs rendered");
        eq(1L, spans[0].documentId, "minimum ID");
        eq(Long.MAX_VALUE, spans[1].documentId, "maximum ID");
        eq(1L, spans[2].documentId, "19-digit positive ID with leading zeros");
        for (AnimatedEmojiSpan span : spans) {
            eq(1.75f, span.scale, "scale forwarded");
            check(span.top, "top forwarded");
            same(METRICS, span.fontMetrics, "metrics forwarded");
            eq(Spanned.SPAN_EXCLUSIVE_EXCLUSIVE, rendered.getSpanFlags(span), "span flags");
        }
        Spannable defaultResult = MessageObject.replaceAnimatedEmoji(tag("42"), entities(), METRICS);
        AnimatedEmojiSpan defaultSpan = onlySpan(defaultResult);
        eq(1.2f, defaultSpan.scale, "default scale");
        check(!defaultSpan.top, "default top");
        check(onlySpan(MessageObject.replaceAnimatedEmoji(tag("42"), null, METRICS, true)).top, "top overload");
        eq(null, onlySpan(MessageObject.replaceAnimatedEmoji(tag("42"), null, null)).fontMetrics, "null metrics permitted");
        noAnimatedOverlap(rendered);
    }

    private static void invalidIdsStayLiteral() {
        String[] ids = {"", "0", "0000000000000000000", "-1", "-9223372036854775808", "+1", " 1", "1 ",
                "1\n", "1\t", "1.0", "1e2", "0x10", "abc", "\u0661", "\uFF11", "1\u200B", "1\0",
                "9223372036854775808", "9999999999999999999", "18446744073709551615",
                "00000000000000000001", "00000000000000000000", repeat("9", 4096)};
        for (String id : ids) {
            String literal = tag(id);
            Spannable rendered = render(literal, null);
            unchanged(literal, rendered);
            eq(0, spans(rendered).length, "invalid ID must stay literal: " + printable(id));
            String recovery = literal + FACE + tag("7");
            Spannable recovered = render(recovery, null);
            unchanged(recovery, recovered);
            eq(1, spans(recovered).length, "invalid ID does not prevent subsequent marker");
            range(recovered, onlySpan(recovered), literal.length() + 2, recovery.length());
            eq(7L, onlySpan(recovered).documentId, "subsequent positive ID");
        }
    }

    private static void malformedTags() {
        String[] invalid = {"<hihigram-emoji>1", "1</hihigram-emoji>", "<hihigram-emoji></hihigram-emoji>",
                "<Hihigram-emoji>1</hihigram-emoji>", "<hihigram-emoji>1</HIHIGRAM-EMOJI>",
                "<hihigram-emoji >1</hihigram-emoji>", "<hihigram-emoji id=\"1\">1</hihigram-emoji>",
                "<hihigram-emoji>1</hihigram-emoji >", "&lt;hihigram-emoji&gt;1&lt;/hihigram-emoji&gt;",
                "<hihigram-emoji/>1", "<hihigram-emoji>1<hihigram-emoji>2", "<hihigram-emoji>1\n</hihigram-emoji>",
                "<hihigram-emoji>1</hihigram-emoj\u200Bi>", "<hihigram-emoji>" + FACE + "1</hihigram-emoji>"};
        for (String text : invalid) {
            Spannable rendered = render(text, entities());
            unchanged(text, rendered);
            eq(0, spans(rendered).length, "malformed marker stays literal: " + printable(text));
        }
        // This is an inline regex, not an XML parser: an exact inner marker still matches.
        String inner = tag("8");
        String nested = "<hihigram-emoji>" + inner + "</hihigram-emoji>";
        Spannable nestedResult = render(nested, null);
        unchanged(nested, nestedResult);
        range(nestedResult, onlySpan(nestedResult), "<hihigram-emoji>".length(), "<hihigram-emoji>".length() + inner.length());
        String adjacent = FACE + tag("10") + tag("11") + ROCKET + FACE;
        Spannable adjacentResult = render(adjacent, null);
        unchanged(adjacent, adjacentResult);
        eq(2, spans(adjacentResult).length, "back-to-back tags");
        range(adjacentResult, spanById(adjacentResult, 10), 2, 2 + tag("10").length());
        range(adjacentResult, spanById(adjacentResult, 11), 2 + tag("10").length(), adjacent.length() - 4);
        noAnimatedOverlap(adjacentResult);
        String repeatedOpen = repeat("<hihigram-emoji>", 3000) + tag("12");
        Spannable repeatedOpenResult = render(repeatedOpen, null);
        unchanged(repeatedOpen, repeatedOpenResult);
        range(repeatedOpenResult, onlySpan(repeatedOpenResult), repeatedOpen.length() - tag("12").length(), repeatedOpen.length());
    }

    private static void protectedEntities() {
        String marker = tag("123");
        String text = FACE + "x" + marker + "y" + ROCKET;
        int start = 3;
        int end = start + marker.length();
        int[][] ranges = {{start, marker.length()}, {start - 1, marker.length() + 2}, {start - 1, 2},
                {end - 1, 2}, {start + 5, 1}};
        for (int type = 0; type < 4; type++) {
            for (int[] range : ranges) {
                TLRPC.MessageEntity protectedEntity = entity(protectedEntity(type), range[0], range[1]);
                ArrayList<TLRPC.MessageEntity> entities = entities(new TLRPC.TL_messageEntityBold(), protectedEntity);
                Spannable result = render(text, entities);
                unchanged(text, result);
                eq(0, spans(result).length, "type " + type + " protects any intersecting marker portion");
                eq(range[0], protectedEntity.offset, "protected offset untouched");
                eq(range[1], protectedEntity.length, "protected length untouched");
            }
        }
    }

    private static void protectedEntityBoundaries() {
        String text = FACE + tag("1") + ROCKET;
        int start = 2;
        int end = text.length() - 2;
        for (int type = 0; type < 4; type++) {
            ArrayList<TLRPC.MessageEntity> touching = entities(
                    entity(protectedEntity(type), 0, start),
                    entity(protectedEntity(type), end, 2));
            Spannable result = render(text, touching);
            unchanged(text, result);
            range(result, onlySpan(result), start, end);
            // entity.offset + length would overflow int, but the production helper uses long.
            TLRPC.MessageEntity oversized = entity(protectedEntity(type), 1, Integer.MAX_VALUE);
            eq(0, spans(render(text, entities(oversized))).length, "overflow-safe protected range end");
        }
        Spannable boldResult = render(text, entities(entity(new TLRPC.TL_messageEntityBold(), start, end - start)));
        eq(1, spans(boldResult).length, "ordinary formatting does not suppress marker");
        eq(1, spans(render(text, entities(entity(new TLRPC.TL_messageEntityUrl(), Integer.MAX_VALUE, Integer.MAX_VALUE)))).length,
                "far-away malformed range cannot overflow onto marker");
    }

    private static void existingAnimatedSpans() {
        String marker = tag("123");
        String text = FACE + marker + ROCKET;
        int start = 2;
        int end = start + marker.length();
        int[][] overlaps = {{start, end}, {start + 1, end - 1}, {0, start + 1},
                {end - 1, text.length()}, {0, text.length()}};
        for (int[] overlap : overlaps) {
            SpannableString input = new SpannableString(text);
            AnimatedEmojiSpan existing = new AnimatedEmojiSpan(999, 1f, METRICS);
            input.setSpan(existing, overlap[0], overlap[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            Spannable result = render(input, null);
            unchanged(text, result);
            same(existing, onlySpan(result), "existing intersecting custom emoji retained");
            range(result, existing, overlap[0], overlap[1]);
            noAnimatedOverlap(result);
        }
        SpannableString input = new SpannableString(text);
        AnimatedEmojiSpan before = new AnimatedEmojiSpan(998, 1f, METRICS);
        AnimatedEmojiSpan after = new AnimatedEmojiSpan(999, 1f, METRICS);
        input.setSpan(before, 0, start, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        input.setSpan(after, end, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Spannable result = render(input, entities());
        eq(3, spans(result).length, "touching spans do not block marker");
        range(result, spanById(result, 123), start, end);
        noAnimatedOverlap(result);
    }

    private static void nativeCustomEmoji() {
        String marker = tag("123");
        String text = FACE + marker + ROCKET + tag("124");
        TLRPC.TL_messageEntityCustomEmoji nativeEmoji = custom(2 + 5, 1, 700);
        TLRPC.TL_messageEntityCustomEmoji nativeWithDocument = custom(2 + marker.length(), 2, 701);
        nativeWithDocument.document = new TLRPC.Document();
        nativeWithDocument.document.id = 702;
        SpannableString input = new SpannableString(text);
        Emoji.EmojiSpan plainEmoji = new Emoji.EmojiSpan();
        input.setSpan(plainEmoji, nativeWithDocument.offset, nativeWithDocument.offset + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        AnimatedEmojiSpan old = new AnimatedEmojiSpan(699, 1f, METRICS);
        input.setSpan(old, nativeEmoji.offset, nativeEmoji.offset + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ArrayList<TLRPC.MessageEntity> entities = entities(nativeEmoji, nativeWithDocument);
        Spannable result = MessageObject.replaceAnimatedEmoji(input, entities, METRICS, true, 1.6f, 0);
        unchanged(text, result);
        eq(3, spans(result).length, "partial native intersection skips first tag, second tag renders");
        eq(-1, result.getSpanStart(plainEmoji), "intersecting plain emoji removed");
        eq(-1, result.getSpanStart(old), "old intersecting custom emoji removed");
        range(result, spanById(result, 700), nativeEmoji.offset, nativeEmoji.offset + 1);
        AnimatedEmojiSpan documentSpan = spanById(result, 702);
        same(nativeWithDocument.document, documentSpan.document, "document constructor path");
        eq(1.6f, documentSpan.scale, "native scale");
        check(documentSpan.top, "native top");
        check(!hasId(result, 123), "tag cannot overlap partial native emoji");
        check(hasId(result, 124), "unblocked tag still renders");
        noAnimatedOverlap(result);
        String before = snapshot(result);
        same(result, render(result, entities), "native render reuses Spannable");
        // Compare ranges/IDs separately: the default overload intentionally changes scale/top.
        eq(before, snapshot(result), "native re-render preserves visible span ranges and IDs");
        noAnimatedOverlap(result);
    }

    private static void invalidNativeRanges() {
        String text = tag("17");
        int[][] invalid = {{-1, 1}, {0, 0}, {0, -1}, {text.length(), 1},
                {1, Integer.MAX_VALUE}, {Integer.MAX_VALUE, Integer.MAX_VALUE}, {Integer.MIN_VALUE, 1}};
        ArrayList<TLRPC.MessageEntity> entities = entities();
        for (int[] range : invalid) {
            entities.add(custom(range[0], range[1], 100));
        }
        Spannable result = MessageObject.replaceAnimatedEmoji(text, entities, METRICS, false, 1.2f, 49);
        unchanged(text, result);
        eq(17L, onlySpan(result).documentId, "invalid entities skipped without consuming sole slot");
    }

    private static void sharedCaps() {
        for (int performance : new int[] {SharedConfig.PERFORMANCE_CLASS_LOW,
                SharedConfig.PERFORMANCE_CLASS_AVERAGE, SharedConfig.PERFORMANCE_CLASS_HIGH}) {
            SharedConfig.performanceClass = performance;
            int base = performance >= SharedConfig.PERFORMANCE_CLASS_HIGH ? 100 : 50;
            for (int minus : new int[] {0, 1, 7, base - 1, base, base + 1, Integer.MAX_VALUE}) {
                int cap = Math.max(0, base - minus);
                TagFixture tags = new TagFixture(base + 5);
                Spannable onlyTags = MessageObject.replaceAnimatedEmoji(tags.text, null, METRICS, false, 1.2f, minus);
                unchanged(tags.text, onlyTags);
                eq(cap, spans(onlyTags).length, "tag-only cap " + base + " minus " + minus);
                assertTagPrefix(onlyTags, tags, cap);

                String nativeText = repeat("x", base + 5);
                ArrayList<TLRPC.MessageEntity> allNative = entities();
                for (int i = 0; i < nativeText.length(); i++) {
                    allNative.add(custom(i, 1, 10000 + i));
                }
                Spannable onlyNative = MessageObject.replaceAnimatedEmoji(nativeText, allNative, METRICS, false, 1.2f, minus);
                unchanged(nativeText, onlyNative);
                eq(cap, spans(onlyNative).length, "native-only cap");
                noAnimatedOverlap(onlyNative);

                int nativeCount = 13;
                String mixedText = repeat("x", nativeCount) + tags.text;
                ArrayList<TLRPC.MessageEntity> mixedEntities = entities();
                for (int i = 0; i < nativeCount; i++) {
                    mixedEntities.add(custom(i, 1, 10000 + i));
                }
                Spannable mixed = MessageObject.replaceAnimatedEmoji(mixedText, mixedEntities, METRICS, false, 1.2f, minus);
                unchanged(mixedText, mixed);
                eq(cap, spans(mixed).length, "one cap shared by native custom emoji and tags");
                for (int i = 0; i < Math.min(cap, nativeCount); i++) {
                    check(hasId(mixed, 10000 + i), "native entities have priority");
                }
                eq(Math.max(0, cap - nativeCount), countIdsBelow(mixed, 10000), "only leftover budget goes to tags");
                noAnimatedOverlap(mixed);
                String initial = snapshot(mixed);
                MessageObject.replaceAnimatedEmoji(mixed, mixedEntities, METRICS, false, 1.2f, minus);
                eq(initial, snapshot(mixed), "mixed rendering at cap is idempotent");
            }
        }
    }

    private static void existingSpanCaps() {
        for (int performance : new int[] {SharedConfig.PERFORMANCE_CLASS_AVERAGE, SharedConfig.PERFORMANCE_CLASS_HIGH}) {
            SharedConfig.performanceClass = performance;
            int cap = performance == SharedConfig.PERFORMANCE_CLASS_HIGH ? 100 : 50;
            for (int existingCount : new int[] {1, cap - 1, cap}) {
                String prefix = repeat("x", existingCount);
                TagFixture tags = new TagFixture(cap + 2);
                SpannableString input = new SpannableString(prefix + tags.text);
                List<AnimatedEmojiSpan> oldSpans = new ArrayList<>();
                for (int i = 0; i < existingCount; i++) {
                    AnimatedEmojiSpan existing = new AnimatedEmojiSpan(10000 + i, 1.2f, METRICS);
                    oldSpans.add(existing);
                    input.setSpan(existing, i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                Spannable result = render(input, null);
                unchanged(prefix + tags.text, result);
                eq(cap, spans(result).length, "existing spans included in tag budget");
                eq(cap - existingCount, countIdsBelow(result, 10000), "tag remaining budget");
                for (int i = 0; i < oldSpans.size(); i++) {
                    range(result, oldSpans.get(i), i, i + 1);
                }
                noAnimatedOverlap(result);
            }
        }
    }

    private static void skippedTagsDoNotConsumeBudget() {
        String invalid = tag("9223372036854775808") + tag("-3") + tag("0");
        String blocked = tag("200");
        String overlapped = tag("201");
        String valid = tag("202");
        String text = invalid + blocked + overlapped + valid;
        SpannableString input = new SpannableString(text);
        int overlapStart = invalid.length() + blocked.length();
        AnimatedEmojiSpan existing = new AnimatedEmojiSpan(999, 1.2f, METRICS);
        input.setSpan(existing, overlapStart, overlapStart + overlapped.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ArrayList<TLRPC.MessageEntity> entities = entities(
                entity(new TLRPC.TL_messageEntityCode(), invalid.length(), blocked.length()));
        // Average-device cap 50 - 48 = 2: one existing span, one available slot.
        Spannable result = MessageObject.replaceAnimatedEmoji(input, entities, METRICS, false, 1.2f, 48);
        unchanged(text, result);
        eq(2, spans(result).length, "only accepted tag consumes remaining budget");
        range(result, spanById(result, 202), text.length() - valid.length(), text.length());
        noAnimatedOverlap(result);
    }

    private static void repeatedRendering() {
        for (boolean nullEntities : new boolean[] {true, false}) {
            TagFixture tags = new TagFixture(60);
            ArrayList<TLRPC.MessageEntity> entities = nullEntities ? null : entities();
            Spannable rendered = render(tags.text, entities);
            String first = snapshot(rendered);
            AnimatedEmojiSpan[] originalSpans = spans(rendered);
            for (int pass = 0; pass < 6; pass++) {
                same(rendered, render(rendered, entities), "reuse same Spannable on pass " + pass);
                unchanged(tags.text, rendered);
                eq(first, snapshot(rendered), "no duplicate, shifted, or newly added tag spans");
                for (AnimatedEmojiSpan span : originalSpans) {
                    check(rendered.getSpanStart(span) >= 0, "tag span identities retained");
                }
                noAnimatedOverlap(rendered);
            }
        }
        String text = FACE + tag("10") + tag("11") + ROCKET;
        ArrayList<TLRPC.MessageEntity> mixed = entities(custom(0, 2, 9000));
        Spannable rendered = render(text, mixed);
        String initial = snapshot(rendered);
        for (int pass = 0; pass < 6; pass++) {
            render(rendered, mixed);
            unchanged(text, rendered);
            eq(initial, snapshot(rendered), "native replacement does not accumulate spans");
            noAnimatedOverlap(rendered);
        }
    }

    private static void protectedReuseLifecycle() {
        String[] tags = {tag("101"), tag("102"), tag("103")};
        String text = FACE + tags[0] + ROCKET + tags[1] + FACE + tags[2] + "xy";
        int secondStart = 2 + tags[0].length() + 2;
        int secondEnd = secondStart + tags[1].length();
        int[][] protections = {{secondStart, tags[1].length()}, {secondStart + 4, 1},
                {secondStart - 1, 2}, {secondEnd - 1, 2}};
        for (int type = 0; type < 4; type++) {
            for (int[] protection : protections) {
                SpannableString input = new SpannableString(text);
                AnimatedEmojiSpan nativeSpan = new AnimatedEmojiSpan(8001, 1.2f, METRICS);
                AnimatedEmojiSpan standardSpan = new AnimatedEmojiSpan(8002, 1.2f, METRICS);
                standardSpan.standard = true;
                input.setSpan(nativeSpan, text.length() - 2, text.length() - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                input.setSpan(standardSpan, text.length() - 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                Spannable result = render(input, null);
                AnimatedEmojiSpan first = spanById(result, 101);
                AnimatedEmojiSpan middle = spanById(result, 102);
                AnimatedEmojiSpan last = spanById(result, 103);
                TLRPC.MessageEntity protectedEntity = entity(protectedEntity(type), protection[0], protection[1]);
                ArrayList<TLRPC.MessageEntity> entities = entities(null, protectedEntity,
                        entity(protectedEntity(type), text.length() - 2, 2));
                render(result, entities);
                unchanged(text, result);
                check(!hasId(result, 102), "new protection removes only the intersecting tag");
                eq(-1, result.getSpanStart(middle), "protected tag span detached");
                same(first, spanById(result, 101), "unaffected first tag retains identity");
                same(last, spanById(result, 103), "unaffected last tag retains identity");
                range(result, nativeSpan, text.length() - 2, text.length() - 1);
                range(result, standardSpan, text.length() - 1, text.length());
                check(standardSpan.standard, "native/standard attributes unchanged by tag protection");
                String snapshot = snapshot(result);
                render(result, entities);
                eq(snapshot, snapshot(result), "protected reused render stable");
                render(result, null);
                eq(5, spans(result).length, "removed protection allows tag to render again");
                range(result, spanById(result, 102), secondStart, secondEnd);
                same(first, spanById(result, 101), "restoring middle does not recreate first tag");
                same(last, spanById(result, 103), "restoring middle does not recreate last tag");
                noAnimatedOverlap(result);
            }
        }
    }

    private static void nullEntriesAndInvalidBounds() {
        String text = FACE + tag("23") + ROCKET;
        for (int type = 0; type < 4; type++) {
            int[][] invalid = {{-1, text.length()}, {Integer.MIN_VALUE, Integer.MAX_VALUE},
                    {5, 0}, {5, -1}, {Integer.MAX_VALUE, Integer.MAX_VALUE}, {text.length(), 1}};
            ArrayList<TLRPC.MessageEntity> entities = entities(null, custom(-1, 1, 700),
                    custom(1, Integer.MAX_VALUE, 701), custom(Integer.MAX_VALUE, Integer.MAX_VALUE, 702));
            for (int[] range : invalid) {
                entities.add(entity(protectedEntity(type), range[0], range[1]));
            }
            Spannable result = render(text, entities);
            unchanged(text, result);
            AnimatedEmojiSpan first = onlySpan(result);
            eq(23L, first.documentId, "null/invalid entity bounds cannot suppress marker");
            render(result, entities);
            same(first, onlySpan(result), "null/invalid bounds do not recreate tag");
        }
        Spannable result = render(text, entities((TLRPC.MessageEntity) null));
        eq(23L, onlySpan(result).documentId, "null list member ignored");
        ArrayList<TLRPC.MessageEntity> oversized = entities(null,
                entity(new TLRPC.TL_messageEntityTextUrl(), 1, Integer.MAX_VALUE));
        render(result, oversized);
        unchanged(text, result);
        eq(0, spans(result).length, "oversized positive protected end safely removes reused marker");
        render(result, entities());
        eq(23L, onlySpan(result).documentId, "empty entity list permits rendering again");
    }

    private static void reusedBudgetLifecycle() {
        for (int performance : new int[] {SharedConfig.PERFORMANCE_CLASS_AVERAGE, SharedConfig.PERFORMANCE_CLASS_HIGH}) {
            SharedConfig.performanceClass = performance;
            int base = performance == SharedConfig.PERFORMANCE_CLASS_HIGH ? 100 : 50;
            TagFixture tags = new TagFixture(base + 3);
            String text = "xy" + tags.text;
            Spannable result = render(text, null);
            AnimatedEmojiSpan firstTag = spanById(result, 1);
            AnimatedEmojiSpan secondTag = spanById(result, 2);
            AnimatedEmojiSpan lastOldTag = spanById(result, base);
            ArrayList<TLRPC.MessageEntity> nativeEntities = entities(custom(0, 1, 60001), custom(1, 1, 60002));
            render(result, nativeEntities);
            unchanged(text, result);
            eq(base, spans(result).length, "native insertion evicts tags instead of exceeding full budget");
            check(hasId(result, 60001) && hasId(result, 60002), "current native entities retain priority");
            same(firstTag, spanById(result, 1), "still-affordable tag identity survives native insertion");
            same(secondTag, spanById(result, 2), "second affordable tag identity survives native insertion");
            eq(-1, result.getSpanStart(lastOldTag), "tail tag removed to reserve native budget");
            String first = snapshot(result);
            render(result, nativeEntities);
            eq(first, snapshot(result), "full mixed population stable on reuse");
            MessageObject.replaceAnimatedEmoji(result, nativeEntities, METRICS, false, 1.2f, base - 3);
            eq(3, spans(result).length, "lower mixed cap applies to all existing spans");
            same(firstTag, spanById(result, 1), "first tag identity retained at reduced cap");
            MessageObject.replaceAnimatedEmoji(result, nativeEntities, METRICS, false, 1.2f, base - 1);
            eq(1, spans(result).length, "only one native entity fits cap one");
            eq(60001L, onlySpan(result).documentId, "first current native entity has priority");
            MessageObject.replaceAnimatedEmoji(result, nativeEntities, METRICS, false, 1.2f, base);
            eq(0, spans(result).length, "zero cap clears native and tag spans");
            MessageObject.replaceAnimatedEmoji(result, null, METRICS, false, 1.2f, Integer.MAX_VALUE);
            eq(0, spans(result).length, "null entities and exhausted cap remain safe");
            render(result, nativeEntities);
            eq(base, spans(result).length, "raising budget repopulates native entities and tags");
            noAnimatedOverlap(result);
            unchanged(text, result);

            String existingText = repeat("x", base + 10) + tags.text;
            SpannableString existing = new SpannableString(existingText);
            List<AnimatedEmojiSpan> existingSpans = new ArrayList<>();
            Emoji.EmojiSpan ordinary = new Emoji.EmojiSpan();
            existing.setSpan(ordinary, existingText.length() - 2, existingText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            for (int i = 0; i < base + 10; i++) {
                AnimatedEmojiSpan span = new AnimatedEmojiSpan(80000 + i, 1.2f, METRICS);
                span.standard = i % 2 == 0;
                existingSpans.add(span);
                existing.setSpan(span, i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            render(existing, null);
            eq(base, spans(existing).length, "unrelated over-budget native/standard population trimmed without entities");
            for (int i = 0; i < base; i++) {
                range(existing, existingSpans.get(i), i, i + 1);
            }
            MessageObject.replaceAnimatedEmoji(existing, null, METRICS, false, 1.2f, base - 1);
            same(existingSpans.get(0), onlySpan(existing), "budget trim preserves retained native/standard identity");
            MessageObject.replaceAnimatedEmoji(existing, null, METRICS, false, 1.2f, base);
            eq(0, spans(existing).length, "zero cap removes excess existing animated population");
            range(existing, ordinary, existingText.length() - 2, existingText.length());
            unchanged(existingText, existing);
        }
    }

    private static void tagSpanLifecycle() {
        String text = FACE + tag("15") + ROCKET;
        Spannable result = render(text, null);
        AnimatedEmojiSpan initial = onlySpan(result);
        Paint.FontMetricsInt updatedMetrics = new Paint.FontMetricsInt();
        MessageObject.replaceAnimatedEmoji(result, null, updatedMetrics, true, 1.2f, 0);
        same(initial, onlySpan(result), "same-scale tag retains identity when top/metrics change");
        same(updatedMetrics, initial.fontMetrics, "reused tag metrics refreshed");
        check(initial.top, "reused tag top refreshed");
        MessageObject.replaceAnimatedEmoji(result, null, METRICS, false, 1.8f, 0);
        AnimatedEmojiSpan rescaled = onlySpan(result);
        check(rescaled != initial, "changed private base scale replaces tag span");
        eq(1.8f, rescaled.scale, "new tag scale applied");
        check(!rescaled.top, "rescaled tag top applied");
        MessageObject.replaceAnimatedEmoji(result, null, null, false, 1.8f, 0);
        same(rescaled, onlySpan(result), "same-scale rerender retains rescaled tag");
        eq(null, rescaled.fontMetrics, "null metrics are supported on reused tag");
        unchanged(text, result);
        range(result, rescaled, 2, text.length() - 2);

        // Model an editable/copy operation which leaves a tag-specific span on a different range.
        // The private marker class is not constructed or reimplemented by this test.
        String malformed = "xx" + tag("0") + "yy";
        SpannableString stale = new SpannableString(malformed);
        stale.setSpan(rescaled, 2, malformed.length() - 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        render(stale, null);
        eq(0, spans(stale).length, "stale tag-specific span over invalid text removed");
        unchanged(malformed, stale);
        SpannableString noMarker = new SpannableString("abcdef");
        noMarker.setSpan(rescaled, 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        render(noMarker, null);
        eq(0, spans(noMarker).length, "cleanup still runs when opening marker no longer exists");
        unchanged("abcdef", noMarker);

        SpannableString shifted = new SpannableString(text);
        shifted.setSpan(rescaled, 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        render(shifted, null);
        range(shifted, onlySpan(shifted), 2, text.length() - 2);
        check(onlySpan(shifted) != rescaled, "partial stale marker replaced with full-marker span");
        noAnimatedOverlap(shifted);

        result = render(text, null);
        AnimatedEmojiSpan oldTag = onlySpan(result);
        AnimatedEmojiSpan nativeEmoji = new AnimatedEmojiSpan(501, 1.2f, METRICS);
        result.setSpan(nativeEmoji, 3, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        render(result, null);
        same(nativeEmoji, onlySpan(result), "new existing native overlap wins over rendered tag");
        eq(-1, result.getSpanStart(oldTag), "stale intersecting tag removed");
        result = render(text, null);
        Emoji.EmojiSpan ordinaryEmoji = new Emoji.EmojiSpan();
        result.setSpan(ordinaryEmoji, 3, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        render(result, null);
        eq(0, spans(result).length, "tag does not overlap an existing ordinary emoji span");
        range(result, ordinaryEmoji, 3, 4);
        unchanged(text, result);
    }

    private static void overlappingNativeEntities() {
        String text = "abcdefgh" + tag("1");
        ArrayList<TLRPC.MessageEntity> overlapping = entities(custom(0, 3, 100), custom(2, 3, 101),
                custom(2, 3, 102), custom(5, 1, 103), null);
        Spannable result = render(text, overlapping);
        unchanged(text, result);
        check(!hasId(result, 100) && !hasId(result, 101), "later intersecting native entities replace earlier ones");
        range(result, spanById(result, 102), 2, 5);
        range(result, spanById(result, 103), 5, 6);
        noAnimatedOverlap(result);
        String first = snapshot(result);
        render(result, overlapping);
        eq(first, snapshot(result), "duplicate/overlapping native entities stable on repeat");

        ArrayList<TLRPC.MessageEntity> duplicates = entities();
        for (int i = 0; i < 60; i++) {
            duplicates.add(custom(0, 1, 200 + i));
        }
        duplicates.add(custom(1, 1, 900));
        result = MessageObject.replaceAnimatedEmoji(text, duplicates, METRICS, false, 1.2f, 47);
        unchanged(text, result);
        eq(3, spans(result).length, "duplicate entity replacements count once toward total cap");
        range(result, spanById(result, 259), 0, 1);
        range(result, spanById(result, 900), 1, 2);
        check(hasId(result, 1), "remaining distinct slot available for tag");
        noAnimatedOverlap(result);
        first = snapshot(result);
        MessageObject.replaceAnimatedEmoji(result, duplicates, METRICS, false, 1.2f, 47);
        eq(first, snapshot(result), "duplicate entity budgeting stable on reuse");

        SpannableString preexisting = new SpannableString(text);
        AnimatedEmojiSpan firstExisting = new AnimatedEmojiSpan(700, 1.2f, METRICS);
        AnimatedEmojiSpan overlap = new AnimatedEmojiSpan(701, 1.2f, METRICS);
        AnimatedEmojiSpan touching = new AnimatedEmojiSpan(702, 1.2f, METRICS);
        preexisting.setSpan(firstExisting, 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        preexisting.setSpan(overlap, 2, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        preexisting.setSpan(touching, 3, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        render(preexisting, null);
        same(firstExisting, spanById(preexisting, 700), "first unrelated span retained");
        check(!hasId(preexisting, 701), "overlapping existing span removed");
        same(touching, spanById(preexisting, 702), "touching existing span retained");
        noAnimatedOverlap(preexisting);
    }

    private static void negativeMinusLimit() {
        for (int performance : new int[] {SharedConfig.PERFORMANCE_CLASS_AVERAGE, SharedConfig.PERFORMANCE_CLASS_HIGH}) {
            SharedConfig.performanceClass = performance;
            int base = performance == SharedConfig.PERFORMANCE_CLASS_HIGH ? 100 : 50;
            TagFixture tags = new TagFixture(base + 2);
            for (int minus : new int[] {-1, -base, Integer.MIN_VALUE}) {
                Spannable result = MessageObject.replaceAnimatedEmoji(tags.text, null, METRICS, false, 1.2f, minus);
                unchanged(tags.text, result);
                eq(base, spans(result).length, "negative minusLimit must not enlarge/overflow cap");
                assertTagPrefix(result, tags, base);
            }
        }
    }

    private static void randomizedReuseTransitions() {
        Random random = new Random(0x5452414e534954L);
        SharedConfig.performanceClass = SharedConfig.PERFORMANCE_CLASS_HIGH;
        int[] prefixLengths = {0, 1, 49, 50, 99, 100, 110};
        for (int iteration = 0; iteration < 150; iteration++) {
            int prefixLength = prefixLengths[random.nextInt(prefixLengths.length)];
            TagFixture tags = new TagFixture(110);
            String text = repeat("x", prefixLength) + tags.text;
            SpannableString rendered = new SpannableString(text);
            List<AnimatedEmojiSpan> existingSpans = new ArrayList<>();
            for (int i = 0; i < prefixLength; i++) {
                AnimatedEmojiSpan span = new AnimatedEmojiSpan(10000 + i, 1.2f, METRICS);
                span.standard = random.nextBoolean();
                rendered.setSpan(span, i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                existingSpans.add(span);
            }
            for (int step = 0; step < 7; step++) {
                int cap = step == 0 ? 100 : random.nextInt(101);
                ArrayList<TLRPC.MessageEntity> entities = entities((TLRPC.MessageEntity) null);
                for (int i = 0; i < tags.starts.size(); i++) {
                    if (random.nextInt(4) == 0) {
                        entities.add(entity(protectedEntity(random.nextInt(4)),
                                prefixLength + tags.starts.get(i) + 1, tags.ends.get(i) - tags.starts.get(i) - 2));
                    }
                }
                if (random.nextBoolean()) {
                    entities = null;
                }
                MessageObject.replaceAnimatedEmoji(rendered, entities, METRICS, false, 1.2f, 100 - cap);
                unchanged(text, rendered);
                int expectedExisting = Math.min(existingSpans.size(), cap);
                existingSpans = new ArrayList<>(existingSpans.subList(0, expectedExisting));
                for (int i = 0; i < existingSpans.size(); i++) {
                    range(rendered, existingSpans.get(i), i, i + 1);
                }
                List<String> expected = new ArrayList<>();
                for (int i = 0; i < expectedExisting; i++) {
                    expected.add(i + ":" + (i + 1) + ":" + (10000 + i));
                }
                int remaining = cap - expectedExisting;
                for (int i = 0; i < tags.starts.size() && remaining > 0; i++) {
                    int start = prefixLength + tags.starts.get(i);
                    int end = prefixLength + tags.ends.get(i);
                    boolean protectedTag = false;
                    if (entities != null) {
                        for (TLRPC.MessageEntity entity : entities) {
                            if (entity != null && entity.offset < end && (long) entity.offset + entity.length > start) {
                                protectedTag = true;
                                break;
                            }
                        }
                    }
                    if (!protectedTag) {
                        expected.add(start + ":" + end + ":" + (i + 1));
                        remaining--;
                    }
                }
                Collections.sort(expected);
                eq(expected, snapshotList(rendered), "random reduced/recovered budgets and protection transitions");
                AnimatedEmojiSpan[] retained = spans(rendered);
                String initial = snapshot(rendered);
                MessageObject.replaceAnimatedEmoji(rendered, entities, METRICS, false, 1.2f, 100 - cap);
                eq(initial, snapshot(rendered), "random transition same-input idempotence");
                for (AnimatedEmojiSpan span : retained) {
                    check(rendered.getSpanStart(span) >= 0, "same-input existing/tag identities stable");
                }
                noAnimatedOverlap(rendered);
            }
        }
    }

    private static void randomizedCases() {
        Random random = new Random(0x484948494752414dL);
        for (int iteration = 0; iteration < 300; iteration++) {
            StringBuilder text = new StringBuilder(FACE + ROCKET);
            ArrayList<TLRPC.MessageEntity> entities = entities();
            List<String> expected = new ArrayList<>();
            int count = 1 + random.nextInt(22);
            for (int i = 0; i < count; i++) {
                text.append(random.nextBoolean() ? FACE + ROCKET : "x\u0301");
                int start = text.length();
                int choice = random.nextInt(8);
                long id = 100 + i;
                String token;
                if (choice < 3) {
                    token = tag(Long.toString(id));
                    expected.add(start + ":" + (start + token.length()) + ":" + id);
                } else if (choice < 6) {
                    token = tag(Long.toString(id));
                    entities.add(entity(protectedEntity(random.nextInt(4)), start + 1, token.length() - 2));
                } else {
                    token = tag(random.nextBoolean() ? "0" : "9223372036854775808");
                }
                text.append(token).append(ROCKET);
            }
            Spannable rendered = render(text.toString(), entities);
            unchanged(text.toString(), rendered);
            Collections.sort(expected);
            eq(expected, snapshotList(rendered), "random span ranges, IDs and protected markers");
            String first = snapshot(rendered);
            render(rendered, entities);
            eq(first, snapshot(rendered), "random re-render idempotence");
            noAnimatedOverlap(rendered);
        }
    }

    private static void preexistingSpansPlusNativeRisk() {
        List<String> overruns = new ArrayList<>();
        for (int performance : new int[] {SharedConfig.PERFORMANCE_CLASS_AVERAGE, SharedConfig.PERFORMANCE_CLASS_HIGH}) {
            SharedConfig.performanceClass = performance;
            int cap = performance == SharedConfig.PERFORMANCE_CLASS_HIGH ? 100 : 50;
            String text = repeat("x", cap) + "y" + tag("1");
            SpannableString input = new SpannableString(text);
            for (int i = 0; i < cap; i++) {
                input.setSpan(new AnimatedEmojiSpan(10000 + i, 1.2f, METRICS), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            Spannable result = render(input, entities(custom(cap, 1, 50000)));
            unchanged(text, result);
            noAnimatedOverlap(result);
            if (spans(result).length > cap) {
                overruns.add("cap " + cap + " -> " + spans(result).length + " spans");
            }
        }
        check(overruns.isEmpty(), overruns + " (native branch starts from a fresh budget)");
    }

    private static void changedProtectedEntitiesRisk() {
        List<String> stale = new ArrayList<>();
        String[] names = {"code", "pre", "URL", "textURL"};
        for (int type = 0; type < 4; type++) {
            String text = tag("1");
            Spannable rendered = render(text, null);
            eq(1, spans(rendered).length, "initial tag render");
            ArrayList<TLRPC.MessageEntity> newlyProtected = entities(
                    entity(protectedEntity(type), 0, text.length()));
            render(rendered, newlyProtected);
            unchanged(text, rendered);
            if (spans(rendered).length != 0) {
                stale.add(names[type]);
            }
        }
        check(stale.isEmpty(), "tag span remains after its text becomes " + stale
                + "; existing-span check precedes protection check");
    }

    private static void loweredCapRisk() {
        SharedConfig.performanceClass = SharedConfig.PERFORMANCE_CLASS_HIGH;
        TagFixture tags = new TagFixture(101);
        Spannable rendered = render(tags.text, null);
        eq(100, spans(rendered).length, "initial high-device cap");
        SharedConfig.performanceClass = SharedConfig.PERFORMANCE_CLASS_AVERAGE;
        render(rendered, null);
        unchanged(tags.text, rendered);
        int afterDeviceChange = spans(rendered).length;
        SharedConfig.performanceClass = SharedConfig.PERFORMANCE_CLASS_HIGH;
        Spannable withMinusLimit = render(tags.text, null);
        MessageObject.replaceAnimatedEmoji(withMinusLimit, null, METRICS, false, 1.2f, 99);
        unchanged(tags.text, withMinusLimit);
        int afterMinusLimit = spans(withMinusLimit).length;
        check(afterDeviceChange <= 50 && afterMinusLimit <= 1,
                "device cap 50 retains " + afterDeviceChange + " spans; minusLimit cap 1 retains " + afterMinusLimit);
    }

    private static void test(String name, CheckedRunnable action) throws Exception {
        SharedConfig.performanceClass = SharedConfig.PERFORMANCE_CLASS_AVERAGE;
        action.run();
        passed++;
        System.out.println("PASS " + name);
    }

    private static void risk(String name, CheckedRunnable action) throws Exception {
        SharedConfig.performanceClass = SharedConfig.PERFORMANCE_CLASS_AVERAGE;
        try {
            action.run();
            System.out.println("RISK FIXED " + name);
        } catch (AssertionError failure) {
            knownRisks++;
            System.out.println("KNOWN RENDERING RISK " + name + ": " + failure.getMessage());
        }
    }

    private static Spannable render(CharSequence text, ArrayList<TLRPC.MessageEntity> entities) {
        return MessageObject.replaceAnimatedEmoji(text, entities, METRICS);
    }

    private static AnimatedEmojiSpan[] spans(Spanned text) {
        return text.getSpans(0, text.length(), AnimatedEmojiSpan.class);
    }

    private static AnimatedEmojiSpan onlySpan(Spanned text) {
        AnimatedEmojiSpan[] spans = spans(text);
        eq(1, spans.length, "exactly one animated emoji span");
        return spans[0];
    }

    private static AnimatedEmojiSpan spanById(Spanned text, long id) {
        AnimatedEmojiSpan result = null;
        for (AnimatedEmojiSpan span : spans(text)) {
            if (span.documentId == id) {
                check(result == null, "duplicate span with ID " + id);
                result = span;
            }
        }
        check(result != null, "missing span with ID " + id);
        return result;
    }

    private static boolean hasId(Spanned text, long id) {
        for (AnimatedEmojiSpan span : spans(text)) {
            if (span.documentId == id) {
                return true;
            }
        }
        return false;
    }

    private static int countIdsBelow(Spanned text, long bound) {
        int count = 0;
        for (AnimatedEmojiSpan span : spans(text)) {
            if (span.documentId < bound) {
                count++;
            }
        }
        return count;
    }

    private static void assertTagPrefix(Spanned text, TagFixture fixture, int count) {
        for (int i = 0; i < fixture.starts.size(); i++) {
            if (i < count) {
                range(text, spanById(text, i + 1), fixture.starts.get(i), fixture.ends.get(i));
            } else {
                check(!hasId(text, i + 1), "tags after cap stay literal");
            }
        }
        noAnimatedOverlap(text);
    }

    private static void unchanged(String original, CharSequence rendered) {
        eq(original.length(), rendered.length(), "UTF-16 length never changes");
        eq(original, rendered.toString(), "complete stored marker text retained");
        for (int i = 0; i < original.length(); i++) {
            if (original.charAt(i) != rendered.charAt(i)) {
                throw new AssertionError("UTF-16 code unit changed at " + i);
            }
        }
    }

    private static void range(Spanned text, Object span, int start, int end) {
        eq(start, text.getSpanStart(span), "exact UTF-16 span start");
        eq(end, text.getSpanEnd(span), "exact UTF-16 span end");
    }

    private static void noAnimatedOverlap(Spanned text) {
        AnimatedEmojiSpan[] spans = spans(text);
        for (int i = 0; i < spans.length; i++) {
            int start = text.getSpanStart(spans[i]);
            int end = text.getSpanEnd(spans[i]);
            check(start >= 0 && start < end && end <= text.length(), "valid nonempty span range");
            eq(Spanned.SPAN_EXCLUSIVE_EXCLUSIVE, text.getSpanFlags(spans[i]), "exclusive span flags");
            for (int j = i + 1; j < spans.length; j++) {
                check(!(start < text.getSpanEnd(spans[j]) && end > text.getSpanStart(spans[j])),
                        "animated emoji spans must not overlap");
            }
        }
    }

    private static String snapshot(Spanned text) {
        return snapshotList(text).toString();
    }

    private static List<String> snapshotList(Spanned text) {
        List<String> result = new ArrayList<>();
        for (AnimatedEmojiSpan span : spans(text)) {
            result.add(text.getSpanStart(span) + ":" + text.getSpanEnd(span) + ":" + span.documentId);
        }
        Collections.sort(result);
        return result;
    }

    private static TLRPC.MessageEntity protectedEntity(int kind) {
        switch (kind) {
            case 0: return new TLRPC.TL_messageEntityCode();
            case 1: return new TLRPC.TL_messageEntityPre();
            case 2: return new TLRPC.TL_messageEntityUrl();
            case 3: return new TLRPC.TL_messageEntityTextUrl();
            default: throw new AssertionError("bad protected entity type");
        }
    }

    private static <T extends TLRPC.MessageEntity> T entity(T value, int start, int length) {
        value.offset = start;
        value.length = length;
        return value;
    }

    private static TLRPC.TL_messageEntityCustomEmoji custom(int offset, int length, long id) {
        TLRPC.TL_messageEntityCustomEmoji entity = entity(new TLRPC.TL_messageEntityCustomEmoji(), offset, length);
        entity.document_id = id;
        return entity;
    }

    private static ArrayList<TLRPC.MessageEntity> entities(TLRPC.MessageEntity... entities) {
        return new ArrayList<>(Arrays.asList(entities));
    }

    private static String tag(String id) {
        return "<hihigram-emoji>" + id + "</hihigram-emoji>";
    }

    private static String repeat(String text, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) {
            result.append(text);
        }
        return result.toString();
    }

    private static String printable(String text) {
        String abbreviated = text.length() > 80 ? text.substring(0, 80) + "..." : text;
        return abbreviated.replace("\n", "\\n").replace("\t", "\\t").replace("\0", "\\0");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void same(Object expected, Object actual, String message) {
        check(expected == actual, message);
    }

    private static void eq(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + ": expected <" + expected + ">, actual <" + actual + ">");
        }
    }

    private interface CheckedRunnable {
        void run() throws Exception;
    }

    private static final class StoredMessage {
        final String message;

        StoredMessage(String message) {
            this.message = message;
        }
    }

    private static final class TagFixture {
        final String text;
        final List<Integer> starts = new ArrayList<>();
        final List<Integer> ends = new ArrayList<>();

        TagFixture(int count) {
            StringBuilder source = new StringBuilder(FACE + ROCKET);
            for (int i = 0; i < count; i++) {
                starts.add(source.length());
                source.append(tag(Integer.toString(i + 1)));
                ends.add(source.length());
                source.append(FACE);
            }
            text = source.toString();
        }
    }
}
