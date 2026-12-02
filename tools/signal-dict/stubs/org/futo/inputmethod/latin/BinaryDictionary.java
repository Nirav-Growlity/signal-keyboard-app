package org.futo.inputmethod.latin;

// Signal Keyboard: host-side stub for MakeDict. Only the constants the makedict encoder needs,
// so the real (JNI-backed) BinaryDictionary and its Android dependencies aren't compiled.
public final class BinaryDictionary {
    public static final int NOT_A_VALID_TIMESTAMP = -1;
    public static final int FORMAT_WORD_PROPERTY_PROBABILITY_INDEX = 0;
    public static final int FORMAT_WORD_PROPERTY_TIMESTAMP_INDEX = 1;
    public static final int FORMAT_WORD_PROPERTY_LEVEL_INDEX = 2;
    public static final int FORMAT_WORD_PROPERTY_COUNT_INDEX = 3;
}
