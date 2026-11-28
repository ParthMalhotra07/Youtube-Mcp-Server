# TextNormalizer

Source: [`TextNormalizer.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/TextNormalizer.java)  
Kind: class

## What it does

Turns free text (titles, tags, descriptions) into comparable word tokens: Unicode-normalised, lower case, without links or punctuation, and without common English filler words.

Missing, blank, or all-filler text gives no tokens. Input is cut at `MAX_INPUT_LENGTH` characters so one huge text cannot make scoring slow.

## Members

- `private static final Pattern SEPARATOR`: Anything that is not a letter, a combining mark, a digit or a zero-width joiner or non-joiner.
- `private static boolean hasLetterOrDigit(String token)`: A run of only joiners or marks (for example between two emoji) is not a word.
