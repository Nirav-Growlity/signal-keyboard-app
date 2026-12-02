/*
 * Signal Keyboard (personal modification of FUTO Keyboard): builds a binary main dictionary
 * (.dict, format v2 / version 202, the same format as the bundled main_en.dict) from one or more
 * "combined" word lists, so extra words (for example Hinglish spellings) can be added to a
 * language's dictionary and imported in the app (Languages & Models -> import file).
 *
 * Uses FUTO's own makedict encoder (tests/src/.../makedict). Build and run with build.ps1.
 *
 * Usage: MakeDict <out.dict> <locale> <description> <list.combined[.gz]>...
 * When a word appears in several lists, the highest frequency wins.
 * Combined format (one entry per line, header line first):
 *   dictionary=main:en,locale=en,description=English,date=1414726273,version=54
 *    word=the,f=222,flags=,originalFreq=222
 * Lines other than " word=" lines (shortcut, bigram) are ignored.
 */
import org.futo.inputmethod.latin.makedict.BinaryDictEncoderUtils;
import org.futo.inputmethod.latin.makedict.FormatSpec;
import org.futo.inputmethod.latin.makedict.FusionDictionary;
import org.futo.inputmethod.latin.makedict.ProbabilityInfo;
import org.futo.inputmethod.latin.makedict.Ver2DictEncoder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public class MakeDict {
    private static final class Entry {
        int freq;
        boolean offensive;
        boolean notAWord;
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            System.err.println("Usage: MakeDict <out.dict> <locale> <description> <list.combined[.gz]>...");
            System.exit(2);
        }
        final File out = new File(args[0]);
        final String locale = args[1];
        final String description = args[2];

        final Map<String, Entry> words = new LinkedHashMap<>();
        for (int i = 3; i < args.length; i++) {
            int n = read(new File(args[i]), words);
            System.out.println("read " + n + " words from " + args[i]);
        }

        final HashMap<String, String> attributes = new HashMap<>();
        attributes.put("dictionary", "main:" + locale.toLowerCase());
        attributes.put("locale", locale);
        attributes.put("description", description);
        attributes.put("date", String.valueOf(System.currentTimeMillis() / 1000));
        attributes.put("version", "54");

        final FusionDictionary dict = new FusionDictionary(new FusionDictionary.PtNodeArray(),
                new FormatSpec.DictionaryOptions(attributes));
        for (Map.Entry<String, Entry> e : words.entrySet()) {
            final Entry v = e.getValue();
            dict.add(e.getKey(), new ProbabilityInfo(v.freq), v.notAWord, v.offensive);
        }

        final Ver2DictEncoder encoder = new Ver2DictEncoder(out, Ver2DictEncoder.CODE_POINT_TABLE_ON);
        encoder.writeDictionary(dict, new FormatSpec.FormatOptions(FormatSpec.VERSION202));
        System.out.println("wrote " + words.size() + " words to " + out + " (" + out.length() + " bytes)");
    }

    private static int read(File file, Map<String, Entry> words) throws Exception {
        InputStream in = new FileInputStream(file);
        if (file.getName().endsWith(".gz")) in = new GZIPInputStream(in);
        int count = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.startsWith(" word=")) continue;
                String word = null;
                int freq = -1;
                boolean offensive = false, notAWord = false;
                // word=<w>,f=<n>,... ; the word itself never contains ",f="
                final String body = line.substring(1);
                final int fIdx = body.indexOf(",f=");
                if (fIdx < 0) continue;
                word = body.substring("word=".length(), fIdx);
                for (String part : body.substring(fIdx + 1).split(",")) {
                    final int eq = part.indexOf('=');
                    if (eq < 0) continue;
                    final String k = part.substring(0, eq), val = part.substring(eq + 1);
                    if (k.equals("f")) freq = Integer.parseInt(val);
                    else if (k.equals("possibly_offensive")) offensive = val.equals("true");
                    else if (k.equals("not_a_word")) notAWord = val.equals("true");
                }
                if (word.isEmpty() || freq < 0) continue;
                freq = Math.max(0, Math.min(255, freq));
                Entry e = words.get(word);
                if (e == null) {
                    e = new Entry();
                    e.freq = freq;
                    e.notAWord = notAWord;
                    words.put(word, e);
                } else {
                    e.freq = Math.max(e.freq, freq);
                    // a real word in any list makes it a real word (e.g. a spelling I really use)
                    e.notAWord &= notAWord;
                }
                e.offensive |= offensive;
                count++;
            }
        }
        return count;
    }
}
