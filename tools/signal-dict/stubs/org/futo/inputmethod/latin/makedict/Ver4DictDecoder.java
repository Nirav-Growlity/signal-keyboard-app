package org.futo.inputmethod.latin.makedict;

import java.io.File;

// Signal Keyboard: host-side stub for MakeDict. MakeDict only writes v2 dictionaries; the real
// Ver4DictDecoder needs the JNI BinaryDictionary, so reading is not supported here.
public class Ver4DictDecoder extends AbstractDictDecoder {
    public Ver4DictDecoder(final File dictFile) {
        throw new UnsupportedOperationException("Reading dictionaries is not supported by MakeDict");
    }

    @Override
    public DictionaryHeader readHeader() {
        throw new UnsupportedOperationException();
    }

    @Override
    public FusionDictionary readDictionaryBinary(final boolean deleteDictIfBroken) {
        throw new UnsupportedOperationException();
    }
}
