package ict.minesunshineone.chinesefood.block.entity;

/** Wall slots count Unicode code points; storage and the client edit box count UTF-16 units. */
public final class WallText {
    public static final int MAX_UNITS = 2048;

    private WallText() { }

    public static String limit(String text, int slots) {
        StringBuilder result = new StringBuilder(Math.min(text.length(), slots));
        for (int offset = 0; offset < text.length() && slots > 0;) {
            int point = text.codePointAt(offset);
            offset += Character.charCount(point);
            if (point == '\r' || point == '\n' || (point >= Character.MIN_SURROGATE && point <= Character.MAX_SURROGATE)) {
                continue;
            }
            result.appendCodePoint(point);
            slots--;
        }
        return result.toString();
    }

    public static int[] verticalSlots(String text, int slots) {
        return limit(text, slots).codePoints().toArray();
    }
}
