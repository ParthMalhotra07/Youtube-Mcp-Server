# MetadataSanitizer

Source: [`MetadataSanitizer.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/MetadataSanitizer.java)  
Kind: class  
Requirements: NFR-SEC05

## What it does

Cleans everything that comes from the YouTube API before the rest of the feature sees it (NFR-SEC05). Video titles, tags and descriptions are written by strangers, so they are treated as untrusted data: text is stripped of control and invisible characters and length-capped, and identifiers must have the exact expected shape. Nothing in metadata is ever used as an instruction, a command, a URL or a query without encoding.

## Members

- `private static final Pattern WHITESPACE`: Unicode-aware, so non-breaking and other exotic spaces collapse like normal ones.
- `public static Optional<VideoMetadata> sanitize(VideoMetadata video)`
- `static String clean(String text, int maxLength)`: Removes characters that are invisible or can disguise text, turns control characters into spaces, collapses whitespace and caps the length.
- `private static boolean isInvisibleOrUnsafe(int cp)`: Zero-width and other format characters, direction overrides, invisible "tag" characters (used to hide text), lone surrogates, private-use and unassigned code points.

## Implementation notes

- Code points U+E0100 to U+E01EF (the Variation Selectors Supplement) are removed. They render as nothing and can be used to hide data inside a title, so they are treated like other invisible format characters.
- U+200C and U+200D (zero-width non-joiner and joiner) are kept: they change how Hindi, Persian and other scripts are written, and removing them would change or split words.
