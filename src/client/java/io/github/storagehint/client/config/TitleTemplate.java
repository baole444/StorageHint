package io.github.storagehint.client.config;

import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An editable menu title. {@code *} stands for any text and {@code {page}} for the page number.
 */
public final class TitleTemplate {
    public static final String PageToken = "{page}";
    /**
     * How many {@code *} a template may contain. Each one multiplies the time that a long title can take to match.
     */
    public static final int MaxWildcards = 3;
    /**
     * The length of the longest title that can match.
     */
    public static final int MaxTitleLength = 128;

    private static final Pattern Token = Pattern.compile("\\{page}|\\*");
    /**
     * The template as written by the player.
     */
    public final String text;

    private final Pattern pattern;

    /**
     * Creates a template.
     * @param text the template text, containing {@code {page}} at most once
     */
    public TitleTemplate(String text) {
        this.text = text;
        this.pattern = compile(text);
    }

    /**
     * Checks a template for a menu that has a page number.
     * @param text the template text
     * @return whether the text contains {@code {page}} exactly once and no more than {@link #MaxWildcards} {@code *}
     */
    public static boolean isPageTemplate(String text) {
        int first = text.indexOf(PageToken);
        return first >= 0 && first == text.lastIndexOf(PageToken) && hasFewWildcards(text);
    }

    /**
     * Checks a template for a menu without a page number.
     * @param text the template text
     * @return whether the text is not blank, has no {@code {page}} and no more than {@link #MaxWildcards} {@code *}
     */
    public static boolean isPlainTemplate(String text) {
        return !text.isBlank() && !text.contains(PageToken) && hasFewWildcards(text);
    }

    /**
     * Tests a whole title against this template.
     * @param title the menu title, without formatting codes
     * @return whether the title matches
     */
    public boolean matches(String title) {
        return title.length() <= MaxTitleLength && pattern.matcher(title).matches();
    }

    /**
     * Reads the page number from a title.
     * @param title the menu title, without formatting codes
     * @return the page number, or empty if the title does not match or the template has no page number
     */
    public OptionalInt page(String title) {
        if (title.length() > MaxTitleLength) return OptionalInt.empty();
        Matcher matcher = pattern.matcher(title);
        if (matcher.groupCount() == 0 || !matcher.matches()) return OptionalInt.empty();
        return OptionalInt.of(Integer.parseInt(matcher.group(1)));
    }

    private static boolean hasFewWildcards(String text) {
        return text.chars().filter(character -> character == '*').count() <= MaxWildcards;
    }

    private static Pattern compile(String text) {
        StringBuilder regex = new StringBuilder();
        Matcher token = Token.matcher(text);
        int end = 0;
        while (token.find()) {
            regex.append(Pattern.quote(text.substring(end, token.start())));
            regex.append(token.group().equals(PageToken) ? "(\\d{1,4})" : ".*");
            end = token.end();
        }
        return Pattern.compile(regex.append(Pattern.quote(text.substring(end))).toString());
    }
}
